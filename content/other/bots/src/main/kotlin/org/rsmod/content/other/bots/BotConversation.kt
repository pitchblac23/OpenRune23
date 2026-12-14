package org.rsmod.content.other.bots

import org.rsmod.api.player.stat.statBase
import org.rsmod.api.random.GameRandom
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Player
import org.rsmod.game.stat.PlayerSkillXPTable

/**
 * lets bots answer what real players say near them.
 *
 * Each tick it reads the public chat real players sent that tick (it is only kept for one tick),
 * picks one or two bots in earshot that aren't on cooldown, and queues a short, lowercase reply a
 * few seconds later, like someone typing. Bots asked about their level answer with their real level
 * in the skill they are training.
 */
internal class BotConversation(
    private val random: GameRandom,
    private val mapClock: MapClock,
    private val enabled: Boolean,
) {
    private val lastHeard = HashMap<Player, Any>()

    fun listen(players: Iterable<Player>, bots: List<Bot>) {
        if (!enabled || bots.isEmpty()) {
            lastHeard.clear()
            return
        }
        lastHeard.keys.retainAll(players.toSet())
        for (player in players) {
            val message = player.publicMessage ?: continue
            if (lastHeard[player] === message) continue
            lastHeard[player] = message
            hear(player, message.text, bots)
        }
    }

    fun deliver(bot: Bot) {
        val reply = bot.chatReply ?: return
        if (mapClock.cycle < reply.cycle) return
        bot.chatReply = null
        if (bot.player.publicMessage == null) {
            BotChat.say(bot.player, reply.text, reply.style)
        }
    }

    private fun hear(speaker: Player, text: String, bots: List<Bot>) {
        val lower = text.lowercase().trim()
        if (lower.isEmpty()) return
        val words = lower.split(NON_WORD).filter { it.isNotEmpty() }.toSet()
        val listeners =
            bots.filter {
                it.chatReply == null &&
                    mapClock.cycle >= it.chatCooldownUntil &&
                    it.player.coords.level == speaker.coords.level &&
                    it.player.coords.chebyshevDistance(speaker.coords) <= HEAR_RADIUS
            }
        if (listeners.isEmpty()) return

        val named = listeners.firstOrNull { mentions(lower, it.player.displayName) }
        val topic = topicOf(lower, words)
        val skill = askedSkill(words)

        val responders: List<Bot> =
            when {
                named != null -> listOf(named)
                topic == Topic.NONE -> return
                topic == Topic.LEVEL -> pickMany(listeners.filter { knowsLevel(it, skill) })
                random.randomBoolean(IGNORE_CHANCE) -> return
                else -> pickSome(listeners)
            }

        var delay = 0
        for (bot in responders) {
            val reply = replyFor(bot, topic, skill, addressed = named === bot) ?: continue
            delay += random.of(TYPING_TICKS) + reply.length / CHARS_PER_TICK
            bot.chatReply = BotChatReply(reply, mapClock.cycle + delay)
            bot.chatCooldownUntil = mapClock.cycle + delay + random.of(COOLDOWN_TICKS)
        }
    }

    private fun pickMany(candidates: List<Bot>): List<Bot> {
        if (candidates.isEmpty()) return emptyList()
        val count = minOf(candidates.size, random.of(MANY_REPLIES))
        return candidates.shuffled().take(count)
    }

    /**
     * A real player levelled up near some bots. One to three of them say gz a moment later, like
     * players who saw the fireworks; level 99 and round numbers get a bit more excitement.
     */
    fun playerLeveledUp(player: Player, level: Int, bots: List<Bot>) {
        if (!enabled || random.randomBoolean(SILENT_LEVEL_UP_CHANCE)) return
        val nearby =
            bots.filter {
                it.chatReply == null &&
                    it.player.coords.level == player.coords.level &&
                    it.player.coords.chebyshevDistance(player.coords) <= LEVEL_UP_RADIUS
            }
        if (nearby.isEmpty()) return
        var delay = 0
        for (bot in nearby.shuffled().take(minOf(nearby.size, random.of(LEVEL_UP_REPLIES)))) {
            val text = random.pick(congratsFor(level))
            val style = BotChat.festiveStyle(random, big = level >= 99 || level % 10 == 0)
            delay += random.of(LEVEL_UP_TYPING_TICKS)
            bot.chatReply = BotChatReply(text, mapClock.cycle + delay, style)
            bot.chatCooldownUntil = maxOf(bot.chatCooldownUntil, mapClock.cycle + delay + random.of(COOLDOWN_TICKS))
        }
    }

    private fun congratsFor(level: Int): List<String> =
        when {
            level >= 99 -> listOf("gz on 99!!", "omg 99 gz", "GZ!!!", "huge gz on 99", "99!! congrats", "gzzz")
            level % 10 == 0 -> CONGRATS + listOf("gz on $level", "$level nice", "gz on $level!")
            else -> CONGRATS
        }

    private fun pickSome(candidates: List<Bot>): List<Bot> {
        if (candidates.isEmpty()) return emptyList()
        val count = if (candidates.size > 1 && random.randomBoolean(SECOND_REPLY_CHANCE)) 2 else 1
        return candidates.shuffled().take(count)
    }

    private fun replyFor(bot: Bot, topic: Topic, skill: Skill?, addressed: Boolean): String? =
        when (topic) {
            Topic.GREETING -> random.pick(GREETINGS)
            Topic.LEVEL ->
                when {
                    knowsLevel(bot, skill) -> levelReply(bot, skill)
                    addressed -> random.pick(NOT_TRAINING)
                    else -> null
                }
            Topic.THANKS -> random.pick(WELCOMES)
            Topic.BOT -> random.pick(NOT_A_BOT)
            Topic.BYE -> random.pick(BYES)
            Topic.GZ -> random.pick(THANKS_BACK)
            Topic.NONE -> if (addressed) random.pick(WHAT) else null
        }

    private fun knowsLevel(bot: Bot, skill: Skill?): Boolean =
        when (skill) {
            null -> bot.activity.skill != null
            Skill.COMBAT -> true
            else -> bot.activity.skill == skill.stat
        }

    private fun levelReply(bot: Bot, asked: Skill?): String? {
        if (asked == Skill.COMBAT) {
            val cb = bot.player.appearance.combatLevel
            return random.pick(listOf("$cb", "cb $cb", "$cb cb", "only $cb lol"))
        }
        val stat = bot.activity.skill ?: return null
        val short = Skill.entries.first { it.stat == stat }.short
        val level = bot.player.statBase(stat)
        val options = mutableListOf("$level", "$level $short", "$level lol", "lvl $level")
        if (level < 99 && closeToNext(bot.player, stat, level)) {
            options += listOf("$level almost ${level + 1}", "$level, so close to ${level + 1}")
        }
        if (level < 40) options += "only $level lol"
        if (level >= 80) options += listOf("$level, getting there", "$level :)")
        if (level == 99) options += listOf("99 :)", "maxed it already")
        return random.pick(options)
    }

    private fun closeToNext(player: Player, stat: String, level: Int): Boolean {
        val xp = player.statMap.getXP(stat)
        val from = PlayerSkillXPTable.getXPFromLevel(level)
        val to = PlayerSkillXPTable.getXPFromLevel(level + 1)
        return to > from && (xp - from) * 100 / (to - from) >= CLOSE_PERCENT
    }

    private fun topicOf(lower: String, words: Set<String>): Topic =
        when {
            words.any { it in BOT_WORDS } -> Topic.BOT
            words.any { it in LEVEL_WORDS } -> Topic.LEVEL
            words.any { it in THANKS_WORDS } || "thank you" in lower -> Topic.THANKS
            words.any { it in GZ_WORDS } -> Topic.GZ
            words.any { it in BYE_WORDS } -> Topic.BYE
            words.any { it in GREETING_WORDS } || lower.startsWith("good morning") -> Topic.GREETING
            else -> Topic.NONE
        }

    private fun askedSkill(words: Set<String>): Skill? =
        Skill.entries.firstOrNull { skill -> words.any { it in skill.words } }

    private fun mentions(lower: String, name: String): Boolean {
        val n = name.lowercase()
        return n.length >= 3 && (n in lower || n.replace(' ', '_') in lower)
    }

    private enum class Topic { GREETING, LEVEL, THANKS, BOT, BYE, GZ, NONE }

    private enum class Skill(val stat: String?, val short: String, val words: Set<String>) {
        WOODCUTTING("stat.woodcutting", "wc", setOf("wc", "woodcutting", "woodcut", "chopping")),
        MINING("stat.mining", "mining", setOf("mining", "mine")),
        FISHING("stat.fishing", "fishing", setOf("fishing", "fish", "fishin")),
        SMITHING("stat.smithing", "smithing", setOf("smithing", "smith", "smithin", "smelting")),
        COMBAT(null, "cb", setOf("cb", "combat", "cmb")),
    }

    private companion object {
        private val NON_WORD = Regex("[^a-z0-9]+")

        private const val HEAR_RADIUS = 8
        private val TYPING_TICKS = 2..5
        private const val CHARS_PER_TICK = 12
        private val COOLDOWN_TICKS = 25..60
        private const val IGNORE_CHANCE = 4
        private const val SECOND_REPLY_CHANCE = 3
        private const val CLOSE_PERCENT = 75
        private val MANY_REPLIES = 2..4

        private const val LEVEL_UP_RADIUS = 10
        private val LEVEL_UP_REPLIES = 1..3
        private val LEVEL_UP_TYPING_TICKS = 2..4
        private const val SILENT_LEVEL_UP_CHANCE = 5
        private val CONGRATS =
            listOf("gz", "grats", "gz!", "congrats", "congrats!", "grtz", "nice lvl", "gratz", "nice one", "gz gz")

        private val GREETING_WORDS =
            setOf("hi", "hello", "hey", "heya", "hiya", "yo", "sup", "howdy", "hallo", "hai", "gm", "wassup")
        private val LEVEL_WORDS = setOf("lvl", "lvls", "level", "levels", "lv")
        private val THANKS_WORDS = setOf("ty", "thx", "thanks", "tyvm", "thnx")
        private val BOT_WORDS = setOf("bot", "bots", "botting", "botter", "macro", "macroing")
        private val BYE_WORDS = setOf("bye", "cya", "gn", "later", "laters", "goodbye", "ttyl")
        private val GZ_WORDS = setOf("gz", "grats", "congrats", "gratz", "grtz")

        private val GREETINGS =
            listOf("hi", "hey", "hello", "sup", "yo", "hi there", "heya", "hey!", "hiya", "o/", "hey whats up")
        private val WELCOMES = listOf("np", "no problem", "yw", "np :)", "anytime")
        private val NOT_A_BOT = listOf("lol no", "no u", "nope lol", "im not a bot lol", "beep boop", "?? no")
        private val BYES = listOf("cya", "bye", "later", "gn", "cya o/", "take care")
        private val THANKS_BACK = listOf("ty", "thanks", "ty :)", "thx")
        private val NOT_TRAINING = listOf("not training that", "idk lol", "not that one", "havent checked")
        private val WHAT = listOf("?", "what", "yeah?", "huh", "sup", "hm?", "hey")
    }
}

internal data class BotChatReply(val text: String, val cycle: Int, val style: ChatStyle = ChatStyle.PLAIN)

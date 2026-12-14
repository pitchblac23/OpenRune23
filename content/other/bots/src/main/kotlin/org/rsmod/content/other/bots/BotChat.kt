package org.rsmod.content.other.bots

import org.rsmod.api.random.GameRandom
import org.rsmod.game.entity.Player
import org.rsmod.game.entity.player.PublicMessage

object BotChat {
    val congratulations = listOf("gz", "grtz", "grats", "congrats!", "congratulations!", "nice lvl", "nice!")

    /**
     * Queues public chat through the bot's avatar so nearby clients can see it.
     *
     * As with other avatar updates, call this before the bot's client cycle updates.
     */
    fun say(player: Player, text: String, style: ChatStyle = ChatStyle.PLAIN) {
        player.publicMessage = PublicMessage(text, style.colour, style.effect, null, 0, false, style.pattern)
    }

    /**
     * a random chat colour/effect for congratulations, like players typing "flash3:wave:gz".
     * Values are the client's own: colours 0 yellow, 1 red, 2 green, 3 cyan, 4 purple, 5 white,
     * 6-8 flash1-3, 9-11 glow1-3, 12 rainbow, 13-20 a pattern of 1-8 colours (12 + count, with the
     * pattern's colour keys 0-9 / a-z sent as 0-35); effects 0 none, 1 wave, 2 wave2, 3 shake,
     * 4 scroll, 5 slide. (Checked against what the client sends for "rainbow:" and "pattern...:".)
     * [big] (level 99, round levels) is always styled and leans on the flashy ones.
     */
    fun festiveStyle(random: GameRandom, big: Boolean = false): ChatStyle {
        if (!big && random.randomBoolean(PLAIN_CHANCE)) return ChatStyle.PLAIN
        val pattern = if (random.randomBoolean(if (big) BIG_PATTERN_CHANCE else PATTERN_CHANCE)) pickPattern(random) else null
        val colour =
            when {
                pattern != null -> PATTERN_BASE + pattern.size
                big -> random.pick(BIG_COLOURS)
                else -> random.of(0, MAX_COLOUR)
            }
        val effect =
            when {
                big && !random.randomBoolean(BIG_NO_EFFECT_CHANCE) -> random.pick(BIG_EFFECTS)
                !big && random.randomBoolean(EFFECT_CHANCE) -> random.of(1, MAX_EFFECT)
                else -> 0
            }
        return ChatStyle(colour, effect, pattern)
    }

    private fun pickPattern(random: GameRandom): ByteArray {
        val keys =
            if (random.randomBoolean(RANDOM_PATTERN_CHANCE)) {
                (1..random.of(2, 8)).joinToString("") { PATTERN_KEYS[random.of(0, PATTERN_KEYS.length - 1)].toString() }
            } else {
                random.pick(PATTERNS)
            }
        return patternBytes(keys)
    }

    /** "q3r1" -> the codes the client sends: digits stay 0-9, letters a-z become 10-35. */
    fun patternBytes(keys: String): ByteArray =
        keys.lowercase().map { c -> (if (c.isDigit()) c - '0' else c - 'a' + 10).toByte() }.toByteArray()

    private const val PLAIN_CHANCE = 3
    private const val EFFECT_CHANCE = 2
    private const val BIG_NO_EFFECT_CHANCE = 4
    private const val MAX_COLOUR = 11
    private const val MAX_EFFECT = 5
    private val BIG_COLOURS = listOf(6, 7, 8, 9, 10, 11, 12, 12)
    private const val PATTERN_BASE = 12
    private const val PATTERN_CHANCE = 6
    private const val BIG_PATTERN_CHANCE = 3
    private const val RANDOM_PATTERN_CHANCE = 3
    private const val PATTERN_KEYS = "0123456789abcdefghijklmnopqrstuvwxyz"
    /** Colour keys from the wiki's pattern chart: q black, 0 white, 1 red, 2 orange, 3 yellow, 4 green... */
    private val PATTERNS =
        listOf(
            "q3q3", // bumblebee black/yellow
            "1234569", // rainbow-ish
            "14", // red/green
            "0101", // candy cane
            "5f0f", // blues
            "7h7h", // pinks
            "3d3c2k", // sunset
            "4el", // greens
            "6gn", // purples
            "1q1q", // red/black
        )
    private val BIG_EFFECTS = listOf(1, 2, 3)

    private val GENERAL =
        listOf(
            "anyone know a good money maker?",
            "nice weather today",
            "lol",
            "brb",
            "gl all",
            "hi",
            "how long have you been playing?",
            "this takes forever",
        )

    private val SKILLING =
        GENERAL +
            listOf(
                "so close to the next level",
                "finally got the level",
                "these xp rates though",
                "one more inventory then i'm done",
                "zzz",
            )

    private val SMITHING =
        SKILLING +
            listOf(
                "so many bars",
                "anyone selling bars?",
                "furnace run lol",
                "cannonballs again",
                "smelting at the furnace",
                "turning bars into plates",
                "anyone got coal?",
                "another furnace trip",
                "making more steel",
                "smithing for alchs",
                "anyone selling coal?",
                "plates and more plates",
                "smelting then smithing",
                "furnace is busy today",
                "need more bars",
                "anyone selling iron bars?",
                "furnace runs all day",
                "smithing for money",
                "smelting then straight to anvil",
                "cannonball stack going up",
                "anyone got spare bars?",
            )

    private val IDLING =
        GENERAL +
            listOf(
                "anyone else here?",
                "pretty quiet today",
                "selling some stuff, pm me",
                "where's a good training spot?",
                "this place feels empty",
                "anyone grinding right now?",
                "slow day on the server",
                "pm if you wanna hang",
                "how's everyone doing?",
                "anyone want to train together?",
                "what are people training?",
                "server feels chill today",
                "pretty quiet in here",
                "this is taking forever",
                "anyone else bored?",
                "pm me if you're free",
                "anyone know a better spot?",
                "server's quiet tonight",
                "anyone want to talk?"
            )

    private val QUESTING =
        GENERAL +
            listOf(
                "where do i go next for this quest?",
                "anyone done this quest before?",
                "need to find some npc around here",
                "almost got the quest cape",
                "this quest is so long",
            )

    fun linesFor(activity: BotActivity): List<String> =
        when (activity) {
            BotActivity.WOODCUTTING,
            BotActivity.MINING,
            BotActivity.FISHING -> SKILLING
            BotActivity.SMITHING -> SMITHING
            BotActivity.QUESTING -> QUESTING
            BotActivity.IDLING -> IDLING
            BotActivity.WANDERING -> GENERAL
        }
}

/** Public chat colour and effect codes (see [BotChat.festiveStyle]). */
class ChatStyle(val colour: Int, val effect: Int, val pattern: ByteArray? = null) {
    companion object {
        val PLAIN = ChatStyle(0, 0)
    }
}

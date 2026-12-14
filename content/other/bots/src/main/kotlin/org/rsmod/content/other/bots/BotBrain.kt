package org.rsmod.content.other.bots

import dev.openrune.ParamReferences.param
import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM
import dev.openrune.rscm.RSCMType
import dev.openrune.types.ItemServerType
import dev.openrune.types.ObjectServerType
import dev.openrune.types.enums.EnumTypeMap
import jakarta.inject.Inject
import org.rsmod.api.config.locParam
import org.rsmod.api.config.refs.params
import org.rsmod.api.player.righthand
import org.rsmod.api.player.stat.statBase
import org.rsmod.api.player.stat.statRate
import org.rsmod.api.random.GameRandom
import org.rsmod.api.registry.loc.LocRegistry
import org.rsmod.api.registry.npc.NpcRegistry
import org.rsmod.api.repo.loc.LocRepository
import org.rsmod.api.server.config.ServerConfig
import org.rsmod.api.table.mining.MiningRocksRow
import org.rsmod.game.MapClock
import org.rsmod.game.entity.Npc
import org.rsmod.game.loc.LocInfo
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.game.movement.RouteRequestCoord
import org.rsmod.game.movement.RouteRequestLoc
import org.rsmod.game.movement.RouteRequestPathingEntity
import org.rsmod.game.stat.PlayerSkillXPTable
import org.rsmod.game.entity.util.PathingEntityCommon
import org.rsmod.game.type.getInvObj
import org.rsmod.map.CoordGrid
import org.rsmod.map.zone.ZoneKey
import org.rsmod.routefinder.collision.CollisionFlagMap
import org.rsmod.routefinder.flag.CollisionFlag

/**
 * Drives a bot's look of being busy. Bots only ever change their own avatar: they never run an
 * interaction or receive items.
 *
 * woodcutting and mining bots do use up the trees and rocks they work, rolling with the
 * same success rates and depletion rules a player triggers, scaled by `bot-depletion` in game.yml.
 * Fishing spots are left alone (players never deplete them either).
 */
class BotBrain
@Inject
constructor(
    private val locRegistry: LocRegistry,
    private val npcRegistry: NpcRegistry,
    private val random: GameRandom,
    private val mapClock: MapClock,
    private val locRepo: LocRepository,
    private val collision: CollisionFlagMap,
    config: ServerConfig,
) {
    private val claimed = HashSet<CoordGrid>()
    internal var bots: List<Bot> = emptyList()
    private val depletion = config.gameplay.botDepletion.coerceIn(0.0, 1.0)

    private val treeCutTicks = HashMap<CoordGrid, Int>()
    private val treeYields = HashMap<CoordGrid, Int>()
    private val rockCounts = HashMap<CoordGrid, Int>()
    private val rockThresholds = HashMap<CoordGrid, Int>()
    private val rocksByLoc: Map<Int, MiningRocksRow> by lazy {
        MiningRocksRow.all().flatMap { row -> row.rockObject.map { loc -> loc.id to row } }.toMap()
    }

    /**
     * Advances the bot's behaviour by one tick.
     *
     * Returns the new skill level if the bot gained a level during a skilling action.
     */
    fun tick(bot: Bot): Int? {
        when (bot.phase) {
            BotPhase.RESTING -> rest(bot)
            BotPhase.WALKING -> walk(bot)
            BotPhase.WORKING -> return work(bot)
        }
        return null
    }

    /**
     * Gives a skilling bot a starting level and some progress toward its next level.
     *
     * These stats belong to the cosmetic avatar and last until it despawns.
     */
    fun seedSkill(bot: Bot) {
        val skill = bot.activity.skill ?: return
        val level = random.of(startingLevels(bot))
        val levelXp = PlayerSkillXPTable.getXPFromLevel(level)
        val nextXp = PlayerSkillXPTable.getXPFromLevel(level + 1)
        val remaining = bot.activity.workXp * random.of(FIRST_LEVEL_ACTIONS)
        setSkill(bot, skill, maxOf(levelXp, nextXp - remaining), level)
    }

    /**
     * a bot's starting level matches where it spawns, like real players. Spots with
     * resources needing 50+ (mithril, yews, rune...) get 50-90, never below what that spot's
     * best resource needs to be usable at all when possible; other spots get 1-50, but at least the
     * level of the easiest resource there, so every bot has something it can actually work.
     */
    private fun startingLevels(bot: Bot): IntRange {
        if (bot.activity == BotActivity.SMITHING) return SMITHING_LEVELS
        val reqs = areaRequirements(bot)
        bot.areaLevel = reqs.maxOrNull() ?: 0
        val easiest = reqs.minOrNull() ?: 1
        return if (bot.areaLevel >= HIGH_AREA_LEVEL) {
            val low = maxOf(HIGH_AREA_LEVEL, easiest)
            low..maxOf(low, HIGH_AREA_MAX)
        } else {
            val low = easiest.coerceIn(1, LOW_AREA_MAX)
            low..LOW_AREA_MAX
        }
    }

    private fun areaRequirements(bot: Bot): List<Int> {
        val ops =
            when (bot.activity) {
                BotActivity.WOODCUTTING -> CHOP_OPS
                BotActivity.MINING -> MINE_OPS
                else -> return emptyList()
            }
        return zonesNear(bot)
            .flatMap(locRegistry::findAll)
            .filter { it.coords.distanceTo(bot.home) <= bot.radius }
            .mapNotNull { loc ->
                val type = ServerCacheManager.getObject(loc.id) ?: return@mapNotNull null
                if ((0 until OP_COUNT).none { type.actions.getOpOrNull(it)?.lowercase() in ops }) {
                    return@mapNotNull null
                }
                levelNeeded(bot.activity, type)
            }
            .toList()
    }

    private fun levelNeeded(activity: BotActivity, type: ObjectServerType): Int? =
        when (activity) {
            BotActivity.WOODCUTTING ->
                if (type.hasParam(params.levelrequire)) type.treeLevelReq else null
            BotActivity.MINING -> rocksByLoc[type.id]?.level
            else -> null
        }

    private fun canWork(bot: Bot, type: ObjectServerType): Boolean {
        val skill = bot.activity.skill ?: return true
        val needed = levelNeeded(bot.activity, type) ?: return true
        return bot.player.statBase(skill) >= needed
    }

    fun forget(bot: Bot) {
        unclaim(bot)
    }

    private fun rest(bot: Bot) {
        maybeChat(bot)
        if (--bot.phaseTicks > 0) {
            return
        }
        if (bot.onErrand) {
            bot.onErrand = false
            // Smiths head straight back to the anvil/furnace; others jog back to their area first.
            if (bot.activity != BotActivity.SMITHING) {
                walkTo(bot, random.of(bot.home, bot.radius), run = true)
                return
            }
        }
        val bank = bot.bank
        if (bank != null && bot.tripsSinceBank >= random.of(tripsPerBankRun(bot))) {
            bot.tripsSinceBank = 0
            bot.onErrand = true
            goToBank(bot, bank)
            return
        }
        // Smiths run between the bank and the station, which can be further apart than a bot strays.
        if (bot.player.coords.distanceTo(bot.home) > bot.radius + STRAY_DISTANCE &&
            bot.activity != BotActivity.SMITHING
        ) {
            walkTo(bot, bot.home)
            return
        }
        when (bot.activity) {
            BotActivity.WOODCUTTING -> startLocWork(bot, CHOP_OPS)
            BotActivity.MINING -> startLocWork(bot, MINE_OPS)
            BotActivity.FISHING -> startFishing(bot)
            BotActivity.QUESTING -> startQuestStep(bot)
            BotActivity.WANDERING -> walkTo(bot, random.of(bot.home, bot.radius), bot.runs)
            BotActivity.IDLING -> idle(bot)
            BotActivity.SMITHING -> startLocWork(bot, SMITHING_OPS)
        }
    }

    private fun walk(bot: Bot) {
        if (bot.player.routeDestination.isNotEmpty() && --bot.phaseTicks > 0) {
            return
        }
        val loc = bot.targetLoc
        val npc = bot.targetNpc
        when {
            loc != null -> arriveAtLoc(bot, loc)
            npc != null -> arriveAtNpc(bot, npc)
            bot.onErrand -> {
                faceBankBooth(bot)
                rest(bot, random.of(BANK_TICKS))
            }
            else -> rest(bot, random.of(REST_TICKS))
        }
    }

    private fun work(bot: Bot): Int? {
        val targetGone = !isTargetStillThere(bot)
        if (targetGone) {
            bot.targetLoc?.let { forgetResource(it.coords) }
        }
        if (--bot.phaseTicks <= 0 || targetGone) {
            stopWork(bot)
            return null
        }
        if (mapClock.cycle >= bot.nextRollCycle) {
            bot.nextRollCycle = mapClock.cycle + swingDelay(bot)
            deplete(bot)
        }
        if (mapClock.cycle < bot.nextAnimCycle) {
            return null
        }
        bot.workAnim?.let { bot.player.anim(it) }
        bot.nextAnimCycle = mapClock.cycle + ANIM_INTERVAL
        return gainWorkXp(bot)
    }

    /**
     * One swing at the bot's tree or rock. On a "successful" swing the resource may run out, exactly
     * as when a player takes a log or ore; the bot then sees its target gone and moves on.
     */
    private fun deplete(bot: Bot) {
        if (depletion <= 0.0) return
        val loc = bot.targetLoc ?: return
        val type = ServerCacheManager.getObject(loc.id) ?: return
        val into: Pair<ObjectServerType, Int> =
            when (bot.activity) {
                BotActivity.WOODCUTTING -> chop(bot, loc.coords, type)
                BotActivity.MINING -> mine(bot, loc.coords, type)
                else -> null
            } ?: return
        locRepo.change(loc, into.first, into.second)
    }

    private fun chop(bot: Bot, coords: CoordGrid, type: ObjectServerType): Pair<ObjectServerType, Int>? {
        if (!type.hasParam(params.next_loc_stage)) return null
        if (type.hasParam(params.levelrequire) && bot.player.statBase("stat.woodcutting") < type.treeLevelReq) {
            return null
        }
        val respawn = treeRespawnTime(type) ?: return null
        if (type.hasParam(params.despawn_time)) {
            // Timed trees (oak, willow, yew...) fall after enough time spent cutting them.
            val ticks = (treeCutTicks[coords] ?: 0) + WOODCUTTING_SWING_DELAY
            if (ticks < type.treeDespawnTime / depletion) {
                treeCutTicks[coords] = ticks
                return null
            }
            if (!rollTreeSuccess(bot, type)) return null
            treeCutTicks.remove(coords)
            return type.treeStump to respawn
        }
        if (!rollTreeSuccess(bot, type)) return null
        val yields = if (type.hasParam(TREE_FIXED_YIELDS)) type.param(TREE_FIXED_YIELDS) else 0
        if (yields > 0) {
            val count = (treeYields[coords] ?: 0) + 1
            if (count < yields) {
                treeYields[coords] = count
                return null
            }
            treeYields.remove(coords)
            return if (keepByDepletion()) type.treeStump to respawn else null
        }
        if (!type.hasParam(params.deplete_chance)) return null
        if (random.of(1, 255) <= type.treeDepleteChance) return null
        return if (keepByDepletion()) type.treeStump to respawn else null
    }

    private fun mine(bot: Bot, coords: CoordGrid, type: ObjectServerType): Pair<ObjectServerType, Int>? {
        val row = rocksByLoc[type.id] ?: return null
        if (bot.player.statBase("stat.mining") < row.level) return null
        // 3 = never runs out (essence), 4 = timed (calcified rocks): players don't deplete these.
        if (row.depleteMechanic == 3 || row.depleteMechanic == 4) return null
        val empty = row.emptyRockObject ?: return null
        if (row.respawnCycles <= 0) return null
        val rate = bot.player.statRate("stat.mining", row.successRateLow, row.successRateHigh, 0)
        if (random.randomDouble() >= rate) return null
        if (row.depleteMechanic == 2) {
            val min = row.depleteMinAmount ?: 1
            val max = maxOf(row.depleteMaxAmount ?: min, min)
            val threshold = rockThresholds.getOrPut(coords) { random.of(min, max) }
            val count = (rockCounts[coords] ?: 0) + 1
            if (count < threshold) {
                rockCounts[coords] = count
                return null
            }
            rockCounts.remove(coords)
            rockThresholds.remove(coords)
        }
        // Same +1 as the mining script: timed loc changes fire a tick early.
        return if (keepByDepletion()) empty to row.respawnCycles + ROCK_RESPAWN_TICK_OFFSET else null
    }

    /**
     * Ticks between attempts, as for a player: every axe swings every 4 ticks; a pickaxe uses its own
     * delay (bronze 8 ... rune 3, dragon/crystal sometimes 2).
     */
    private fun swingDelay(bot: Bot): Int {
        if (bot.activity != BotActivity.MINING) return WOODCUTTING_SWING_DELAY
        val tool = bot.player.righthand ?: return NO_PICKAXE_DELAY
        val type = getInvObj(tool)
        return when (type.internalName) {
            "obj.dragon_pickaxe",
            "obj.dragon_pickaxe_pretty",
            "obj.zalcano_pickaxe",
            "obj.infernal_pickaxe",
            "obj.infernal_pickaxe_empty",
            "obj.3a_pickaxe",
            "obj.crystal_pickaxe_inactive" -> if (random.of(6) == 0) 2 else 3
            "obj.crystal_pickaxe" -> if (random.of(4) == 0) 2 else 3
            else -> type.paramOrNull(PICKAXE_DELAY) ?: NO_PICKAXE_DELAY
        }
    }

    private fun rollTreeSuccess(bot: Bot, type: ObjectServerType): Boolean {
        val axe = bot.player.righthand
        val packed =
            if (axe != null && type.hasParam(TREE_SUCCESS_RATES)) {
                type.param(TREE_SUCCESS_RATES).find { it.key.id == axe.id }?.value
            } else {
                null
            }
        val low = packed?.let { it shr 16 } ?: FALLBACK_TREE_RATE_LOW
        val high = packed?.let { it and 0xFFFF } ?: FALLBACK_TREE_RATE_HIGH
        return random.randomDouble() < bot.player.statRate("stat.woodcutting", low, high, 0)
    }

    private fun keepByDepletion(): Boolean = depletion >= 1.0 || random.randomDouble() < depletion

    /** A tree or rock depleted by someone else must not carry its old count into the respawn. */
    private fun forgetResource(coords: CoordGrid) {
        treeCutTicks -= coords
        treeYields -= coords
        rockCounts -= coords
        rockThresholds -= coords
    }

    /** Null for trees that never come back, so bots can't remove them for good. */
    private fun treeRespawnTime(type: ObjectServerType): Int? {
        val fixed = if (type.hasParam(params.respawn_time)) type.treeRespawnTime else 0
        val time =
            when {
                fixed > 0 -> fixed
                type.hasParam(params.respawn_time_low) && type.hasParam(params.respawn_time_high) ->
                    random.of(type.treeRespawnTimeLow, type.treeRespawnTimeHigh)
                else -> return null
            }
        return time.takeIf { it in 1 until Int.MAX_VALUE }
    }

    private fun gainWorkXp(bot: Bot): Int? {
        val skill = bot.activity.skill ?: return null
        val previous = bot.player.statBase(skill)
        if (previous >= MAX_SKILL_LEVEL) return null

        val stats = bot.player.statMap
        val xp = stats.getXP(skill) + bot.activity.workXp
        val level = PlayerSkillXPTable.getLevelFromXP(xp)
        if (level == previous) {
            stats.setXP(skill, xp)
            return null
        }
        setSkill(bot, skill, xp, level)
        return level
    }

    private fun setSkill(bot: Bot, skill: String, xp: Int, level: Int) {
        val stats = bot.player.statMap
        stats.setXP(skill, xp)
        stats.setBaseLevel(skill, level.toByte())
        stats.setCurrentLevel(skill, level.toByte())
    }

    private fun startLocWork(bot: Bot, ops: Set<String>) {
        val loc = random.pickOrNull(locsNear(bot, ops))
        if (loc == null) {
            walkTo(bot, random.of(bot.home, bot.radius))
            return
        }
        val type = ServerCacheManager.getObject(loc.id) ?: return rest(bot, IDLE_FALLBACK)
        bot.targetLoc = loc
        if (bot.activity == BotActivity.SMITHING) {
            bot.player.tempMoveSpeed = MoveSpeed.Run
        } else {
            claim(bot, loc.coords)
        }
        bot.player.routeRequest =
            RouteRequestLoc(
                destination = loc.coords,
                width = type.width,
                length = type.length,
                shape = loc.entity.shape,
                angle = loc.entity.angle,
                forceApproachFlags = type.forceApproachFlags,
            )
        bot.phase = BotPhase.WALKING
        bot.phaseTicks = WALK_TIMEOUT
    }

    private fun startFishing(bot: Bot) {
        val spot = random.pickOrNull(fishingSpotsNear(bot))
        if (spot == null) {
            walkTo(bot, random.of(bot.home, bot.radius))
            return
        }
        bot.targetNpc = spot
        claim(bot, spot.coords)
        bot.player.routeRequest = RouteRequestPathingEntity(spot.avatar)
        bot.phase = BotPhase.WALKING
        bot.phaseTicks = WALK_TIMEOUT
    }

    private fun arriveAtLoc(bot: Bot, loc: LocInfo) {
        val type = ServerCacheManager.getObject(loc.id)
        if (type == null || !isAdjacent(bot.player.coords, loc.coords, type.width, type.length)) {
            bot.targetLoc = null
            unclaim(bot)
            return rest(bot, IDLE_FALLBACK)
        }
        bot.player.faceLoc(loc, type.width, type.length)
        bot.workAnim = if (bot.activity == BotActivity.SMITHING) stationAnim(type) else toolAnim(bot)
        startWork(bot, loc.coords)
    }

    private fun startQuestStep(bot: Bot) {
        val npc = random.pickOrNull(questNpcsNear(bot))
        if (npc == null) {
            walkTo(bot, random.of(bot.home, bot.radius))
            return
        }
        bot.targetNpc = npc
        bot.player.routeRequest = RouteRequestPathingEntity(npc.avatar)
        bot.phase = BotPhase.WALKING
        bot.phaseTicks = WALK_TIMEOUT
    }

    private fun arriveAtNpc(bot: Bot, npc: Npc) {
        val reach = if (bot.activity == BotActivity.QUESTING || bot.activity == BotActivity.IDLING) TALK_DISTANCE else 1
        if (!npc.isSlotAssigned || bot.player.coords.distanceTo(npc.coords) > reach) {
            bot.targetNpc = null
            unclaim(bot)
            return rest(bot, IDLE_FALLBACK)
        }
        bot.player.faceNpc(npc)
        if (bot.activity == BotActivity.IDLING) {
            bot.targetNpc = null
            return rest(bot, random.of(SHOP_STOP_TICKS))
        }
        if (bot.activity == BotActivity.QUESTING) {
            bot.workAnim = null
            startWork(bot, npc.coords)
            bot.phaseTicks = random.of(TALK_TICKS)
            return
        }
        bot.workAnim = fishingAnim(npc)
        startWork(bot, npc.coords)
    }

    private fun startWork(bot: Bot, target: CoordGrid) {
        bot.workTarget = target
        bot.phase = BotPhase.WORKING
        bot.phaseTicks = random.of(WORK_TICKS)
        bot.nextAnimCycle = mapClock.cycle
        // Like a player: a short wind-up after clicking, then the first swing lands one tool delay later.
        bot.nextRollCycle = mapClock.cycle + START_DELAY + swingDelay(bot)
    }

    private fun stopWork(bot: Bot) {
        bot.player.resetAnim()
        if (bot.targetNpc != null) {
            bot.player.resetFaceEntity()
        }
        bot.targetLoc = null
        bot.targetNpc = null
        bot.workAnim = null
        bot.tripsSinceBank++
        unclaim(bot)
        rest(bot, random.of(REST_TICKS))
    }

    private fun isTargetStillThere(bot: Bot): Boolean {
        val loc = bot.targetLoc
        if (loc != null) {
            return locRegistry.isValid(loc.coords, loc.id)
        }
        val npc = bot.targetNpc ?: return true
        if (bot.activity == BotActivity.QUESTING) {
            return npc.isSlotAssigned && bot.player.coords.distanceTo(npc.coords) <= TALK_DISTANCE
        }
        return npc.isSlotAssigned && npc.coords == bot.workTarget
    }

    private fun idle(bot: Bot) {
        val pastime = bot.pastime ?: choosePastime(bot).also { bot.pastime = it }
        when {
            pastime == BotPastime.SHOP_RUN -> shopRun(bot)
            pastime == BotPastime.TELEPORT -> teleportSpam(bot)
            pastime.bankStanding -> bankSkill(bot, pastime)
            else -> loiter(bot)
        }
    }

    /**
     * Rolls a pastime with the usual odds, re-rolling when [MAX_SAME_PASTIME] bots around this spot
     * are already doing it, so a group of idlers shows a mix rather than four of the same thing.
     */
    private fun choosePastime(bot: Bot): BotPastime {
        repeat(PASTIME_ROLLS) {
            val pastime = rollPastime(bot)
            if (doingNear(bot, pastime) < MAX_SAME_PASTIME) return pastime
        }
        // Rare: every roll was already full here. Take the least crowded thing this spot allows.
        return availablePastimes(bot).minByOrNull { doingNear(bot, it) } ?: BotPastime.LOITER
    }

    private fun doingNear(bot: Bot, pastime: BotPastime): Int =
        bots.count { it !== bot && it.pastime == pastime && it.spot.distanceTo(bot.spot) <= PASTIME_AREA }

    private fun availablePastimes(bot: Bot): List<BotPastime> {
        val options = arrayListOf(BotPastime.LOITER)
        if (bankBoothsNear(bot.spot, BANK_STAND_RADIUS).isNotEmpty()) options += BotPastime.BANK_STANDING.distinct()
        if (nearTeleportLanding(bot)) options += BotPastime.TELEPORT
        if (shopsNear(bot).size >= 2) options += BotPastime.SHOP_RUN
        return options
    }

    private fun rollPastime(bot: Bot): BotPastime {
        val roll = random.of(0, 99)
        return when {
            roll < TELEPORT_PERCENT && nearTeleportLanding(bot) -> BotPastime.TELEPORT
            roll < TELEPORT_PERCENT + SHOP_RUN_PERCENT && shopsNear(bot).size >= 2 -> BotPastime.SHOP_RUN
            roll < TELEPORT_PERCENT + SHOP_RUN_PERCENT + BANK_SKILL_PERCENT &&
                bankBoothsNear(bot.spot, BANK_STAND_RADIUS).isNotEmpty() -> random.pick(BotPastime.BANK_STANDING)
            else -> BotPastime.LOITER
        }
    }

    /**
     * At a bank booth near the bot's spot: one action of an "inventory" (alch, fletch, mix, cut, bury)
     * at a time, then a banking pause facing the booth.
     */
    private fun bankSkill(bot: Bot, pastime: BotPastime) {
        val booth = bot.standBooth?.takeIf { locRegistry.isValid(it.coords, it.id) } ?: pickStandBooth(bot)
        if (booth == null) {
            bot.pastime = BotPastime.LOITER
            return loiter(bot)
        }
        val type = ServerCacheManager.getObject(booth.id) ?: return rest(bot, IDLE_FALLBACK)
        if (!isAdjacent(bot.player.coords, booth.coords, type.width, type.length)) {
            return runToLoc(bot, booth, type, run = false)
        }
        if (bot.actionsLeft <= 0) {
            bot.player.resetAnim()
            bot.player.faceLoc(booth, type.width, type.length)
            bot.actionsLeft = random.of(INVENTORY_ACTIONS)
            bot.pastimeAnim = random.pick(pastime.anims)
            maybeChangePastime(bot)
            rest(bot, random.of(BANKING_TICKS))
            return
        }
        val anim = bot.pastimeAnim ?: random.pick(pastime.anims).also { bot.pastimeAnim = it }
        bot.player.anim(anim)
        pastime.spotanim?.let { bot.player.spotanim(it, height = pastime.spotanimHeight) }
        bot.actionsLeft--
        rest(bot, random.of(pastime.actionTicks))
    }

    private fun pickStandBooth(bot: Bot): LocInfo? {
        val booths = bankBoothsNear(bot.spot, BANK_STAND_RADIUS)
        val inUse = bots.mapNotNullTo(HashSet()) { other -> other.standBooth?.coords?.takeIf { other !== bot } }
        val booth = random.pickOrNull(booths.filter { it.coords !in inUse }) ?: random.pickOrNull(booths)
        bot.standBooth = booth
        return booth
    }

    /** After a bank trip, shop stop or teleport, now and then switches to something else entirely. */
    private fun maybeChangePastime(bot: Bot) {
        if (!random.randomBoolean(PASTIME_CHANGE_CHANCE)) return
        bot.pastime = choosePastime(bot)
        bot.pastimeAnim = null
        if (bot.pastime?.bankStanding != true) bot.standBooth = null
    }

    private fun shopRun(bot: Bot) {
        bot.player.resetFaceEntity()
        maybeChangePastime(bot)
        if (bot.pastime != BotPastime.SHOP_RUN) return idle(bot)
        val shops = shopsNear(bot).filter { it !== bot.lastShop }
        val shop = random.pickOrNull(shops)
        if (shop == null) {
            bot.pastime = BotPastime.LOITER
            return loiter(bot)
        }
        bot.lastShop = shop
        bot.targetNpc = shop
        bot.player.tempMoveSpeed = MoveSpeed.Run
        bot.player.routeRequest = RouteRequestPathingEntity(shop.avatar)
        bot.phase = BotPhase.WALKING
        bot.phaseTicks = WALK_TIMEOUT
    }

    /**
     * Casts a standard teleport (same animation and graphic as the spell) and lands a few tiles
     * away at the same spot, again and again, like players training magic with tele spam.
     */
    private fun teleportSpam(bot: Bot) {
        val landing = bot.teleportLanding
        if (landing != null) {
            bot.teleportLanding = null
            PathingEntityCommon.telejump(bot.player, collision, landing)
            bot.player.anim(BotPastime.TELEPORT_END)
            maybeChangePastime(bot)
            return rest(bot, random.of(TELEPORT_GAP_TICKS))
        }
        bot.player.anim(BotPastime.TELEPORT_START)
        bot.player.spotanim(BotPastime.TELEPORT_SPOTANIM, height = BotPastime.TELEPORT_SPOTANIM_HEIGHT)
        bot.teleportLanding = walkableNear(bot.spot, TELEPORT_LANDING_RADIUS)
        rest(bot, TELEPORT_CAST_TICKS)
    }

    private fun tripsPerBankRun(bot: Bot): IntRange =
        if (bot.activity == BotActivity.SMITHING) 1..1 else TRIPS_PER_BANK_RUN

    /**
     * Runs to a real bank booth near [bank] (found by its "Bank" option), or to [bank] if there is none.
     * Like players, bots use one of the few booths nearest to where they work, not the far end.
     */
    private fun goToBank(bot: Bot, bank: CoordGrid) {
        val nearest =
            bankBoothsNear(bank, BANK_BOOTH_RADIUS)
                .sortedBy { it.coords.chebyshevDistance(bot.home) }
                .take(NEAREST_BOOTHS)
        val booth = random.pickOrNull(nearest)
        val type = booth?.let { ServerCacheManager.getObject(it.id) }
        bot.bankBooth = booth?.takeIf { type != null }
        if (booth == null || type == null) {
            walkTo(bot, walkableNear(bank, BANK_SPREAD), run = true)
            return
        }
        bot.targetLoc = null
        bot.targetNpc = null
        unclaim(bot)
        bot.player.resetAnim()
        runToLoc(bot, booth, type)
    }

    private fun faceBankBooth(bot: Bot) {
        val booth = bot.bankBooth ?: return
        bot.bankBooth = null
        val type = ServerCacheManager.getObject(booth.id) ?: return
        bot.player.faceLoc(booth, type.width, type.length)
    }

    private fun stationAnim(type: ObjectServerType): String {
        val smelting = (0 until OP_COUNT).any { type.actions.getOpOrNull(it)?.lowercase() == "smelt" }
        return if (smelting) FURNACE_ANIM else ANVIL_ANIM
    }

    private fun runToLoc(bot: Bot, loc: LocInfo, type: ObjectServerType, run: Boolean = true) {
        if (run) {
            bot.player.tempMoveSpeed = MoveSpeed.Run
        }
        bot.player.routeRequest =
            RouteRequestLoc(
                destination = loc.coords,
                width = type.width,
                length = type.length,
                shape = loc.entity.shape,
                angle = loc.entity.angle,
                forceApproachFlags = type.forceApproachFlags,
            )
        bot.phase = BotPhase.WALKING
        bot.phaseTicks = WALK_TIMEOUT
    }

    private fun bankBoothsNear(center: CoordGrid, radius: Int): List<LocInfo> =
        locsWithOps(center, radius, BANK_OPS)

    private fun locsWithOps(center: CoordGrid, radius: Int, ops: Set<String>): List<LocInfo> =
        zonesAround(center, radius)
            .flatMap(locRegistry::findAll)
            .filter { it.coords.distanceTo(center) <= radius }
            .filter { loc ->
                val type = ServerCacheManager.getObject(loc.id) ?: return@filter false
                (0 until OP_COUNT).any { type.actions.getOpOrNull(it)?.lowercase() in ops }
            }
            .toList()

    private fun nearTeleportLanding(bot: Bot): Boolean =
        BotPastime.TELEPORT_LANDINGS.any {
            it.level == bot.home.level && it.chebyshevDistance(bot.home) <= TELEPORT_LANDING_RANGE
        }

    private fun shopsNear(bot: Bot): List<Npc> =
        zonesNear(bot, shopRadius(bot))
            .flatMap(npcRegistry::findAll)
            .filter { it.coords.distanceTo(bot.home) <= shopRadius(bot) }
            .filter { npc -> (0 until OP_COUNT).any { npc.type.actions.getOpOrNull(it)?.lowercase() == "trade" } }
            .toList()

    private fun shopRadius(bot: Bot): Int = maxOf(bot.radius, SHOP_RADIUS)

    private fun walkableNear(center: CoordGrid, radius: Int): CoordGrid {
        repeat(WALKABLE_ATTEMPTS) {
            val c = random.of(center, radius)
            if (collision[c.x, c.z, c.level] and BLOCKED_FLAGS == 0) return c
        }
        return center
    }

    private fun loiter(bot: Bot) {
        if (bot.player.coords.distanceTo(bot.spot) > IDLE_STEP_RADIUS) {
            walkTo(bot, bot.spot)
            return
        }
        when (random.of(4)) {
            0 -> walkTo(bot, random.of(bot.spot, IDLE_STEP_RADIUS))
            1 -> {
                bot.player.faceSquare(random.of(bot.player.coords, IDLE_STEP_RADIUS))
                rest(bot, random.of(IDLE_TICKS))
            }
            else -> rest(bot, random.of(IDLE_TICKS))
        }
    }

    private fun walkTo(bot: Bot, dest: CoordGrid, run: Boolean = false) {
        bot.targetLoc = null
        bot.targetNpc = null
        unclaim(bot)
        if (run) {
            bot.player.tempMoveSpeed = MoveSpeed.Run
        }
        bot.player.routeRequest = RouteRequestCoord(dest)
        bot.phase = BotPhase.WALKING
        bot.phaseTicks = WALK_TIMEOUT
    }

    private fun claim(bot: Bot, target: CoordGrid) {
        unclaim(bot)
        claimed += target
        bot.claim = target
    }

    private fun unclaim(bot: Bot) {
        val claim = bot.claim ?: return
        claimed -= claim
        bot.claim = null
    }

    private fun rest(bot: Bot, ticks: Int) {
        bot.phase = BotPhase.RESTING
        bot.phaseTicks = ticks
    }

    private fun maybeChat(bot: Bot) {
        val chance = if (bot.activity == BotActivity.IDLING) IDLER_CHAT_CHANCE else CHAT_CHANCE
        if (random.of(chance) != 0) {
            return
        }
        val pastimeLines = bot.pastime?.chat.orEmpty()
        val text =
            if (pastimeLines.isNotEmpty() && random.randomBoolean(PASTIME_CHAT_SHARE)) random.pick(pastimeLines)
            else random.pick(BotChat.linesFor(bot.activity))
        BotChat.say(bot.player, text)
    }

    private fun toolAnim(bot: Bot): String? {
        val tool = bot.player.righthand ?: return null
        val seq = getInvObj(tool).paramOrNull(params.skill_anim) ?: return null
        return RSCM.getReverseMapping(RSCMType.SEQ, seq.id)
    }

    private fun fishingAnim(npc: Npc): String {
        val ops = (0 until OP_COUNT).mapNotNull { npc.type.actions.getOpOrNull(it)?.lowercase() }
        return when {
            "harpoon" in ops -> "seq.human_harpoon"
            "cage" in ops -> "seq.human_lobster"
            "big net" in ops -> "seq.human_largenet"
            "net" in ops || "small net" in ops -> "seq.human_smallnet"
            else -> "seq.human_fishing_casting"
        }
    }

    private fun locsNear(bot: Bot, ops: Set<String>): List<LocInfo> =
        zonesNear(bot)
            .flatMap(locRegistry::findAll)
            .filter { it.coords.distanceTo(bot.home) <= bot.radius }
            // Trees and rocks are one bot each; any number of smiths can share an anvil or furnace.
            .filter { bot.activity == BotActivity.SMITHING || it.coords !in claimed }
            .filter { loc ->
                val type = ServerCacheManager.getObject(loc.id) ?: return@filter false
                (0 until OP_COUNT).any { type.actions.getOpOrNull(it)?.lowercase() in ops } &&
                    canWork(bot, type)
            }
            .toList()

    private fun fishingSpotsNear(bot: Bot): List<Npc> =
        zonesNear(bot)
            .flatMap(npcRegistry::findAll)
            .filter { it.coords.distanceTo(bot.home) <= bot.radius && it.coords !in claimed }
            .filter { it.name.contains(FISHING_SPOT, ignoreCase = true) }
            .toList()

    private fun questNpcsNear(bot: Bot): List<Npc> =
        zonesNear(bot)
            .flatMap(npcRegistry::findAll)
            .filter { it.coords.distanceTo(bot.home) <= bot.radius }
            .filter { !it.name.contains(FISHING_SPOT, ignoreCase = true) && it.name != NULL_NAME }
            .toList()

    private fun zonesNear(bot: Bot, radius: Int = bot.radius): Sequence<ZoneKey> = zonesAround(bot.home, radius)

    private fun zonesAround(home: CoordGrid, radius: Int): Sequence<ZoneKey> {
        val minX = (home.x - radius) shr ZONE_SHIFT
        val maxX = (home.x + radius) shr ZONE_SHIFT
        val minZ = (home.z - radius) shr ZONE_SHIFT
        val maxZ = (home.z + radius) shr ZONE_SHIFT
        return sequence {
            for (x in minX..maxX) {
                for (z in minZ..maxZ) {
                    yield(ZoneKey(x, z, home.level))
                }
            }
        }
    }

    private fun isAdjacent(coords: CoordGrid, loc: CoordGrid, width: Int, length: Int): Boolean {
        val dx = maxOf(loc.x - coords.x, 0, coords.x - (loc.x + width - 1))
        val dz = maxOf(loc.z - coords.z, 0, coords.z - (loc.z + length - 1))
        return coords.level == loc.level && dx <= 1 && dz <= 1
    }

    private fun CoordGrid.distanceTo(other: CoordGrid): Int =
        if (level != other.level) Int.MAX_VALUE else chebyshevDistance(other)

    private companion object {
        private val TREE_SUCCESS_RATES =
            param<EnumTypeMap<ItemServerType, Int>>("woodcutting_axe_success_rates")
        private val TREE_FIXED_YIELDS = param<Int>("woodcutting_fixed_yields")
        private val PICKAXE_DELAY = param<Int>("skill_action_delay")
        private const val START_DELAY = 3
        private const val WOODCUTTING_SWING_DELAY = 4
        private const val NO_PICKAXE_DELAY = 8
        private val ObjectServerType.treeStump: ObjectServerType by locParam(params.next_loc_stage)
        private val ObjectServerType.treeLevelReq: Int by locParam(params.levelrequire)
        private val ObjectServerType.treeDespawnTime: Int by locParam(params.despawn_time)
        private val ObjectServerType.treeDepleteChance: Int by locParam(params.deplete_chance)
        private val ObjectServerType.treeRespawnTime: Int by locParam(params.respawn_time)
        private val ObjectServerType.treeRespawnTimeLow: Int by locParam(params.respawn_time_low)
        private val ObjectServerType.treeRespawnTimeHigh: Int by locParam(params.respawn_time_high)
        /** For trees without per-axe rates: roughly a mid-tier axe. */
        private const val FALLBACK_TREE_RATE_LOW = 32
        private const val FALLBACK_TREE_RATE_HIGH = 160

        private val CHOP_OPS = setOf("chop down", "chop")
        private val MINE_OPS = setOf("mine")
        private val SMITHING_OPS = setOf("smith", "smelt")
        private const val ANVIL_ANIM = "seq.human_smithing"
        private const val FURNACE_ANIM = "seq.human_furnace"
        private const val FISHING_SPOT = "fishing spot"
        private const val OP_COUNT = 5

        private const val NULL_NAME = "null"
        private const val TALK_DISTANCE = 2
        private val TALK_TICKS = 8..25
        private val TRIPS_PER_BANK_RUN = 3..6
        private val BANK_TICKS = 4..12
        private const val BANK_SPREAD = 2

        private val WORK_TICKS = 20..70
        private val REST_TICKS = 3..15
        private val IDLE_TICKS = 10..40

        private val SMITHING_LEVELS = 15..90
        private val BANK_OPS = setOf("bank")
        private const val BANK_BOOTH_RADIUS = 8
        /** Bank runs pick one of this many booths closest to the bot's work area. */
        private const val NEAREST_BOOTHS = 3
        private const val BANK_STAND_RADIUS = 10
        /** At most this many bots around one spot doing the same pastime; more re-roll. */
        private const val MAX_SAME_PASTIME = 2
        /** Bots whose spots are this close count as the same group of idlers. */
        private const val PASTIME_AREA = 12
        private const val PASTIME_ROLLS = 12
        private const val TELEPORT_PERCENT = 15
        private const val SHOP_RUN_PERCENT = 15
        private const val BANK_SKILL_PERCENT = 40
        private val INVENTORY_ACTIONS = 14..27
        private val BANKING_TICKS = 6..14
        /** 1 in N: after banking, switch to something else entirely. */
        private const val PASTIME_CHANGE_CHANCE = 8
        private const val PASTIME_CHAT_SHARE = 2
        private const val SHOP_RADIUS = 12
        private val SHOP_STOP_TICKS = 4..12
        private const val TELEPORT_CAST_TICKS = 3
        private val TELEPORT_GAP_TICKS = 2..5
        private const val TELEPORT_LANDING_RADIUS = 3
        private const val TELEPORT_LANDING_RANGE = 20
        private const val WALKABLE_ATTEMPTS = 8
        private val BLOCKED_FLAGS =
            CollisionFlag.LOC or CollisionFlag.BLOCK_WALK or CollisionFlag.GROUND_DECOR or
                CollisionFlag.BLOCK_PLAYERS
        private const val IDLE_FALLBACK = 5
        private const val IDLE_STEP_RADIUS = 2
        private const val WALK_TIMEOUT = 40
        private const val STRAY_DISTANCE = 10
        private const val ANIM_INTERVAL = 4
        private const val HIGH_AREA_LEVEL = 50
        private const val HIGH_AREA_MAX = 90
        private const val LOW_AREA_MAX = 50
        private val FIRST_LEVEL_ACTIONS = 15..55
        private const val MAX_SKILL_LEVEL = 99
        private const val ROCK_RESPAWN_TICK_OFFSET = 1
        private const val ZONE_SHIFT = 3
        private const val CHAT_CHANCE = 1500
        private const val IDLER_CHAT_CHANCE = 300
    }
}

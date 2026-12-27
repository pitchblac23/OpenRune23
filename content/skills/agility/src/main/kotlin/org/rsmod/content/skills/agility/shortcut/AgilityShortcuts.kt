package org.rsmod.content.skills.agility.shortcut

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.player.vars.varMoveSpeed
import org.rsmod.api.script.onApLoc1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.quest.manager.QuestRequirements
import org.rsmod.game.hit.HitType
import org.rsmod.game.movement.MoveSpeed
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Agility shortcuts, timed tick for tick against live recordings (exactmove delays, landing tiles).
 */
class AgilityShortcuts @Inject constructor(private val xpMods: XpModifiers) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.falador_sc_castlewall_south") {
            crawl(CASTLE_TUNNEL_LEVEL, CASTLE_TUNNEL_SOUTH, CASTLE_TUNNEL_NORTH_PATH, NORTH)
        }
        onOpLoc1("loc.falador_sc_castlewall_north") {
            crawl(CASTLE_TUNNEL_LEVEL, CASTLE_TUNNEL_NORTH, CASTLE_TUNNEL_SOUTH_PATH, SOUTH)
        }

        onOpLoc1("loc.draynor_diary_under_wall_e") { underWall(DRAYNOR_WALL_WEST, towardX = -1) }
        onOpLoc1("loc.draynor_diary_under_wall_w") { underWall(DRAYNOR_WALL_EAST, towardX = 1) }

        onApLoc1("loc.xbows_raft_tr") { if (isWithinApRange(it.loc, RAFT_AP_RANGE)) raft(east = true) }
        onApLoc1("loc.xbows_raft_tl") { if (isWithinApRange(it.loc, RAFT_AP_RANGE)) raft(east = false) }
        onApLoc1("loc.xbows_raft_br") { if (isWithinApRange(it.loc, RAFT_AP_RANGE)) grapple() }

        onApLoc1("loc.lumbridge_sc_stepstone") { stepStone() }
        onOpLoc1("loc.lumbridge_sc_stepstone") { stepStone() }

        onApLoc1("loc.champions_guild_stepstone") { guildStones() }
        onOpLoc1("loc.champions_guild_stepstone") { guildStones() }

        onOpLoc1("loc.lumbridge_sc_fencejump") { jumpFence(it.loc) }

        onOpLoc1("loc.alkharid_mine_sc_top") { climbDown() }
        onOpLoc1("loc.alkharid_mine_sc_bottom") { climbUp() }

        onOpLoc1("loc.kharid_bigwindow") { palaceWindow() }
        onOpLoc1("loc.kharid_poshwall_topless") { palaceWindow() }
    }

    private suspend fun ProtectedAccess.crawl(
        level: Int,
        start: CoordGrid,
        path: List<CoordGrid>,
        angle: Int,
    ) {
        if (!hasLevel(level, "You need an Agility level of $level to negotiate this tunnel.")) {
            return
        }
        if (!arriveAt(start)) {
            return
        }
        faceIfArrived(path.first())
        leap(path[0], 0, CRAWL_CYCLES, angle)
        anim("seq.agilty_shortcut_enter_hole")
        soundSynth("synth.climb_under")
        delay(1)
        leap(path[1], 0, CRAWL_CYCLES, angle)
        anim("seq.agilty_shortcut_tunnel_walk")
        delay(1)
        leap(path[2], 0, CRAWL_CYCLES, angle)
        anim("seq.agilty_shortcut_exit_hole")
        delay(1)
    }

    private suspend fun ProtectedAccess.stepStone() {
        if (!hasLevel(STONE_LEVEL, "You need level $STONE_LEVEL Agility to tackle this obstacle.")) {
            return
        }
        if (!walkIn(STONE_STARTS)) {
            return
        }
        val west = coords.x > STONE.x
        val angle = if (west) WEST else EAST
        spam("You attempt to balance on the stepping stone.")
        leap(STONE, STONE_CYCLES_1, STONE_CYCLES_2, angle)
        stoneJump()
        delay(3)
        if (fails(STONE_LEVEL, STONE_FAIL_CHANCE, STONE_FAIL_STOP)) {
            delay(1)
            swimAshore(west, angle)
            return
        }
        leap(if (west) STONE_WEST_BANK else STONE_EAST_BANK, STONE_CYCLES_1, STONE_CYCLES_2, angle)
        stoneJump()
        agilityXp(STONE_XP)
        delay(3)
        spam("You manage to make it to the other side of the river.")
        agilityXp(STONE_XP)
    }

    private fun ProtectedAccess.stoneJump() {
        anim("seq.human_steppingstonejump", delay = 19)
        soundSynth("synth.jump", delay = 59)
    }

    private suspend fun ProtectedAccess.swimAshore(west: Boolean, angle: Int) {
        spam("You slip and fall...")
        leap(STONE_FALL_TILE, 22, 35, angle)
        val wobble = if (west) "seq.human_wobbleandfall_short_l" else "seq.human_wobbleandfall_short_r"
        anim(wobble, delay = 30)
        soundSynth("synth.pool_plop", delay = 25)
        try {
            delay(1)
            setBas(DROWNING_BAS)
            delay(2)
            setBas(SWIM_BAS)
            delay(1)
            balance(SWIM_BAS, if (west) WEST_SWIM_PATH else EAST_SWIM_PATH)
        } finally {
            setBas(null)
        }
        forcedWalk(if (west) WEST_SHORE else EAST_SHORE, 2)
        delay(1)
        spam("You get washed up on the side of the river, after being nearly half drowned")
        val damage = random.of(STONE_FAIL_DAMAGE)
        soundSynth(if (damage == 1) "synth.human_hit_1" else "synth.human_hit_4", delay = 20)
        takeInstantHit(HitType.Typeless, damage)
        agilityXp(STONE_FAIL_XP)
    }

    /** Live crawls from wherever the route stops, facing the wall tile on the player's own row. */
    private suspend fun ProtectedAccess.underWall(exit: CoordGrid, towardX: Int) {
        val text = "You need an Agility level of $DRAYNOR_WALL_LEVEL to negotiate this tunnel."
        if (!hasLevel(DRAYNOR_WALL_LEVEL, text)) {
            return
        }
        faceSquare(coords.translate(towardX, 0))
        anim("seq.human_crawling")
        soundSynth("synth.climb_under")
        delay(1)
        teleport(exit)
        resetAnim()
    }

    private suspend fun ProtectedAccess.raft(east: Boolean) {
        if (stat(AGILITY) < RAFT_LEVEL) {
            mesbox("You need an Agility level of $RAFT_LEVEL to jump across.")
            return
        }
        faceSquare(if (east) RAFT_WEST_FACE else RAFT_EAST_FACE)
        delay(1)
        if (east && coords != RAFT_WEST_START && coords.chebyshevDistance(RAFT_WEST_START) == 1) {
            forcedWalk(RAFT_WEST_START, 1)
            delay(1)
        }
        val angle = if (east) EAST else WEST
        val path = if (east) RAFT_EAST_PATH else RAFT_WEST_PATH
        if (east) {
            // Live draws the run-up from the west start onto the raft row wherever the player stood.
            slide(path[0], RAFT_WEST_START, path[0], 0, 30, angle)
        } else {
            leap(path[0], 0, 30, angle)
        }
        anim("seq.human_running")
        delay(1)
        raftJump(path[1], angle)
        delay(2)
        leap(path[2], 0, 30, angle)
        anim("seq.human_running", delay = 2)
        delay(1)
        raftJump(path[3], angle)
        delay(2)
        leap(path[4], 0, if (east) 30 else 60, angle)
        anim("seq.human_climbing_loop")
        soundSynth("synth.climbing_loop", delay = 5)
        delay(if (east) 1 else 2)
        resetAnim()
    }

    private fun ProtectedAccess.raftJump(to: CoordGrid, angle: Int) {
        leap(to, 0, 60, angle)
        anim("seq.human_triple_jump_middle")
        soundSynth("synth.jump_further")
    }

    private suspend fun ProtectedAccess.grapple() {
        delay(3)
        mes("You need a mithril grapple tipped bolt with a rope to do that.")
    }

    private suspend fun ProtectedAccess.guildStones() {
        if (!hasLevel(GUILD_LEVEL, "You need an Agility level of $GUILD_LEVEL to negotiate this obstacle.")) {
            return
        }
        if (!walkIn(GUILD_STARTS)) {
            return
        }
        val south = coords == GUILD_NORTH
        val path = if (south) GUILD_SOUTH_PATH else GUILD_SOUTH_PATH.reversed().drop(1) + GUILD_NORTH
        val angle = if (south) SOUTH else NORTH
        for ((index, next) in path.withIndex()) {
            leap(next, 30, 45, angle)
            anim("seq.human_spot_jump", delay = 15)
            soundSynth("synth.jump", delay = 20)
            if (index == GUILD_XP_HOP) {
                agilityXp(GUILD_XP)
            }
            delay(2)
        }
        agilityXp(GUILD_XP)
    }

    private suspend fun ProtectedAccess.jumpFence(fence: BoundLocInfo) {
        if (!hasLevel(FENCE_LEVEL, "You need an Agility level of $FENCE_LEVEL to negotiate this obstacle.")) {
            return
        }
        val starts = if (coords.z >= FENCE_NORTH.z) FENCE_NORTH else FENCE_SOUTH
        if (!arriveAt(listOf(starts), maxDistance = WALK_IN_RANGE)) {
            return
        }
        faceIfArrived(fence.coords)
        val north = coords.z >= FENCE_NORTH.z
        val land = if (north) FENCE_SOUTH else FENCE_NORTH
        // Live lands on the fence column but draws the jump straight from the tile the player stood on.
        slide(land, coords, tile(coords.x, land.z, 0), 15, 30, if (north) SOUTH else NORTH)
        anim("seq.human_spot_jump")
        soundSynth("synth.jump")
        delay(1)
    }

    private suspend fun ProtectedAccess.climbDown() {
        if (!hasLevel(ROCKS_LEVEL, "You need an Agility level of $ROCKS_LEVEL to negotiate this obstacle.")) {
            return
        }
        // The top rock tile is solid, so walk normally to the tile behind it and step on with a forced walk.
        if (coords != ROCKS_TOP && !arriveAt(ROCKS_TOP_BACK)) {
            return
        }
        if (coords != ROCKS_TOP) {
            faceSquare(ROCKS_TOP)
            delay(1)
            forcedWalk(ROCKS_TOP, 1)
        }
        faceSquare(ROCKS_TOP_BACK)
        delay(1)
        leap(ROCKS_BOTTOM, 0, 120, EAST)
        anim("seq.death_human_climbing_down", delay = 10)
        soundSynth("synth.climbing_loop", loops = 4, delay = 10)
        delay(4)
        resetAnim()
    }

    private suspend fun ProtectedAccess.climbUp() {
        if (!hasLevel(ROCKS_LEVEL, "You need an Agility level of $ROCKS_LEVEL to negotiate this obstacle.")) {
            return
        }
        if (!arriveAt(ROCKS_BOTTOM)) {
            return
        }
        try {
            setBas(CLIMBING_BAS)
            soundSynth("synth.climbing_loop", loops = 4)
            forcedWalk(ROCKS_FOOT, 1)
            // Live covers the two rock tiles in one tick, so the second step is an exactmove.
            leap(ROCKS_TOP, 0, 30, EAST)
            delay(1)
        } finally {
            setBas(null)
        }
        resetAnim()
        forcedWalk(ROCKS_TOP_BACK, 1)
    }

    /** Two glides with a stop on the sill: squeezing through on one side, stepping over the other. */
    private suspend fun ProtectedAccess.palaceWindow() {
        if (stat(AGILITY) < WINDOW_LEVEL) {
            val text = "You'll need an Agility level of $WINDOW_LEVEL to get through there."
            objbox("obj.agility_contortion", text)
            return
        }
        if (!QuestRequirements.hasCompleted(player, WINDOW_QUEST)) {
            mes("You need to complete Prince Ali Rescue to use this shortcut.")
            return
        }
        val south = coords.z >= WINDOW_NORTH.z
        if (!arriveAt(if (south) WINDOW_NORTH else WINDOW_SOUTH)) {
            return
        }
        val exit = if (south) WINDOW_SOUTH else WINDOW_NORTH
        try {
            if (south) {
                // Live only turns to the window first when going south.
                faceIfArrived(WINDOW_SILL)
                leap(WINDOW_SILL, 24, 110, SOUTH)
                anim("seq.human_doublepipesqueeze", delay = 24)
                soundSynth("synth.squeeze_in", delay = 52)
                delay(4)
                leap(exit, 0, 60, SOUTH)
                anim("seq.human_walk_style")
            } else {
                leap(WINDOW_SILL, 26, 90, NORTH)
                anim("seq.human_walk_style", delay = 26)
                delay(3)
                leap(exit, 0, 80, NORTH)
                anim("seq.human_doublepipesqueeze")
                soundSynth("synth.squeeze_in", delay = 22)
            }
            delay(2)
        } finally {
            // The sill is solid, so never leave the player on it.
            if (coords == WINDOW_SILL) {
                hop(exit)
            }
        }
    }

    /** Routes with the player's own run/walk setting, walking the last tiles onto the start like live. */
    private suspend fun ProtectedAccess.walkIn(starts: List<CoordGrid>): Boolean {
        if (coords in starts) {
            return true
        }
        val target = starts.minBy { it.chebyshevDistance(coords) }
        if (target.level != coords.level || target.chebyshevDistance(coords) > WALK_IN_RANGE) {
            return false
        }
        walk(target)
        player.moveSpeed = player.varMoveSpeed
        var ticks = 0
        try {
            while (coords != target && !player.routeDestination.isEmpty() && ticks++ < WALK_IN_RANGE * 3) {
                if (coords.chebyshevDistance(target) <= 2) {
                    player.tempMoveSpeed = MoveSpeed.Walk
                }
                delay(1)
            }
        } finally {
            player.tempMoveSpeed = null
        }
        return coords == target
    }

    /** Live faces the obstacle for a tick only when the player walked up to it. */
    private suspend fun ProtectedAccess.faceIfArrived(target: CoordGrid) {
        if (player.hasMovedPreviousCycle) {
            faceSquare(target)
            delay(1)
        }
    }

    private fun ProtectedAccess.hasLevel(level: Int, text: String): Boolean {
        if (stat(AGILITY) >= level) {
            return true
        }
        mes(text)
        return false
    }

    /** Fail roll: [base] at the requirement, fading linearly to 0 at [stopLevel]. */
    private fun ProtectedAccess.fails(required: Int, base: Double, stopLevel: Int): Boolean {
        val level = stat(AGILITY)
        if (level >= stopLevel) {
            return false
        }
        val chance = base * (stopLevel - level) / (stopLevel - required).toDouble()
        return random.of(10_000) < (chance * 10_000).toInt()
    }

    private fun ProtectedAccess.agilityXp(xp: Double) {
        statAdvance(AGILITY, xp * xpMods.get(player, AGILITY))
    }

    private fun ProtectedAccess.setBas(bas: String?) {
        player.bas = bas?.let { ServerCacheManager.getBas(it) }
        player.rebuildAppearance()
    }

    private companion object {
        const val AGILITY = "stat.agility"
        const val DROWNING_BAS = "bas.agility_drowning"
        const val SWIM_BAS = "bas.agility_swim"
        const val CLIMBING_BAS = "bas.agility_climbing"

        const val CRAWL_CYCLES = 30

        const val CASTLE_TUNNEL_LEVEL = 26
        val CASTLE_TUNNEL_SOUTH = CoordGrid(2948, 3309, 0)
        val CASTLE_TUNNEL_NORTH = CoordGrid(2948, 3313, 0)
        val CASTLE_TUNNEL_NORTH_PATH =
            listOf(CoordGrid(2948, 3310, 0), CoordGrid(2948, 3312, 0), CASTLE_TUNNEL_NORTH)
        val CASTLE_TUNNEL_SOUTH_PATH =
            listOf(CoordGrid(2948, 3312, 0), CoordGrid(2948, 3310, 0), CASTLE_TUNNEL_SOUTH)

        const val DRAYNOR_WALL_LEVEL = 42
        val DRAYNOR_WALL_EAST = CoordGrid(3070, 3257, 0)
        val DRAYNOR_WALL_WEST = CoordGrid(3066, 3257, 0)

        const val RAFT_LEVEL = 48
        const val RAFT_AP_RANGE = 10
        val RAFT_WEST_START = CoordGrid(3246, 3180, 0)
        val RAFT_WEST_FACE = CoordGrid(3252, 3180, 0)
        val RAFT_EAST_FACE = CoordGrid(3258, 3180, 0)
        val RAFT_EAST_PATH =
            listOf(
                CoordGrid(3248, 3180, 0),
                CoordGrid(3252, 3180, 0),
                CoordGrid(3253, 3180, 0),
                CoordGrid(3257, 3180, 0),
                CoordGrid(3259, 3180, 0),
            )
        val RAFT_WEST_PATH =
            listOf(
                CoordGrid(3258, 3180, 0),
                CoordGrid(3253, 3180, 0),
                CoordGrid(3252, 3180, 0),
                CoordGrid(3248, 3180, 0),
                RAFT_WEST_START,
            )

        const val STONE_LEVEL = 31
        const val STONE_XP = 3.0
        const val STONE_FAIL_XP = 1.0
        const val STONE_CYCLES_1 = 47
        const val STONE_CYCLES_2 = 59
        /* Estimate: live failed 2 of 12 at level 62; no published rate. */
        const val STONE_FAIL_CHANCE = 0.30
        const val STONE_FAIL_STOP = 99
        val STONE_FAIL_DAMAGE = 1..3
        val STONE = CoordGrid(3151, 3363, 0)
        val STONE_WEST_BANK = CoordGrid(3149, 3363, 0)
        val STONE_EAST_BANK = CoordGrid(3154, 3363, 0)
        val STONE_STARTS = listOf(STONE_WEST_BANK, STONE_EAST_BANK)
        val STONE_FALL_TILE = CoordGrid(3151, 3362, 0)
        val EAST_SWIM_PATH =
            listOf(CoordGrid(3152, 3361, 0), CoordGrid(3153, 3361, 0), CoordGrid(3154, 3361, 0))
        val WEST_SWIM_PATH =
            listOf(CoordGrid(3151, 3361, 0), CoordGrid(3150, 3361, 0), CoordGrid(3149, 3361, 0))
        val EAST_SHORE = CoordGrid(3155, 3363, 0)
        val WEST_SHORE = CoordGrid(3148, 3363, 0)

        const val GUILD_LEVEL = 52
        const val GUILD_XP = 2.5
        const val GUILD_XP_HOP = 2
        val GUILD_NORTH = CoordGrid(3193, 3346, 0)
        val GUILD_SOUTH = CoordGrid(3193, 3338, 0)
        val GUILD_STARTS = listOf(GUILD_NORTH, GUILD_SOUTH)
        val GUILD_SOUTH_PATH =
            listOf(
                CoordGrid(3193, 3344, 0),
                CoordGrid(3193, 3342, 0),
                CoordGrid(3193, 3340, 0),
                GUILD_SOUTH,
            )

        const val FENCE_LEVEL = 13
        val FENCE_NORTH = CoordGrid(3240, 3335, 0)
        val FENCE_SOUTH = CoordGrid(3240, 3334, 0)
        const val WALK_IN_RANGE = 10

        const val ROCKS_LEVEL = 38
        val ROCKS_TOP = CoordGrid(3305, 3315, 0)
        val ROCKS_TOP_BACK = CoordGrid(3306, 3315, 0)
        val ROCKS_FOOT = CoordGrid(3303, 3315, 0)
        val ROCKS_BOTTOM = CoordGrid(3302, 3315, 0)

        const val WINDOW_LEVEL = 70
        const val WINDOW_QUEST = "quest_princealirescue"
        val WINDOW_NORTH = CoordGrid(3295, 3159, 0)
        val WINDOW_SILL = CoordGrid(3295, 3158, 0)
        val WINDOW_SOUTH = CoordGrid(3295, 3157, 0)
    }
}

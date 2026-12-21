package org.rsmod.content.skills.agility.rooftop

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.skills.agility.rooftop.RooftopCourse.Falador
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Falador Rooftop (level 50). XP and timing from two live laps (586 a lap); only the hand holds fail, until 66.
 */
class FaladorRooftop @Inject constructor(private val rooftops: Rooftops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.rooftops_falador_wallclimb") { roughWall() }
        onOpLoc1("loc.rooftops_falador_tightrope_1") { tightrope1(it.loc) }
        onOpLoc1("loc.rooftops_falador_handholds_start") { handholds(it.loc) }
        onOpLoc1("loc.rooftops_falador_gap_1") { gap1(it.loc) }
        onOpLoc1("loc.rooftops_falador_gap_2") { gap2(it.loc) }
        onOpLoc1("loc.rooftops_falador_tightrope_2") { tightrope2(it.loc) }
        onOpLoc1("loc.rooftops_falador_tightrope_3") { tightrope3(it.loc) }
        onOpLoc1("loc.rooftops_falador_gap_3") {
            hurdle(it.loc, GAP_3_STARTS, step = 7, xp = 30.0, 0, -4, SOUTH)
        }
        onOpLoc1("loc.rooftops_falador_ledge_1") {
            hurdle(it.loc, LEDGE_1_STARTS, step = 8, xp = 13.4, -2, 0, WEST)
        }
        onOpLoc1("loc.rooftops_falador_ledge_2") {
            hurdle(it.loc, LEDGE_2_STARTS, step = 9, xp = 13.4, 0, -2, SOUTH)
        }
        onOpLoc1("loc.rooftops_falador_ledge_3a") {
            hurdle(it.loc, LEDGE_3A_STARTS, step = 10, xp = 13.4, 0, -2, SOUTH)
        }
        onOpLoc1("loc.rooftops_falador_ledge_3b") {
            hurdle(it.loc, listOf(tile(3013, 3335, 3)), step = 10, xp = 13.4, 2, -1, EAST)
        }
        onOpLoc1("loc.rooftops_falador_ledge_4") {
            hurdle(it.loc, LEDGE_4_STARTS, step = 11, xp = 13.4, 2, 0, EAST)
        }
        onOpLoc1("loc.rooftops_falador_edge") { edge(it.loc) }
    }

    private suspend fun ProtectedAccess.roughWall() {
        if (!arriveAt(tile(3036, 3341, 0))) return
        with(rooftops) {
            obstacle(Falador, step = 0, xp = 10.7) {
                faceSquare(tile(3036, 3341, 0))
                delay(1)
                faceSquare(tile(3036, 3342, 0))
                anim("seq.human_reachforladder", delay = 15)
                delay(2)
                hop(tile(3036, 3342, 3))
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.tightrope1(loc: BoundLocInfo) {
        if (!arriveAt(tile(3039, 3343, 3))) return
        with(rooftops) {
            obstacle(Falador, step = 1, xp = 22.7) {
                rope(loc, tile(3040, 3343, 3), listOf(tile(3047, 3343, 3)), loops = 5)
                forcedWalk(tile(3047, 3344, 3), 1)
                true
            }
        }
    }

    private suspend fun ProtectedAccess.tightrope2(loc: BoundLocInfo) {
        if (!arriveAt(tile(3035, 3361, 3))) return
        with(rooftops) {
            obstacle(Falador, step = 5, xp = 60.3) {
                val path = listOf(tile(3033, 3361, 3), tile(3028, 3356, 3), tile(3028, 3355, 3))
                rope(loc, tile(3034, 3361, 3), path, loops = 4)
                forcedWalk(tile(3028, 3354, 3), 1)
                true
            }
        }
    }

    /** Live steps onto the rope normally, then balances from the next step; the last step is normal. */
    private suspend fun ProtectedAccess.rope(
        loc: BoundLocInfo,
        onto: CoordGrid,
        path: List<CoordGrid>,
        loops: Int,
    ) {
        faceLoc(loc)
        delay(1)
        forcedWalk(onto, 1)
        soundSynth("synth.tightrope", loops = loops)
        balance(TIGHTROPE_BAS, path)
    }

    private suspend fun ProtectedAccess.tightrope3(loc: BoundLocInfo) {
        if (!arriveAt(tile(3027, 3353, 3))) return
        with(rooftops) {
            obstacle(Falador, step = 6, xp = 53.6) {
                faceLoc(loc)
                delay(1)
                forcedWalk(tile(3026, 3353, 3), 1)
                player.bas = ServerCacheManager.getBas(TIGHTROPE_BAS)
                player.rebuildAppearance()
                try {
                    leap(tile(3021, 3353, 3), 0, 89, WEST)
                    anim("seq.human_walk_logbalance_loop")
                    soundSynth("synth.deathslide_first", delay = 5)
                    delay(3)
                } finally {
                    player.bas = null
                    player.rebuildAppearance()
                }
                resetAnim()
                soundSynth("synth.fall_land")
                forcedWalk(tile(3020, 3353, 3), 1)
                true
            }
        }
    }

    private suspend fun ProtectedAccess.handholds(loc: BoundLocInfo) {
        if (!arriveAt(tile(3050, 3349, 3))) return
        with(rooftops) {
            obstacle(Falador, step = 2, xp = 60.3) {
                val slips = fails(Falador, HANDHOLDS_FAIL_CHANCE, HANDHOLDS_STOP_LEVEL)
                faceLoc(loc)
                delay(1)
                leap(tile(3050, 3351, 3), 25, 30, NORTH)
                anim("seq.agility_shortcut_wall_jump", delay = 20)
                soundSynth("synth.jump_up", delay = 20)
                delay(1)
                hop(tile(3050, 3351, 2))
                anim("seq.agilityarena_handholds_middle")
                soundSynth("synth.handholds_loop", delay = 35)
                delay(1)
                slide(tile(3051, 3352, 2), tile(3050, 3351, 2), tile(3050, 3352, 2), 13, 22, WEST)
                delay(1)
                for (z in 3353..3355) {
                    val falling = slips && z == FAIL_HOLD_Z
                    leap(tile(3051, z, 2), 34, 52, WEST)
                    if (falling) {
                        anim("seq.agilityarena_handholds_middlefall")
                    } else {
                        anim("seq.agilityarena_handholds_middle")
                    }
                    soundSynth("synth.handholds_loop", delay = 35)
                    delay(2)
                    if (falling) {
                        fall(tile(3052, 3354, 0), 3..8)
                        return@obstacle false
                    }
                }
                leap(tile(3050, 3357, 2), 34, 60, WEST)
                anim("seq.agilityarena_handholds_last")
                soundSynth("synth.handholds_loop", delay = 35)
                delay(2)
                hop(tile(3050, 3357, 3))
                true
            }
        }
    }

    private suspend fun ProtectedAccess.gap1(loc: BoundLocInfo) {
        if (!arriveAt(tile(3048, 3358, 3))) return
        with(rooftops) {
            obstacle(Falador, step = 3, xp = 26.8) {
                spotJump(loc, tile(3048, 3361, 3), NORTH)
                true
            }
        }
    }

    private suspend fun ProtectedAccess.gap2(loc: BoundLocInfo) {
        if (!arriveAt(GAP_2_STARTS)) return
        val to = coords.translate(-4, 0, 0)
        with(rooftops) {
            obstacle(Falador, step = 4, xp = 26.8) {
                spotJump(loc, to, WEST)
                true
            }
        }
    }

    private suspend fun ProtectedAccess.spotJump(loc: BoundLocInfo, to: CoordGrid, angle: Int) {
        faceLoc(loc)
        delay(1)
        leap(to, 15, 30, angle)
        anim("seq.human_spot_jump")
        soundSynth("synth.jump")
        delay(1)
        resetAnim()
    }

    /** Gap 3 and the ledges: a hurdle jump of ([dx], [dz]) from the start tile. */
    private suspend fun ProtectedAccess.hurdle(
        loc: BoundLocInfo,
        starts: List<CoordGrid>,
        step: Int,
        xp: Double,
        dx: Int,
        dz: Int,
        angle: Int,
    ) {
        if (!arriveAt(starts)) return
        val to = coords.translate(dx, dz, 0)
        with(rooftops) {
            obstacle(Falador, step, xp) {
                faceLoc(loc)
                delay(1)
                hurdleTo(to, angle)
                delay(1)
                resetAnim()
                true
            }
        }
    }

    private fun ProtectedAccess.hurdleTo(to: CoordGrid, angle: Int) {
        leap(to, 15, 30, angle)
        anim("seq.human_jump_hurdle")
        soundSynth("synth.jump")
    }

    private suspend fun ProtectedAccess.edge(loc: BoundLocInfo) {
        if (!arriveAt(EDGE_STARTS)) return
        val z = coords.z
        with(rooftops) {
            obstacle(Falador, step = 12, xp = 241.2) {
                faceLoc(loc)
                delay(1)
                hurdleTo(tile(3027, z, 3), EAST)
                delay(1)
                anim("seq.agility_shortcut_wall_jumpdown", delay = 15)
                soundSynth("synth.jump2", delay = 15)
                delay(1)
                hop(tile(3029, z, 0))
                anim("seq.agility_shortcut_wall_jumpdown2")
                true
            }
        }
    }

    private companion object {
        /** Fail chance at level 50 (estimate); the wiki says hand holds stop failing at 66. */
        const val HANDHOLDS_FAIL_CHANCE = 0.20
        const val HANDHOLDS_STOP_LEVEL = 66
        /** No live fail recording yet: the fall comes on the 3rd hold, onto the grass east of it. */
        const val FAIL_HOLD_Z = 3354
        /** Every start tile below was seen on live; each jump is relative to where the player stands. */
        val GAP_2_STARTS = listOf(CoordGrid(3045, 3361, 3), CoordGrid(3045, 3364, 3))
        val GAP_3_STARTS = (3016..3018).map { CoordGrid(it, 3353, 3) }
        val LEDGE_1_STARTS = listOf(CoordGrid(3016, 3346, 3), CoordGrid(3016, 3345, 3))
        val LEDGE_2_STARTS = (3011..3013).map { CoordGrid(it, 3344, 3) }
        val LEDGE_3A_STARTS = listOf(CoordGrid(3013, 3335, 3), CoordGrid(3012, 3335, 3))
        val LEDGE_4_STARTS = (3332..3334).map { CoordGrid(3017, it, 3) }
        val EDGE_STARTS = (3332..3335).map { CoordGrid(3024, it, 3) }
    }
}

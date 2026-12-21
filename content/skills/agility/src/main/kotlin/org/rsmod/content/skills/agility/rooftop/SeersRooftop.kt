package org.rsmod.content.skills.agility.rooftop

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.skills.agility.rooftop.RooftopCourse.Seers
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Seers' Village Rooftop (level 60). Timing from 20 live laps; gap 1 and the tightrope fail.
 */
class SeersRooftop @Inject constructor(private val rooftops: Rooftops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.rooftops_seers_wallclimb") { wall() }
        onOpLoc1("loc.rooftops_seers_jump") { firstGap(it.loc) }
        onOpLoc1("loc.rooftops_seers_tightrope") { tightrope() }
        onOpLoc1("loc.rooftops_seers_jump_1") { secondGap(it.loc) }
        onOpLoc1("loc.rooftops_seers_jump_2") { thirdGap(it.loc) }
        onOpLoc1("loc.rooftops_seers_leapdown") { edge(it.loc) }
    }

    private suspend fun ProtectedAccess.wall() {
        if (!arriveAt(tile(2729, 3489, 0))) return
        with(rooftops) {
            obstacle(Seers, step = 0, xp = 45.0) {
                faceSquare(tile(2729, 3489, 0))
                delay(1)
                spam("You climb up the wall...")
                faceSquare(tile(2729, 3492, 0))
                anim("seq.human_climbing", delay = 15)
                delay(2)
                spam("...jump, and grab hold of the sign!")
                hop(tile(2729, 3488, 1))
                anim("seq.agilityarena_handholds_middle")
                delay(2)
                hop(tile(2729, 3491, 3))
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.firstGap(loc: BoundLocInfo) {
        if (!arriveAt(GAP_1_STARTS)) return
        with(rooftops) {
            obstacle(Seers, step = 1, xp = 20.0) {
                val slips = fails(Seers, FAIL_CHANCE, FAIL_STOP_LEVEL)
                faceLoc(loc)
                delay(1)
                faceSquare(tile(2718, 3495, 3))
                delay(1)
                wallJumpDown()
                delay(1)
                hop(tile(2719, 3495, 2))
                anim("seq.agility_shortcut_wall_jumpdown2")
                delay(1)
                wallJumpDown()
                delay(1)
                if (slips) {
                    hop(tile(2715, 3494, 0))
                    anim("seq.viking_drop_to_knee_and_backtoready")
                    soundSynth("synth.fall_land")
                    soundSynth(HIT_SOUNDS.random(), delay = 20)
                    takeInstantHit(HitType.Typeless, GAP_FAIL_DAMAGE)
                    return@obstacle false
                }
                hop(tile(2713, 3494, 2))
                anim("seq.agility_shortcut_wall_jumpdown2")
                delay(1)
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.tightrope() {
        if (!arriveAt(ROPE_STARTS)) return
        with(rooftops) {
            obstacle(Seers, step = 2, xp = 20.0) {
                val slips = fails(Seers, FAIL_CHANCE, FAIL_STOP_LEVEL)
                val fromFar = coords == ROPE_STARTS.first()
                faceSquare(tile(2710, 3489, 2))
                delay(1)
                forcedWalk(tile(2710, if (fromFar) 3489 else 3487, 2), 1)
                try {
                    setBas(TIGHTROPE_BAS)
                    soundSynth("synth.tightrope", loops = 3)
                    if (fromFar) {
                        // Live steps two rope tiles in one tick here.
                        leap(tile(2710, 3487, 2), 0, 30, SOUTH)
                    }
                    delay(1)
                    forcedWalk(ROPE_FIRST_HALF, ROPE_FIRST_HALF.size)
                    if (slips) {
                        anim("seq.human_walk_logbalance_stumble")
                        soundSynth("synth.stumble_loop", loops = 10)
                        delay(1)
                        setBas(null)
                        hop(tile(2710, 3484, 0))
                        resetAnim()
                        soundSynth("synth.fall_land")
                        soundSynth(HIT_SOUNDS.random(), delay = 20)
                        takeInstantHit(HitType.Typeless, ROPE_FAIL_DAMAGE)
                        return@obstacle false
                    }
                    soundSynth("synth.tightrope", loops = 2)
                    forcedWalk(ROPE_SECOND_HALF, ROPE_SECOND_HALF.size)
                } finally {
                    setBas(null)
                }
                true
            }
        }
    }

    private suspend fun ProtectedAccess.secondGap(loc: BoundLocInfo) {
        if (!arriveAt(GAP_2_STARTS)) return
        with(rooftops) {
            obstacle(Seers, step = 3, xp = 35.0) {
                val x = coords.x
                faceLoc(loc)
                delay(1)
                leap(tile(x, 3474, 2), 25, 30, SOUTH)
                anim("seq.agility_shortcut_wall_jump", delay = 20)
                soundSynth("synth.jump_up", delay = 20)
                delay(1)
                hop(tile(x, 3474, 3))
                anim("seq.agility_shortcut_wall_jump2")
                delay(1)
                leap(tile(x, 3472, 3), 17, 26, SOUTH)
                delay(1)
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.thirdGap(loc: BoundLocInfo) {
        if (!arriveAt(tile(2702, 3470, 3))) return
        with(rooftops) {
            obstacle(Seers, step = 4, xp = 15.0) {
                faceTwice(loc, tile(2702, 3468, 3))
                jumpDown(tile(2702, 3465, 2))
                true
            }
        }
    }

    private suspend fun ProtectedAccess.edge(loc: BoundLocInfo) {
        if (!arriveAt(tile(2702, 3464, 2))) return
        with(rooftops) {
            obstacle(Seers, step = 5, xp = 435.0) {
                faceTwice(loc, tile(2706, 3464, 2))
                jumpDown(tile(2704, 3464, 0))
                true
            }
        }
    }

    private suspend fun ProtectedAccess.faceTwice(loc: BoundLocInfo, landing: CoordGrid) {
        faceLoc(loc)
        delay(1)
        faceSquare(landing)
        delay(1)
    }

    private fun ProtectedAccess.wallJumpDown() {
        anim("seq.agility_shortcut_wall_jumpdown", delay = 15)
        soundSynth("synth.jump2", delay = 15)
    }

    private suspend fun ProtectedAccess.jumpDown(landing: CoordGrid) {
        wallJumpDown()
        delay(1)
        hop(landing)
        anim("seq.agility_shortcut_wall_jumpdown2")
        delay(1)
        resetAnim()
    }

    private fun ProtectedAccess.setBas(bas: String?) {
        player.bas = bas?.let { ServerCacheManager.getBas(it) }
        player.rebuildAppearance()
    }

    private companion object {
        /* Estimate: wiki says fails stop at 79; live failed 4 of ~44 rolls at 62. */
        const val FAIL_CHANCE = 0.10
        const val FAIL_STOP_LEVEL = 79
        /* Live hit every gap 1 fail for 6 and every tightrope fail for 5. */
        const val GAP_FAIL_DAMAGE = 6
        const val ROPE_FAIL_DAMAGE = 5
        /* Live plays any of the four on a fail. */
        val HIT_SOUNDS =
            listOf(
                "synth.human_hit_1",
                "synth.human_hit_2",
                "synth.human_hit_3",
                "synth.human_hit_4",
            )

        val GAP_1_STARTS = listOf(CoordGrid(2721, 3494, 3), CoordGrid(2721, 3495, 3))
        val ROPE_STARTS = listOf(CoordGrid(2710, 3490, 2), CoordGrid(2710, 3488, 2))
        val ROPE_FIRST_HALF =
            listOf(CoordGrid(2710, 3486, 2), CoordGrid(2710, 3485, 2), CoordGrid(2710, 3484, 2))
        val ROPE_SECOND_HALF =
            listOf(
                CoordGrid(2710, 3483, 2),
                CoordGrid(2710, 3482, 2),
                CoordGrid(2710, 3481, 2),
                CoordGrid(2710, 3480, 2),
            )
        val GAP_2_STARTS = (2710..2714).map { CoordGrid(it, 3477, 2) }
    }
}

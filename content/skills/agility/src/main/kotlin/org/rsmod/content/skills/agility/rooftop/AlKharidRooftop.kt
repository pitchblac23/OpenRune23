package org.rsmod.content.skills.agility.rooftop

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.script.onApLoc1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.skills.agility.rooftop.RooftopCourse.AlKharid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Al Kharid Rooftop (level 20). Only the first tightrope can fail; the zip line is no-fail here.
 */
class AlKharidRooftop @Inject constructor(private val rooftops: Rooftops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.rooftops_kharid_wallclimb") { roughWall() }
        onOpLoc1("loc.rooftops_kharid_tightrope_1") { tightrope1() }
        onOpLoc1("loc.rooftops_kharid_rope_swing") { cable() }
        onOpLoc1("loc.rooftops_kharid_slide_side") { zipLine() }
        // No tile touches the tree's op face, so it starts from the approach like live (3318,3165,1).
        onApLoc1("loc.rooftops_kharid_bamboo_tree_top") {
            if (isWithinApRange(it.loc, TREE_AP_RANGE)) tropicalTree()
        }
        onOpLoc1("loc.rooftops_kharid_wallclimb_2") { roofBeams() }
        onOpLoc1("loc.rooftops_kharid_tightrope_4") { tightrope2() }
        onOpLoc1("loc.rooftops_kharid_leapdown") { gap() }
    }

    private suspend fun ProtectedAccess.roughWall() {
        if (!arriveAt(tile(3273, 3195, 0))) return
        with(rooftops) {
            obstacle(AlKharid, step = 0, xp = 12.0) {
                faceSquare(tile(3273, 3195, 0))
                delay(1)
                faceSquare(tile(3273, 3194, 0))
                anim("seq.human_reachforladder", delay = 15)
                delay(2)
                hop(tile(3273, 3192, 3))
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.tightrope1() {
        if (!arriveAt(tile(3272, 3182, 3))) return
        with(rooftops) {
            obstacle(AlKharid, step = 1, xp = 36.0) {
                faceSquare(tile(3272, 3181, 3))
                delay(1)
                forcedWalk(tile(3272, 3181, 3), 1)
                if (fails(AlKharid, TIGHTROPE_FAIL_CHANCE, AlKharid.level + FAIL_FADE_LEVELS)) {
                    // Live: 5 normal steps, a stumble, then a drop straight down.
                    soundSynth("synth.tightrope", loops = 3)
                    balance(TIGHTROPE_BAS, listOf(tile(3272, 3177, 3)))
                    anim("seq.human_walk_logbalance_stumble")
                    soundSynth("synth.stumble_loop", loops = 10)
                    delay(1)
                    fall(tile(3272, 3176, 0), 1..5)
                    return@obstacle false
                }
                soundSynth("synth.tightrope", loops = 6)
                balance(TIGHTROPE_BAS, listOf(tile(3272, 3172, 3)))
                true
            }
        }
    }

    private suspend fun ProtectedAccess.cable() {
        if (!arriveAt(listOf(tile(3266, 3166, 3), tile(3266, 3168, 3)))) return
        val offRow = coords.z != 3166
        val crossed =
            with(rooftops) {
                obstacle(AlKharid, step = 2, xp = 48.0) {
                    faceSquare(tile(3267, 3166, 3))
                    delay(1)
                    spam("You begin an almighty run-up...")
                    if (offRow) {
                        // Live lands short on both legs from 3266,3168 and draws them offset like this.
                        slide(tile(3267, 3166, 3), tile(3264, 3168, 3), tile(3267, 3168, 3), 0, 30, EAST)
                    } else {
                        leap(tile(3269, 3166, 3), 0, 30, EAST)
                    }
                    anim("seq.ic_running")
                    delay(1)
                    spam("You gained enough momentum to swing to the other side!")
                    if (offRow) {
                        slide(tile(3283, 3166, 3), tile(3266, 3166, 3), tile(3281, 3166, 3), 0, 60, EAST)
                    } else {
                        leap(tile(3284, 3166, 3), 0, 60, EAST)
                    }
                    anim("seq.human_ropeswing_long")
                    true
                }
            }
        if (crossed) delay(2)
    }

    private suspend fun ProtectedAccess.zipLine() {
        if (!arriveAt(listOf(tile(3301, 3163, 3), tile(3302, 3162, 3)))) return
        with(rooftops) {
            obstacle(AlKharid, step = 3, xp = 48.0) {
                faceSquare(tile(3302, 3163, 3))
                delay(1)
                anim("seq.agility_shortcut_wall_jumpdown", delay = 10)
                delay(1)
                hop(tile(3303, 3163, 1))
                anim("seq.zipline_bite")
                soundSynth("synth.bite")
                soundSynth("synth.deathslide_first", delay = 15)
                delay(1)
                for (x in 3304..3314) {
                    leap(tile(x, 3163, 1), 0, if (x == 3314) 15 else 30, EAST)
                    if (x == 3304) anim("seq.zipline_slide")
                    delay(1)
                }
                forcedWalk(tile(3315, 3163, 1), 1)
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.tropicalTree() {
        if (!arriveAt(tile(3318, 3165, 1))) return
        with(rooftops) {
            obstacle(AlKharid, step = 4, xp = 12.0) {
                leap(tile(3318, 3169, 1), 35, 49, NORTH)
                anim("seq.agility_shortcut_wall_jump")
                soundSynth("synth.jump_up", delay = 10)
                delay(2)
                leap(tile(3318, 3170, 1), 34, 42, EAST)
                anim("seq.agilityarena_handholds_middlereverse")
                soundSynth("synth.handholds_loop", delay = 35)
                delay(2)
                leap(tile(3317, 3174, 1), 34, 52, NORTH)
                anim("seq.agilityarena_handholds_lastreverse")
                soundSynth("synth.handholds_loop", delay = 35)
                delay(2)
                hop(tile(3317, 3174, 2))
                anim("seq.agility_shortcut_wall_jumpdown2")
                soundSynth("synth.fall_land")
                delay(1)
                faceSquare(tile(3317, 3176, 2))
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.roofBeams() {
        if (!arriveAt(tile(3316, 3179, 2))) return
        with(rooftops) {
            obstacle(AlKharid, step = 5, xp = 6.0) {
                faceSquare(tile(3316, 3179, 2))
                delay(1)
                faceSquare(tile(3316, 3180, 2))
                anim("seq.human_reachforladder", delay = 15)
                delay(2)
                hop(tile(3316, 3180, 3))
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.tightrope2() {
        val ropeStart = tile(3313, 3186, 3)
        if (!arriveAt(listOf(tile(3313, 3185, 3), ropeStart))) return
        with(rooftops) {
            obstacle(AlKharid, step = 6, xp = 18.0) {
                if (coords != ropeStart) {
                    faceSquare(ropeStart)
                    delay(1)
                    forcedWalk(ropeStart, 1)
                }
                soundSynth("synth.tightrope", loops = 6)
                // Live stands on 3303 for a tick before the last step off the rope.
                withBas(TIGHTROPE_BAS) {
                    forcedWalk(tile(3303, 3186, 3), 10)
                    delay(1)
                    forcedWalk(tile(3302, 3186, 3), 1)
                }
                forcedWalk(tile(3302, 3187, 3), 1)
                true
            }
        }
    }

    private suspend fun ProtectedAccess.gap() {
        if (!arriveAt(tile(3300, 3192, 3))) return
        with(rooftops) {
            obstacle(AlKharid, step = 7, xp = 36.0) {
                faceSquare(tile(3300, 3193, 3))
                delay(1)
                faceSquare(tile(3298, 3194, 3))
                anim("seq.agility_shortcut_wall_jumpdown")
                soundSynth("synth.jump2", delay = 15)
                delay(1)
                hop(tile(3299, 3194, 0))
                true
            }
        }
    }

    private companion object {
        /** Fail chance at level 20, fading to 0 by level 60 (estimate from 2 fails in 83 laps). */
        const val TIGHTROPE_FAIL_CHANCE = 0.05
        const val TREE_AP_RANGE = 3
    }
}

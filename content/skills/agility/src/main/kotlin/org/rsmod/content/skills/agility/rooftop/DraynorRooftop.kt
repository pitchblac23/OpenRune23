package org.rsmod.content.skills.agility.rooftop

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.skills.agility.rooftop.RooftopCourse.Draynor
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Draynor Village Rooftop (level 1, no fails). Each obstacle: face on arrival +1, start on +2.
 */
class DraynorRooftop @Inject constructor(private val rooftops: Rooftops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.rooftops_draynor_wallclimb") { roughWall() }
        onOpLoc1("loc.rooftops_draynor_tightrope_1") { tightrope1() }
        onOpLoc1("loc.rooftops_draynor_tightrope_2") { tightrope2() }
        onOpLoc1("loc.rooftops_draynor_wallcrossing") { narrowWall() }
        onOpLoc1("loc.rooftops_draynor_wallscramble") { wall() }
        onOpLoc1("loc.rooftops_draynor_leapdown") { gap() }
        onOpLoc1("loc.rooftops_draynor_crate") { crate() }
    }

    private suspend fun ProtectedAccess.roughWall() {
        if (!arriveAt(tile(3103, 3279, 0))) return
        with(rooftops) {
            obstacle(Draynor, step = 0, xp = 5.0) {
                faceSquare(tile(3103, 3279, 0))
                delay(1)
                faceSquare(tile(3102, 3279, 0))
                anim("seq.human_reachforladder", delay = 15)
                delay(2)
                hop(tile(3102, 3279, 3))
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.tightrope1() {
        if (!arriveAt(tile(3099, 3277, 3))) return
        with(rooftops) {
            obstacle(Draynor, step = 1, xp = 8.0) {
                faceSquare(tile(3098, 3277, 3))
                delay(1)
                forcedWalk(tile(3098, 3277, 3), 1)
                // Live plays loops=3 twice, 4 ticks apart (30 client cycles = 1 tick).
                soundSynth("synth.tightrope", loops = 3)
                soundSynth("synth.tightrope", loops = 3, delay = 120)
                balance(TIGHTROPE_BAS, listOf(tile(3090, 3277, 3), tile(3090, 3276, 3)))
                true
            }
        }
    }

    private suspend fun ProtectedAccess.tightrope2() {
        if (!arriveAt(tile(3091, 3276, 3))) return
        with(rooftops) {
            obstacle(Draynor, step = 2, xp = 7.0) {
                faceSquare(tile(3092, 3276, 3))
                delay(1)
                forcedWalk(tile(3092, 3276, 3), 1)
                soundSynth("synth.tightrope", loops = 7)
                balance(TIGHTROPE_BAS, listOf(tile(3092, 3266, 3)))
                true
            }
        }
    }

    private suspend fun ProtectedAccess.narrowWall() {
        if (!arriveAt(tile(3089, 3265, 3))) return
        with(rooftops) {
            obstacle(Draynor, step = 3, xp = 7.0) {
                faceSquare(tile(3089, 3264, 3))
                delay(1)
                anim("seq.human_into_sidestepl")
                soundSynth("synth.balancing_ledge", loops = 3, delay = 30)
                balance(SIDESTEP_BAS, listOf(tile(3089, 3262, 3), tile(3088, 3261, 3)))
                anim("seq.human_outof_sidestepl")
                true
            }
        }
    }

    private suspend fun ProtectedAccess.wall() {
        if (!arriveAt(tile(3088, 3257, 3))) return
        with(rooftops) {
            obstacle(Draynor, step = 4, xp = 10.0) {
                faceSquare(tile(3088, 3256, 3))
                delay(1)
                leap(tile(3088, 3256, 3), 25, 30, SOUTH)
                anim("seq.agility_shortcut_wall_jump", delay = 20)
                soundSynth("synth.jump_up", delay = 20)
                delay(1)
                anim("seq.agility_shortcut_wall_jump2")
                delay(1)
                leap(tile(3088, 3255, 3), 17, 26, SOUTH)
                delay(1)
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.gap() {
        if (!arriveAt(tile(3094, 3255, 3))) return
        with(rooftops) {
            obstacle(Draynor, step = 5, xp = 4.0) {
                faceSquare(tile(3095, 3255, 3))
                delay(1)
                faceSquare(tile(3097, 3257, 3))
                delay(1)
                anim("seq.agility_shortcut_wall_jumpdown", delay = 15)
                soundSynth("synth.jump2", delay = 15)
                delay(1)
                hop(tile(3096, 3256, 3))
                anim("seq.agility_shortcut_wall_jumpdown2")
                delay(1)
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.crate() {
        if (!arriveAt(tile(3101, 3261, 3))) return
        with(rooftops) {
            obstacle(Draynor, step = 6, xp = 79.0) {
                faceSquare(tile(3102, 3261, 3))
                delay(1)
                // Live drops through plane 1 in two hops.
                anim("seq.agility_shortcut_wall_jumpdown", delay = 15)
                soundSynth("synth.jump2", delay = 15)
                delay(1)
                hop(tile(3102, 3261, 1))
                anim("seq.agility_shortcut_wall_jumpdown2")
                delay(1)
                resetAnim()
                delay(1)
                anim("seq.agility_shortcut_wall_jumpdown", delay = 15)
                soundSynth("synth.jump2", delay = 15)
                delay(1)
                hop(tile(3103, 3261, 0))
                anim("seq.agility_shortcut_wall_jumpdown2")
                true
            }
        }
    }
}

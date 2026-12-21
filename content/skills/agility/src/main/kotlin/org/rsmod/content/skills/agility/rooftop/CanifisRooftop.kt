package org.rsmod.content.skills.agility.rooftop

import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.skills.agility.rooftop.RooftopCourse.Canifis
import org.rsmod.game.hit.HitType
import org.rsmod.game.loc.BoundLocInfo
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Canifis Rooftop (level 40). XP and timing from one live lap (240 a lap); only gap 3 fails (wiki rate).
 */
class CanifisRooftop @Inject constructor(private val rooftops: Rooftops) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.rooftops_canifis_start_tree") { tree(it.loc) }
        onOpLoc1("loc.rooftops_canifis_jump") { firstGap(it.loc) }
        onOpLoc1("loc.rooftops_canifis_jump_2") { secondGap(it.loc) }
        onOpLoc1("loc.rooftops_canifis_jump_5") { thirdGap(it.loc) }
        onOpLoc1("loc.rooftops_canifis_jump_3") { fourthGap(it.loc) }
        onOpLoc1("loc.rooftops_canifis_polevault") { poleVault() }
        onOpLoc1("loc.rooftops_canifis_jump_4") { fifthGap(it.loc) }
        onOpLoc1("loc.rooftops_canifis_leapdown") { leapDown() }
    }

    private suspend fun ProtectedAccess.tree(loc: BoundLocInfo) {
        if (!arriveAt(TREE_STARTS)) return
        with(rooftops) {
            obstacle(Canifis, step = 0, xp = 10.0) {
                if (player.hasMovedPreviousCycle) {
                    faceLoc(loc)
                    delay(1)
                }
                val start = coords
                slide(tile(3507, 3489, 0), start, tile(start.x, start.z + 1, 0), 30, 60, NORTH)
                anim("seq.mdaughter_tree_climb_combi", delay = 60)
                soundSynth("synth.tree_climbing", delay = 60)
                delay(2)
                leap(tile(3505, 3489, 0), 60, 115, EAST)
                delay(4)
                hop(tile(3506, 3492, 2))
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.firstGap(loc: BoundLocInfo) {
        if (!arriveAt(tile(3505, 3497, 2))) return
        with(rooftops) {
            obstacle(Canifis, step = 1, xp = 8.0) {
                faceLoc(loc)
                delay(1)
                leap(tile(3505, 3498, 2), 20, 40, NORTH)
                anim("seq.ic_running", delay = 20)
                delay(1)
                jumpDown(tile(3502, 3504, 2))
                true
            }
        }
    }

    private suspend fun ProtectedAccess.secondGap(loc: BoundLocInfo) {
        if (!arriveAt(GAP_2_STARTS)) return
        with(rooftops) {
            obstacle(Canifis, step = 2, xp = 8.0) {
                faceTwice(loc, tile(3497, 3504, 2))
                jumpDown(tile(3493, 3504, 2))
                forcedWalk(tile(3492, 3504, 2), 1)
                true
            }
        }
    }

    private suspend fun ProtectedAccess.thirdGap(loc: BoundLocInfo) {
        if (!arriveAt(tile(3487, 3499, 2))) return
        with(rooftops) {
            obstacle(Canifis, step = 3, xp = 10.0) {
                val slips = fails(Canifis, GAP_FAIL_CHANCE, GAP_STOP_LEVEL)
                faceLoc(loc)
                delay(1)
                leap(tile(3481, 3499, 2), 25, 30, WEST)
                anim("seq.agility_shortcut_wall_jump", delay = 20)
                soundSynth("synth.jump_up", delay = 20)
                delay(1)
                if (slips) {
                    hop(tile(3482, 3499, 0))
                    anim("seq.viking_drop_to_knee_and_backtoready")
                    soundSynth("synth.fall_land")
                    soundSynth("synth.human_hit_3", delay = 20)
                    takeInstantHit(HitType.Typeless, random.of(GAP_FAIL_DAMAGE))
                    return@obstacle false
                }
                anim("seq.agility_shortcut_wall_jump2")
                delay(1)
                leap(tile(3479, 3499, 2), 17, 26, WEST)
                delay(1)
                hop(tile(3479, 3499, 3))
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.fourthGap(loc: BoundLocInfo) {
        if (!arriveAt(GAP_4_STARTS)) return
        with(rooftops) {
            obstacle(Canifis, step = 4, xp = 8.0) {
                faceTwice(loc, tile(3478, 3491, 3))
                jumpDown(tile(3478, 3486, 2))
                true
            }
        }
    }

    private suspend fun ProtectedAccess.poleVault() {
        if (!arriveAt(tile(3480, 3484, 2))) return
        with(rooftops) {
            obstacle(Canifis, step = 5, xp = 10.0) {
                faceSquare(tile(3480, 3483, 2))
                delay(1)
                slide(tile(3478, 3485, 2), tile(3478, 3486, 2), tile(3480, 3484, 2), 0, 30, EAST)
                anim("seq.ic_running")
                delay(1)
                slide(tile(3482, 3481, 2), tile(3478, 3485, 2), tile(3480, 3483, 2), 0, 30, EAST)
                anim("seq.rooftops_pole_vault")
                delay(1)
                for ((i, step) in VAULT_PATH.withIndex()) {
                    val last = i == VAULT_PATH.lastIndex
                    leap(step, 0, if (last) 28 else 30, EAST)
                    delay(1)
                }
                hop(tile(3489, 3476, 3))
                anim("seq.agility_shortcut_wall_jumpdown2")
                delay(1)
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.fifthGap(loc: BoundLocInfo) {
        if (!arriveAt(GAP_5_STARTS)) return
        with(rooftops) {
            obstacle(Canifis, step = 6, xp = 11.0) {
                faceTwice(loc, tile(3504, 3476, 3))
                jumpDown(tile(3510, 3476, 2))
                true
            }
        }
    }

    private suspend fun ProtectedAccess.leapDown() {
        if (!arriveAt(tile(3510, 3482, 2))) return
        with(rooftops) {
            obstacle(Canifis, step = 7, xp = 175.0) {
                faceTwice(tile(3510, 3483, 2), tile(3510, 3484, 2))
                jumpDown(tile(3510, 3485, 0))
                true
            }
        }
    }

    /** Live faces the gap, then the landing side, a tick apart before jumping. */
    private suspend fun ProtectedAccess.faceTwice(gap: CoordGrid, landing: CoordGrid) {
        faceSquare(gap)
        delay(1)
        faceSquare(landing)
        delay(1)
    }

    private suspend fun ProtectedAccess.faceTwice(gap: BoundLocInfo, landing: CoordGrid) {
        faceLoc(gap)
        delay(1)
        faceSquare(landing)
        delay(1)
    }

    private suspend fun ProtectedAccess.jumpDown(landing: CoordGrid) {
        anim("seq.agility_shortcut_wall_jumpdown", delay = 15)
        soundSynth("synth.jump2", delay = 15)
        delay(1)
        hop(landing)
        anim("seq.agility_shortcut_wall_jumpdown2")
        delay(1)
        resetAnim()
    }

    private companion object {
        /** Wiki: 88.28% success at level 40, rising linearly to no fails at 64. */
        const val GAP_FAIL_CHANCE = 0.1172
        const val GAP_STOP_LEVEL = 64
        /* Live fail hit 4; range is an estimate. */
        val GAP_FAIL_DAMAGE = 2..5

        /* Start tiles seen on live; landings are the same from each. */
        val TREE_STARTS = (3505..3508).map { CoordGrid(it, 3488, 0) }
        val GAP_2_STARTS = listOf(CoordGrid(3498, 3504, 2), CoordGrid(3497, 3505, 2))
        val GAP_4_STARTS =
            listOf(CoordGrid(3478, 3493, 3), CoordGrid(3477, 3492, 3), CoordGrid(3479, 3492, 3))
        val GAP_5_STARTS = listOf(CoordGrid(3502, 3476, 3), CoordGrid(3503, 3475, 3))

        val VAULT_PATH =
            listOf(
                CoordGrid(3483, 3480, 2),
                CoordGrid(3484, 3479, 2),
                CoordGrid(3485, 3478, 2),
                CoordGrid(3486, 3477, 2),
                CoordGrid(3487, 3476, 2),
            )
    }
}

package org.rsmod.content.skills.agility.rooftop

import dev.openrune.ServerCacheManager
import jakarta.inject.Inject
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.repo.world.WorldRepository
import org.rsmod.api.script.onApLoc1
import org.rsmod.api.script.onOpLoc1
import org.rsmod.content.skills.agility.rooftop.RooftopCourse.Varrock
import org.rsmod.game.entity.Npc
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Varrock Rooftop (level 30). XP matches live (269 a lap, above the wiki); only the handholds fail.
 */
class VarrockRooftop
@Inject
constructor(
    private val rooftops: Rooftops,
    private val npcRepo: NpcRepository,
    private val worldRepo: WorldRepository,
) : PluginScript() {
    override fun ScriptContext.startup() {
        onOpLoc1("loc.rooftops_varrock_wallclimb") { roughWall() }
        onOpLoc1("loc.rooftops_varrock_clothesline") { clothesLine() }
        onOpLoc1("loc.rooftops_varrock_leaptoruins") { gapToRuins() }
        onApLoc1("loc.rooftops_varrock_wallswing") {
            if (isWithinApRange(it.loc, WALL_SWING_AP_RANGE)) wallSwing()
        }
        onOpLoc1("loc.rooftops_varrock_wallscramble") { gapScramble() }
        onOpLoc1("loc.rooftops_varrock_leaptobalcony") { gapToBalcony() }
        onOpLoc1("loc.rooftops_varrock_leapdown") { gapDown() }
        onOpLoc1("loc.rooftops_varrock_stepuproof") { ledge() }
        onOpLoc1("loc.rooftops_varrock_finish") { edge() }
    }

    private suspend fun ProtectedAccess.roughWall() {
        if (!arriveAt(tile(3221, 3414, 0))) return
        with(rooftops) {
            obstacle(Varrock, step = 0, xp = 13.0) {
                faceSquare(tile(3218, 3414, 0))
                delay(1)
                anim("seq.human_reachforladder", delay = 15)
                delay(2)
                hop(tile(3220, 3414, 3))
                anim("seq.agility_shortcut_wall_jump2")
                soundSynth("synth.jump_up")
                delay(1)
                leap(tile(3219, 3414, 3), 17, 26, WEST)
                delay(1)
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.clothesLine() {
        if (!arriveAt(tile(3214, 3414, 3))) return
        with(rooftops) {
            obstacle(Varrock, step = 1, xp = 23.0) {
                faceSquare(tile(3213, 3414, 3))
                delay(1)
                leap(tile(3212, 3414, 3), 15, 30, WEST)
                anim("seq.human_spot_jump")
                soundSynth("synth.jump")
                delay(1)
                leap(tile(3210, 3414, 3), 30, 45, WEST)
                anim("seq.human_spot_jump", delay = 15)
                soundSynth("synth.jump", delay = 15)
                delay(1)
                squawk()
                delay(1)
                leap(tile(3208, 3414, 3), 15, 30, WEST)
                anim("seq.human_spot_jump")
                soundSynth("synth.jump")
                delay(2)
                true
            }
        }
    }

    /** Live spawns an invisible npc on the pigeon for 2 ticks to squawk as the player jumps it. */
    private fun squawk() {
        val bird = Npc("npc.desert_treasure_invisible_npc", PIGEON)
        npcRepo.add(bird, SQUAWK_TICKS)
        bird.say("Squawk!")
        worldRepo.soundArea(PIGEON, "synth.quack")
    }

    private suspend fun ProtectedAccess.gapToRuins() {
        if (!arriveAt(listOf(tile(3201, 3416, 3), tile(3201, 3417, 3)))) return
        with(rooftops) {
            obstacle(Varrock, step = 2, xp = 19.0) {
                faceSquare(tile(3200, 3416, 3))
                delay(1)
                faceSquare(tile(3196, 3416, 3))
                delay(1)
                anim("seq.agility_shortcut_wall_jumpdown", delay = 15)
                soundSynth("synth.jump2", delay = 15)
                delay(1)
                hop(tile(3197, 3416, 1))
                anim("seq.agility_shortcut_wall_jumpdown2")
                delay(1)
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.wallSwing() {
        if (!arriveAt(tile(3194, 3416, 1))) return
        with(rooftops) {
            obstacle(Varrock, step = 3, xp = 28.0) {
                val slips = fails(Varrock, WALL_SWING_FAIL_CHANCE, Varrock.level + FAIL_FADE_LEVELS)
                leap(tile(3193, 3416, 1), 15, 45, WEST)
                anim("seq.ic_running", delay = 15)
                delay(1)
                leap(tile(3190, 3414, 1), 25, 30, WEST)
                anim("seq.agility_shortcut_wall_jump", delay = 20)
                soundSynth("synth.jump_up", delay = 20)
                delay(1)
                // Five handholds south, one every 2 ticks. Live fails always came on the 4th.
                for (hold in 1..HANDHOLDS) {
                    leap(tile(3190, 3414 - hold, 1), 34, 52, WEST)
                    val seq =
                        when {
                            slips && hold == FAIL_HANDHOLD ->
                                "seq.agilityarena_handholds_middlefallreverse"
                            hold == HANDHOLDS -> "seq.agilityarena_handholds_lastreverse"
                            else -> "seq.agilityarena_handholds_middlereverse"
                        }
                    anim(seq)
                    soundSynth("synth.handholds_loop", delay = 35)
                    delay(if (hold == HANDHOLDS) 1 else 2)
                    if (slips && hold == FAIL_HANDHOLD) {
                        fall(tile(3190, 3410, 0), 2..5)
                        return@obstacle false
                    }
                }
                // Sidestep bas goes out with the intro anim, or the client shows a stand frame.
                player.bas = ServerCacheManager.getBas(SIDESTEP_BAS)
                player.rebuildAppearance()
                var balancing = false
                try {
                    anim("seq.human_into_sidestepl")
                    delay(1)
                    soundSynth("synth.balancing_ledge", loops = 2)
                    soundSynth("synth.balancing_ledge", loops = 2, delay = 30)
                    balancing = true
                    balance(SIDESTEP_BAS, listOf(tile(3190, 3407, 1)))
                } finally {
                    if (!balancing) {
                        player.bas = null
                        player.rebuildAppearance()
                    }
                }
                leap(tile(3192, 3406, 1), 5, 30, EAST)
                anim("seq.human_spot_jump")
                soundSynth("synth.jump_up")
                delay(1)
                hop(tile(3192, 3406, 3))
                resetAnim()
                delay(1)
                true
            }
        }
    }

    private suspend fun ProtectedAccess.gapScramble() {
        val starts = (3192..3198).map { tile(it, 3402, 3) }
        if (!arriveAt(starts)) return
        val x = coords.x
        with(rooftops) {
            obstacle(Varrock, step = 4, xp = 10.0) {
                faceSquare(tile(x, 3401, 3))
                delay(1)
                leap(tile(x, 3399, 3), 25, 30, SOUTH)
                anim("seq.agility_shortcut_wall_jump", delay = 20)
                soundSynth("synth.jump_up", delay = 20)
                delay(1)
                anim("seq.agility_shortcut_wall_jump2")
                delay(1)
                leap(tile(x, 3398, 3), 17, 26, SOUTH)
                delay(1)
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.gapToBalcony() {
        val starts = (3396..3401).map { tile(3208, it, 3) }
        if (!arriveAt(starts)) return
        with(rooftops) {
            obstacle(Varrock, step = 5, xp = 25.0) {
                faceSquare(tile(3209, coords.z, 3))
                delay(1)
                faceSquare(tile(3215, 3399, 3))
                anim("seq.ic_running")
                delay(1)
                leap(tile(3215, 3399, 3), 20, 50, EAST)
                anim("seq.seaslug_ken_leap", delay = 15)
                soundSynth("synth.jump", delay = 15)
                delay(2)
                leap(tile(3217, 3399, 3), 5, 10, EAST)
                anim("seq.agility_shortcut_wall_jump")
                soundSynth("synth.jump_up")
                delay(1)
                leap(tile(3218, 3399, 3), 18, 27, EAST)
                anim("seq.agility_shortcut_wall_jump2")
                delay(1)
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.gapDown() {
        if (!arriveAt(tile(3232, 3402, 3))) return
        with(rooftops) {
            obstacle(Varrock, step = 6, xp = 4.0) {
                faceSquare(tile(3233, 3402, 3))
                delay(1)
                faceSquare(tile(3237, 3404, 3))
                delay(1)
                anim("seq.agility_shortcut_wall_jumpdown", delay = 15)
                soundSynth("synth.jump2", delay = 15)
                delay(1)
                hop(tile(3236, 3403, 3))
                anim("seq.agility_shortcut_wall_jumpdown2")
                delay(1)
                resetAnim()
                true
            }
        }
    }

    private suspend fun ProtectedAccess.ledge() {
        val starts = (3236..3240).map { tile(it, 3408, 3) }
        if (!arriveAt(starts)) return
        val x = coords.x
        with(rooftops) {
            obstacle(Varrock, step = 7, xp = 4.0) {
                faceSquare(tile(x, 3409, 3))
                delay(1)
                leap(tile(x, 3410, 3), 8, 50, NORTH)
                anim("seq.human_jump_hurdle")
                soundSynth("synth.hurdle")
                delay(2)
                true
            }
        }
    }

    private suspend fun ProtectedAccess.edge() {
        val starts = (3236..3240).map { tile(it, 3415, 3) }
        if (!arriveAt(starts)) return
        val x = coords.x
        with(rooftops) {
            obstacle(Varrock, step = 8, xp = 143.0) {
                faceSquare(tile(x, 3416, 3))
                delay(1)
                leap(tile(x, 3416, 3), 15, 30, NORTH)
                anim("seq.human_spot_jump")
                soundSynth("synth.jump")
                delay(1)
                anim("seq.agility_shortcut_wall_jumpdown")
                soundSynth("synth.jump2", delay = 15)
                delay(1)
                hop(tile(x, 3417, 0))
                anim("seq.agility_shortcut_wall_jumpdown2")
                true
            }
        }
    }

    private companion object {
        const val HANDHOLDS = 5
        const val FAIL_HANDHOLD = 4
        /** Fail chance at level 30, fading to 0 by level 70 (estimate from 5 fails in 30 laps). */
        const val WALL_SWING_FAIL_CHANCE = 0.18
        /** The wall can't be touched from the roof; live starts it from (3194, 3416), 3 tiles off. */
        const val WALL_SWING_AP_RANGE = 3
        const val SQUAWK_TICKS = 2
        val PIGEON = CoordGrid(3211, 3414, 3)
    }
}

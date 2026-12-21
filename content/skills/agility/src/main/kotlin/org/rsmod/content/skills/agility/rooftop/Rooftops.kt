package org.rsmod.content.skills.agility.rooftop

import jakarta.inject.Inject
import jakarta.inject.Singleton
import kotlin.math.min
import org.rsmod.api.config.Constants
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.output.UpdateRun
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.vars.intVarp
import org.rsmod.api.repo.obj.ObjRepository
import org.rsmod.api.stats.xpmod.XpModifiers
import org.rsmod.content.interfaces.collectionlog.CollectionLog
import org.rsmod.game.entity.Player
import org.rsmod.game.hit.HitType
import org.rsmod.map.CoordGrid

/** Where fails stop when the wiki gives no level: this many levels over the course (estimate). */
internal const val FAIL_FADE_LEVELS = 40

private var Player.rooftopProgress by intVarp("varp.agility_rooftop_progress")
private var Player.draynorLaps by intVarp("varp.agility_laps_draynor")
private var Player.alKharidLaps by intVarp("varp.agility_laps_alkharid")
private var Player.varrockLaps by intVarp("varp.agility_laps_varrock")
private var Player.canifisLaps by intVarp("varp.agility_laps_canifis")
private var Player.faladorLaps by intVarp("varp.agility_laps_falador")
private var Player.seersLaps by intVarp("varp.agility_laps_seers")

/**
 * Shared obstacle logic: level check, XP, run energy, lap count and marks of grace.
 */
@Singleton
class Rooftops
@Inject
constructor(private val xpMods: XpModifiers, private val objRepo: ObjRepository) {
    /**
     * Runs one obstacle; [cross] returns `false` on a fail. Returns whether it was crossed.
     */
    suspend fun ProtectedAccess.obstacle(
        course: RooftopCourse,
        step: Int,
        xp: Double,
        cross: suspend ProtectedAccess.() -> Boolean,
    ): Boolean {
        if (stat("stat.agility") < course.level) {
            val text = "You need an Agility level of ${course.level} to use this course."
            mes(text, ChatType.Mesbox)
            objbox("obj.agility_climb", LEVEL_BOX_ZOOM, text)
            return false
        }
        if (!cross()) {
            player.rooftopProgress = 0
            return false
        }
        statAdvance("stat.agility", xp * xpMods.get(player, "stat.agility"))
        restoreRunEnergy()
        advance(course, step)
        return true
    }

    /**
     * Rolls a fail: [baseChance] at the course level, falling linearly to 0 at [stopLevel] (wiki).
     */
    fun ProtectedAccess.fails(course: RooftopCourse, baseChance: Double, stopLevel: Int): Boolean {
        val level = stat("stat.agility")
        if (level >= stopLevel) {
            return false
        }
        val chance = baseChance * (stopLevel - level) / (stopLevel - course.level).toDouble()
        return random.of(10_000) < (chance * 10_000).toInt()
    }

    /**
     * Fail: drop to [landing] and take a hit rolled from [damage], with no XP and no message.
     */
    fun ProtectedAccess.fall(landing: CoordGrid, damage: IntRange) {
        hop(landing)
        resetAnim()
        soundSynth("synth.fall_land")
        soundSynth("synth.human_hit_4", delay = 20)
        takeInstantHit(HitType.Typeless, random.of(damage))
    }

    private fun ProtectedAccess.restoreRunEnergy() {
        val gain = random.of(RUN_RESTORE_MIN, RUN_RESTORE_MAX)
        player.runEnergy = min(Constants.run_max_energy, player.runEnergy + gain)
        UpdateRun.energy(player, player.runEnergy)
    }

    private fun ProtectedAccess.advance(course: RooftopCourse, step: Int) {
        val base = course.id * PROGRESS_STRIDE
        val inOrder = step == 0 || player.rooftopProgress == base + step
        val last = step == course.obstacles - 1
        when {
            last && inOrder -> {
                player.rooftopProgress = 0
                finishLap(course)
            }
            last -> player.rooftopProgress = 0
            step == 0 -> player.rooftopProgress = base + 1
            inOrder -> player.rooftopProgress = base + step + 1
            else -> player.rooftopProgress = 0
        }
    }

    private fun ProtectedAccess.finishLap(course: RooftopCourse) {
        // Live rolls the mark first: the collection log message comes before the lap count.
        rollMark(course)
        val laps = addLap(course)
        mes("Your ${course.displayName} lap count is: <col=ff0000>$laps</col>.")
    }

    private fun ProtectedAccess.rollMark(course: RooftopCourse) {
        val overLevelled =
            course.markPenalty && statBase("stat.agility") >= course.level + MARK_PENALTY_LEVELS
        val rate = if (overLevelled) course.markRate * MARK_PENALTY_FACTOR else course.markRate
        if (random.of(rate) != 0) {
            return
        }
        val tile = course.markTiles[random.of(course.markTiles.size)]
        // Private to the player for its whole life, gone after 1000 ticks (live).
        objRepo.add("obj.grace", tile, MARK_DURATION, player, reveal = MARK_DURATION + 1)
        CollectionLog.grant(player, "obj.grace", 1)
    }

    private fun ProtectedAccess.addLap(course: RooftopCourse): Int =
        when (course) {
            RooftopCourse.Draynor -> (player.draynorLaps + 1).also { player.draynorLaps = it }
            RooftopCourse.AlKharid -> (player.alKharidLaps + 1).also { player.alKharidLaps = it }
            RooftopCourse.Varrock -> (player.varrockLaps + 1).also { player.varrockLaps = it }
            RooftopCourse.Canifis -> (player.canifisLaps + 1).also { player.canifisLaps = it }
            RooftopCourse.Falador -> (player.faladorLaps + 1).also { player.faladorLaps = it }
            RooftopCourse.Seers -> (player.seersLaps + 1).also { player.seersLaps = it }
        }

    private companion object {
        const val PROGRESS_STRIDE = 100
        const val LEVEL_BOX_ZOOM = 400
        const val RUN_RESTORE_MIN = 100
        const val RUN_RESTORE_MAX = 200
        const val MARK_DURATION = 1000
        const val MARK_PENALTY_LEVELS = 20
        const val MARK_PENALTY_FACTOR = 5
    }
}


package org.rsmod.content.skills.fishing.scripts

import jakarta.inject.Inject
import org.rsmod.api.npc.events.AiTimerEvents
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.api.script.onEvent
import org.rsmod.api.table.fishing.FishingSpotTileRow
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext
import org.rsmod.routefinder.collision.CollisionFlagMap

class FishingSpotMovement
@Inject
constructor(
    private val npcRepo: NpcRepository,
    private val collision: CollisionFlagMap,
    private val random: GameRandom,
) : PluginScript() {
    private val tilesBySpot: Map<Int, List<CoordGrid>> by lazy {
        FishingSpotTileRow.all().groupBy({ it.spot.id }, { it.coords })
    }

    override fun ScriptContext.startup() {
        for (spot in tilesBySpot.keys) {
            onEvent<NpcStateEvents.Spawn>(spot) { scheduleMove(npc) }
            onEvent<AiTimerEvents.Type>(spot) { move(npc) }
        }
    }

    private fun scheduleMove(npc: Npc) {
        npc.aiTimer(random.of(MOVE_MIN_TICKS, MOVE_MAX_TICKS))
    }

    private fun move(npc: Npc) {
        val tiles = tilesBySpot[npc.id].orEmpty()
        val free = tiles.filter { tile -> npcRepo.findAll(tile).none { it.id == npc.id } }
        if (free.isNotEmpty()) {
            val dest = random.pick(free)
            npc.teleport(collision, dest)
            npc.spawnCoords = dest
        }
        scheduleMove(npc)
    }

    private companion object {
        const val MOVE_MIN_TICKS = 250
        const val MOVE_MAX_TICKS = 530
    }
}

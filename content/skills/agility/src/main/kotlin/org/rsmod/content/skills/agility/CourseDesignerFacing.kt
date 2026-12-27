package org.rsmod.content.skills.agility

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.script.onEvent
import org.rsmod.game.entity.npc.NpcStateEvents
import org.rsmod.game.map.Direction
import org.rsmod.map.CoordGrid
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/** Live faces the designer towards the last gap; the cache only gives him north. */
class CourseDesignerFacing : PluginScript() {
    override fun ScriptContext.startup() {
        val designer = "npc.rooftops_bigredjapan".asRSCM(RSCMType.NPC)
        onEvent<NpcStateEvents.Create> {
            if (npc.type.id == designer) {
                FACINGS[npc.spawnCoords]?.let { npc.respawnDir = it }
            }
        }
    }

    private companion object {
        val FACINGS =
            mapOf(
                CoordGrid(3302, 3192, 3) to Direction.West,
                CoordGrid(3511, 3480, 2) to Direction.NorthWest,
            )
    }
}

package org.rsmod.content.generic.locs.water

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.types.ItemServerType
import org.rsmod.api.config.constants
import org.rsmod.api.enums.NamedEnums.water_container_fills
import org.rsmod.api.player.events.interact.LocUDefaultEvents
import org.rsmod.api.player.output.ChatType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onOpContentLocU
import org.rsmod.api.script.onOpHeld4
import org.rsmod.api.script.onOpLocU
import org.rsmod.api.script.onPlayerQueueWithArgs
import org.rsmod.game.inv.Inventory
import org.rsmod.game.inv.isType
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

class WaterSourceScript : PluginScript() {
    private var wateringCans = emptySet<Int>()
    private val emptyBucket = checkNotNull(ServerCacheManager.getItem("obj.bucket_empty"))

    override fun ScriptContext.startup() {
        wateringCans = water_container_fills.filterValuesNotNull()
            .filter { (_, value) -> value.internalName == "obj.watering_can_8" }.map { it.key.id }.toSet() +
            "obj.zeah_wateringcan".asRSCM()
        onOpHeld4("obj.zeah_wateringcan") {
            mes("Your can has ${vars["varbit.zeah_wateringcan_charges"]} charges remaining.")
        }
        onOpHeld4("obj.bucket_water") { emptyWaterBucket(it.inventory, it.slot) }
        onOpContentLocU("content.water_source") { fill(it) { true } }
        // UNVERIFIED: other pumps follow Falador's source-free message (live capture).
        onOpContentLocU("content.water_source_pump") { fill(it, sourceSuffix = "") { true } }
        onOpContentLocU("content.water_source_tap") {
            fill(it) { key -> key.internalName != "obj.fishbowl_empty" }
        }
        onOpContentLocU("content.water_source_well") { fillWell(it) }
        onPlayerQueueWithArgs<FillTask>(FILL_QUEUE) { continueFill(it.args) }
        // UNVERIFIED: message type (wiki description)
        water_container_fills.filterValuesNotNull().keys.forEach { key ->
            onOpLocU("loc.civitas_bird_bath", key) {
                mes("There really isn't enough water in here to do that.")
            }
        }
    }

    private fun ProtectedAccess.emptyWaterBucket(inventory: Inventory, slot: Int) {
        if (!inventory[slot].isType("obj.bucket_water")) {
            return
        }
        if (invReplaceSlot(inventory, slot, 1, emptyBucket).failure) {
            return
        }
        spam("You empty the contents of the bucket on the floor.")
        player.afterInventoryUpdates { soundSynth("synth.fishboss_empty_bucket") }
    }

    private fun ProtectedAccess.fill(
        event: LocUDefaultEvents.OpContent,
        sourceSuffix: String = " from the ${event.type.name.lowercase()}",
        sound: String = TAP_SOUND,
        accepts: (ItemServerType) -> Boolean,
    ) {
        val filled = water_container_fills[event.objType]
        if (filled == null && event.objType.id !in wateringCans || !accepts(event.objType)) {
            // UNVERIFIED: unsupported containers get the engine default (guess)
            mes(constants.dm_default, ChatType.Engine)
            return
        }
        if (event.objType.id !in wateringCans) {
            fillContainers(FillTask(sourceSuffix, sound, event.objType.id), CONTAINER_FIRST_DELAY)
            return
        }
        if (!fillContainer(event.invSlot, filled, event.objType, sourceSuffix, sound)) return
        weakQueue(FILL_QUEUE, CAN_DELAY, FillTask(sourceSuffix, sound))
    }

    private fun ProtectedAccess.continueFill(task: FillTask) {
        if (task.container == null) {
            continueCans(task)
        } else {
            fillContainers(task, CONTAINER_NEXT_DELAY)
        }
    }

    private fun ProtectedAccess.fillContainers(task: FillTask, nextDelay: Int) {
        val containerId = checkNotNull(task.container)
        val slot = inv.indexOfFirst { it?.id == containerId }
        if (slot < 0) return
        val container = checkNotNull(ServerCacheManager.getItem(containerId))
        val filled = water_container_fills[container] ?: return
        if (!fillContainer(slot, filled, container, task.sourceSuffix, task.sound)) return
        if (inv.any { it?.id == containerId }) {
            weakQueue(FILL_QUEUE, nextDelay, task)
        }
    }

    private fun ProtectedAccess.continueCans(task: FillTask) {
        val slot = inv.indexOfFirst {
            it != null && it.id in wateringCans &&
                WateringCans.needsRefill(player, checkNotNull(ServerCacheManager.getItem(it.id)).internalName)
        }
        if (slot < 0) return
        val container = checkNotNull(ServerCacheManager.getItem(checkNotNull(inv[slot]).id))
        val filled = water_container_fills[container]
        if (fillContainer(slot, filled, container, task.sourceSuffix, task.sound)) {
            weakQueue(FILL_QUEUE, CAN_DELAY, task)
        }
    }

    private fun ProtectedAccess.fillContainer(
        slot: Int,
        filled: ItemServerType?,
        container: ItemServerType,
        sourceSuffix: String,
        sound: String,
    ): Boolean {
        val wateringCan = container.id in wateringCans
        if (wateringCan) {
            if (!WateringCans.refill(player, container.internalName, slot)) return false
        } else {
            // UNVERIFIED: other ordinary sources follow well/pump slot selection (guess).
            if (invReplace(inv, slot, 1, checkNotNull(filled)).failure) return false
        }
        anim(if (wateringCan) "seq.human_pickuptable" else "seq.human_pickuptable_walkmerge")
        // UNVERIFIED: tap/washbasin/geyser/barrel messages reuse this template
        // (wiki description).
        mes(
            "You fill the ${containerNoun(container)}$sourceSuffix.",
            ChatType.Spam,
        )
        soundSynth(sound)
        return true
    }

    private fun ProtectedAccess.fillWell(event: LocUDefaultEvents.OpContent) {
        val key = event.objType.internalName
        when {
            key == "obj.bucket_empty" || key == "obj.cup_empty" ->
                fill(event, sourceSuffix = " from the well", sound = WELL_SOUND) { true }
            event.objType.id in wateringCans -> {
                // UNVERIFIED: well can continuation follows other sources (live capture).
                fill(event) { true }
            }
            water_container_fills[event.objType] != null -> {
                val comma = if (key == "obj.jug_empty" || key == "obj.vial_empty") "," else ""
                mes(
                    "If I drop my ${containerNoun(event.objType)} down there$comma " +
                        "I don't think I'm likely to get it back."
                )
            }
            else -> mes(constants.dm_default, ChatType.Engine)
        }
    }

    private fun containerNoun(type: ItemServerType): String =
        type.name.removePrefix("Empty ").substringBefore('(').trim().lowercase()

    private data class FillTask(
        val sourceSuffix: String,
        val sound: String,
        val container: Int? = null,
    )

    private companion object {
        const val FILL_QUEUE = "queue.water_source_fill"
        const val TAP_SOUND = "synth.tap_fill"
        const val WELL_SOUND = "synth.well_fill"
        const val CAN_DELAY = 4
        const val CONTAINER_FIRST_DELAY = 1
        const val CONTAINER_NEXT_DELAY = 2
    }
}

package org.rsmod.content.skills.agility

import dev.openrune.types.enums.enum
import dev.openrune.types.hunt.HuntVis
import jakarta.inject.Inject
import org.rsmod.api.hunt.NpcSearch
import org.rsmod.api.random.GameRandom
import org.rsmod.api.repo.npc.NpcRepository
import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.map.CoordGrid

class NpcShouts
@Inject
constructor(
    private val search: NpcSearch,
    private val random: GameRandom,
    private val npcRepo: NpcRepository,
) {
    internal fun say(near: CoordGrid, npc: String, lines: Int, within: Int) {
        val speaker = search.find(near, npc, within, HuntVis.Off) ?: return
        speaker.say(random.pick(lines(lines)))
    }

    internal fun wave(player: Player, npc: String, within: Int) {
        val designer = search.find(player.coords, npc, within, HuntVis.Off) ?: return
        designer.faceSquare(player.coords)
        designer.anim(WAVE)
    }

    internal fun spawnSay(at: CoordGrid, npc: String, lines: Int, ticks: Int) {
        val speaker = Npc(npc, at)
        npcRepo.add(speaker, ticks)
        speaker.say(random.pick(lines(lines)))
    }

    internal fun lines(enum: Int): List<String> =
        enum<Int, String>(enum).backing.values.filterNotNull()

    private companion object {
        const val WAVE = "seq.emote_wave"
    }
}

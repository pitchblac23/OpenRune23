package org.rsmod.content.other.login

import org.rsmod.api.invtx.invAdd
import org.rsmod.api.player.vars.boolVarBit
import org.rsmod.api.script.onPlayerInit
import org.rsmod.game.entity.Player
import org.rsmod.plugin.scripts.PluginScript
import org.rsmod.plugin.scripts.ScriptContext

/**
 * Oakspire has no Tutorial Island, so a brand-new account gets the kit Tutorial Island hands out:
 * the post-tutorial inventory plus 25 coins in the bank.
 *
 * `new_player_account` is only set on an account's first ever login (no save yet), so the kit can
 * never be handed out twice.
 */
class StarterKitScript : PluginScript() {
    private val Player.newAccount: Boolean by boolVarBit("varbit.new_player_account")

    override fun ScriptContext.startup() {
        onPlayerInit { player.giveStarterKit() }
    }

    private fun Player.giveStarterKit() {
        if (!newAccount || inv.isNotEmpty()) {
            return
        }
        for ((obj, count) in INVENTORY) {
            invAdd(inv, obj, count)
        }
        val bank = invMap.getOrPut("inv.bank")
        for ((obj, count) in BANK) {
            invAdd(bank, obj, count)
        }
    }

    private companion object {
        /** In the same order as the inventory after Tutorial Island. */
        val INVENTORY =
            listOf(
                "obj.bronze_axe" to 1,
                "obj.tinderbox" to 1,
                "obj.net" to 1,
                "obj.shrimp" to 1,
                "obj.bucket_empty" to 1,
                "obj.pot_empty" to 1,
                "obj.bread" to 1,
                "obj.bronze_pickaxe" to 1,
                "obj.bronze_dagger" to 1,
                "obj.bronze_sword" to 1,
                "obj.wooden_shield" to 1,
                "obj.shortbow" to 1,
                "obj.bronze_arrow" to 25,
                "obj.airrune" to 25,
                "obj.mindrune" to 15,
                "obj.waterrune" to 6,
                "obj.earthrune" to 4,
                "obj.bodyrune" to 2,
            )

        val BANK = listOf("obj.coins" to 25)
    }
}

package org.rsmod.content.interfaces.omnishop

import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.script.onEvent
import org.rsmod.events.KeyedEvent
import org.rsmod.plugin.scripts.ScriptContext

/**
 * A buy of [requested] from a stock whose transaction multiplier is 0, which hands over no obj
 * (the Agility Arena Store's Agility experience). The script registered for the stock's obj calls
 * [pay], which takes the price of as many as the player can afford up to its argument and returns
 * how many it took, and grants that many.
 */
public class OmnishopVirtualPurchase(
    public val access: ProtectedAccess,
    obj: Int,
    public val requested: Int,
    private val payment: (Int) -> Int,
) : KeyedEvent {
    override val id: Long = obj.toLong()

    public fun pay(quantity: Int): Int = payment(quantity)
}

public fun ScriptContext.onOmnishopVirtualPurchase(
    obj: String,
    action: OmnishopVirtualPurchase.() -> Unit,
): Unit = onEvent(obj.asRSCM(RSCMType.OBJ), action)

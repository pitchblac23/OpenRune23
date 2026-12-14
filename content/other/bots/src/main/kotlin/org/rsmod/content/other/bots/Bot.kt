package org.rsmod.content.other.bots

import org.rsmod.game.entity.Npc
import org.rsmod.game.entity.Player
import org.rsmod.game.loc.LocInfo
import org.rsmod.map.CoordGrid

enum class BotActivity(val skill: String? = null, val workXp: Int = 0) {
    WOODCUTTING("stat.woodcutting", 25),
    MINING("stat.mining", 35),
    FISHING("stat.fishing", 30),
    SMITHING("stat.smithing", 40),
    QUESTING,
    WANDERING,
    IDLING,
}

enum class BotPhase {
    RESTING,
    WALKING,
    WORKING,
}

class Bot(
    val player: Player,
    val activity: BotActivity,
    val home: CoordGrid,
    val radius: Int,
    val spot: CoordGrid,
    val bank: CoordGrid?,
    val runs: Boolean,
    val hotspot: Int,
    val style: String,
) {
    var phase: BotPhase = BotPhase.RESTING
    var phaseTicks: Int = 0
    var nextAnimCycle: Int = 0
    var nextRollCycle: Int = 0
    /** Highest level any tree or rock in this bot's area needs (0 = none). */
    var areaLevel: Int = 0
    var workAnim: String? = null
    var targetLoc: LocInfo? = null
    var targetNpc: Npc? = null
    var workTarget: CoordGrid = CoordGrid.NULL
    var claim: CoordGrid? = null
    var tripsSinceBank: Int = 0
    var onErrand: Boolean = false
    internal var levelUpReply: BotLevelUpReply? = null
    internal var chatReply: BotChatReply? = null
    internal var chatCooldownUntil: Int = 0
    internal var pastime: BotPastime? = null
    internal var pastimeAnim: String? = null
    internal var actionsLeft: Int = 0
    internal var lastShop: Npc? = null
    internal var teleportLanding: CoordGrid? = null
    internal var bankBooth: LocInfo? = null
    internal var standBooth: LocInfo? = null
}

internal data class BotLevelUpReply(val source: Bot, val cycle: Int)

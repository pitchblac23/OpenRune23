package org.rsmod.content.other.bots

import org.rsmod.map.CoordGrid

/**
 * What an idle bot does with its time instead of only standing around.
 *
 * Bank-standing pastimes repeat a real skilling animation for an "inventory", pause as if banking,
 * then go again. Animation names are the same ones the skills themselves play.
 */
internal enum class BotPastime(
    val anims: List<String> = emptyList(),
    val actionTicks: IntRange = 3..3,
    val spotanim: String? = null,
    val spotanimHeight: Int = 0,
    val chat: List<String> = emptyList(),
    /** Relative odds of a bank-standing bot picking this; 0 means it is not a bank pastime. */
    val bankWeight: Int = 0,
) {
    LOITER,
    HIGH_ALCH(
        anims = listOf("seq.human_casthighlvlalchemy"),
        actionTicks = 5..5,
        spotanim = "spotanim.highlvlalchemy_casting",
        spotanimHeight = 92,
        chat =
            listOf(
                "alching for magic xp",
                "anyone selling nats?",
                "so many alchs",
                "high alch is so slow",
                "click click click",
            ),
        bankWeight = 1,
    ),
    FLETCHING(
        anims = listOf("seq.human_cutting_knife", "seq.stringing_yew_shortbow"),
        actionTicks = 2..3,
        chat =
            listOf("fletching longbows", "stringing bows", "fletching is so afk", "bow strings anyone?"),
        bankWeight = 2,
    ),
    HERBLORE(
        anims = listOf("seq.human_herbing_vial", "seq.human_herbing_grind"),
        actionTicks = 2..2,
        chat =
            listOf("making pots", "herblore is so expensive", "anyone selling herbs?", "need more vials"),
        bankWeight = 2,
    ),
    CRAFTING(
        anims =
            listOf(
                "seq.human_sapphirecutting",
                "seq.human_emeraldcutting",
                "seq.human_rubycutting",
                "seq.human_diamondcutting",
                "seq.human_glassblowing",
                "seq.human_leather_crafting",
            ),
        actionTicks = 2..3,
        chat =
            listOf(
                "cutting gems",
                "crafting is decent money",
                "making d'hide bodies",
                "glassblowing ftw",
            ),
        bankWeight = 2,
    ),
    BURYING(
        anims = listOf("seq.human_pickupfloor"),
        actionTicks = 2..2,
        chat =
            listOf("burying bones", "prayer is so expensive", "bones to peaches when", "big bones only"),
        bankWeight = 1,
    ),
    SHOP_RUN(chat = listOf("buying stuff", "anyone selling cheap?", "shop prices lol", "restocking")),
    TELEPORT(
        chat = listOf("tele spamming for magic", "so many teles", "magic xp is slow", "teleporting lol")
    );

    val bankStanding: Boolean
        get() = bankWeight > 0

    companion object {
        const val TELEPORT_START = "seq.human_castteleport"
        const val TELEPORT_END = "seq.human_castteleport_reverse"
        const val TELEPORT_SPOTANIM = "spotanim.teleport_casting"
        const val TELEPORT_SPOTANIM_HEIGHT = 92

        val TELEPORT_LANDINGS =
            listOf(
                CoordGrid(3213, 3425, 0), // Varrock
                CoordGrid(3222, 3218, 0), // Lumbridge
                CoordGrid(2965, 3379, 0), // Falador
                CoordGrid(2757, 3477, 0), // Camelot
                CoordGrid(2662, 3305, 0), // Ardougne
            )

        /** Each pastime appears bankWeight times, so a uniform pick follows the weights. */
        val BANK_STANDING: List<BotPastime> =
            entries.flatMap { pastime -> List(pastime.bankWeight) { pastime } }
    }
}

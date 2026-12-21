package org.rsmod.content.skills.agility.rooftop

import org.rsmod.map.CoordGrid

/**
 * Rooftop courses. [markRate] is 1 in N laps (estimated from live), cut to 20% at 20+ levels over
 * unless [markPenalty] is off (Canifis is exempt on live).
 */
enum class RooftopCourse(
    val id: Int,
    val displayName: String,
    val level: Int,
    val obstacles: Int,
    val markRate: Int,
    val markTiles: List<CoordGrid>,
    val markPenalty: Boolean = true,
) {
    Draynor(
        id = 1,
        displayName = "Draynor Village Rooftop",
        level = 1,
        obstacles = 7,
        markRate = 5,
        markTiles =
            listOf(
                CoordGrid(3098, 3281, 3),
                CoordGrid(3089, 3274, 3),
                CoordGrid(3094, 3266, 3),
                CoordGrid(3100, 3257, 3),
                CoordGrid(3097, 3259, 3),
            ),
    ),
    AlKharid(
        id = 2,
        displayName = "Al Kharid Rooftop",
        level = 20,
        obstacles = 8,
        markRate = 5,
        markTiles =
            listOf(
                CoordGrid(3277, 3186, 3),
                CoordGrid(3266, 3163, 3),
                CoordGrid(3287, 3170, 3),
                CoordGrid(3315, 3161, 1),
                CoordGrid(3304, 3188, 3),
            ),
    ),
    Varrock(
        id = 3,
        displayName = "Varrock Rooftop",
        level = 30,
        obstacles = 9,
        markRate = 4,
        markTiles =
            listOf(
                CoordGrid(3195, 3416, 1),
                CoordGrid(3191, 3394, 3),
                CoordGrid(3186, 3395, 3),
                CoordGrid(3220, 3402, 3),
                CoordGrid(3238, 3408, 3),
            ),
    ),
    Canifis(
        id = 4,
        displayName = "Canifis Rooftop",
        level = 40,
        obstacles = 8,
        markRate = 4,
        markTiles =
            listOf(
                CoordGrid(3506, 3495, 2),
                CoordGrid(3501, 3505, 2),
                CoordGrid(3490, 3501, 2),
                CoordGrid(3478, 3496, 3),
                CoordGrid(3478, 3484, 2),
            ),
        markPenalty = false,
    ),
    Falador(
        id = 5,
        displayName = "Falador Rooftop",
        level = 50,
        obstacles = 13,
        markRate = 4,
        markTiles =
            listOf(
                CoordGrid(3045, 3345, 3),
                CoordGrid(3049, 3357, 3),
                CoordGrid(3019, 3345, 3),
                CoordGrid(3015, 3333, 3),
            ),
    ),
    Seers(
        id = 6,
        displayName = "Seers' Village Rooftop",
        level = 60,
        obstacles = 6,
        markRate = 6,
        markTiles =
            listOf(
                CoordGrid(2706, 3493, 2),
                CoordGrid(2709, 3493, 2),
                CoordGrid(2712, 3481, 2),
                CoordGrid(2698, 3465, 2),
            ),
    ),
}

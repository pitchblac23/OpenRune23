package org.rsmod.content.skills.agility.rooftop

import dev.openrune.ServerCacheManager
import org.rsmod.api.player.hook.TeleportType
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.forcedWalk
import org.rsmod.game.entity.util.EntityExactMove
import org.rsmod.map.CoordGrid

/* Facing angles used by exactmove (live values). */
internal const val SOUTH = 0
internal const val WEST = 512
internal const val NORTH = 1024
internal const val EAST = 1536

internal const val TIGHTROPE_BAS = "bas.agility_tightrope"
internal const val SIDESTEP_BAS = "bas.agility_sidestep"

internal fun tile(x: Int, z: Int, level: Int): CoordGrid = CoordGrid(x, z, level)

/** An exactmove from where the player stands to [to], like every leap and swing on live. */
internal fun ProtectedAccess.leap(to: CoordGrid, delay1: Int, delay2: Int, angle: Int) {
    exactMove(coords, to, delay1, delay2, angle, TeleportType.Exempt)
}

/** Lands the player on [land] but draws the exactmove [from] -> [to]; live does this on Canifis. */
internal fun ProtectedAccess.slide(
    land: CoordGrid,
    from: CoordGrid,
    to: CoordGrid,
    delay1: Int,
    delay2: Int,
    angle: Int,
) {
    hop(land)
    player.pendingExactMove =
        EntityExactMove(
            deltaX1 = from.x - land.x,
            deltaZ1 = from.z - land.z,
            deltaX2 = to.x - land.x,
            deltaZ2 = to.z - land.z,
            clientDelay1 = delay1,
            clientDelay2 = delay2,
            direction = angle,
        )
}

/** An instant move, used on live for climbing up or dropping down a level. */
internal fun ProtectedAccess.hop(to: CoordGrid) {
    telejump(to, TeleportType.Exempt)
}

/**
 * Walks the player onto a start tile if needed. No arriveDelay: op scripts already run a tick late.
 */
internal suspend fun ProtectedAccess.arriveAt(start: CoordGrid): Boolean = arriveAt(listOf(start))

internal suspend fun ProtectedAccess.arriveAt(
    starts: List<CoordGrid>,
    maxDistance: Int = 3,
): Boolean {
    if (coords in starts) {
        return true
    }
    val target = starts.filter { it.level == coords.level }.minByOrNull { it.chebyshevDistance(coords) }
    if (target == null || target.chebyshevDistance(coords) > maxDistance) {
        return false
    }
    playerWalkWithMinDelay(target)
    // Bounded so an unreachable tile can never hold the script (and the player) forever.
    var ticks = 0
    while (coords != target && !player.routeDestination.isEmpty() && ticks++ < maxDistance * 3 + 3) {
        delay(1)
    }
    return coords == target
}

/**
 * Walks [path] one tile a tick, ignoring collision, with [bas] as the walk animation.
 */
internal suspend fun ProtectedAccess.balance(bas: String, path: List<CoordGrid>) {
    var tiles = 0
    var from = coords
    for (next in path) {
        tiles += from.chebyshevDistance(next)
        from = next
    }
    withBas(bas) { forcedWalk(path, tiles) }
}

internal suspend fun ProtectedAccess.withBas(bas: String, block: suspend () -> Unit) {
    player.bas = ServerCacheManager.getBas(bas)
    player.rebuildAppearance()
    try {
        block()
    } finally {
        player.bas = null
        player.rebuildAppearance()
    }
}

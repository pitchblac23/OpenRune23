package org.rsmod.content.skills.fletching

import dev.openrune.ServerCacheManager
import dev.openrune.rscm.RSCM.asRSCM
import dev.openrune.rscm.RSCMType
import java.nio.file.Files
import java.nio.file.Path
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode
import org.junit.jupiter.api.parallel.ResourceLock
import org.rsmod.annotations.InternalApi
import org.rsmod.api.inv.storage.PlayerItemStorage
import org.rsmod.api.invtx.InvTransactionsScript
import org.rsmod.api.player.protect.ProtectedAccess
import org.rsmod.api.player.protect.ProtectedAccessContextFactory
import org.rsmod.api.table.Tuple2
import org.rsmod.content.skills.Material
import org.rsmod.coroutine.GameCoroutine
import org.rsmod.events.EventBus
import org.rsmod.game.cheat.CheatCommandMap
import org.rsmod.game.client.Client
import org.rsmod.game.entity.Player
import org.rsmod.game.inv.InvObj
import org.rsmod.game.inv.InvVirtualStorageHolder
import org.rsmod.game.inv.Inventory
import org.rsmod.game.queue.EngineQueueCache
import org.rsmod.plugin.scripts.ScriptContext

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerCacheManager")
class FletchingTransactionTest {
    @Test
    fun `cutting logs in a full inventory converts them exactly once`() {
        val f = Fixture()
        f.fill(except = listOf(KNIFE, LOGS))
        val before = f.snapshot()
        assertTrue(f.fletch(shafts()))
        assertEquals(before.without(LOGS, 1).with(SHAFT, SHAFTS_PER_LOG), f.snapshot())
        assertEquals(1, f.count(KNIFE))
        assertEquals(SHAFT_XP, f.xp())
    }

    @Test
    fun `repeated cuts convert once each and stop without logs`() {
        val f = Fixture()
        f.give(KNIFE)
        f.give(LOGS, 3)
        repeat(3) { assertTrue(f.fletch(shafts())) }
        assertEquals(0, f.count(LOGS))
        assertEquals(3 * SHAFTS_PER_LOG, f.count(SHAFT))
        assertEquals(3 * SHAFT_XP, f.xp())
        val after = f.snapshot()
        assertFalse(f.fletch(shafts()))
        assertEquals(after, f.snapshot())
        assertEquals(3 * SHAFT_XP, f.xp())
    }

    @Test
    fun `knife removed after validation keeps the logs and gives no XP`() {
        val f = Fixture()
        f.give(KNIFE)
        f.give(LOGS)
        f.remove(KNIFE)
        val before = f.snapshot()
        assertFalse(f.fletch(shafts()))
        assertEquals(before, f.snapshot())
        assertEquals(0, f.xp())
    }

    @Test
    fun `fletching level below the requirement keeps the logs and gives no XP`() {
        val f = Fixture()
        f.give(KNIFE)
        f.give(LOGS)
        f.player.statMap.setBaseLevel(FLETCHING, (REQUIRED_LEVEL - 1).toByte())
        val before = f.snapshot()
        assertFalse(f.fletch(shafts(level = REQUIRED_LEVEL)))
        assertEquals(before, f.snapshot())
        assertEquals(0, f.xp())
    }

    @Test
    fun `no room for the output keeps both inputs and gives no XP`() {
        val f = Fixture()
        f.fill(except = emptyList())
        f.put(0, SHAFT, 30)
        f.put(1, FEATHER, 30)
        val before = f.snapshot()
        assertFalse(f.fletch(headless()))
        assertEquals(before, f.snapshot())
        assertEquals(0, f.xp())
    }

    @Test
    fun `output stack that would overflow keeps the logs and gives no XP`() {
        val f = Fixture()
        f.put(0, KNIFE, 1)
        f.put(1, LOGS, 1)
        f.put(2, SHAFT, Int.MAX_VALUE - 5)
        val before = f.snapshot()
        assertFalse(f.fletch(shafts()))
        assertEquals(before, f.snapshot())
        assertEquals(0, f.xp())
    }

    private fun shafts(level: Int = 1) =
        FletchingRecipe(
            inputs = listOf(Material(LOGS)),
            output = Material(SHAFT).obj,
            outputAmount = SHAFTS_PER_LOG,
            statReq = listOf(Tuple2(fletchingStat(), level)),
            xp = SHAFT_XP / 10.0,
            ticks = 2,
            category = "Cut",
            tool = KNIFE,
        )

    private fun headless() =
        FletchingRecipe(
            inputs = listOf(Material(SHAFT, 15), Material(FEATHER, 15)),
            output = Material(HEADLESS).obj,
            outputAmount = 15,
            statReq = listOf(Tuple2(fletchingStat(), 1)),
            xp = 15.0,
            ticks = 2,
            category = "Make",
        )

    private fun fletchingStat() =
        checkNotNull(ServerCacheManager.getStats(FLETCHING.asRSCM(RSCMType.STAT)))

    @OptIn(InternalApi::class)
    private class Fixture {
        private val coroutine = GameCoroutine("fletching-transaction-test")
        private val context =
            ProtectedAccessContextFactory.empty().copy(getEventBus = { EventBus() })
        val player =
            Player().apply {
                client = SilentClient()
                uuid = 798L
                slotId = 1
                assignUid()
                currentMapClock = 100
                processedMapClock = 100
                inv =
                    Inventory(
                        checkNotNull(ServerCacheManager.getInventory("inv.inv".asRSCM())),
                        arrayOfNulls(28),
                    )
                worn =
                    Inventory(
                        checkNotNull(ServerCacheManager.getInventory("inv.worn".asRSCM())),
                        arrayOfNulls(14),
                    )
                statMap.setXP(FLETCHING, 13_034_431)
                statMap.setBaseLevel(FLETCHING, 99)
                statMap.setCurrentLevel(FLETCHING, 99)
            }
        private val initialXp = player.statMap.getFineXP(FLETCHING)

        fun xp(): Int = player.statMap.getFineXP(FLETCHING) - initialXp

        fun count(obj: String): Int = player.inv.count(obj)

        fun give(obj: String, count: Int = 1) {
            repeat(count) { put(player.inv.indices.first { player.inv[it] == null }, obj, 1) }
        }

        fun put(slot: Int, obj: String, count: Int) {
            player.inv[slot] = InvObj(obj, count)
        }

        fun remove(obj: String) {
            player.inv[player.inv.indices.first { player.inv[it]?.id == obj.asRSCM() }] = null
        }

        fun fill(except: List<String>) {
            for (slot in player.inv.indices) player.inv[slot] = InvObj(SPADE)
            except.forEachIndexed { slot, obj -> player.inv[slot] = InvObj(obj) }
        }

        fun snapshot(): Map<Int, Long> =
            player.inv.indices
                .mapNotNull { player.inv[it] }
                .groupBy { it.id }
                .mapValues { (_, objs) -> objs.sumOf { it.count.toLong() } }

        fun fletch(recipe: FletchingRecipe): Boolean = exec { fletchOnce(recipe) }

        private fun exec(action: suspend ProtectedAccess.() -> Boolean): Boolean {
            var result: Result<Boolean>? = null
            player.activeCoroutine = coroutine
            val access = ProtectedAccess(player, coroutine, context)
            val body: suspend () -> Boolean = { access.action() }
            body.startCoroutine(
                object : Continuation<Boolean> {
                    override val context = EmptyCoroutineContext

                    override fun resumeWith(result2: Result<Boolean>) {
                        result = result2
                    }
                }
            )
            return checkNotNull(result) { "Fletching action suspended" }.getOrThrow()
        }
    }

    private class SilentClient : Client<Any, Any> {
        override fun write(message: Any) {}

        override fun close() {}

        override fun read(player: Player) {}

        override fun flush() {}

        override fun flushHighPriority() {}

        override fun unregister(service: Any, player: Player) {}
    }

    companion object {
        private const val FLETCHING = "stat.fletching"
        private const val KNIFE = "obj.knife"
        private const val SPADE = "obj.spade"
        private const val LOGS = "obj.logs"
        private const val SHAFT = "obj.arrow_shaft"
        private const val FEATHER = "obj.feather"
        private const val HEADLESS = "obj.headless_arrow"
        private const val SHAFTS_PER_LOG = 15
        private const val SHAFT_XP = 50
        private const val REQUIRED_LEVEL = 10
        private val restored = mutableListOf<() -> Unit>()

        private fun Map<Int, Long>.without(obj: String, count: Long): Map<Int, Long> {
            val id = obj.asRSCM()
            val left = getValue(id) - count
            return if (left == 0L) this - id else this + (id to left)
        }

        private fun Map<Int, Long>.with(obj: String, count: Int): Map<Int, Long> {
            val id = obj.asRSCM()
            return this + (id to (getOrDefault(id, 0L) + count))
        }

        @OptIn(InternalApi::class)
        @JvmStatic
        @BeforeAll
        fun cache() {
            val root =
                generateSequence(Path.of("").toAbsolutePath()) { it.parent }
                    .first { Files.isRegularFile(it.resolve("game.yml")) }
            val revision =
                Files.readAllLines(root.resolve("game.yml"))
                    .first { it.startsWith("revision:") }
                    .substringAfter(':')
                    .trim()
                    .substringBefore('.')
                    .toInt()
            ServerCacheManager.init(revision).close()
            for ((owner, name) in
                listOf(
                    "org.rsmod.api.invtx.InvTransactionsScriptKt" to "cachedInventoryTransactions",
                    "org.rsmod.api.invtx.VirtualInvTransactionsKt" to "cachedPlayerItemStorage",
                )) {
                val field =
                    Class.forName(owner).getDeclaredField(name).apply { isAccessible = true }
                val old = field.get(null)
                restored += { field.set(null, old) }
            }
            val oldStorage = InvVirtualStorageHolder.instance
            restored += { InvVirtualStorageHolder.instance = oldStorage }
            with(InvTransactionsScript(PlayerItemStorage(emptySet()))) {
                ScriptContext(EventBus(), CheatCommandMap(), EngineQueueCache()).startup()
            }
        }

        @JvmStatic
        @AfterAll
        fun restore() {
            restored.asReversed().forEach { it() }
            restored.clear()
        }
    }
}

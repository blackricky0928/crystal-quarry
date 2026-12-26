package tw.crystalquarry.data

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import tw.crystalquarry.core.*
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class GameStoreTest {
    private fun directory(): Context = ApplicationProvider.getApplicationContext<Context>()
        .getDir("store-${System.nanoTime()}", Context.MODE_PRIVATE).let { dir ->
            object : android.content.ContextWrapper(ApplicationProvider.getApplicationContext()) {
                override fun getFilesDir(): File = dir
            }
        }
    @Test fun migratesOnlyOnceAndRetainsLegacyBytes() {
        val context = directory()
        val old = SaveData(GameRules.newGame(Difficulty.HARD, 98), mapOf(Difficulty.HARD to 12345))
        val legacy = File(context.filesDir, "quarry-v1.bin")
        val bytes = SaveCodec.encode(old)
        legacy.writeBytes(bytes)
        val store = GameStore(context)
        assertEquals(old, store.load().data)
        assertArrayEquals(bytes, legacy.readBytes())
        val new = old.copy(campaign = Campaign.levels.first().start())
        store.save(new)
        assertEquals(new, GameStore(context).load().data)
    }
    @Test fun damagedV2BlocksWritesUntilPreservedReset() {
        val context = directory()
        val file = File(context.filesDir, "quarry-v2.bin")
        val raw = "unreadable future save".toByteArray()
        file.writeBytes(raw)
        val store = GameStore(context)
        assertTrue(store.load().recovered)
        assertThrows(IllegalStateException::class.java) { store.save(SaveData()) }
        assertArrayEquals(raw, file.readBytes())
        store.preserveAndReset()
        assertEquals(SaveData(), store.load().data)
        assertArrayEquals(raw, context.filesDir.listFiles()!!.first { it.name.contains("recovery-") }.readBytes())
    }
    @Test fun existingUnreadableV2NeverReimportsOlderV1() {
        val context = directory()
        val legacy = File(context.filesDir, "quarry-v1.bin")
        val old = SaveCodec.encode(SaveData(GameRules.newGame(Difficulty.EASY, 44)))
        legacy.writeBytes(old)
        // Opening a directory as a file raises FileNotFoundException too; it is not absence.
        val newer = File(context.filesDir, "quarry-v2.bin")
        assertTrue(newer.mkdir())
        val store = GameStore(context)
        assertTrue(store.load().recovered)
        assertThrows(IllegalStateException::class.java) { store.save(SaveData()) }
        assertTrue(newer.isDirectory)
        assertArrayEquals(old, legacy.readBytes())
    }
    @Test fun interruptedAtomicWriteRestoresLastCommittedState() {
        val context = directory()
        val old = SaveData(GameRules.newGame(Difficulty.EASY, 42))
        GameStore(context).save(old)
        val atomic = android.util.AtomicFile(File(context.filesDir, "quarry-v2.bin"))
        // Simulate a process ending before finishWrite. readFully recovers the backup.
        atomic.startWrite().use { it.write(byteArrayOf(1, 2, 3)) }
        assertEquals(old, GameStore(context).load().data)
    }
}

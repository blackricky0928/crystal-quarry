package tw.crystalquarry.data

import android.content.Context
import android.util.AtomicFile
import java.io.File

interface GameStorage {
    fun load(): GameStore.Loaded
    fun save(data: SaveData)
    fun preserveAndReset()
}

class GameStore(context: Context) : GameStorage {
    private val directory = context.filesDir
    private val file = AtomicFile(File(directory, "quarry-v2.bin"))
    private val legacy = AtomicFile(File(directory, "quarry-v1.bin"))
    private var blocked = false

    data class Loaded(val data: SaveData, val recovered: Boolean = false, val needsSave: Boolean = false)

    @Synchronized
    override fun load(): Loaded {
        return try {
            Loaded(SaveCodecV2.decode(file.readFully()))
        } catch (_: java.io.FileNotFoundException) {
            if (File(directory, "quarry-v2.bin").exists() || File(directory, "quarry-v2.bin.bak").exists()) {
                blocked = true
                return Loaded(SaveData(), recovered = true)
            }
            try {
                val migrated = SaveCodec.decode(legacy.readFully())
                // A write failure is not a decoding failure: retain the readable old game
                // in memory and retry through the normal save queue, without asking for reset.
                try {
                    save(migrated)
                    Loaded(migrated)
                } catch (_: Exception) {
                    Loaded(migrated, needsSave = true)
                }
            } catch (_: java.io.FileNotFoundException) {
                val unreadable = File(directory, "quarry-v1.bin").exists() || File(directory, "quarry-v1.bin.bak").exists()
                blocked = unreadable
                Loaded(SaveData(), recovered = unreadable)
            } catch (_: Exception) {
                blocked = true
                Loaded(SaveData(), recovered = true)
            }
        } catch (_: Exception) {
            // A damaged/future-version save must never be overwritten automatically.
            blocked = true
            Loaded(SaveData(), recovered = true)
        }
    }

    @Synchronized
    override fun save(data: SaveData) {
        check(!blocked) { "Existing save requires recovery" }
        val bytes = SaveCodecV2.encode(data)
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }

    /** Preserve unreadable data before allowing a fresh offline game. */
    @Synchronized
    override fun preserveAndReset() {
        listOf("quarry-v1.bin", "quarry-v2.bin", "quarry-v2.bin.bak", "quarry-v2.bin.new").forEach { name ->
            val source = File(directory, name)
            if (source.exists()) source.copyTo(File(directory, "$name.recovery-${System.currentTimeMillis()}"))
        }
        blocked = false
        save(SaveData())
    }
}

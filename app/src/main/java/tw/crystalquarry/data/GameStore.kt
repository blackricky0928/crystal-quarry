package tw.crystalquarry.data

import android.content.Context
import android.util.AtomicFile
import java.io.File

class GameStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "quarry-v1.bin"))

    data class Loaded(val data: SaveData, val recovered: Boolean = false)

    @Synchronized
    fun load(): Loaded {
        return try {
            Loaded(SaveCodec.decode(file.readFully()))
        } catch (_: java.io.FileNotFoundException) {
            Loaded(SaveData())
        } catch (_: Exception) {
            // Keep the original for diagnosis. The next successful save replaces it atomically.
            Loaded(SaveData(), recovered = true)
        }
    }

    @Synchronized
    fun save(data: SaveData) {
        val bytes = SaveCodec.encode(data)
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }
}

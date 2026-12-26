package tw.crystalquarry.data

import tw.crystalquarry.core.Difficulty
import tw.crystalquarry.core.GameState
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.zip.CRC32

data class Preferences(val haptics: Boolean = true, val reducedMotion: Boolean = false, val arrows: Boolean = false)
data class SaveData(
    val game: GameState? = null,
    val best: Map<Difficulty, Long> = emptyMap(),
    val preferences: Preferences = Preferences(),
    val campaign: tw.crystalquarry.core.CampaignRun? = null,
    val completed: Set<Int> = emptySet()
)

/** Small versioned format. CRC detects accidental corruption; no network or account data. */
object SaveCodec {
    private const val MAGIC = 0x43515931
    private const val VERSION = 1

    fun encode(save: SaveData): ByteArray {
        val content = ByteArrayOutputStream()
        DataOutputStream(content).use { out ->
            out.writeInt(MAGIC)
            out.writeInt(VERSION)
            out.writeBoolean(save.preferences.haptics)
            out.writeBoolean(save.preferences.reducedMotion)
            out.writeBoolean(save.preferences.arrows)
            Difficulty.entries.forEach {
                out.writeBoolean(save.best.containsKey(it))
                out.writeLong(save.best[it] ?: 0L)
            }
            out.writeBoolean(save.game != null)
            save.game?.let { s ->
                out.writeUTF(s.difficulty.name)
                s.board.forEach(out::writeInt)
                out.writeLong(s.score)
                out.writeInt(s.highest)
                out.writeInt(s.untilStone)
                out.writeInt(s.stonesBroken)
                out.writeInt(s.turns)
                out.writeBoolean(s.over)
                out.writeLong(s.rngState)
            }
        }
        val payload = content.toByteArray()
        return ByteArrayOutputStream().also { result ->
            result.write(payload)
            DataOutputStream(result).writeLong(CRC32().apply { update(payload) }.value)
        }.toByteArray()
    }

    fun decode(bytes: ByteArray): SaveData {
        require(bytes.size in 43..1024) { "Invalid save length" }
        val payload = bytes.copyOf(bytes.size - 8)
        val crc = DataInputStream(ByteArrayInputStream(bytes, bytes.size - 8, 8)).readLong()
        require(CRC32().apply { update(payload) }.value == crc) { "Corrupted save" }
        return DataInputStream(ByteArrayInputStream(payload)).use { input ->
            require(input.readInt() == MAGIC && input.readInt() == VERSION) { "Unsupported save" }
            val prefs = Preferences(input.readBoolean(), input.readBoolean(), input.readBoolean())
            val best = buildMap {
                Difficulty.entries.forEach { difficulty ->
                    val present = input.readBoolean()
                    val value = input.readLong().also { require(it >= 0) }
                    if (present) put(difficulty, value)
                }
            }
            val game = if (!input.readBoolean()) null else {
                val difficulty = Difficulty.valueOf(input.readUTF())
                val board = List(25) { input.readInt().also { require(it in -2..1_000_000) } }
                val score = input.readLong().also { require(it >= 0) }
                val highest = input.readInt().also { require(it >= maxOf(1, board.max())) }
                val until = input.readInt().also { require(it in 1..difficulty.every) }
                val broken = input.readInt().also { require(it >= 0) }
                val turns = input.readInt().also { require(it >= 0) }
                val over = input.readBoolean()
                val rng = input.readLong().also { require(it in 0..0xffffffffL) }
                GameState(board, difficulty, score = score, highest = highest,
                    untilStone = until, stonesBroken = broken, turns = turns, over = over, rngState = rng)
            }
            require(input.available() == 0) { "Unexpected save data" }
            SaveData(game, best, prefs)
        }
    }
}

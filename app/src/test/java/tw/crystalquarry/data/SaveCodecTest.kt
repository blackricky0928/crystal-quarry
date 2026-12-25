package tw.crystalquarry.data

import org.junit.Assert.*
import org.junit.Test
import tw.crystalquarry.core.*

class SaveCodecTest {
    @Test fun roundTripPreservesEveryFieldAndNextTurn() {
        val original = GameRules.newGame(Difficulty.HARD, 42)
        val state = GameRules.turn(original, Direction.DOWN)?.state ?: original
        val save = SaveData(state, mapOf(Difficulty.HARD to 9999L), Preferences(false, true, true))
        val loaded = SaveCodec.decode(SaveCodec.encode(save))
        assertEquals(save, loaded)
        assertEquals(GameRules.turn(state, Direction.LEFT), GameRules.turn(loaded.game!!, Direction.LEFT))
    }

    @Test fun emptySaveAndAllDifficultyScoresRoundTrip() {
        assertEquals(SaveData(), SaveCodec.decode(SaveCodec.encode(SaveData())))
        val data = SaveData(best = Difficulty.entries.associateWith { (it.ordinal + 1) * 123L })
        assertEquals(data, SaveCodec.decode(SaveCodec.encode(data)))
        val zero = SaveData(best = mapOf(Difficulty.EASY to 0L))
        assertEquals(zero, SaveCodec.decode(SaveCodec.encode(zero)))
    }

    @Test fun rejectsCorruptionTruncationAndUnsupportedVersions() {
        val valid = SaveCodec.encode(SaveData(GameRules.newGame(Difficulty.NORMAL, 3)))
        val corrupt = valid.copyOf().also { it[20] = (it[20].toInt() xor 1).toByte() }
        listOf(corrupt, valid.copyOf(30), ByteArray(0), ByteArray(2048)).forEach { bytes ->
            assertTrue(runCatching { SaveCodec.decode(bytes) }.isFailure)
        }
        val version = valid.copyOf().apply { this[7] = 99 }
        val payload = version.copyOf(version.size - 8)
        val crc = java.util.zip.CRC32().apply { update(payload) }.value
        val crcBytes = java.nio.ByteBuffer.allocate(8).putLong(crc).array()
        crcBytes.copyInto(version, version.size - 8)
        assertTrue(runCatching { SaveCodec.decode(version) }.isFailure)
    }

    @Test fun keepsHighLevelGemsAndLongScores() {
        val state = GameState(List(25) { if (it == 0) 125 else 0 }, highest = 125, score = 8_000_000_000)
        assertEquals(state, SaveCodec.decode(SaveCodec.encode(SaveData(state))).game)
    }
}

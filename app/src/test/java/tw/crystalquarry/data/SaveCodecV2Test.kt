package tw.crystalquarry.data

import org.junit.Assert.*
import org.junit.Test
import tw.crystalquarry.core.*

class SaveCodecV2Test {
    @Test fun bothModesAndRuleSnapshotRoundTrip() {
        val level = Campaign.levels[0].copy(version = 7, stoneEvery = 17, hint = "snapshot")
        val run = requireNotNull(level.start().turn(Direction.LEFT)).first
        val data = SaveData(GameRules.newGame(Difficulty.HARD, 42), mapOf(Difficulty.EASY to 999L),
            Preferences(false, true, true), run)
        assertEquals(data, SaveCodecV2.decode(SaveCodecV2.encode(data)))
        assertEquals(data.game, SaveCodecV2.decode(SaveCodecV2.encode(data.copy(campaign = level.start()))).game)
    }
    @Test fun corruptionTruncationAndFutureVersionRejected() {
        val raw = SaveCodecV2.encode(SaveData())
        assertThrows(IllegalArgumentException::class.java) { SaveCodecV2.decode(raw.copyOf(raw.size - 1)) }
        assertThrows(IllegalArgumentException::class.java) { SaveCodecV2.decode(raw.copyOf().also { it[10] = 55 }) }
        assertThrows(IllegalArgumentException::class.java) { SaveCodecV2.decode(SaveCodec.encode(SaveData())) }
    }
    @Test fun legacyMigrationPreservesAllExistingData() {
        val old = SaveData(GameRules.newGame(Difficulty.NORMAL, 83), mapOf(Difficulty.NORMAL to 8000000000), Preferences(false, false, true))
        val migrated = SaveCodecV2.decode(SaveCodecV2.encode(SaveCodec.decode(SaveCodec.encode(old))))
        assertEquals(old, migrated)
        assertTrue(migrated.completed.isEmpty())
        assertNull(migrated.campaign)
    }
}

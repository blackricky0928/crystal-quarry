package tw.crystalquarry.core

import org.junit.Assert.*
import org.junit.Test

class CampaignTest {
    @Test fun fixedWinningPathsReplayExactly() {
        val paths = requireNotNull(javaClass.getResourceAsStream("/campaign-paths.tsv")).bufferedReader().use { it.readLines() }
        assertEquals(10, paths.size)
        for (line in paths) {
            val parts = line.split('\t')
            val level = Campaign.levels.single { it.id == parts[0].toInt() }
            var run = level.start()
            val directions = parts[1].split(',').map(Direction::valueOf)
            directions.forEach { run = requireNotNull(run.turn(it)).first }
            assertEquals(RunOutcome.WON, run.outcome)
            assertEquals(directions.size, run.state.turns)
            assertNull(run.turn(Direction.LEFT))
        }
    }

    @Test fun invalidMovesAreFreeAndWinPrecedesFailure() {
        val level = Campaign.levels.first().copy(moveLimit = 1, goal = LevelGoal(GoalKind.SCORE, 1))
        val run = level.start()
        val won = requireNotNull(run.turn(Direction.LEFT)).first
        assertEquals(0, won.remaining)
        assertEquals(RunOutcome.WON, won.outcome)
        assertEquals(RunOutcome.WON, won.copy(state = won.state.copy(over = true)).outcome)
        val blank = level.copy(initialBoard = List(25) { if (it == 0) 1 else 0 }).start()
        assertNull(blank.turn(Direction.LEFT))
        assertEquals(0, blank.state.turns)
        val lost = requireNotNull(blank.turn(Direction.RIGHT)).first
        assertEquals(RunOutcome.LOST_MOVES, lost.outcome)
        assertNull(lost.turn(Direction.LEFT))
    }

    @Test fun unlockAndFixedRetry() {
        assertTrue(Campaign.unlocked(1, emptySet()))
        assertFalse(Campaign.unlocked(3, setOf(1)))
        assertTrue(Campaign.unlocked(3, setOf(1, 2)))
        for (level in Campaign.levels) {
            assertEquals(25, level.initialBoard.size)
            if (level.goal.kind == GoalKind.LEVEL) assertTrue(level.goal.target > level.initialBoard.max())
            val a = level.start().turn(Direction.LEFT)
            val b = level.start().turn(Direction.LEFT)
            assertEquals(a, b)
        }
    }
}

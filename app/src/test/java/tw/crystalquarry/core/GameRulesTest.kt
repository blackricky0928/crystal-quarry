package tw.crystalquarry.core

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class GameRulesTest {
    private fun board4(vararg cells: Int) = cells.toList() + List(16 - cells.size) { 0 }

    @Test fun slideAndFuse() {
        val r = GameRules.slide(board4(0, 1, 0, 1), 4, Direction.LEFT)
        assertEquals(listOf(2, 0, 0, 0), r.board.take(4))
        assertEquals(20L, r.gained)
        assertEquals(listOf(0), r.fused)
    }

    @Test fun eachGemMergesOnce() {
        assertEquals(listOf(3, 3, 0, 0), GameRules.slide(board4(2, 2, 2, 2), 4, Direction.LEFT).board.take(4))
        assertEquals(listOf(0, 0, 1, 2), GameRules.slide(board4(1, 1, 1, 0), 4, Direction.RIGHT).board.take(4))
    }

    @Test fun stonesBlockAndDoNotMove() {
        assertEquals(listOf(0, -2, 1, 0), GameRules.slide(board4(0, -2, 0, 1), 4, Direction.LEFT).board.take(4))
        assertFalse(GameRules.slide(board4(1, -2, 1, 0), 4, Direction.LEFT).moved)
    }

    @Test fun stoneDamageScoreAndNoSecondSlide() {
        val hit = GameRules.slide(board4(-2, 0, 1, 1), 4, Direction.LEFT)
        assertEquals(listOf(-1, 2, 0, 0), hit.board.take(4))
        assertEquals(listOf(0), hit.cracked)
        assertEquals(35L, hit.gained)
        val broken = GameRules.slide(board4(-1, 0, 1, 1), 4, Direction.LEFT)
        assertEquals(listOf(0, 2, 0, 0), broken.board.take(4))
        assertEquals(95L, broken.gained)
        assertEquals(listOf(0), broken.broken)
        assertTrue(broken.cracked.isEmpty())
    }

    @Test fun hitsAllOrthogonalNeighbours() {
        val board = board4().toMutableList()
        board[4] = -2; board[1] = -2; board[9] = -2; board[6] = 1; board[7] = 1
        assertEquals(listOf(1, 4, 9), GameRules.slide(board, 4, Direction.LEFT).cracked.sorted())
    }

    @Test fun twoFusionsCanBreakOneStone() {
        val board = board4().toMutableList()
        board[5] = -2; board[6] = 1; board[7] = 1
        board[0] = -9; board[2] = 1; board[3] = 1
        val result = GameRules.slide(board, 4, Direction.LEFT)
        assertEquals(0, result.board[5])
        assertEquals(listOf(5), result.broken)
        assertEquals(listOf(0), result.cracked)
    }

    @Test fun emptySpaceCanStillBeDeadlocked() {
        val walled = listOf(0, -2, 1, 2, -2, 1, 2, 1, 1, 2, 1, 2, 2, 1, 2, 1)
        assertFalse(GameRules.canMove(walled, 4))
        assertTrue(GameRules.canMove(walled.toMutableList().apply { this[2] = 0 }, 4))
    }

    @Test fun spawnsOnlyInEmptyCellsAndUsesTwelvePercentThreshold() {
        val board = mutableListOf(1, -2, 1, 0)
        assertEquals(3, GameRules.spawnStone(board, 2) { .5 })
        assertEquals(-1, GameRules.spawnGem(board) { error("No random call on a full board") })
        val rare = mutableListOf(0)
        GameRules.spawnGem(rare) { .119 }
        assertEquals(2, rare[0])
        val common = mutableListOf(0)
        GameRules.spawnGem(common) { .12 }
        assertEquals(1, common[0])
    }

    @Test fun invalidMoveDoesNotAdvanceAnything() {
        val state = GameState(listOf(1, 2) + List(23) { 0 })
        assertNull(GameRules.turn(state, Direction.LEFT) { error("Invalid move must not consume RNG") })
        assertEquals(9, state.untilStone)
        assertEquals(0, state.turns)
        assertEquals(0L, state.score)
    }

    @Test fun stoneTimingAndDurabilityForAllDifficulties() {
        Difficulty.entries.forEach { difficulty ->
            var state = GameRules.newGame(difficulty, 11)
            var firstStone = -1
            for (i in 0 until 200) {
                val result = GameRules.turn(state, Direction.entries[i % 4]) ?: continue
                state = result.state
                if (result.stone >= 0) { firstStone = result.stone; break }
            }
            assertEquals(difficulty.every, state.turns)
            assertTrue(firstStone >= 0)
            assertEquals(-difficulty.hits, state.board[firstStone])
            assertEquals(difficulty.every, state.untilStone)
        }
    }

    @Test fun gemSpawnsBeforeStoneAndFullBoardResetsCountdown() {
        val state = GameState(listOf(5, 0, 3, 4), Difficulty.EASY, size = 2, highest = 5, untilStone = 1)
        val result = GameRules.turn(state, Direction.RIGHT) { .5 }!!
        assertEquals(0, result.spawned)
        assertEquals(-1, result.stone)
        assertEquals(12, result.state.untilStone)
        assertTrue(result.state.over)
        assertNull(GameRules.turn(result.state, Direction.LEFT))
    }

    @Test fun stateIsImmutableAndRngReplayable() {
        val state = GameRules.newGame(Difficulty.NORMAL, 123)
        val original = state.board.toList()
        val dir = Direction.entries.first { GameRules.slide(state.board, 5, it).moved }
        assertEquals(GameRules.turn(state, dir), GameRules.turn(state, dir))
        assertEquals(original, state.board)
    }

    @Test fun verticalMovesAreTransposeEquivalent() {
        val random = Random(7)
        repeat(200) {
            val board = List(25) { random.nextInt(-2, 6) }
            fun transpose(b: List<Int>) = List(25) { b[(it % 5) * 5 + it / 5] }
            val up = GameRules.slide(board, 5, Direction.UP)
            val left = GameRules.slide(transpose(board), 5, Direction.LEFT)
            assertEquals(up.board, transpose(left.board))
            assertEquals(up.gained, left.gained)
        }
    }

    @Test fun randomizedSlidesConserveGemMassAndNeverMutateInput() {
        val random = Random(42)
        repeat(500) {
            val board = List(25) { random.nextInt(-2, 7) }
            val original = board.toList()
            Direction.entries.forEach { direction ->
                val result = GameRules.slide(board, 5, direction)
                fun mass(b: List<Int>) = b.filter { it > 0 }.sumOf { 1L shl it }
                assertEquals(mass(board), mass(result.board))
                assertEquals(original, board)
                assertEquals(result.fused.distinct(), result.fused)
                assertTrue(result.gained >= 0)
            }
        }
    }

    @Test fun matchesUpstreamGoldenFixtures() {
        val stream = javaClass.getResourceAsStream("/upstream-slides.tsv") ?: error("Generate upstream fixtures first")
        stream.bufferedReader().useLines { rows ->
            rows.forEachIndexed { line, row ->
                val parts = row.split('|')
                fun values(index: Int) = if (parts[index].isEmpty()) emptyList() else parts[index].split(',').map(String::toInt)
                val result = GameRules.slide(values(2), parts[0].toInt(), Direction.valueOf(parts[1].uppercase()))
                assertEquals("board at fixture $line", values(3), result.board)
                assertEquals("score at fixture $line", parts[4].toLong(), result.gained)
                assertEquals("moved at fixture $line", parts[5] == "1", result.moved)
                assertEquals(values(6), result.fused)
                assertEquals(values(7), result.cracked)
                assertEquals(values(8), result.broken)
            }
        }
    }

    @Test fun matchesUpstreamFullTurnsIncludingSpawnOrderAndGameOver() {
        val stream = javaClass.getResourceAsStream("/upstream-turns.tsv") ?: error("Generate upstream fixtures first")
        stream.bufferedReader().useLines { rows -> rows.forEachIndexed { line, row ->
            val p = row.split('|')
            val board = p[3].split(',').map(String::toInt)
            val state = GameState(board, Difficulty.valueOf(p[0].uppercase()), score = 123,
                highest = maxOf(1, board.max()), untilStone = p[2].toInt(), stonesBroken = 2)
            val result = GameRules.turn(state, Direction.valueOf(p[1].uppercase())) { .28 }
            if (p[4] == "null") assertNull("fixture $line", result) else {
                assertNotNull("fixture $line", result)
                val next = result!!.state
                assertEquals("board $line", p[4].split(',').map(String::toInt), next.board)
                assertEquals(p[5].toLong(), next.score)
                assertEquals(p[6].toInt(), next.highest)
                assertEquals(p[7].toInt(), next.untilStone)
                assertEquals(p[8].toInt(), next.stonesBroken)
                assertEquals(p[9] == "1", next.over)
                assertEquals(p[10].toInt(), result.spawned)
                assertEquals(p[11].toInt(), result.stone)
            }
        } }
    }
}

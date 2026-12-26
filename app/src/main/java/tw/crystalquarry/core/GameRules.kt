package tw.crystalquarry.core

/** Adapted from PocketArcade Gem Quarry (MIT); see THIRD_PARTY_NOTICES.md. */
enum class Direction { LEFT, RIGHT, UP, DOWN }

enum class Difficulty(val label: String, val every: Int, val hits: Int, val description: String) {
    EASY("悠遊", 12, 1, "每 12 步落石 · 一擊碎石"),
    NORMAL("探索", 9, 2, "每 9 步落石 · 兩擊碎石"),
    HARD("深掘", 6, 2, "每 6 步落石 · 兩擊碎石")
}

data class GameState(
    val board: List<Int>,
    val difficulty: Difficulty = Difficulty.NORMAL,
    val size: Int = 5,
    val score: Long = 0,
    val highest: Int = 1,
    val untilStone: Int = difficulty.every,
    val stonesBroken: Int = 0,
    val turns: Int = 0,
    val over: Boolean = false,
    val rngState: Long = 1
)

data class GemMove(val from: Int, val to: Int, val level: Int)
data class SlideResult(
    val board: List<Int>, val moved: Boolean, val gained: Long,
    val moves: List<GemMove>, val fused: List<Int>,
    val cracked: List<Int>, val broken: List<Int>
)
data class TurnResult(val state: GameState, val slide: SlideResult, val spawned: Int, val stone: Int)

/** Replayable, non-cryptographic game RNG; its state is part of the save. */
class GameRandom(var state: Long) {
    fun next(): Double {
        state = (state * 1664525L + 1013904223L) and 0xffffffffL
        return state.toDouble() / 4294967296.0
    }
}

object GameRules {
    fun newGame(difficulty: Difficulty, seed: Long = System.nanoTime()): GameState {
        val rng = GameRandom(seed and 0xffffffffL)
        val board = MutableList(25) { 0 }
        spawnGem(board, rng::next)
        spawnGem(board, rng::next)
        return GameState(board.toList(), difficulty, highest = board.max(), rngState = rng.state)
    }

    fun neighbours(index: Int, size: Int): List<Int> = buildList {
        if (index % size > 0) add(index - 1)
        if (index % size < size - 1) add(index + 1)
        if (index >= size) add(index - size)
        if (index + size < size * size) add(index + size)
    }

    fun slide(board: List<Int>, size: Int, direction: Direction): SlideResult {
        require(size in 2..5 && board.size == size * size)
        val next = MutableList(board.size) { 0 }
        val moves = mutableListOf<GemMove>()
        val fused = mutableListOf<Int>()
        var moved = false
        var gained = 0L
        for (a in 0 until size) {
            val line = (0 until size).map { b ->
                when (direction) {
                    Direction.LEFT -> a * size + b
                    Direction.RIGHT -> a * size + size - 1 - b
                    Direction.UP -> b * size + a
                    Direction.DOWN -> (size - 1 - b) * size + a
                }
            }
            var target = 0
            var last = 0
            for ((k, index) in line.withIndex()) {
                val value = board[index]
                if (value < 0) {
                    next[index] = value
                    target = k + 1
                    last = 0
                } else if (value > 0) {
                    if (last == value) {
                        val dest = line[target - 1]
                        next[dest] = value + 1
                        gained += (value + 1).toLong() * 10
                        fused.add(dest)
                        moves.add(GemMove(index, dest, value))
                        moved = true
                        last = 0
                    } else {
                        val dest = line[target]
                        next[dest] = value
                        moves.add(GemMove(index, dest, value))
                        if (dest != index) moved = true
                        last = value
                        target++
                    }
                }
            }
        }
        val cracked = linkedSetOf<Int>()
        val broken = mutableListOf<Int>()
        for (cell in fused) for (n in neighbours(cell, size)) {
            if (next[n] >= 0) continue
            next[n]++
            gained += 15
            if (next[n] == 0) {
                gained += 60
                broken.add(n)
                cracked.remove(n)
            } else cracked.add(n)
        }
        return SlideResult(next.toList(), moved, gained, moves, fused, cracked.toList(), broken)
    }

    fun canMove(board: List<Int>, size: Int = 5): Boolean =
        Direction.entries.any { slide(board, size, it).moved }

    fun spawnGem(board: MutableList<Int>, random: () -> Double): Int {
        val free = board.indices.filter { board[it] == 0 }
        if (free.isEmpty()) return -1
        val index = free[(random() * free.size).toInt()]
        board[index] = if (random() < 0.12) 2 else 1
        return index
    }

    fun spawnStone(board: MutableList<Int>, hits: Int, random: () -> Double): Int {
        val free = board.indices.filter { board[it] == 0 }
        if (free.isEmpty()) return -1
        val index = free[(random() * free.size).toInt()]
        board[index] = -hits
        return index
    }

    fun turn(state: GameState, direction: Direction,
        stoneEvery: Int = state.difficulty.every, stoneHits: Int = state.difficulty.hits,
        random: (() -> Double)? = null): TurnResult? {
        if (state.over) return null
        val result = slide(state.board, state.size, direction)
        if (!result.moved) return null
        val rng = GameRandom(state.rngState)
        val nextRandom = random ?: rng::next
        val board = result.board.toMutableList()
        val spawned = spawnGem(board, nextRandom)
        var stone = -1
        var countdown = state.untilStone - 1
        if (countdown <= 0) {
            stone = spawnStone(board, stoneHits, nextRandom)
            countdown = stoneEvery
        }
        val next = state.copy(
            board = board.toList(), score = state.score + result.gained,
            highest = maxOf(state.highest, board.max()), untilStone = countdown,
            stonesBroken = state.stonesBroken + result.broken.size,
            turns = state.turns + 1, over = !canMove(board, state.size), rngState = rng.state
        )
        return TurnResult(next, result, spawned, stone)
    }
}

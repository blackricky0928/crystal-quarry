package tw.crystalquarry.core

enum class GameMode { ENDLESS, CAMPAIGN }
enum class GoalKind { LEVEL, SCORE, STONES }
enum class RunOutcome { PLAYING, WON, LOST_MOVES, LOST_BLOCKED }

data class LevelGoal(val kind: GoalKind, val target: Long) {
    fun value(state: GameState): Long = when (kind) {
        GoalKind.LEVEL -> state.highest.toLong()
        GoalKind.SCORE -> state.score
        GoalKind.STONES -> state.stonesBroken.toLong()
    }
    val label: String get() = when (kind) {
        GoalKind.LEVEL -> "合成 ${target} 階水晶"
        GoalKind.SCORE -> "累積 ${target} 分"
        GoalKind.STONES -> "清除 ${target} 顆礦石"
    }
}

/** Full rules/initial-condition snapshot: catalog edits never mutate an existing run. */
data class LevelSpec(
    val id: Int, val version: Int, val title: String, val hint: String,
    val goal: LevelGoal, val moveLimit: Int?, val stoneEvery: Int, val stoneHits: Int,
    val initialBoard: List<Int>, val seed: Long
) {
    fun start(): CampaignRun = CampaignRun(this, GameState(initialBoard.toList(),
        highest = maxOf(1, initialBoard.max()), untilStone = stoneEvery, rngState = seed))
}

data class CampaignRun(val level: LevelSpec, val state: GameState) {
    val remaining: Int? get() = level.moveLimit?.let { maxOf(0, it - state.turns) }
    // Goal is evaluated after the entire turn, before either failure condition.
    val outcome: RunOutcome get() = when {
        level.goal.value(state) >= level.goal.target -> RunOutcome.WON
        remaining == 0 -> RunOutcome.LOST_MOVES
        state.over -> RunOutcome.LOST_BLOCKED
        else -> RunOutcome.PLAYING
    }
    fun turn(direction: Direction): Pair<CampaignRun, TurnResult>? {
        if (outcome != RunOutcome.PLAYING) return null
        val result = GameRules.turn(state, direction, stoneEvery = level.stoneEvery, stoneHits = level.stoneHits)
            ?: return null
        return copy(state = result.state) to result
    }
}

/** IDs are permanent. Change version when publishing a new board/rule set. */
object Campaign {
    private fun board(vararg rows: String): List<Int> = rows.flatMap { row -> row.split(" ").map(String::toInt) }
    private fun level(id: Int, title: String, hint: String, kind: GoalKind, target: Long,
        limit: Int?, every: Int, hits: Int, seed: Long, board: List<Int>) =
        LevelSpec(id, 1, title, hint, LevelGoal(kind, target), limit, every, hits, board, seed)

    val levels = listOf(
        level(1, "初見微光", "先把同階水晶聚在一起，再合出三階。", GoalKind.LEVEL, 3, null, 14, 1, 1001,
            board("1 1 0 0 0", "1 1 0 0 0", "0 0 0 0 0", "0 0 0 0 0", "0 0 0 0 0")),
        level(2, "聚光成河", "連續合併累積分數，先留出空間。", GoalKind.SCORE, 180, null, 12, 1, 2002,
            board("1 1 2 0 0", "0 2 1 0 0", "0 0 0 0 0", "0 0 0 0 0", "0 0 0 0 0")),
        level(3, "岩隙回聲", "在礦石旁合併，就能擊碎它。", GoalKind.STONES, 1, null, 12, 1, 3003,
            board("1 1 0 0 0", "-1 0 0 0 0", "0 0 0 0 0", "0 0 0 0 0", "0 0 0 0 0")),
        level(4, "交錯礦脈", "換個方向，讓合併位置貼近礦石。", GoalKind.STONES, 3, null, 10, 1, 4004,
            board("1 1 0 0 0", "-1 0 2 2 0", "0 0 -1 0 0", "1 1 0 0 0", "-1 0 0 0 0")),
        level(5, "凝晶之路", "開始計算有效步數；無效滑動不扣步。", GoalKind.LEVEL, 5, 36, 10, 1, 5005,
            board("2 2 1 0 0", "1 1 2 0 0", "0 0 0 0 0", "0 0 0 0 0", "0 0 0 0 0")),
        level(6, "光的重量", "合併與破石都能得分，找出高效走法。", GoalKind.SCORE, 650, 36, 9, 1, 6006,
            board("2 2 1 1 0", "-1 0 2 0 0", "1 1 0 0 0", "0 0 0 -1 0", "0 0 0 0 0")),
        level(7, "雙層岩壁", "完整礦石需要兩擊，安排連續合併。", GoalKind.STONES, 4, 30, 9, 2, 7007,
            board("1 1 0 0 0", "-2 0 2 2 0", "1 1 -2 0 0", "-1 0 1 1 0", "0 0 -1 0 0")),
        level(8, "深處星芒", "保持大水晶在同一側，留下合併空間。", GoalKind.LEVEL, 6, 44, 8, 2, 8008,
            board("3 2 1 0 0", "2 1 0 0 0", "-2 0 0 0 0", "0 0 0 0 0", "0 0 0 0 0")),
        level(9, "岩潮之間", "落石更頻繁，兼顧清石與棋盤空間。", GoalKind.STONES, 6, 32, 7, 2, 9009,
            board("1 1 2 2 0", "-2 0 -1 0 0", "1 1 2 2 0", "-2 0 -1 0 0", "1 1 -2 0 0")),
        level(10, "秘境之心", "整合合併、清石和空間管理，抵達章節終點。", GoalKind.SCORE, 1600, 46, 6, 2, 10010,
            board("2 2 1 1 0", "-2 0 3 0 0", "1 1 0 -1 0", "0 -2 2 2 0", "0 0 0 0 0"))
    )
    fun unlocked(id: Int, completed: Set<Int>): Boolean =
        levels.any { it.id == id } && (id == 1 || (1 until id).all { it in completed })
}

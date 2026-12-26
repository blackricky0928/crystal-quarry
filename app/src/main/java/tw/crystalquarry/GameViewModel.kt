package tw.crystalquarry

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tw.crystalquarry.core.*
import tw.crystalquarry.data.*

enum class Screen { HOME, LEVELS, GAME }
enum class Overlay { HELP, SETTINGS, PAUSE, RESTART, REPLACE_LEVEL, ABOUT }
data class AnimationTurn(val id: Long, val before: List<Int>, val result: TurnResult)
data class QuarryUi(
    val loading: Boolean = true, val data: SaveData = SaveData(),
    val screen: Screen = Screen.HOME, val overlay: Overlay? = null,
    val selected: Difficulty = Difficulty.NORMAL, val mode: GameMode = GameMode.ENDLESS,
    val animation: AnimationTurn? = null, val saving: Boolean = false,
    val saveError: Boolean = false, val recoveryNotice: Boolean = false,
    val durableCompleted: Set<Int> = emptySet(), val pendingLevel: Int? = null
) {
    val game: GameState? get() = if (mode == GameMode.CAMPAIGN) data.campaign?.state else data.game
    val terminal: Boolean get() = if (mode == GameMode.CAMPAIGN)
        data.campaign?.outcome != RunOutcome.PLAYING else game?.over == true
}

class GameViewModel @JvmOverloads constructor(application: Application,
    private val store: GameStorage = GameStore(application)) : AndroidViewModel(application) {
    private val _ui = MutableStateFlow(QuarryUi())
    val ui = _ui.asStateFlow()
    private val saves = Channel<Pair<Long, SaveData>>(Channel.UNLIMITED)
    private var revision = 0L
    private var animationId = 0L

    init {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { store.load() }
            _ui.value = QuarryUi(loading = false, data = loaded.data,
                selected = loaded.data.game?.difficulty ?: Difficulty.NORMAL,
                recoveryNotice = loaded.recovered, durableCompleted = loaded.data.completed)
            if (loaded.needsSave) persist()
            for ((id, data) in saves) {
                val success = withContext(Dispatchers.IO) { runCatching { store.save(data) }.isSuccess }
                _ui.update { it.copy(durableCompleted = if (success) data.completed else it.durableCompleted,
                    saving = if (id == revision) false else it.saving,
                    saveError = if (id == revision) !success else it.saveError) }
            }
        }
    }
    private fun persist() {
        revision++
        _ui.update { it.copy(saving = true, saveError = false) }
        saves.trySend(revision to _ui.value.data)
    }
    private fun canReplace(): Boolean = !_ui.value.loading && !_ui.value.recoveryNotice &&
        !(_ui.value.data.campaign?.outcome == RunOutcome.WON && (_ui.value.saving || _ui.value.saveError))
    fun retrySave() = persist()
    fun dismissRecovery() {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { store.preserveAndReset() }.isSuccess }
            _ui.update { it.copy(recoveryNotice = !ok, saveError = !ok) }
        }
    }
    fun select(difficulty: Difficulty) { _ui.update { it.copy(selected = difficulty) } }
    fun show(overlay: Overlay) { _ui.update { it.copy(overlay = overlay, animation = null) } }
    fun closeOverlay() { _ui.update { it.copy(overlay = null, pendingLevel = null) } }
    fun start() {
        if (!canReplace()) return
        if (_ui.value.mode == GameMode.CAMPAIGN && _ui.value.screen == Screen.GAME) {
            _ui.value.data.campaign?.level?.let(::beginLevel)
            return
        }
        val s = GameRules.newGame(_ui.value.selected)
        _ui.update { it.copy(data = it.data.copy(game = s), mode = GameMode.ENDLESS,
            screen = Screen.GAME, overlay = null, animation = null) }
        persist()
    }
    fun resume() {
        if (_ui.value.data.game?.over == false) _ui.update {
            it.copy(screen = Screen.GAME, overlay = null, mode = GameMode.ENDLESS,
                selected = it.data.game?.difficulty ?: it.selected)
        }
    }
    fun levels() { _ui.update { it.copy(screen = Screen.LEVELS, overlay = null, animation = null) } }
    fun resumeCampaign() {
        if (_ui.value.data.campaign != null) _ui.update {
            it.copy(screen = Screen.GAME, mode = GameMode.CAMPAIGN, overlay = null)
        }
    }
    fun chooseLevel(id: Int) {
        if (!canReplace() || !Campaign.unlocked(id, _ui.value.durableCompleted)) return
        val active = _ui.value.data.campaign
        if (active?.level?.id == id && active.outcome == RunOutcome.PLAYING) { resumeCampaign(); return }
        if (active?.outcome == RunOutcome.PLAYING) {
            _ui.update { it.copy(overlay = Overlay.REPLACE_LEVEL, pendingLevel = id) }
        } else Campaign.levels.find { it.id == id }?.let(::beginLevel)
    }
    fun confirmLevel() {
        if (!canReplace()) return
        val id = _ui.value.pendingLevel ?: return
        Campaign.levels.find { it.id == id && Campaign.unlocked(id, _ui.value.durableCompleted) }?.let(::beginLevel)
    }
    private fun beginLevel(level: LevelSpec) {
        _ui.update { it.copy(data = it.data.copy(campaign = level.start()), mode = GameMode.CAMPAIGN,
            screen = Screen.GAME, overlay = null, animation = null, pendingLevel = null) }
        persist()
    }
    fun nextLevel() {
        val s = _ui.value
        if (s.saving || s.saveError || s.data.campaign?.outcome != RunOutcome.WON) return
        val id = (s.data.campaign?.level?.id ?: return) + 1
        if (Campaign.unlocked(id, s.durableCompleted)) Campaign.levels.find { it.id == id }?.let(::beginLevel)
    }
    fun move(direction: Direction): Boolean {
        val current = _ui.value
        if (current.loading || current.screen != Screen.GAME || current.overlay != null || current.terminal ||
            current.recoveryNotice || current.saveError) return false
        val old = current.game ?: return false
        val data: SaveData
        val result: TurnResult
        if (current.mode == GameMode.CAMPAIGN) {
            val (run, turn) = current.data.campaign?.turn(direction) ?: return false
            result = turn
            data = current.data.copy(campaign = run, completed = if (run.outcome == RunOutcome.WON)
                current.data.completed + run.level.id else current.data.completed)
        } else {
            result = GameRules.turn(old, direction) ?: return false
            val best = current.data.best + (old.difficulty to maxOf(current.data.best[old.difficulty] ?: 0, result.state.score))
            data = current.data.copy(game = result.state, best = best)
        }
        animationId++
        _ui.update { it.copy(data = data, animation = if (it.data.preferences.reducedMotion) null
            else AnimationTurn(animationId, old.board, result)) }
        persist()
        return true
    }
    fun finishAnimation(id: Long) { if (_ui.value.animation?.id == id) _ui.update { it.copy(animation = null) } }
    fun setPreferences(preferences: Preferences) {
        _ui.update { it.copy(data = it.data.copy(preferences = preferences),
            animation = if (preferences.reducedMotion) null else it.animation) }
        persist()
    }
    fun pause() {
        val current = _ui.value
        if (current.screen == Screen.GAME && !current.terminal && current.overlay == null) show(Overlay.PAUSE)
    }
    fun home() { _ui.update { it.copy(screen = Screen.HOME, mode = GameMode.ENDLESS, overlay = null, animation = null) } }
    fun back() {
        if (_ui.value.overlay != null) closeOverlay()
        else if (_ui.value.screen == Screen.LEVELS || _ui.value.terminal) home()
        else pause()
    }
}

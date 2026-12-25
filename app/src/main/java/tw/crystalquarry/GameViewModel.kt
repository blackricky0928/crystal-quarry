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

enum class Screen { HOME, GAME }
enum class Overlay { HELP, SETTINGS, PAUSE, RESTART, ABOUT }
data class AnimationTurn(val id: Long, val before: List<Int>, val result: TurnResult)
data class QuarryUi(
    val loading: Boolean = true,
    val data: SaveData = SaveData(),
    val screen: Screen = Screen.HOME,
    val overlay: Overlay? = null,
    val selected: Difficulty = Difficulty.NORMAL,
    val animation: AnimationTurn? = null,
    val saving: Boolean = false,
    val saveError: Boolean = false,
    val recoveryNotice: Boolean = false
)

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val store = GameStore(application)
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
                recoveryNotice = loaded.recovered)
            for ((id, data) in saves) {
                val success = withContext(Dispatchers.IO) { runCatching { store.save(data) }.isSuccess }
                if (id == revision) _ui.update { it.copy(saving = false, saveError = !success) }
            }
        }
    }

    private fun persist() {
        revision++
        _ui.update { it.copy(saving = true, saveError = false) }
        saves.trySend(revision to _ui.value.data)
    }

    fun retrySave() = persist()
    fun dismissRecovery() { _ui.update { it.copy(recoveryNotice = false) } }
    fun select(difficulty: Difficulty) { _ui.update { it.copy(selected = difficulty) } }
    fun show(overlay: Overlay) { _ui.update { it.copy(overlay = overlay, animation = null) } }
    fun closeOverlay() { _ui.update { it.copy(overlay = null) } }

    fun start() {
        if (_ui.value.loading) return
        val s = GameRules.newGame(_ui.value.selected)
        _ui.update { it.copy(data = it.data.copy(game = s), screen = Screen.GAME, overlay = null, animation = null) }
        persist()
    }

    fun resume() {
        if (_ui.value.data.game?.over == false) _ui.update {
            it.copy(screen = Screen.GAME, overlay = null, selected = it.data.game!!.difficulty)
        }
    }

    fun move(direction: Direction): Boolean {
        val current = _ui.value
        if (current.loading || current.screen != Screen.GAME || current.overlay != null) return false
        val old = current.data.game ?: return false
        val result = GameRules.turn(old, direction) ?: return false
        val best = current.data.best + (old.difficulty to maxOf(current.data.best[old.difficulty] ?: 0, result.state.score))
        animationId++
        _ui.update { it.copy(data = it.data.copy(game = result.state, best = best),
            animation = if (it.data.preferences.reducedMotion) null else AnimationTurn(animationId, old.board, result)) }
        persist()
        return true
    }

    fun finishAnimation(id: Long) {
        if (_ui.value.animation?.id == id) _ui.update { it.copy(animation = null) }
    }

    fun setPreferences(preferences: Preferences) {
        _ui.update { it.copy(data = it.data.copy(preferences = preferences),
            animation = if (preferences.reducedMotion) null else it.animation) }
        persist()
    }

    fun pause() {
        val current = _ui.value
        if (current.screen == Screen.GAME && current.data.game?.over == false && current.overlay == null)
            show(Overlay.PAUSE)
    }

    fun home() { _ui.update { it.copy(screen = Screen.HOME, overlay = null, animation = null) } }
    fun back() {
        if (_ui.value.overlay != null) closeOverlay()
        else if (_ui.value.data.game?.over == true) home()
        else pause()
    }
}

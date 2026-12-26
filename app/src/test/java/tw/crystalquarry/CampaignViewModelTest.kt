package tw.crystalquarry

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import tw.crystalquarry.core.*
import tw.crystalquarry.data.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@LooperMode(LooperMode.Mode.PAUSED)
class CampaignViewModelTest {
    private class Storage : GameStorage {
        var data = SaveData(game = GameRules.newGame(Difficulty.HARD, 85))
        @Volatile var fail = false
        @Volatile var gate: CountDownLatch? = null
        override fun load() = GameStore.Loaded(data)
        override fun save(data: SaveData) {
            check(gate?.await(10, TimeUnit.SECONDS) != false)
            check(!fail)
            this.data = data
        }
        override fun preserveAndReset() { data = SaveData() }
    }
    private fun await(condition: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15)
        while (!condition() && System.nanoTime() < deadline) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(10) }
        assertTrue("Timed out", condition())
    }
    @Test fun winMustCommitBeforeNextLevelAndModesStayIndependent() {
        val storage = Storage()
        val old = storage.data.game
        val vm = GameViewModel(ApplicationProvider.getApplicationContext<Application>(), storage)
        await { !vm.ui.value.loading }
        vm.chooseLevel(1)
        await { !vm.ui.value.saving }
        storage.gate = CountDownLatch(1)
        assertTrue(vm.move(Direction.LEFT))
        assertTrue(vm.move(Direction.UP))
        assertEquals(RunOutcome.WON, vm.ui.value.data.campaign?.outcome)
        assertFalse(vm.move(Direction.RIGHT))
        assertTrue(vm.ui.value.durableCompleted.isEmpty())
        vm.nextLevel()
        assertEquals(1, vm.ui.value.data.campaign?.level?.id)
        storage.fail = true
        storage.gate?.countDown()
        await { vm.ui.value.saveError }
        vm.home(); vm.chooseLevel(2)
        assertEquals(1, vm.ui.value.data.campaign?.level?.id)
        storage.fail = false; storage.gate = null
        vm.retrySave()
        await { !vm.ui.value.saving && !vm.ui.value.saveError }
        assertEquals(setOf(1), vm.ui.value.durableCompleted)
        vm.resumeCampaign(); vm.nextLevel()
        await { !vm.ui.value.saving }
        assertEquals(2, vm.ui.value.data.campaign?.level?.id)
        vm.home(); vm.resume()
        assertEquals(old, vm.ui.value.game)
        assertEquals(2, vm.ui.value.data.campaign?.level?.id)
    }
}

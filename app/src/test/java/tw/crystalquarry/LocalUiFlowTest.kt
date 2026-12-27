package tw.crystalquarry

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import tw.crystalquarry.data.SaveCodecV2
import java.io.File

/** Local Android simulation: verifies UI logic; does not replace physical-device checks. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class LocalUiFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun screenshot(name: String) {
        val directory = File(requireNotNull(System.getProperty("quarry.artifacts")))
        directory.mkdirs()
        // Draw the real Android view tree. PixelCopy waits for a hardware frame,
        // which is unavailable in this JVM simulation.
        compose.runOnIdle {
            val decor = compose.activity.window.decorView
            val image = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
            decor.draw(Canvas(image))
            File(directory, name).outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            image.recycle()
        }
    }

    @Test fun startPlayPauseResumeAndRestoreLocalData() {
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("start").fetchSemanticsNodes().isNotEmpty() }
        screenshot("home.png")
        compose.onNodeWithText("設定").performClick()
        if (runCatching { compose.onNodeWithContentDescription("顯示方向按鈕").assertIsOff() }.isSuccess)
            compose.onNodeWithContentDescription("顯示方向按鈕").performClick()
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithTag("start").performScrollTo().performClick()
        if (compose.onAllNodesWithTag("confirm-restart").fetchSemanticsNodes().isNotEmpty())
            compose.onNodeWithTag("confirm-restart").performClick()
        compose.onNodeWithTag("board").assertIsDisplayed()
        compose.onNodeWithTag("board").performTouchInput { swipeLeft() }
        compose.onNodeWithTag("board").performTouchInput { swipeDown() }
        // Buttons test input dispatch without relying on the simulator's touch driver.
        for (description in listOf("向左滑動", "向下滑動", "向右滑動", "向上滑動")) {
            compose.onNodeWithContentDescription(description).performScrollTo().performClick()
        }
        compose.waitForIdle()
        val file = File(compose.activity.filesDir, "quarry-v2.bin")
        compose.waitUntil(10_000) {
            runCatching { SaveCodecV2.decode(file.readBytes()).game!!.turns >= 2 }.getOrDefault(false)
        }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("探索已保存在此裝置").fetchSemanticsNodes().isNotEmpty()
        }
        val saved = SaveCodecV2.decode(file.readBytes())
        assertEquals(25, saved.game!!.board.size)
        assertTrue(saved.preferences.arrows)
        compose.onNodeWithTag("board").performScrollTo()
        screenshot("game.png")
        compose.onNodeWithTag("pause").performScrollTo().performClick()
        compose.onNodeWithText("稍作停留").assertIsDisplayed()
        compose.onNodeWithText("返回首頁").performScrollTo().performClick()
        compose.onNodeWithTag("resume").performScrollTo().performClick()
        assertEquals(saved.game, SaveCodecV2.decode(file.readBytes()).game)
        compose.onNodeWithTag("board").assertIsDisplayed()
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        if (compose.onAllNodesWithText("繼續探索").fetchSemanticsNodes().isNotEmpty())
            compose.onNodeWithText("繼續探索").performClick()
        compose.onNodeWithTag("board").assertIsDisplayed()
        assertEquals(saved.game, SaveCodecV2.decode(file.readBytes()).game)
    }

    @Test
    @Config(qualifiers = "w360dp-h568dp-xxhdpi")
    fun campaignGoalUnlockReplaceAndFixedRetry() {
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("campaign").fetchSemanticsNodes().isNotEmpty() }
        val file = File(compose.activity.filesDir, "quarry-v2.bin")
        compose.onNodeWithTag("campaign").performScrollTo().performClick()
        compose.onNodeWithTag("level-2").assertIsNotEnabled()
        compose.onNodeWithTag("level-1").performScrollTo().performClick()
        compose.onNodeWithText("初見微光 · 合成 3 階水晶").assertExists()
        // M8's 640 dp display leaves about 568 dp after system bars. All five
        // rows must be visible before scrolling; clipped semantics lose height.
        val board = compose.onNodeWithTag("board").fetchSemanticsNode().boundsInRoot
        assertEquals("Campaign board clipped on short screen", board.width, board.height, 1f)
        screenshot("campaign-goal.png")
        compose.onNodeWithTag("board").performScrollTo().performTouchInput { swipeUp() }
        compose.onNodeWithTag("board").performScrollTo().performTouchInput { swipeRight() }
        compose.waitUntil(15_000) { compose.onAllNodesWithTag("next-level").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(setOf(1), SaveCodecV2.decode(file.readBytes()).completed)
        compose.onNodeWithTag("next-level").performClick()
        compose.onNodeWithTag("pause").performScrollTo().performClick()
        compose.onNodeWithText("返回首頁").performScrollTo().performClick()
        compose.onNodeWithTag("campaign").performScrollTo().performClick()
        compose.onNodeWithTag("level-1").performScrollTo().performClick()
        compose.onNodeWithText("確認切換關卡").performClick()
        compose.onNodeWithTag("board").performScrollTo().performTouchInput { swipeLeft() }
        compose.onNodeWithTag("pause").performScrollTo().performClick()
        compose.onNodeWithText("重新開始").performScrollTo().performClick()
        compose.onNodeWithTag("confirm-restart").performClick()
        compose.waitUntil(10_000) {
            runCatching { SaveCodecV2.decode(file.readBytes()).campaign?.state?.turns == 0 }.getOrDefault(false)
        }
        val saved = SaveCodecV2.decode(file.readBytes())
        assertEquals(tw.crystalquarry.core.Campaign.levels.first().start(), saved.campaign)
        assertEquals(setOf(1), saved.completed)
    }

    @Test
    @Config(qualifiers = "w320dp-h600dp-hdpi")
    fun narrowScreenCanStartAndReachPause() {
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("start").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("start").performScrollTo().assertIsDisplayed().performClick()
        if (compose.onAllNodesWithTag("confirm-restart").fetchSemanticsNodes().isNotEmpty())
            compose.onNodeWithTag("confirm-restart").performClick()
        compose.onNodeWithTag("board").performScrollTo().assertIsDisplayed()
        screenshot("game-small.png")
        compose.onNodeWithTag("pause").performScrollTo().performClick()
        compose.onNodeWithText("繼續探索").assertIsDisplayed().performClick()
        compose.onNodeWithTag("board").assertIsDisplayed()
    }
}

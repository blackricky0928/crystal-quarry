package tw.crystalquarry

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import tw.crystalquarry.data.SaveCodecV2
import java.io.File

class OfflineFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun offlineGameSettingsPauseAndSavedBoard() {
        compose.waitUntil(15_000) { compose.onAllNodesWithTag("start").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("設定").performClick()
        if (runCatching { compose.onNodeWithContentDescription("顯示方向按鈕").assertIsOff() }.isSuccess)
            compose.onNodeWithContentDescription("顯示方向按鈕").performClick()
        compose.onNodeWithText("完成").performClick()
        compose.onNodeWithTag("start").performScrollTo().performClick()
        if (compose.onAllNodesWithTag("confirm-restart").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag("confirm-restart").performClick()
        }
        compose.onNodeWithTag("board").assertIsDisplayed()
        compose.onNodeWithTag("board").performTouchInput { swipeLeft() }
        compose.onNodeWithTag("board").performTouchInput { swipeDown() }
        compose.onNodeWithTag("board").performTouchInput { swipeRight() }
        val file = File(compose.activity.filesDir, "quarry-v2.bin")
        compose.waitUntil(10_000) {
            runCatching { SaveCodecV2.decode(file.readBytes()).game!!.turns >= 1 }.getOrDefault(false)
        }
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("探索已保存在此裝置").fetchSemanticsNodes().isNotEmpty()
        }
        val saved = SaveCodecV2.decode(file.readBytes())
        assertNotNull(saved.game)
        assertEquals(25, saved.game!!.board.size)
        assertTrue(saved.preferences.arrows)
        compose.onNodeWithTag("pause").performScrollTo().performClick()
        compose.onNodeWithText("稍作停留").assertIsDisplayed()
        compose.onNodeWithText("返回首頁").performScrollTo().performClick()
        compose.onNodeWithTag("resume").performScrollTo().performClick()
        compose.onNodeWithTag("board").assertIsDisplayed()
        assertEquals(saved.game, SaveCodecV2.decode(file.readBytes()).game)
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        // Recreation can pause the run; resuming must not change the saved board.
        val continueButton = compose.onAllNodesWithText("繼續探索").fetchSemanticsNodes()
        if (continueButton.isNotEmpty()) compose.onNodeWithText("繼續探索").performClick()
        compose.onNodeWithTag("board").assertIsDisplayed()
        assertEquals(saved.game, SaveCodecV2.decode(file.readBytes()).game)
    }
}

package tw.crystalquarry

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import tw.crystalquarry.core.*
import tw.crystalquarry.data.SaveCodecV2
import java.io.File

/** Replays authored solutions through real touch input on the authorized device. */
class CampaignFlowTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun saved() = SaveCodecV2.decode(File(compose.activity.filesDir, "quarry-v2.bin").readBytes())
    private fun ensureForeground() {
        val descriptor = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("dumpsys window windows")
        val text = android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
        val focus = text.lineSequence().firstOrNull { it.contains("mCurrentFocus=") }
        check(focus?.contains("tw.crystalquarry/") == true) { "Another app took foreground; stop device test" }
    }

    @Test fun tenLevelsUnlockAndPersistWithoutChangingEndless() {
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("campaign").fetchSemanticsNodes().isNotEmpty() }
        val originalEndless = saved().game
        val paths = InstrumentationRegistry.getInstrumentation().context.assets.open("campaign-paths.tsv")
            .bufferedReader().use { it.readLines() }.filter { it.isNotBlank() }.map { line ->
                val parts = line.split('\t')
                parts[0].toInt() to parts[1].split(',').map(Direction::valueOf)
            }
        compose.onNodeWithTag("campaign").performScrollTo().performClick()
        compose.onNodeWithTag("level-1").performScrollTo().performClick()
        if (compose.onAllNodesWithText("確認切換關卡").fetchSemanticsNodes().isNotEmpty())
            compose.onNodeWithText("確認切換關卡").performClick()
        // Explicit retry ensures replay starts at the saved level's initial conditions.
        compose.onNodeWithTag("pause").performScrollTo().performClick()
        compose.onNodeWithText("重新開始").performScrollTo().performClick()
        compose.onNodeWithTag("confirm-restart").performClick()
        for ((id, path) in paths) {
            for (direction in path) {
                ensureForeground()
                compose.onNodeWithTag("board").performScrollTo().performTouchInput {
                    when (direction) {
                        Direction.LEFT -> swipeLeft()
                        Direction.RIGHT -> swipeRight()
                        Direction.UP -> swipeUp()
                        Direction.DOWN -> swipeDown()
                    }
                }
            }
            val title = if (id == 10) "第一章完成！" else "第 $id 關通關！"
            compose.waitUntil(20_000) { compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty() }
            val data = saved()
            assertEquals((1..id).toSet(), data.completed)
            assertEquals(path.size, data.campaign?.state?.turns)
            assertEquals(RunOutcome.WON, data.campaign?.outcome)
            assertEquals(originalEndless, data.game)
            if (id < 10) compose.onNodeWithTag("next-level").performScrollTo().performClick()
        }
        compose.onNodeWithText("返回首頁").performScrollTo().performClick()
        compose.activityRule.scenario.recreate()
        compose.waitUntil(20_000) { compose.onAllNodesWithTag("campaign").fetchSemanticsNodes().isNotEmpty() }
        assertEquals((1..10).toSet(), saved().completed)
        assertEquals(originalEndless, saved().game)
    }
}

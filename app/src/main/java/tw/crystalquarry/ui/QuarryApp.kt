package tw.crystalquarry.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import tw.crystalquarry.*
import tw.crystalquarry.R
import tw.crystalquarry.core.*
import tw.crystalquarry.data.Preferences
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.*

private val scheme = darkColorScheme(primary = Mint, onPrimary = Ink, background = Ink,
    surface = Panel, onSurface = Paper, onBackground = Paper, outline = Mist)
private fun number(value: Long): String = NumberFormat.getIntegerInstance(Locale.TAIWAN).format(value)

@Composable
fun QuarryApp(vm: GameViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val view = LocalView.current
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) vm.pause() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    BackHandler(ui.overlay != null || ui.screen != Screen.HOME) { vm.back() }
    val move: (Direction) -> Unit = { direction ->
        if (vm.move(direction) && ui.data.preferences.haptics)
            view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
    }
    MaterialTheme(colorScheme = scheme) {
        Box(Modifier.fillMaxSize().background(Ink)) {
            Image(painterResource(R.drawable.cavern), contentDescription = null,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Ink.copy(alpha = .20f), Ink.copy(alpha = .55f), Ink.copy(alpha = .36f)))))
            when {
                ui.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = Mint)
                ui.screen == Screen.HOME -> HomeScreen(ui, vm)
                ui.screen == Screen.LEVELS -> LevelScreen(ui, vm)
                else -> GameScreen(ui, vm, move)
            }
            if (!ui.loading) {
                if (ui.recoveryNotice) QuarryDialog("存檔需要重建", "原存檔無法讀取，可能損壞或來自較新版本。選擇重建會先在裝置保留原檔副本，再建立新進度。", {}) {
                    PrimaryAction("保留原檔並重建", vm::dismissRecovery)
                }
                else if (ui.overlay != null) OverlayContent(ui, vm)
                else if (ui.screen == Screen.GAME && ui.terminal && ui.animation == null) {
                    if (ui.mode == GameMode.CAMPAIGN) CampaignResults(ui, vm) else Results(ui, vm)
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(ui: QuarryUi, vm: GameViewModel) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
        .padding(horizontal = 28.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().widthIn(max = 500.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text("CQ  /  晶礦秘境", color = Paper, fontSize = 13.sp, letterSpacing = 2.sp)
            Row {
                SmallAction("玩法", { vm.show(Overlay.HELP) })
                SmallAction("設定", { vm.show(Overlay.SETTINGS) })
            }
        }
        Spacer(Modifier.height(28.dp))
        Eyebrow("THE CRYSTAL CAVERN")
        Spacer(Modifier.height(12.dp))
        Text("晶礦秘境", color = Paper, fontSize = 38.sp, fontWeight = FontWeight.Light, letterSpacing = 6.sp)
        Spacer(Modifier.height(10.dp))
        Text("合併微光，探索更深的可能。", color = Mist, fontSize = 14.sp, letterSpacing = 1.sp, textAlign = TextAlign.Center)
        Canvas(Modifier.fillMaxWidth().widthIn(max = 440.dp).height(160.dp)) {
            val c = Offset(size.width / 2, size.height / 2)
            drawCircle(Brush.radialGradient(listOf(Mint.copy(alpha = .12f), Color.Transparent), c, size.height * .8f), size.height * .8f, c)
            drawCircle(Gold.copy(alpha = .25f), size.height * .41f, c, style = Stroke(1.dp.toPx()))
            withTransform({ rotate(-22f, c + Offset(-size.height * .30f, size.height * .05f)) }) {
                drawCrystal(c + Offset(-size.height * .30f, size.height * .05f), size.height * .25f, 2, false)
            }
            withTransform({ rotate(23f, c + Offset(size.height * .29f, size.height * .07f)) }) {
                drawCrystal(c + Offset(size.height * .29f, size.height * .07f), size.height * .23f, 3, false)
            }
            drawCrystal(c, size.height * .38f, 1, false)
            drawSpark(c + Offset(-size.height * .66f, -size.height * .16f), 5.dp.toPx(), Gold.copy(alpha = .8f))
            drawSpark(c + Offset(size.height * .59f, -size.height * .24f), 3.dp.toPx(), Mint.copy(alpha = .7f))
        }
        Column(Modifier.widthIn(max = 500.dp).fillMaxWidth()) {
            PrimaryAction("關卡探索 · ${ui.durableCompleted.size} / 10", vm::levels, Modifier.testTag("campaign"))
            ui.data.campaign?.let { run ->
                Spacer(Modifier.height(8.dp))
                SecondaryAction("接續第 ${run.level.id} 關 · ${run.level.title}", vm::resumeCampaign,
                    Modifier.testTag("resume-campaign"))
            }
            Spacer(Modifier.height(24.dp))
            Eyebrow("無盡模式 / ENDLESS")
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("選擇探索深度", fontSize = 13.sp, color = Mist)
                Text("01 — 03", color = Gold, fontSize = 11.sp, letterSpacing = 2.sp)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Difficulty.entries.forEach { difficulty ->
                    val selected = difficulty == ui.selected
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .background(if (selected) Color(0xFF193C43) else Ink.copy(alpha = .65f))
                        .border(1.dp, if (selected) Mint.copy(alpha = .8f) else Mist.copy(alpha = .22f), RoundedCornerShape(12.dp))
                        .clickable { vm.select(difficulty) }.padding(vertical = 15.dp, horizontal = 4.dp)
                        .semantics { contentDescription = "${difficulty.label}，${difficulty.description}${if (selected) "，已選取" else ""}" },
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("0${difficulty.ordinal + 1}", color = if (selected) Mint else Mist, fontSize = 10.sp, letterSpacing = 2.sp)
                        Spacer(Modifier.height(7.dp))
                        Text(difficulty.label, color = if (selected) Paper else Mist, fontSize = 17.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(ui.selected.description, Modifier.fillMaxWidth(), color = Mist, fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(22.dp))
            PrimaryAction("開始探索  →", {
                if (ui.data.game?.over == false) vm.show(Overlay.RESTART) else vm.start()
            }, Modifier.testTag("start"))
            if (ui.data.game?.over == false) {
                Spacer(Modifier.height(8.dp))
                SecondaryAction("繼續探索 · ${number(ui.data.game.score)} 分", vm::resume, Modifier.testTag("resume"))
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${ui.selected.label}最佳紀錄", color = Mist, fontSize = 12.sp)
                Text(number(ui.data.best[ui.selected] ?: 0), color = Gold, fontSize = 14.sp, fontFamily = FontFamily.Serif)
            }
            SaveStatus(ui, vm)
        }
        Spacer(Modifier.height(24.dp))
        Text("隨時離線，慢慢探索。", color = Mist.copy(alpha = .65f), fontSize = 11.sp, letterSpacing = 2.sp)
        SmallAction("關於晶礦秘境", { vm.show(Overlay.ABOUT) })
    }
}

@Composable
private fun LevelScreen(ui: QuarryUi, vm: GameViewModel) {
    LazyColumn(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 16.dp)) {
        item {
            SmallAction("返回首頁", vm::home)
            Text("第一章 · 礦脈甦醒", color = Paper, fontSize = 27.sp)
            Text("已通關 ${ui.durableCompleted.size} / 10 · 逐關解鎖，可重玩已通關關卡", color = Mist, fontSize = 13.sp)
            SaveStatus(ui, vm)
        }
        items(Campaign.levels, key = { it.id }) { level ->
            val unlocked = Campaign.unlocked(level.id, ui.durableCompleted)
            val active = ui.data.campaign?.takeIf { it.level.id == level.id && it.outcome == RunOutcome.PLAYING }
            val label = when {
                !unlocked -> "未解鎖"
                active != null -> "接續"
                level.id in ui.durableCompleted -> "已通關 · 重玩"
                else -> "開始"
            }
            PanelBox {
                Text("${level.id.toString().padStart(2, '0')}  ${level.title}", color = if (unlocked) Paper else Mist, fontSize = 19.sp)
                Text("${level.goal.label} · ${level.moveLimit?.let { "$it 步內" } ?: "不限步數"}", color = Mint, fontSize = 13.sp)
                Text("每 ${level.stoneEvery} 步落石 · ${level.stoneHits} 擊碎石", color = Mist, fontSize = 12.sp)
                OutlinedButton(onClick = { vm.chooseLevel(level.id) }, enabled = unlocked && !ui.saving && !ui.saveError,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("level-${level.id}")) {
                    Text("第 ${level.id} 關 · $label")
                }
            }
        }
    }
}

@Composable
private fun CampaignResults(ui: QuarryUi, vm: GameViewModel) {
    val run = ui.data.campaign ?: return
    val committed = !ui.saving && !ui.saveError
    val won = run.outcome == RunOutcome.WON
    val title = when {
        !committed -> "正在保存關卡結果"
        won && run.level.id == 10 -> "第一章完成！"
        won -> "第 ${run.level.id} 關通關！"
        run.outcome == RunOutcome.LOST_MOVES -> "步數用盡"
        else -> "棋盤無法移動"
    }
    QuarryDialog(title, if (won) "${run.level.goal.label} · 使用 ${run.state.turns} 步"
        else "${run.level.goal.label} · 目前 ${run.level.goal.value(run.state)}。重試將回到相同開局。", vm::home) {
        SaveStatus(ui, vm)
        if (committed) {
            if (won && run.level.id < 10) PrimaryAction("下一關 →", vm::nextLevel, Modifier.testTag("next-level"))
            if (won && run.level.id == 10) Text("十道礦脈已點亮。你可以重玩關卡，或回到無盡模式繼續探索。", color = Mint)
            SecondaryAction("重試本關", vm::start, Modifier.testTag("retry-level"))
            SecondaryAction("返回選關", vm::levels)
        }
        SecondaryAction("返回首頁", vm::home)
    }
}

@Composable
private fun GameScreen(ui: QuarryUi, vm: GameViewModel, move: (Direction) -> Unit) {
    val game = ui.game ?: return
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 500.dp).fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("晶礦秘境", color = Paper, fontSize = 17.sp, letterSpacing = 3.sp)
                SmallAction("暫停  Ⅱ", { vm.show(Overlay.PAUSE) }, Modifier.testTag("pause"))
            }
            Spacer(Modifier.height(if (ui.mode == GameMode.CAMPAIGN) 8.dp else 18.dp))
            if (ui.mode == GameMode.CAMPAIGN) Row(Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Eyebrow("第 ${ui.data.campaign?.level?.id} 關 / CHAPTER 01")
                Text("分數 ${number(game.score)}", color = Paper, fontSize = 16.sp, modifier = Modifier.testTag("score"))
            } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Eyebrow("${game.difficulty.label} / SCORE")
                    Text(number(game.score), color = Paper, fontSize = 44.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Light,
                        modifier = Modifier.testTag("score"))
                }
                if (ui.mode == GameMode.ENDLESS) Column(horizontalAlignment = Alignment.End) {
                    Text("最佳紀錄", color = Mist, fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(number(ui.data.best[game.difficulty] ?: 0), color = Gold, fontSize = 20.sp, fontFamily = FontFamily.Serif)
                    Spacer(Modifier.height(6.dp))
                }
            }
            Spacer(Modifier.height(if (ui.mode == GameMode.CAMPAIGN) 8.dp else 16.dp))
            if (ui.mode == GameMode.CAMPAIGN) {
                val run = ui.data.campaign ?: return
                PanelBox {
                    Text("${run.level.title} · ${run.level.goal.label}", color = Mint, fontSize = 16.sp)
                    Text("目前 ${run.level.goal.value(game)} / ${run.level.goal.target} · " +
                        (run.remaining?.let { "剩餘 $it 步" } ?: "不限步數"), color = Paper, fontSize = 14.sp)
                    Text(run.level.hint, color = Mist, fontSize = 12.sp)
                }
                Spacer(Modifier.height(12.dp))
            }
            Board(game, ui.animation, ui.data.preferences.reducedMotion, move, vm::finishAnimation)
            Spacer(Modifier.height(16.dp))
            PanelBox {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("下一次落石", color = Mist, fontSize = 12.sp)
                    Text("${game.untilStone} 步", color = if (game.untilStone <= 2) Gold else Mint, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(if (ui.mode == GameMode.CAMPAIGN) ui.data.campaign?.level?.stoneEvery ?: 9 else game.difficulty.every) { i ->
                        Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp))
                            .background(if (i < game.untilStone) (if (game.untilStone <= 2) Gold else Mint) else Mist.copy(alpha = .14f)))
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Stat("最高晶階", game.highest.toString())
                Box(Modifier.width(1.dp).height(34.dp).background(Mist.copy(alpha = .2f)))
                Stat("清除礦石", game.stonesBroken.toString())
                Box(Modifier.width(1.dp).height(34.dp).background(Mist.copy(alpha = .2f)))
                Stat("探索步數", game.turns.toString())
            }
            if (ui.data.preferences.arrows) {
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("←" to Direction.LEFT, "↑" to Direction.UP, "↓" to Direction.DOWN, "→" to Direction.RIGHT).forEach { (label, dir) ->
                        SecondaryAction(label, { move(dir) }, Modifier.weight(1f).semantics {
                            contentDescription = when (dir) { Direction.LEFT -> "向左滑動"; Direction.RIGHT -> "向右滑動"; Direction.UP -> "向上滑動"; Direction.DOWN -> "向下滑動" }
                        })
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("滑動合併水晶 · 擊碎相鄰礦石", Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                color = Mist.copy(alpha = .8f), fontSize = 12.sp)
            SaveStatus(ui, vm)
        }
    }
}

@Composable
private fun Board(game: GameState, animation: AnimationTurn?, reduced: Boolean,
    onMove: (Direction) -> Unit, onAnimationEnd: (Long) -> Unit) {
    val sprites = remember { TileSprites() }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(animation?.id, reduced) {
        if (animation != null && !reduced) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(280, easing = LinearEasing))
            onAnimationEnd(animation.id)
        }
    }
    val latestMove by rememberUpdatedState(onMove)
    val semantics = game.board.chunked(5).mapIndexed { row, cells ->
        "第${row + 1}行：" + cells.joinToString("、") { if (it == 0) "空" else if (it < 0) "礦石${-it}耐久" else "${it}階" }
    }.joinToString("。")
    Canvas(Modifier.fillMaxWidth().aspectRatio(1f).testTag("board")
        .semantics {
            contentDescription = "5乘5棋盤。$semantics"
            customActions = Direction.entries.map { direction ->
                CustomAccessibilityAction(when (direction) { Direction.LEFT -> "向左滑動"; Direction.RIGHT -> "向右滑動"; Direction.UP -> "向上滑動"; Direction.DOWN -> "向下滑動" }) {
                    latestMove(direction); true
                }
            }
        }
        .pointerInput(Unit) {
            var delta = Offset.Zero
            detectDragGestures(onDragStart = { delta = Offset.Zero }, onDragCancel = { delta = Offset.Zero },
                onDragEnd = {
                    val threshold = maxOf(20.dp.toPx(), size.width * .045f)
                    if (maxOf(abs(delta.x), abs(delta.y)) >= threshold) {
                        latestMove(if (abs(delta.x) > abs(delta.y)) {
                            if (delta.x > 0) Direction.RIGHT else Direction.LEFT
                        } else if (delta.y > 0) Direction.DOWN else Direction.UP)
                    }
                }) { change, drag -> change.consume(); delta += drag }
        }) {
        val pad = size.width * .027f
        val gap = size.width * .016f
        val cell = (size.width - pad * 2 - gap * 4) / 5
        val corner = androidx.compose.ui.geometry.CornerRadius(size.width * .04f)
        drawRoundRect(Color(0xFF0B1D29).copy(alpha = .94f), cornerRadius = corner)
        drawRoundRect(Brush.linearGradient(listOf(Gold.copy(alpha = .50f), Mint.copy(alpha = .18f), Gold.copy(alpha = .28f))),
            topLeft = Offset(1f, 1f), size = Size(size.width - 2f, size.height - 2f), cornerRadius = corner, style = Stroke(1.dp.toPx()))
        fun center(index: Int) = Offset(pad + (index % 5) * (cell + gap) + cell / 2,
            pad + (index / 5) * (cell + gap) + cell / 2)
        repeat(25) { index ->
            drawRoundRect(Color(0xFF17313E).copy(alpha = .68f),
                center(index) - Offset(cell / 2, cell / 2), Size(cell, cell),
                androidx.compose.ui.geometry.CornerRadius(cell * .12f))
            drawRoundRect(Mist.copy(alpha = .08f), center(index) - Offset(cell / 2, cell / 2), Size(cell, cell),
                androidx.compose.ui.geometry.CornerRadius(cell * .12f), style = Stroke(.7.dp.toPx()))
        }
        val anim = animation?.takeUnless { reduced }
        val t = if (anim == null) 1f else progress.value
        val slideT = (t / .40f).coerceIn(0f, 1f)
        val fxT = ((t - .40f) / .60f).coerceIn(0f, 1f)
        val radius = cell * .37f
        if (anim != null && t < .40f) {
            anim.before.forEachIndexed { index, value -> if (value < 0) with(sprites) { tile(center(index), radius, value) } }
            anim.result.slide.moves.forEach { m ->
                val position = center(m.from) + (center(m.to) - center(m.from)) * (1 - (1 - slideT).pow(3))
                with(sprites) { tile(position, radius, m.level) }
            }
        } else {
            game.board.forEachIndexed { index, value ->
                val spawn = anim != null && (index == anim.result.spawned || index == anim.result.stone)
                val fused = anim != null && index in anim.result.slide.fused
                val scale = if (spawn) (.2f + .8f * minOf(1f, fxT * 2)) else if (fused) (1 + .15f * sin(fxT * PI).toFloat()) else 1f
                with(sprites) { tile(center(index), radius, value, scale, if (spawn) minOf(1f, fxT * 3) else 1f) }
            }
            if (anim != null) {
                anim.result.slide.fused.forEach { index ->
                    drawCircle(Mint.copy(alpha = (1 - fxT) * .55f), radius * (1 + fxT * .6f), center(index), style = Stroke(1.5.dp.toPx()))
                }
                anim.result.slide.broken.forEach { index ->
                    repeat(7) { particle ->
                        val angle = particle * 2 * PI / 7
                        val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                        val position = center(index) + direction * (radius * (.3f + fxT * 1.4f))
                        drawCircle(Gold.copy(alpha = (1 - fxT) * .8f), radius * .10f * (1 - fxT), position)
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayContent(ui: QuarryUi, vm: GameViewModel) {
    when (ui.overlay) {
        Overlay.HELP -> QuarryDialog("每一步，都有微光", "向四個方向滑動整盤水晶。相同晶階相遇會合併升一階，每顆水晶每步只能合併一次。", vm::closeOverlay) {
            HelpLine("01", "合併擊石", "合併位置會擊中上下左右的礦石。裂痕礦石再受一擊就會破碎，當步不會補滑。")
            HelpLine("02", "留意落石", "每次有效移動後生成水晶，倒數歸零時再落下一顆礦石。無效滑動不消耗步數。")
            HelpLine("03", "追尋高分", "合併得新晶階 ×10 分，擊石 +15 分，破石額外 +60 分。四方向都無法移動時結束。")
            PrimaryAction("開始探索", vm::closeOverlay)
        }
        Overlay.SETTINGS -> QuarryDialog("探索設定", "你的設定會保存在這台裝置。", vm::closeOverlay) {
            val preferences = ui.data.preferences
            PreferenceRow("觸覺回饋", "有效移動時輕微震動", preferences.haptics) { vm.setPreferences(preferences.copy(haptics = it)) }
            PreferenceRow("減少動態效果", "即時更新棋盤，關閉滑動與粒子", preferences.reducedMotion) { vm.setPreferences(preferences.copy(reducedMotion = it)) }
            PreferenceRow("顯示方向按鈕", "使用按鈕代替滑動操作", preferences.arrows) { vm.setPreferences(preferences.copy(arrows = it)) }
            Spacer(Modifier.height(8.dp))
            PrimaryAction("完成", vm::closeOverlay)
        }
        Overlay.PAUSE -> QuarryDialog("稍作停留", "探索進度會保存在這台裝置，隨時可以繼續。", vm::closeOverlay) {
            PrimaryAction("繼續探索", vm::closeOverlay)
            SecondaryAction("玩法說明", { vm.show(Overlay.HELP) })
            SecondaryAction("探索設定", { vm.show(Overlay.SETTINGS) })
            SecondaryAction("重新開始", { vm.show(Overlay.RESTART) })
            SecondaryAction("返回首頁", vm::home)
        }
        Overlay.RESTART -> QuarryDialog("開始新的探索？", if (ui.mode == GameMode.CAMPAIGN && ui.screen == Screen.GAME)
            "本關將回到相同開局，已通關紀錄會保留。無盡模式不受影響。"
            else "目前無盡棋局將被取代，最佳紀錄會保留。新棋局難度：${ui.selected.label}。", vm::closeOverlay) {
            PrimaryAction("確認重新開始", vm::start, Modifier.testTag("confirm-restart"))
            SecondaryAction("保留目前棋局", vm::closeOverlay)
        }
        Overlay.REPLACE_LEVEL -> QuarryDialog("切換關卡？", "目前關卡棋局會被取代。已通關紀錄和無盡模式進度會保留。", vm::closeOverlay) {
            PrimaryAction("確認切換關卡", vm::confirmLevel)
            SecondaryAction("保留目前棋局", vm::closeOverlay)
        }
        Overlay.ABOUT -> {
            val context = LocalContext.current
            val license = remember { context.assets.open("PocketArcade-LICENSE.txt").bufferedReader().use { it.readText() } }
            QuarryDialog("晶礦秘境", "CRYSTAL QUARRY · 0.2.0\n離線關卡版 · 無帳號、無廣告\n\n玩法依據 PocketArcade Gem Quarry 改寫，美術與 Android 介面重新設計。", vm::closeOverlay) {
                Text(license, color = Mist, fontSize = 11.sp, lineHeight = 18.sp)
                PrimaryAction("返回秘境", vm::closeOverlay)
            }
        }
        null -> Unit
    }
}

@Composable
private fun Results(ui: QuarryUi, vm: GameViewModel) {
    val game = ui.data.game ?: return
    QuarryDialog("這次探索，留下了光", "四個方向都無法移動，這次探索已完成。", vm::home) {
        Eyebrow("EXPEDITION COMPLETE")
        Text(number(game.score), color = Mint, fontSize = 52.sp, fontFamily = FontFamily.Serif)
        Text("${game.difficulty.label} · ${game.turns} 步 · 最高 ${game.highest} 階 · 清石 ${game.stonesBroken}", color = Mist, fontSize = 13.sp)
        PrimaryAction("再探索一次", vm::start)
        SecondaryAction("返回首頁", vm::home)
    }
}

@Composable
private fun QuarryDialog(title: String, description: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.widthIn(max = 440.dp).fillMaxWidth().heightIn(max = 680.dp)
            .clip(RoundedCornerShape(24.dp)).background(Color(0xFF102632))
            .border(1.dp, Gold.copy(alpha = .36f), RoundedCornerShape(24.dp))
            .verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("◇  CRYSTAL QUARRY", color = Gold, fontSize = 10.sp, letterSpacing = 2.sp)
            Text(title, color = Paper, fontSize = 24.sp, fontWeight = FontWeight.Light)
            Text(description, color = Mist, fontSize = 14.sp, lineHeight = 23.sp)
            content()
        }
    }
}

@Composable
private fun HelpLine(index: String, title: String, description: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(index, color = Gold, fontSize = 13.sp)
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = Paper, fontSize = 15.sp)
            Text(description, color = Mist, fontSize = 12.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun PreferenceRow(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Paper, fontSize = 14.sp)
            Text(description, color = Mist, fontSize = 11.sp, lineHeight = 18.sp)
        }
        Switch(checked, onChange, modifier = Modifier.semantics { contentDescription = title },
            colors = SwitchDefaults.colors(checkedTrackColor = Mint, checkedThumbColor = Ink))
    }
}

@Composable
private fun PanelBox(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Panel.copy(alpha = .8f))
        .border(1.dp, Mist.copy(alpha = .16f), RoundedCornerShape(12.dp)).padding(14.dp), content = content)
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Paper, fontSize = 17.sp, fontFamily = FontFamily.Serif)
        Spacer(Modifier.height(4.dp))
        Text(label, color = Mist, fontSize = 10.sp)
    }
}

@Composable
private fun Eyebrow(text: String) { Text(text, color = Gold, fontSize = 10.sp, letterSpacing = 2.sp) }

@Composable
private fun SaveStatus(ui: QuarryUi, vm: GameViewModel) {
    if (ui.saveError) {
        Text("儲存失敗，請確認裝置空間後重試。", color = Gold, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        SmallAction("重試儲存", vm::retrySave)
    } else if (ui.data.game != null || ui.data.campaign != null) {
        Text(if (ui.saving) "正在保存探索…" else "探索已保存在此裝置", color = Mist.copy(alpha = .6f), fontSize = 10.sp,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp), textAlign = TextAlign.Center)
    }
}

@Composable
private fun PrimaryAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 54.dp), shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink), contentPadding = PaddingValues(16.dp)) {
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SecondaryAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(onClick, modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Mist.copy(alpha = .28f)), colors = ButtonDefaults.outlinedButtonColors(contentColor = Paper),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)) {
        Text(label, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SmallAction(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick, modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 10.dp)) {
        Text(label, fontSize = 12.sp, color = Mist)
    }
}

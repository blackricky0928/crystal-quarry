# 美術來源

## 洞穴背景

- 方法：內建 imagegen 工具（非 CLI）。
- 原始輸出：`source/cavern.png`。
- App 使用：`../app/src/main/res/drawable-nodpi/cavern.png`。
- 未對生成圖進行後製；以 Compose 的深色漸層控制介面對比。

完整提示詞：

> Use case: stylized-concept. Asset type: background art for a portrait Android sliding crystal puzzle. Primary request: an original premium fantasy crystal cavern, deep midnight navy, muted teal bioluminescent crystal clusters at the lower corners and top edges, atmospheric layered rock formations, subtle mist and dust, refined painterly 2D game art, restrained cyan highlights, tiny warm gold mineral accents. Composition: tall portrait 2:3, central 75 percent kept very dark and visually quiet to place a square 5x5 game board and readable UI over it. Beautiful immersive cavern framing along the edges, no busy detail in center, no characters, no text, no letters, no numbers, no UI, no grid, no watermark. Art should feel sophisticated, tactile and mysterious rather than cartoonish. Opaque background.

## 可編輯圖形

- 水晶與礦石：`QuarryArt.kt`，多色切面、晶階文字、耐久裂痕；高於第八階重複色盤並增加金環，始終保留等級數字。
- 介面與特效：`QuarryApp.kt`，按鈕、棋盤、倒數條、合併光環與碎石粒子。
- App 圖示：`app/src/main/res/drawable/ic_crystal.xml`。
- 字體：Android 系統字體，未另外打包字型。

背景原圖及繪圖程式一併交付。所有新美術均未複用原作素材。

# 晶礦秘境 · Crystal Quarry

原生 Android 離線滑動合併遊戲。保留 Gem Quarry 的 5×5 核心規則，以奇幻水晶礦洞重新設計美術與互動。

## 安裝試玩

建置產物放在 `artifacts/`，APK 可直接側載。手機需 Android 8.0（API 26）以上，並允許從所選檔案管理器安裝應用程式。試玩版採開發簽章；沒有 Google Play 發布設定。

```powershell
adb install -r artifacts/CrystalQuarry-0.1.0-debug.apk
```

## 建置

需要 JDK 17、Android SDK Platform 35、Build Tools 34.0.0，以及網路下載建置依賴。遊戲執行期間不需網路；Manifest 沒有 INTERNET 權限。

1. 在 Android Studio 開啟此目錄，讓 IDE 設定 SDK 路徑；或建立 `local.properties`，內容如 `sdk.dir=D:/Android/SDK`。
2. 設定 `JAVA_HOME` 指向 JDK 17。
3. 執行：

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

使用 Gradle 8.7、Android Gradle Plugin 8.6.1、Kotlin 2.0.21 與 Compose BOM 2024.10.01，版本固定於建置檔。`assembleRelease` 產出未簽章 release APK；正式簽章由持有人另行設定，勿將私人金鑰提交至原始碼庫。

## 玩法

- 四向滑動整盤水晶，相同等級合併升一階，每顆每步最多合併一次。
- 礦石固定不動並阻擋水晶。合併位置擊中四鄰礦石；耐久耗盡後破碎，該步不再次滑動補位。
- 每次有效移動先生成水晶，再處理落石倒數。無效操作不計步、不生成。
- 悠遊／探索／深掘分別每 12／9／6 步落石，耐久為 1／2／2。
- 合併得新晶階 ×10 分，擊石 +15，破石另 +60。四方向均不能移動即結束。

## 結構

- `app/src/main/java/tw/crystalquarry/core/`：純 Kotlin、不可變棋局、可重播亂數、滑動與回合事件。
- `app/src/main/java/tw/crystalquarry/data/`：存檔編碼、版本及完整性檢查、原子檔案寫入。
- `GameViewModel.kt`：輸入、畫面狀態與依序執行的非同步存檔。
- `ui/`：Compose 介面、棋盤與可編輯的程序式寶石／岩石美術。
- `art/source/`：原始背景與生成紀錄。
- `docs/reference/`：規則研究時保存的上游程式及 MIT 授權。

## 存檔行為

每次有效移動、開新局或更改設定後，將完整棋局與亂數狀態存到應用程式內部空間。畫面顯示「探索已保存在此裝置」後代表該份寫入完成。切換背景會暫停；重新啟動從首頁接續。解除安裝或清除 App 資料會刪除存檔。

存檔格式有版本與 CRC 檢查，以 AtomicFile 避免中斷留下半份資料。無法讀取時提供重新開始提示；寫入失敗會顯示重試按鈕。版本 0.1.0 只有一份進行中的棋局，最佳紀錄依難度分開。

## 測試

JVM 測試涵蓋原作規則、隨機棋盤不變量、存檔損毀與重播，並以 Robolectric 驗證 Android 介面流程。另以原始 TypeScript 生成 1,200 份滑動與 400 份完整回合案例，和 Kotlin 結果對照。對照資料已提交，不需要 Node 即可執行測試；第一次執行需要下載測試環境依賴。

重新產生資料時：

```powershell
cd tools/reference
npm ci
node generate.mjs
cd ../..
```

連接測試裝置或啟動模擬器後：

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest
```

實際測試環境、結果與限制見 [測試紀錄](docs/TESTING.md)。

## 美術與授權

背景使用內建 imagegen 產生；提示詞與檔案位置見 [美術來源](art/ASSETS.md)。寶石與岩石以 Kotlin Canvas 程式繪製，圖示採 Android VectorDrawable，均可直接修改。沒有加入音樂或音效。

規則與對照測試依據 PocketArcade Gem Quarry（MIT）。完整聲明見 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)，App「關於」也可查看上游授權。

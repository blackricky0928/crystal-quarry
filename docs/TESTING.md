# 測試紀錄

日期：2026-12-25。環境：Windows 10 x64、JDK 17.0.11、Android SDK 35、Gradle 8.7、AGP 8.6.1、Kotlin 2.0.21。

## 自動測試

22 項 JVM 測試全部通過：16 項規則測試、4 項存檔格式測試及 2 項 Robolectric 介面流程測試。

- 原作對照：直接從保存的 TypeScript 規則產生 1,200 份滑動與 400 份完整回合案例，核對棋盤、計分、合併位置、擊石結果、生成順序、倒數及結束判定。
- 隨機不變量：檢查四方向滑動的寶石質量守恆、輸入不變性，以及垂直滑動與盤面轉置的一致性。
- 邊界案例：單回合不重複合併、石頭阻擋、同回合多次擊石、碎石後不補滑、無效操作、無空位時的落石倒數、存在空格的死局。
- 存檔：欄位完整往返、不同難度最佳紀錄、零分與未建立紀錄的區分、亂數重播、高晶階與長整數分數；拒絕毀損、截斷及不支援的格式。
- UI 流程：設定方向按鈕、開始與重新開始確認、滑動、方向按鈕、實際本機寫入及讀回、暫停、返回首頁、接續棋局與 Activity 重建。
- 版面：411×891 dp（xhdpi）與 320×600 dp（hdpi）兩種尺寸；確認小螢幕可透過捲動觸及主要操作。

UI 測試使用 Robolectric 4.14.1、API 28 與 native graphics。這是 JVM 中的 Android 模擬環境，並非手機或完整系統模擬器。

## 建置與檢查

- 已建置主程式 debug APK 及裝置測試 APK。
- Android Lint：0 errors、9 warnings。警告為較新依賴版本提示、依需求鎖定直向畫面，以及 Android 12 以上資料備份設定建議；未壓制警告。
- `apksigner verify --verbose` 驗證開發簽章；採 APK Signature Scheme v2。
- APK metadata 確認 `minSdk=26`、`targetSdk=35`、版本 `0.1.0`。
- Manifest 未包含 INTERNET 權限。遊戲不依賴帳號、伺服器或網路資源。

重現指令：

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
```

Gradle 的詳細報告位於 `app/build/reports/tests/testDebugUnitTest/` 與 `app/build/reports/lint-results-debug.html`；重新執行會產生報告。

## 渲染預覽

以下圖片由實際 Android View 樹在 Robolectric native graphics 中繪製，並非設計稿。系統狀態列、字體與真機仍可能不同。

- [首頁](previews/home.png)
- [一般手機棋盤](previews/game.png)
- [小螢幕棋盤](previews/game-small.png)

## 實機驗收進度

已完成 HTC M8（Android 8.1／API 27）的一輪實機驗證。功能通過，但效能未達 60 fps，並發現狀態列對比問題，詳見 [HTC M8 實機測試報告](DEVICE_TEST.md)。原先 API 26 與 API 35 的系統模擬器曾因缺少可用硬體加速而啟動失敗，沒有以其結果代替實機驗收。

已在這台手機測試安裝、130% 字體、Activity 重建、強制停止後接續及幀時間。仍需修正已發現問題，並補測第二款手機、完全斷網、觸覺手感、低記憶體系統回收及長時間穩定性。Activity 重建與強制停止的測試方法不同，皆不直接等同於低記憶體系統回收。

連接手機並啟用 USB 偵錯後，可執行 `gradlew.bat :app:connectedDebugAndroidTest` 進行既有的裝置流程測試，再補上上述人工驗收。

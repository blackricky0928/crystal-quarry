# 0.2.0 測試紀錄

日期：2026-12-27。環境：Windows 10 x64、JDK 17.0.11、Android SDK 35、Gradle 8.7、AGP 8.6.1、Kotlin 2.0.21。

## 自動測試：34 項通過

| 範圍 | 數量 | 結果及覆蓋 |
| --- | ---: | --- |
| 原有規則 | 16 | 原作 1,200 份滑動／400 份完整回合對照、質量守恆、轉置、石頭阻擋、計分、生成順序及死局 |
| 關卡規則 | 3 | 10 關固定通關路徑共 160 回合；最後一步及同時死局達標優先、無效步不扣步、失敗／勝利封鎖、順序解鎖及固定重試 |
| v1 格式 | 4 | 舊格式往返、最佳分數、高晶階、長整數、CRC、截斷與版本拒絕 |
| v2 格式 | 3 | 兩模式及自訂規則快照往返、資料損壞拒絕、v1 等價轉換 |
| 實際檔案儲存 | 4 | 只遷移一次、保留 v1、損壞封鎖及明確重建、未完成寫入復原、現存但不可讀 v2 不退回舊 v1 |
| ViewModel | 1 | 阻塞／失敗儲存時不可解鎖下一關；重試成功後才開放；兩模式棋局獨立 |
| Robolectric UI | 3 | 無盡操作／設定／保存／暫停／接續／重建；關卡目標／通關／下一關／切換確認／固定重試；窄螢幕操作 |

0 failures、0 errors、0 skipped。UI 測試使用 Robolectric 4.14.1、API 28、native graphics，覆蓋 411×891 dp、320×600 dp 與模擬 HTC M8 扣除系統列後的 360×568 dp 可用視窗。關卡測試另檢查五行棋盤在初始畫面完整可見。這是 JVM Android 模擬環境，不能代替手機實測或完整系統模擬器。

## 建置與檢查

- 主程式 debug APK、Android test APK 均有獨立建置流程，版本 0.2.0／versionCode 2，minSdk 26、targetSdk 35。
- Android Lint：0 errors、4 warnings。分別為 target SDK 更新提示、直向鎖定的兩項提醒及資料備份規則建議。未壓制警告；本次維持既有 SDK／直向離線 APK 範圍。
- debug APK 使用原有開發簽章，`apksigner verify` 驗證 APK Signature Scheme v2。正式發布簽章仍需由持有人管理。
- Manifest 沒有 INTERNET 權限；未加入帳號、廣告或連網依賴。
- 裝置輔助工具的 Python 語法、v2 讀取及前景 App 防護已離線檢查。

重現：

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:lintDebug
```

HTML 報告位於 `app/build/reports/tests/testDebugUnitTest/` 與 `app/build/reports/lint-results-debug.html`。關卡配置及重播資料見 [關卡說明](CAMPAIGN.md)，儲存／提交規則見 [存檔設計](SAVE_FORMAT.md)。

## 介面預覽

由真實 Android View 樹在 Robolectric native graphics 中繪製，並非設計稿；系統列與字體仍需實機確認。

- [新版首頁](previews/home.png)
- [關卡目標與棋盤](previews/campaign-goal.png)
- [無盡棋盤](previews/game.png)
- [320 dp 窄螢幕](previews/game-small.png)

## 實機驗收

HTC M8（Android 8.1／API 27）已完成最終 0.2.0 APK 的更新安裝、真實 v1 → v2 遷移、兩項 AndroidJUnitRunner 流程及額外的保存／重試／步數用盡檢查。原始 v1／v2 均已還原並核對 bytes，測試 APK 已移除，手機保留新版。

`OfflineFlowTest` 通過（10.211 秒）；`CampaignFlowTest` 通過（49.938 秒），以觸控重播 10 關、160 個有效回合，逐關驗證通關集合及無盡棋局不變。第 5 關另驗證走 3 步後強制停止接續、固定開局重試及第 36 步失敗，永久通關紀錄保留。

相同裝置、同為 debug、相同存檔及 20 次操作，P50 幀時間由 73 ms 降至 13 ms，P95 由 150 ms 降至 73 ms；慢幀比例由 100% 降為 30.14%。兩版最終狀態均與原作重播一致。**效能有改善，仍未穩定達到 60 fps。** 詳細條件、原始數據及截圖見 [0.2 實機報告](DEVICE_TEST_0.2.md)。

上述兩項實機測試與 34 項 JVM 測試分開計算。先前因其他 App 切入或連線中斷而中止的資料不納入結果；本報告使用恢復連線後的最終 APK 重測資料。

0.1.0 的歷史實機結果保留在 [舊版實機報告](DEVICE_TEST.md)。新版已確認系統列對比及正常字體下的完整棋盤。其他尚未涵蓋的範圍包括 release 效能、第二款手機、實際 TalkBack 操作、完全斷網、系統低記憶體回收、長時間穩定性及新版關卡的 130% 字體實測。

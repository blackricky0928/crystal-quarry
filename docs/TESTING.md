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

0 failures、0 errors、0 skipped。UI 測試使用 Robolectric 4.14.1、API 28、native graphics，覆蓋 411×891 dp 與 320×600 dp。這是 JVM Android 模擬環境，不能代替手機實測或完整系統模擬器。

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

## 實機狀態：部分完成

HTC M8（Android 8.1／API 27）已完成第一個 0.2.0 候選版更新安裝與真實 v1 → v2 遷移，舊棋局和設定逐欄一致，原始備份已保留並還原。

接續操作期間裝置切到另一個遊戲，該輪資料已排除，未據此宣稱效能改善。最終 APK 的完整實機關卡流程、系統列、強制停止接續與效能比較仍待裝置可供本案單獨使用；詳見 [0.2 實機進度及重測步驟](DEVICE_TEST_0.2.md)。

恢復測試時 ADB 清單為空，原位址兩次連線逾時。最終 APK 已在本機封裝並通過簽章驗證；需恢復手機連線後才能更新安裝並完成上述實機驗收。

已提供 `OfflineFlowTest` 與 `CampaignFlowTest`。後者以觸控重播 10 關並驗證永久通關與無盡存檔不變；目前僅完成測試 APK 建置，尚未完成此版本的裝置執行，不能計入上面的 34 項 JVM 通過數量。

0.1.0 的歷史實機結果保留在 [舊版實機報告](DEVICE_TEST.md)。其未達 60 fps 與系統列問題，仍需用新版實測確認改善。其他尚未涵蓋的範圍包括第二款手機、實際 TalkBack 操作、完全斷網、系統低記憶體回收及長時間穩定性。

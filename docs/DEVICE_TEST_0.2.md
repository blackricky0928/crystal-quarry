# HTC M8：0.2.0 實機驗收

日期：2026-12-27。裝置：HTC M8／lineage_m8，Android 8.1.0／API 27、armeabi-v7a、1080×1920、480 dpi，約 1.8 GiB 可見記憶體。本輪只操作這台已授權手機。

**功能驗收通過。繪製效能明顯改善，但仍未達穩定 60 fps。** 最終 0.2.0 debug APK 已安裝並保留，測試 APK 已移除，使用者原始 v1／v2 存檔皆已還原及逐位元組核對。

受測及交付 APK SHA-256：`8b58d3080fdb21ef97fb8f77ced1b025cc55932c5a20a0b37b9903bceace5ee4`。

## 功能結果

| 項目 | 結果 | 實際驗證 |
| --- | --- | --- |
| 更新安裝 | 通過 | 套件 `tw.crystalquarry`，versionName 0.2.0、versionCode 2；開發簽章延續，未清除主程式資料 |
| 真實 v1 → v2 升級 | 通過 | 以最終 APK 重新執行遷移；新產生 v2 與測試前 v2 原始 bytes 完全相同，v1 原檔亦未變 |
| 無盡模式裝置流程 | 通過 | `OfflineFlowTest`：`OK (1 test)`，10.211 秒；涵蓋設定、滑動、保存、暫停、首頁接續及 Activity 重建 |
| 10 關觸控重播 | 通過 | `CampaignFlowTest`：`OK (1 test)`，49.938 秒；160 個有效回合逐關核對通關、步數與永久完成集合 |
| 模式隔離 | 通過 | 關卡流程沒有更動原有無盡棋局；另核對清石／失敗／重試後的無盡資料與最佳紀錄 |
| 第 10 關章節完成 | 通過 | 35 步、1,650 分、最高 6 階、清石 7 顆；完成集合為 1–10，Activity 重建後仍保留 |
| 未完成關卡強制停止接續 | 通過 | 第 5 關走 3 步後強制停止，重啟與接續前後的整份資料相同，包含盤面、規則快照、計數及 RNG |
| 固定開局重試 | 通過 | 進行中及失敗後重試，都與第 5 關初始完整存檔相同；通關集合仍保留 1–10 |
| 有效步數用盡 | 通過 | 第 5 關以水平往返到第 36 個有效回合，最高 4 階、未達 5 階，顯示「步數用盡」；可重試 |
| 完整棋盤與目標 | 通過 | 修正大分數列擠壓棋盤；M8 正常字體下，不捲動即可看到目標和完整五行。另以 360×568 dp 可用視窗做 JVM 版面回歸 |
| 系統列對比 | 通過 | 狀態列與導覽列採深色底、亮色圖示，實機截圖可讀；沒有調整系統亮暗模式、音量或 Wi-Fi |
| 原進度還原與清理 | 通過 | 原棋局探索難度、104 步、3,595 分；v1／v2 bytes 均與備份一致，關卡回到使用者原本的 0 關完成狀態，測試 APK 已移除 |

實機額外檢查由 `tools/campaign_device_checks.py` 執行。最後一步達標、同時達標與死局的優先順序，以及儲存失敗時禁止下一關，由 JVM 核心／ViewModel 測試覆蓋；本輪未在手機上模擬磁碟故障。

本輪沒有觀察到遊戲崩潰；這不等同長時間穩定性認證。

## 相同條件的效能比較

同一 HTC M8、同為 debug APK、同一個探索難度的 104 步存檔、相同 20 次「左／下／右／上」循環操作、相同動畫／方向按鈕／觸覺設定。每次先接續棋局，再重設 `gfxinfo`，取樣期間沒有其他 APK 安裝或測試併行。

| 版本 | 系統渲染幀數 | Janky frames | P50 | P90 | P95 |
| --- | ---: | ---: | ---: | ---: | ---: |
| 0.1.0 debug | 237 | 237（100.00%） | 73 ms | 121 ms | 150 ms |
| 0.2.0 debug（交付 APK） | 365 | 110（30.14%） | 13 ms | 53 ms | 73 ms |

P50 幀時間降低約 82%，P95 降低約 51%。新版在相同操作期間能產生更多動畫幀，兩組樣本幀數因此不同。兩版均產生 20 個有效回合，最終棋盤、分數、倒數、清石數、最高晶階、死局旗標與 RNG 不但彼此一致，也與原始 TypeScript 重播完全一致。

60 fps 的單幀預算約 16.7 ms。新版中位數已在預算內，但仍有 30.14% 系統判定慢幀，P95 仍為 73 ms，**不能宣稱穩定達到 60 fps**。這是單台裝置、單段 debug 取樣，沒有以 debug／release 差異冒充優化成效，也不能直接用 P50 倒數當作整段平均 FPS。尚未控制熱狀態做多輪統計或測量正式 release 版。

本版將晶體、礦石與陰影文字改用有上限的圖像快取，降低逐幀路徑及文字繪製成本。後續仍需針對這台低階裝置的長尾幀時間進一步 profiling。

證據：

- [舊版 gfxinfo](device-test-0.2/gfxinfo-baseline.txt)
- [新版 gfxinfo](device-test-0.2/gfxinfo-optimized.txt)
- [效能及 APK 摘要](device-test-0.2/performance-summary.json)
- [無盡模式裝置測試輸出](device-test-0.2/offline-instrumentation.txt)
- [10 關裝置測試輸出](device-test-0.2/campaign-instrumentation.txt)
- [強制停止／重試／步數檢查](device-test-0.2/campaign-extra-checks.json)
- [最終安裝、遷移及原檔還原核對](device-test-0.2/release-checks.json)

## 實機截圖

- [第 5 關接續後：目標、剩餘步數與完整棋盤](device-test-0.2/level5-restored.png)
- [第 36 步用盡](device-test-0.2/moves-exhausted.png)
- [已驗證的完賽存檔接續後：第一章完成](device-test-0.2/chapter-complete.png)

## 重現與範圍

先備份裝置的 v1／v2，再安裝主 APK 及 Android test APK，使用明確 serial 執行 `OfflineFlowTest`、還原原備份、執行 `CampaignFlowTest`，接著執行 `tools/campaign_device_checks.py`。存檔還原使用 `tools/device_restore.py` 的 base64 傳輸及 bytes 核對。工具與關卡觸控測試均會檢查前景 App。

效能對照使用從 `f0b94ba` 對應的 0.1.0 debug APK 與交付的 0.2.0 debug APK。暫時側載舊版時，`QUARRY_SAVE_VERSION=1` 讓讀取工具選擇 v1，避免誤讀舊版不會更新的 v2；兩版本都從相同原始棋局開始。完成後回裝新版、還原兩個原始檔並移除測試 APK。本機備份及完整棋局 JSON 留在 git 忽略的 `artifacts/device-test/`。

先前因其他 App 切入及 ADB 離線而中止的取樣，未計入本報告；連線恢復後已使用最終 APK 重測。未涵蓋第二款手機、實際 TalkBack 操作、完全斷網、系統低記憶體回收、長時間穩定性與新版關卡的 130% 字體實測。0.1.0 的歷史測試另見 [舊版報告](DEVICE_TEST.md)。

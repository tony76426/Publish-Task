# VERA A/B/C/D/E/F/H 修改報告（隔離候選版）

日期：2026-11-29。基準：vera-mvp；候選分支：feat/vera-autowork-safe-20261129。

## 2026-11-29 GitHub CI 與 APK 實際驗證

- 候選版後端 CI：39 項 unittest 均通過（包含 6 項新增安全測試）、Python 編譯及 Node 語法驗證完成。
- Android CI：最新保留 0.3.2 視覺資產後的編譯再次成功；27 項既有後端回歸測試、Java 提醒時效邊界測試、Gradle Android Debug assemble 均成功。CI 報告有提供 Firebase Android client 設定；**這仍不代表手機推播或背景來電已完成實機驗收**。
- 原先提供的 APK：package=tw.vera.nexus、versionName=0.3.2、versionCode=13，簽署憑證 SHA-256 為 09c4e9e29ed765828698205da9daecb2b4480a895f5046a4ee8c51afd5c1c523。
- 本 PR 最新 GitHub Actions 產出的 Debug APK（已含原版專屬 CSS／JS 及人像資產）：package=tw.vera.nexus、versionName=0.3.3-candidate、versionCode=14，簽署憑證 SHA-256 為 fe72516af3de56fdfaf1db6ab3101b3433ddda2b6d6af61574a378c68b8b8a14。
- **結論：兩份 APK 簽章不同，候選 Debug APK 不可直接覆蓋現有手機版本。** 未取得原 APK 的相同簽署私鑰之前，不可承諾無損升級。不要為了安裝候選版先解除安裝原版，以免遺失本機資料。
- 舊來電與 Firebase 設定未變更，但新增成果通知需要新 APK，實機測試、同金鑰正式簽署後才可能更新。候選 APK 僅作隔離 QA。
- A 的前置條件：原來電須設定 return_result=true，摘要產生經證據檢查的明確 instructions，工作專案須明確分類為公開旅遊／研究，且環境及本人 policy 均啟用。未達成任一條件不會自行執行工作。

## 不得變更事項

- 本次僅建立隔離分支與候選 PR；不得合併、部署 Render、重新發布 Sites、寫入正式資料、發起來電或寄信。
- 保留既有 Render 網址 https://publish-task.onrender.com、Firebase 專案、FCM 來電 type=vera_call、原九項 Sites MCP 工具、驗證機制、加密及所有既有憑證。
- 自動執行預設由環境旗標 VERA_AUTOWORK_ENABLED=false 和擁有人資料庫 policy.enabled=false 雙重停用。
- 只支援經明確標示的公開旅遊／公開研究之報告、草稿；私人案件、敏感內容及其餘工作一律要求人工核對。規則偵測無法保證排除所有個資，不得直接拿私人案件做測試。

## 七項功能與實際限制

| 項目 | 本 PR 已寫入候選程式 | 未達成、待驗收 |
|---|---|---|
| A 自動執行 | 可恢復 SQLite 工作佇列、游標去重、工作 lease、重試及每日限額 | 僅限「通話結束並完成摘要」且雙重開關開啟，非每一句話即時啟動 |
| B AI 搜尋與草稿 | 以 Responses API 產生公開資料報告；只有主人額外勾選才能開啟 web_search；引用的 URL 從 API 實際 citation annotations 擷取 | 不執行網站操作、寄信、付款、正式修改、預訂或發佈；需 API 額度；每日最多 3 筆完成 |
| C 已收到確認 | 伺服器已受理通話並保存後，手機 WebView 顯示「已收到，正在整理指示」 | 非通話中即時回覆；未增加原生語音朗讀（原選項 G 未勾選） |
| D 成果完成通知 | FCM 擴增 vera_work_done 通知，只含 job UUID 與是否有下一項；有效期 24 小時 | 需本人授權並實際手機驗證通知、背景、離線恢復；不安排來電 |
| E 下一項提示 | 依優先級及到期時間選未結雲端工作，畫面顯示；完成通知提示還有下一項 | 不自動排定另一通電話，也沒有獨立的到期定時推播 |
| F 工作進度 | 現有 Render /app/v3 新增工作狀態、成果、研究來源、下一項、授權提示；頁面約每 8 秒刷新 | 真正 ChatGPT Sites 網頁 UI 原始碼未出現在此倉庫，沒有發佈或修改該 Site；仍待獨立串接驗收 |
| H 本機雲端整合 | 預覽本機待辦、勾選並再次確認才匯入 Render；對相同本機 ID 去重，且保留手機原始資料 | 目前只是手動單向匯入，沒有自動雙向同步及衝突解決，不會偷傳私人工作 |

## 既有 0.3.2 手機介面保留修正

對使用者提供的 0.3.2 APK 與最初的候選包比對後，發現原版含 vera-apk-skin.css、vera-apk-skin.js 及原生來電人像；最初候選包未包含。為避免介面倒退，已從同倉庫的 feat/vera-apk-only-dashboard-skin-20261129 分支，將下列程式與資產完整帶入候選分支：

- android/app/src/main/java/tw/vera/nexus/MainActivity.java（保留 APK 專用 WebView 樣式注入）
- android/app/src/main/java/tw/vera/nexus/IncomingActivity.java（保留新版原生接聽畫面）
- android/app/src/main/assets/vera-apk-skin.css（新增保留）
- android/app/src/main/assets/vera-apk-skin.js（新增保留）
- android/app/src/main/res/drawable-nodpi/vera_portrait.webp（新增保留二進位資產）

原 FCM 來電流程與原本的樣式不應因新增自動工作而退回舊版；但合併後的畫面仍須手機人工驗收，不能只依編譯通過宣稱一致。工作完成通知另位於 VeraMessagingService.java，未覆寫上述 MainActivity 與 IncomingActivity 的來電事件處理。

## 修改檔案

| 檔案 | 作用 |
|---|---|
| vera_autowork.py（新增） | 擁有人授權、工作佇列、公開研究、安全範圍、結果、Firebase 通知、下一項建議、手動匯入 API |
| vera_work.py | 在既有摘要結果寫入交易內依授權建立佇列；註冊新增 owner-only 路由 |
| gunicorn.conf.py | 加入預設關閉的背景 worker，保留既有 FCM 排程與摘要 worker |
| vera_push.py | 原 FCM TTL 45 秒不變，只給完成通知增加可指定 24 小時 TTL |
| vera_v3_ui.js | 進度、下一件、已收件提示、手動匯入、授權設定畫面 |
| android/app/src/main/java/tw/vera/nexus/VeraMessagingService.java | 舊 vera_call 流程不變；新增一般工作完成通知，通知不含任何工作內容 |
| android/app/build.gradle | 候選 versionCode 14 與 versionName 0.3.3-candidate；不修改簽署金鑰 |
| test_vera_autowork.py（新增） | 測試預設關閉、權限、去重、敏感工作阻擋、模擬模型、模擬 FCM 與單向匯入 |
| .github/workflows/vera-autowork-candidate.yml（新增） | 無正式憑證、無正式外部 API 的 mock CI；不部署 |
| VERA-AUTOWORK-CHANGE-REPORT.md（本檔） | 明示已實作、未完成和後續驗收要求 |

## 驗收阻塞與風險

1. GitHub CI 必須實際通過 Python compile、Node syntax、現有 regression 及新測試，才可聲稱程式層候選驗收完成；mock 測試不是正式服務驗收。
2. Android 需確認既有已安裝 APK 和候選 APK 包名與 SHA-256 簽章相容；簽章不同不能覆蓋安裝，應先備份，不能要求未確認即卸載舊版。
3. VERA FCM 新型別必須用真實手機測試 App 前景／背景／鎖屏、通知權限、連線中斷、回覆去重。Android 系統強制停止後推播可能無法送達。
4. Render 正式啟用前應先備份持久化 SQLite，確認租約、重試、錯誤碼、加密、模型費用，以及公開內容資料分類。政策開關不會自動處理過去已回傳的舊工作。
5. 自動公開研究需要 OpenAI API；關鍵字偵測不保證涵蓋所有個資。對涉及私人資訊、法律案件、郵件和內部文件的工作一律人工審查。
6. 真正 Sites 的網站程式沒有被存入本 repo，僅有 MCP bridge；本 PR 不增加或刪除任何原 MCP 工具，也不會在 Sites 重新發佈。
7. 任務完成不等於 ChatGPT 一般對話會被自行喚醒。本 PR 自動工作的執行者是 Render 後端，成果在 Render 顯示。

## 尚需後續明確授權

合併、正式部署、調整 Render 環境旗標、在介面啟用自動工作／公開搜尋／通知、發布 Sites、安裝候選 APK，以及任何真實來電或對外動作，都必須經主人確認。

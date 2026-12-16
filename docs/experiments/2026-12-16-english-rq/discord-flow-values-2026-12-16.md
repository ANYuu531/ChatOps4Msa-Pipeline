# Discord 實際執行：流量參數（Bank of Anthos），2026-12-16 23:29–23:37

機器 B 的 bot（重編後 23:29 啟動，`DEPENDENCY_EXAMPLE_REQUESTS_ENABLED=false`），ChatOps4Msa 伺服器 #一般 頻道。
指令由 Claude 透過使用者的 Chrome 送出；之後**沒有再按任何按鈕、沒有填任何值**（原因見最後）。

指令：`/get dependency analysis repo_name:GoogleCloudPlatform/bank-of-anthos namespace:bank-of-anthos entry_url:http://bankofanthos.local:31403/ auth_hint:none`

bot 的訊息（全部是英文，以下照抄重點）：

- 23:29 `DEBUG: analysis mode = runtime`；程式碼抽取完成。
- 23:34 `DEBUG: DeepWiki questions done`；23:35 `DEBUG: K8s runtime data collected`。
- 23:36 Traffic Execution Report：`Target: http://bankofanthos.local:31403/ Steps executed: 2 (each repeated 2x) Transport errors (never reached the service): 2`
- 23:36 `Traffic iteration - coverage after round 1`：`Deterministic runtime coverage: 7/7 service-to-service edges observed (100%). … Data layer (measured separately, TCP): 5/5 datastore edges observed (100%).`
- 23:37 名稱：`1 name(s) in the docs/code do not match any service on the graph`（github）。
- 23:37 **`The traffic generator needs 4 value(s) only you can give`**
  `These could not be derived from the repository's own example requests, and guessing them just 4xx's — which stops the journey before the deep edge is ever crossed. The requests that need them were held back ([WAIT] in the traffic report above), not sent half-filled.`
  - `username — a valid username for login`
  - `password — the password for the username`
  - `recipient — a valid recipient account number different from sender`
  - `amount — a valid positive amount to transfer`
  `Clicking Provide values opens a form. Answer what you know and leave the rest blank; the analysis then re-drives traffic with them automatically.`
- 23:37 `Dependency Analysis - collection done, completeness checked`（Generate report／Pause & supplement）。

## 這次執行能說明什麼、不能說明什麼

- 能說明：關掉第 1 層後，工具把需要值的請求扣住（[WAIT]）、開口要 4 個值，提問全是英文。
- 不能說明：「問人之後覆蓋率由 5/7 升到 7/7」。兩個原因：
  1. 工具自己的流量沒有打到服務（2 個步驟都是 transport error，容器解析不到 `bankofanthos.local`）。
  2. 即使如此覆蓋率第一輪就是 7/7、資料層 5/5——叢集裡已經有別的流量被 Istio 量到（最可能是 Bank of Anthos 自己的 loadgenerator 還在跑，或查詢視窗內還留著先前的流量）。基準已經是滿的，填值之後量不出差別。
- 所以停在這裡，沒有填值。要重現 8/26 的 5/7 → 6/7 → 7/7，需要先停掉 loadgenerator、等量測視窗清空，並讓容器連得到入口。

---

# 第二次執行：2026-12-16 23:43 – 2026-12-17 01:51

第一次的兩個問題先排除：Bank of Anthos 八個 pod 全部 rollout restart（Istio 計數器是累計值、查詢不帶時間視窗，只有 pod 重啟才會歸零）；在 chatops4msa 容器的 `/etc/hosts` 加上 `192.168.100.106 bankofanthos.local`。第 1 層維持關閉。指令與第一次相同。

操作分工：指令、非密碼的值、按鈕由 Claude 透過使用者的 Chrome 操作；**密碼由使用者自己貼進表單**。表單第一次送出失敗（Discord 顯示「出問題了，再試一次」，表單開了約兩小時），重新按 Provide values 後送出成功，所以值是 01:46 才送到。

| 時間 | 事件 | 服務間的邊 | 資料層 |
|---|---|---|---|
| 23:51 | 工具自己跑第一輪：`Steps executed: 7 (each repeated 2x) Transport errors: 0` | **1/5（20%）** | 3/3 |
| 23:52 | `The traffic generator needs 6 value(s) only you can give`：username、password、contactUsername、accountId、recipientAccountId，另 1 個（amount）下一輪問 | | |
| 01:46 | 操作者回答前五個（testuser／密碼／alice／1011226111／1033623433）；bot 回 `Got it — re-driving traffic with: …`，密碼顯示成 `••••••••` | | |
| 01:47 | 自動重跑 | **5/7（71%）** | 5/5 |
| 01:47 | `The traffic generator needs 1 value(s) only you can give`：amount | | |
| 01:48 | 操作者回答 amount = 10，自動重跑（11 個步驟） | 5/7 | 5/5 |
| 01:50 | Pause & supplement → Resume，不給新值再跑一輪（6 個步驟） | 5/7 | 5/5 |

還沒觀測到的兩條：`frontend -> ledgerwriter`、`ledgerwriter -> balancereader`。沒有按 Generate report。

## 讀法

- 分母從 5 變成 7：登入成功前，`userservice` 與 `contacts` 只在文件裡出現、對不上圖上的服務（23:52 的名稱訊息列了 3 個對不上的名稱）；登入後流量打到這兩個服務，圖上多了兩條邊，名稱訊息只剩 github 一個。
- 問人有用的部分：沒有帳號密碼時只看得到 ingress → frontend 一條；給了值之後多觀測到 4 條服務間的邊與 2 條資料層的邊。
- 沒到 7/7 的原因：最後兩條要一筆成功的轉帳。這次流量產生器把轉帳送到 `POST /transactions`（ledgerwriter 自己的路徑），前端沒有這條路由，回 404；前端的轉帳路由是 `/payment`。01:48 與 01:50 兩輪都是同一個錯，流量報告裡「404＝送錯服務」的提示沒有讓它改過來。同兩輪也把 `/balances/...`、`/contacts/...`、`/users` 這些後端路徑送到前端，一樣 404。
- 和 8/26 的差別：8/26 是 5/7 →（密碼、收款帳號）→ 6/7 → 7/7；這次是 1/5 →（六個值）→ 5/7，停住。值都給對了，卡在產生器選錯路徑，不是缺值。流量腳本由 LLM 產生，每次不同。
- 提問、回覆、流量報告全部是英文；操作者的回答是帳號、數字。
- 操作者仍是作者這一邊（使用者＋Claude），不算非作者操作者。

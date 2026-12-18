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

---

# 第三次執行：2026-12-17 02:10 – 02:26（程式 5572ea7，加了入口路由判斷）

準備同第二次：六個服務的 pod rollout restart（兩個資料庫 StatefulSet 這次沒重啟）、容器 hosts、第 1 層關閉。密碼由使用者自己貼。

| 時間 | 事件 | 服務間的邊 | 資料層 |
|---|---|---|---|
| 02:16 | 工具自己跑第一輪 | 1/5 | 3/3 |
| 02:16 | 要 4 個值：username、password、recipient（問的是收款人的使用者名稱）、amount | | |
| 02:18 | 回答 testuser／密碼／alice／10，自動重跑 | | |
| 02:21 | 這一輪仍送後端路徑（`/contacts/testuser`、`/balances/testuser`、`/transactions/testuser`、`POST /transactions`，全 404）；報告末尾出現新的 `Sent to the wrong service (computed, not a guess)`，逐條指名所屬服務 | 5/7 | 5/5 |
| 02:22 | Pause → Resume：轉帳改送 `POST /payment`，回 **400**（Flask 的通用 Bad Request 頁，沒說缺哪個欄位）；三條 GET 後端路徑還在 | 5/7 | 5/5 |
| 02:26 | 再 Resume 一次：所有步驟都是入口服務自己的路由（`/login`、`/home`、`/deposit`、`/payment`、`/logout`），沒有任何後端路徑；`POST /payment`、`POST /deposit` 仍 400 | 5/7 | 5/5 |

## 讀法

- 入口路由判斷有用：提示詞裡那一節第一輪沒被採用，但報告裡逐條指名的標註有效——下一輪轉帳就改送 `/payment`，再下一輪後端路徑全部消失。
- 還沒到 7/7 的原因換了一個：路徑對了，內容被拒絕。`/payment` 的處理函式讀表單欄位 `account_num`、`amount`、`uuid`（`src/frontend/frontend.py:220–238`），產生器不知道欄位名稱，Flask 的 400 也不說。這些名稱第 1 層（repo 自己的範例請求）本來會給，這個實驗把它關了。
- 另外這次問的是「收款人的使用者名稱」，而 `/payment` 要的是收款帳號；欄位名稱對了之後這個值還會被拒絕一次。

## 第三次之後的修改（2026-12-17，尚未在機器 B 重跑）

欄位名稱改成從原始碼讀，跟路由一樣交給產生器：入口路由那一節每條路由後面列出「處理函式讀哪些欄位」，路由回 400 時報告再列一次。

- 七種語言都有規則（`src/main/resources/treesitter/*.scm` 的 `http-input`）：Python（Flask 的 `request.form[...]`、FastAPI 的 `Form(...)` 與模型參數）、Java（`@RequestParam`／`@RequestBody` 等 Spring 與 JAX-RS 標註、Servlet 的 `getParameter`）、Kotlin、C#（`[FromBody]`／`[FromQuery]`、`Request.Form[...]`）、Go（`FormValue`、`Query().Get`、`BindJSON(&x)`、`json.NewDecoder(r.Body).Decode(&x)`）、JavaScript／TypeScript（`req.body.x`、解構）、PHP（`$_POST[...]`、Laravel／Symfony 的 request 物件）。
- 內容綁到型別的（`@RequestBody Transaction`、Go 的 struct）展開成該型別的欄位；Go 用 struct tag 的名稱。
- 路由和處理函式分開寫的（Go 的 `HandleFunc("/cart", svc.addToCart)`、Express、Laravel）用處理函式名稱對回路由。
- 順帶修正：Java／Kotlin／C# 類別層級的路由前綴接到方法的路徑上（`/api/orders` ＋ `@PostMapping` → `POST /api/orders`）；Go 的 `baseUrl+"/cart"` 認得出路由。
- 真實原始碼上看過的：Bank of Anthos frontend（`/payment` 讀 `account_num, contact_account_num, contact_label, amount, uuid`）、ledgerwriter（`POST /transactions` 的 JSON 欄位）、Online Boutique frontend（Go，結帳 10 個表單欄位）、train-ticket ts-order-service、ecommerce order-service、robot-shop user（`POST /login` 讀 `name, password`）。C#、Kotlin、PHP 只有單元測試、沒有在真實專案上看過。
- 沒做的：繼承與巢狀型別的欄位、NestJS 的參數裝飾器、Django 的 `urls.py`、JAX-RS 沒有標註的內容參數。讀不出來時不輸出欄位，行為同修改前。
- 23 個系統逐邊回歸：相同 23、不同 0（這些規則不產生邊）。測試 503 個、0 失敗。


---

# 第四次執行：2026-12-17 09:02 – 09:19（程式 4a1a872，加了處理函式讀的欄位）

準備同前：pod rollout restart、容器 hosts、第 1 層關閉。密碼由使用者自己貼。

| 時間 | 事件 | 服務間的邊 | 資料層 |
|---|---|---|---|
| 09:11 | 工具自己跑第一輪（3 個步驟） | 1/5 | 3/3 |
| 09:11 | 要 4 個值：username、password、recipient（仍問收款人的使用者名稱）、amount | | |
| 09:13 | 回答 testuser／密碼／alice／10，自動重跑 | | |
| 09:14 | 13 個步驟：後端路徑仍在（404，報告逐條指名）；同一輪就送了 `POST /payment`，回 **200**；`POST /deposit` 回 500 | **6/7（86%）** | 5/5 |
| 09:16 | Pause → Resume：`POST /payment` 200；工具改問 `csrf_token`（登出表單用，與缺的邊無關，沒回答） | 6/7 | 5/5 |
| 09:19 | 再 Resume：同上 | 6/7 | 5/5 |

還沒觀測到的一條：`ledgerwriter -> balancereader`。沒有按 Generate report。

## 讀法

- 欄位名稱有用：第三次 `POST /payment` 三輪都回 400；這次第一輪重跑就回 200，`frontend -> ledgerwriter` 觀測到，5/7 變 6/7。
- 沒到 7/7 的原因：ledgerwriter 要驗證通過才會向 balancereader 查餘額，收款人給的是 `alice`、不是帳號，在驗證就被擋下。這和 8/26 那次 6/7 的情況相同（收款帳號不對）。
- 8/26 工具有重問、這次沒有：前端對被拒絕的轉帳不回錯誤碼，而是轉址到 `/home?msg=Payment failed…`，執行器跟著轉址，報告裡只有 `[200]`。產生器看不到這筆失敗與原因，三輪送同一筆，還把提問用在 `csrf_token` 上。
- 這次仍看到的問題：後端路徑沒有像第三次那樣在兩輪內消失（09:19 還有四條 404），每輪都被標註、下一輪又出現。

## 第四次之後的修改（尚未在機器 B 重跑）

執行器把「轉址後實際停在哪裡」寫進報告（`redirected to: /home?msg=Payment failed: …`），讀法說明加一條。這是執行器本來就有的事實，不是新的規則；只在最終網址與送出的網址不同時出現。測試 504 個、0 失敗。

---

# 第五次執行：2026-12-17 09:30 – 09:51（程式 12598b2，報告多了「轉址後停在哪裡」）

準備同前。密碼由使用者自己貼；其餘的值由 Claude 填並送出。

| 時間 | 事件 | 服務間的邊 | 資料層 |
|---|---|---|---|
| 09:36 | 工具自己跑第一輪 | 1/5 | 3/3 |
| 09:36 | 要 4 個值：username、password、accountId（查餘額與交易用的帳號）、recipientUsername | | |
| 09:37 | 回答 testuser／密碼／1011226111／alice，自動重跑 | | |
| 09:38 | 10 個步驟全是登入＋後端路徑（404，逐條標註），沒有送 `/payment` | 5/7 | 5/5 |
| 09:40 | Resume：後端路徑全部消失；`POST /payment` 保留不送，改問 **`contact_account_num`**（既有聯絡人的收款帳號，名稱來自處理函式讀的欄位） | 5/7 | 5/5 |
| 09:42 | 回答 1033623433，自動重跑：`POST /payment` 200，報告出現 `redirected to: /home?msg=Payment failed: can't send to self` | **6/7** | 5/5 |
| 09:44 | Resume：`POST /payment` 保留不送，問 `uuid_payment`、`uuid_deposit` | 6/7 | 5/5 |
| 09:46 | 回答兩個 UUID，自動重跑（09:47）：仍是 `can't send to self` | 6/7 | 5/5 |
| 09:49 | Resume：問 **`recipient_account_num`**——`a different recipient account number (not the same as accountId) to avoid 'can't send to self' error` | 6/7 | 5/5 |
| 09:50 | 回答 1033623433（同一個帳號，第二次），自動重跑（09:51）：仍是 `can't send to self` | 6/7 | 5/5 |

還沒觀測到的一條：`ledgerwriter -> balancereader`。沒有按 Generate report。第 09:40 那次 Provide values 第一次按下去顯示「此交互失敗」，再按一次才開。

## 讀法

- 這次修改有用的部分：失敗原因進了報告，產生器讀到後照著它重問（09:49 的問句直接引用 `can't send to self`）。第四次沒有這一行時，工具問的是不相干的 `csrf_token`。
- 沒到 7/7 的原因：收款帳號給了兩次，轉帳還是轉給自己。處理函式是 `recipient = request.form['account_num']`，只有 `account_num` 等於 `add` 時才改用 `contact_account_num`。產生器把 testuser 自己的帳號放在 `account_num`，把收款帳號放在 `contact_account_num`（第二次放在處理函式根本不讀的 `recipient_account_num`）。欄位名稱 `account_num` 看不出它是收款人；原始碼裡看得出來（讀出來的值被指定給 `recipient`）。
- 五次執行的最高值：第二、三次 5/7，第四、五次 6/7。8/26 那次的 7/7 這幾次都沒有重現。
- 後端路徑：第一輪重跑仍全送後端路徑，被標註後下一輪全部消失（與第三次相同，與第四次不同）。

## 第五次之後的修改（尚未在機器 B 重跑）

欄位多帶一項事實：讀出來的值被指定給哪個變數。Bank of Anthos 的 `/payment` 現在列成 `account_num (as recipient), contact_account_num (as recipient), contact_label (as label), amount (as user_input), uuid`。七種語言都有規則（指定敘述，或標註綁定的參數名稱）；變數名稱和欄位名稱相同時不寫。只有欄位直接被指定給變數時才讀得到，經過函式呼叫或運算的不算。測試 505 個、0 失敗；23 個系統逐邊回歸相同 23、不同 0。

---

# 第六次執行：2026-12-17 10:09 – 10:21（程式 2c49229，欄位帶上「被當成什麼用」）

準備同前。密碼由使用者自己貼；其餘的值由 Claude 填並送出。

| 時間 | 事件 | 服務間的邊 | 資料層 |
|---|---|---|---|
| 10:15 | 工具自己跑第一輪 | 1/5 | 3/3 |
| 10:15 | 要 3 個值：username、password、recipientUsername | | |
| 10:17 | 回答 testuser／密碼／alice，自動重跑 | | |
| 10:18 | 10 個步驟：登入、後端路徑（404，逐條標註）、`POST /payment` 回 400 | 5/7 | 5/5 |
| 10:19 | Resume：`POST /payment` 保留不送，要 4 個值——`account_num`（recipient account number for payment）、`contact_account_num`（recipient contact account number for payment）、`contact_label`、`uuid` | 5/7 | 5/5 |
| 10:21 | 回答 1033623433／1033623433／Alice／一個 UUID，自動重跑：`POST /payment` 200，`redirected to: /home?msg=Payment successful` | **7/7（100%）** | 5/5 |

`Every service-to-service edge has already been exercised by traffic.` 沒有按 Generate report。

## 讀法

- 這次到 7/7。操作者共回答兩次：第一次帳號、密碼、收款人的使用者名稱（1/5 → 5/7），第二次收款帳號等四個欄位（5/7 → 7/7）。
- 第二次的問句用的是處理函式讀的欄位名稱，而且把 `account_num` 說成 recipient account number——這是原始碼裡 `recipient = request.form['account_num']` 的那個變數名稱。第五次沒有這項資訊時，產生器把自己的帳號放進 `account_num`，收款帳號給了兩次仍轉給自己。
- 轉帳成功是從報告看出來的（`Payment successful`），不是只看狀態碼。
- 六次執行（都關掉第 1 層）：第二、三次 5/7，第四、五次 6/7，第六次 7/7。每次之間改的都是「把程式拿得到的事實交給產生器」：入口服務有哪些路由（第三次前）、處理函式讀哪些欄位（第四次前）、轉址後停在哪裡（第五次前）、欄位被當成什麼用（第六次前）。提示詞裡沒有加任何 Bank of Anthos 專屬的規則。
- 限制：只有一次 7/7，流量腳本由 LLM 產生、每次不同，沒有重複量過成功率。操作者是作者這一邊（使用者＋Claude），不算非作者操作者。

---

# 第七次執行：2026-12-17 10:27 – 10:42（程式 2c49229，**第 1 層開啟**）

容器內 `DEPENDENCY_EXAMPLE_REQUESTS_ENABLED=true`（使用者在機器 B 確認）。pod 重啟後執行。

| 時間 | 事件 | 服務間的邊 | 資料層 |
|---|---|---|---|
| 10:34 | 工具自己跑第一輪 | 1/5 | 3/3 |
| 10:34 | 要 4 個值：username、password、account_num（自己的帳號）、recipient_account_num | | |
| 10:35 | 回答 testuser／密碼／1011226111／1033623433，自動重跑（10:36） | 5/7 | 5/5 |
| 10:36 | 要 2 個值：`csrf_token`（CSRF token extracted from /home page HTML form）、`uuid` | | |
| 10:37 | 回答 uuid，csrf_token 留空（這個應用程式沒有 CSRF token），自動重跑：`POST /payment` 保留不送，等 csrf_token | 5/7 | 5/5 |
| 10:42 | Pause → Resume：仍然只問 csrf_token | 5/7 | 5/5 |

停在 5/7。沒有按 Generate report。（10:39 有一次誤點到 Provide values，開出的空表單已取消、沒有送出。）

## 讀法

- 第 1 層開著，第一輪仍是 1/5、仍要問帳密：repo 的範例請求裡沒有這個部署的密碼。
- 卡住的原因是新的：產生器要一個不存在的值（`csrf_token`），並把轉帳保留到有答案為止。`/payment` 的處理函式讀的欄位裡沒有這一項，操作者也給不出來；留空之後工具每一輪都重問同一個值。第四次也出現過（當時問的是登出用的 csrf_token，沒有擋住轉帳）。
- 第六次的 7/7 沒有在這一次重現。兩次用的是同一版程式；差別只在產生器這次多要了一個值。

---

## 第七次之後的修改（2026-12-18，尚未在機器 B 重跑）

七次執行只有一次到 7/7。同一版程式結果不同，差別都出在流量產生器（LLM）每次寫出的腳本不一樣。這次的修改方向是：程式已經知道的事不再交給產生器決定，交給它的資料只留程式算出來的事實。溫度本來就是 0，沒有動。

**一、程式直接決定、不再由產生器決定的事**

- 操作者留空的值：表單送出時留空，記成「沒有這個值」。之後不再問，帶這個值的欄位從請求拿掉，請求照送。第七次的 `csrf_token` 留空後每輪重問，就是這一項。產生器下一輪會看到「問過、使用者說沒有」的清單。
- 處理函式不讀的欄位：入口路由的處理函式讀哪些欄位已經從原始碼讀出來；產生器要問的值如果只用在一個處理函式不讀的欄位上，程式把欄位拿掉、不問、請求照送，並在執行報告寫明拿掉了什麼和依據（例如 `POST /payment reads account_num, …, not csrf_token`）。值出現在網址或標頭、或該路由的欄位沒讀到時不處理。
- 第一輪就知道入口服務：產生第一份腳本之前先送一個 `GET /`，量到入口服務後，第一輪的提示詞就帶「入口網址有哪些路由、各讀哪些欄位」。以前這段第二輪才有，第一輪是從整個 repo 的端點裡挑。

**二、缺的邊對到要送的路由**

以前給產生器的是「缺 frontend→ledgerwriter」和一份路由清單，哪個路由會造成這條邊由它自己推。現在從原始碼讀：圖上每條邊都有出處（例如 `frontend.py:663`，位址被存進 `app.config["TRANSACTIONS_URI"]` 的那一行），程式從這一行找到用到這個名字的函式，再往上找同一個檔案裡呼叫它的函式，直到路由的處理函式。Bank of Anthos 的 checkout 上讀出來的是：

| 邊 | 讀出的路由 |
|---|---|
| frontend → ledgerwriter | `/payment`、`/deposit` |
| frontend → userservice | `/login`、`/signup` |
| frontend → balancereader | `/`、`/home` |
| frontend → transactionhistory | `/`、`/home` |
| frontend → contacts | `/`、`/home`、`/payment`、`/deposit` |
| ledgerwriter → balancereader | ledgerwriter 自己的 `POST /transactions`；frontend 經 `/payment`、`/deposit` 呼叫 ledgerwriter |

七種語言都有函式範圍的規則。限制：只看同一個檔案。位址在一個檔案宣告、在另一個檔案使用的（train-ticket 的 controller 呼叫另一個檔案的 service 類別、Online Boutique 的 handler 與連線設定分檔、piggymetrics 的 Feign client）讀不到，這時不輸出，產生器照舊自己推。試過的五個系統裡，Bank of Anthos 和 robot-shop 讀得到，另外三個讀不到。「讀得到」表示處理函式的程式裡有這個呼叫，不表示每個請求都會走到；例如轉給自己時 ledgerwriter 不會問 balancereader，這一步仍要靠欄位用途（`account_num (as recipient)`）。

**三、交給產生器的資料與指令**

- 補充輪拿掉兩份由另一個 LLM 寫的摘要（完整性檢查、文件摘要），留下程式算的缺邊、缺邊對路由、入口路由、執行報告、已提供／不存在的值，並排在最前面。Kubernetes 路由摘要還留著，閘道型系統要靠它知道路徑前綴。
- 入口服務讀表單欄位時，「用表單送、登入回的是轉址和 cookie」這段說明由程式附在入口路由後面，不再讓產生器自己判斷前端是閘道還是網頁。入口服務不知道時，提示詞才退回原本那段判斷。
- 提示詞改寫：原本「絕不送會 4xx 的猜測」「問人是最後手段」「帳密一定要問」三條互相拉扯，改成一張由上往下、遇到第一條符合就停的清單（已提供→使用者說沒有→處理函式不讀→範例請求→從回應擷取→帳密要問→操作者知道的值要問→標成到不了）。範例改成同時示範 JSON 和表單兩種內容。282 行縮成 220 行。

**沒有照原本說的做的一項**：原本打算「腳本不合就退回讓產生器重產一次」。改成程式直接修正並把修正寫進執行報告，因為重產等於再抽一次 LLM，又多一個會變的地方。

測試 519 個、0 失敗（新增 `ScenarioCheckTest`、`RouteReachTest`，`EntryRoutesTest` 加兩個）；23 個系統逐邊回歸相同 23、不同 0。

**還沒驗證的**：以上都沒有經過真的 LLM。提示詞改寫和拿掉兩份摘要對其他系統的影響、Bank of Anthos 的成功率，都要在機器 B 連跑幾次才知道。


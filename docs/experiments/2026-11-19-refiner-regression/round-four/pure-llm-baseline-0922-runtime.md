# Pure LLM vs the grounded pipeline

- archive: `docs/experiments/archives/824657585331372043-1790044430313.json` (GoogleCloudPlatform/bank-of-anthos, runtime)
- model: `gpt-4.1-mini`, temperature 0; 26 questions × 4 arms
- routing: T/M/H 0.51/0.10/0.80; question-refiner=true, band 0.06/0.02
- `depweaver-before` is the pipeline as it was until 2026-11-12 (router, else planner); `depweaver` adds the question refiner. When both run the same queries the answer is the same call, asked once.
- gold answers: the graph query engine's own result for the labelled query
- report given to arm 1: 19775 of 19775 characters

Precision, recall and F1 are over the 7 questions whose graph answer names at least one node. The 3 whose graph answer is "nothing" are **not** scored automatically — counting names cannot tell a useful "they are unrelated, X and Y are the ones that use it" from a list of everything — they are read by hand in the detail below; the last column is how many services each arm named there beyond the ones the question itself spells.

| arm | precision | recall | F1 | off-graph names / question | of those, not in the report | names beyond the question, "nothing" questions |
|---|---|---|---|---|---|---|
| report-only | 0.980 | 0.907 | 0.936 | 0.00 | 0.00 | 8, 8, 2 |
| rag | 0.980 | 0.867 | 0.914 | 0.20 | 0.00 | 1, 8, 0 |
| depweaver-before | 1.000 | 1.000 | 1.000 | 0.00 | 0.00 | 0, 0, 0 |
| depweaver | 1.000 | 1.000 | 1.000 | 0.00 | 0.00 | 0, 0, 0 |
| depweaver, reply only | 1.000 | 1.000 | 1.000 | 0.00 | 0.00 | 0, 0, 0 |

## Hold-out sentences

16 sentences of the 2026-09-14 router hold-out for this project: one expected intent, a non-empty node set as the engine's answer for it. They were written to be phrased unlike the router's examples; the refiner had a say on **9** of them and the queries that were run differ on **1**. Kept apart from the table above so that one stays comparable with the earlier rounds.

| arm | precision | recall | F1 | off-graph names / question | of those, not in the report | names beyond the question, "nothing" questions |
|---|---|---|---|---|---|---|
| report-only | 0.909 | 0.946 | 0.915 | 0.13 | 0.06 | — |
| rag | 0.988 | 0.911 | 0.942 | 0.69 | 0.13 | — |
| depweaver-before | 1.000 | 1.000 | 1.000 | 0.00 | 0.00 | — |
| depweaver | 1.000 | 0.988 | 0.993 | 0.00 | 0.00 | — |
| depweaver, reply only | 1.000 | 0.988 | 0.993 | 0.00 | 0.00 | — |

- chat calls: 111 (395875 prompt + 11418 completion tokens)

## What the refiner changed

Of 26 questions: a rewording was tried on 9 unsure ones and used on 8; a second opinion was asked on 2 marginal routes and overruled 0; **the queries that were run differ on 1**. On every other question `depweaver` and `depweaver-before` are the same answer.

| question | router alone | what the refiner did | queries before | queries now |
|---|---|---|---|---|
| frontend 會呼叫哪些服務？ | dependencies-of 0.81 (next dependents-of 0.69) | untouched (confident, outside the band) | [dependencies-of(frontend)] | same |
| Which services call ledgerwriter? | dependents-of 0.90 (next dependencies-of 0.85) | untouched (confident, outside the band) | [dependents-of(ledgerwriter)] | same |
| 如果 accounts-db 掛掉，哪些服務會受影響？ | impact-of 0.70 (next dependents-of 0.64) unsure (unsure) | rewritten: "如果 accounts-db 掛了會影響誰？" → impact-of 1.00 (next dependents-of 0.59) | [impact-of(accounts-db)] | same |
| What has to be running before frontend can serve a request? | startup-needs 0.81 (next dependents-of 0.56) | untouched (confident, outside the band) | [startup-needs(frontend)] | same |
| 哪些服務會直接存取資料庫？ | db-users 0.86 (next dependencies-of 0.56) | untouched (confident, outside the band) | [db-users()] | same |
| Which dependencies were never confirmed by runtime traffic? | uncovered 0.82 (next uncovered 0.54) | untouched (confident, outside the band) | [uncovered(), unobserved-edges()] | same |
| 圖上有哪些節點其實沒有部署起來？ | undeployed 0.62 (next deploy-order 0.51) | second opinion AGREE → route stands | [undeployed()] | same |
| List every external host this system talks to. | externals 0.66 (next dependencies-of 0.34) | untouched (confident, outside the band) | [externals()] | same |
| 部署順序應該怎麼排？ | deploy-order 0.76 (next undeployed 0.53) | untouched (confident, outside the band) | [deploy-order()] | same |
| transactionhistory 和 ledger-db 之間有沒有關係？ | path 0.74 (next subgraph 0.58) | untouched (confident, outside the band) | [path(transactionhistory, ledger-db)] | same |
| ledgerwriter 往下會連到哪些元件？ | dependencies-of 0.63 (next startup-needs 0.53) | second opinion AGREE → route stands | [dependencies-of(ledgerwriter)] | same |
| list everything frontend sends requests to | path 0.60 (next dependencies-of 0.59) unsure (unsure) | untouched (the step does not apply) → planner | [dependencies-of(frontend)] | same |
| balancereader 的請求是從哪些服務來的？ | dependents-of 0.73 (next dependencies-of 0.69) unsure (unsure) | rewritten: "balancereader 的上游是誰？" → dependents-of 1.00 (next dependencies-of 0.86) | [dependents-of(balancereader)] | same |
| name the services that send requests into userservice | dependents-of 0.76 (next dependencies-of 0.73) unsure (unsure) | rewritten: "which services use userservice?" → dependents-of 1.00 (next dependencies-of 0.94) | [dependents-of(userservice)] | same |
| accounts-db 當機的話，前端哪些功能會受牽連？ | path 0.63 (next dependents-of 0.62) unsure (unsure) | rewritten: "accounts-db 出問題誰會受影響？" → impact-of 1.00 (next path 0.53) | [impact-of(accounts-db)] | **[impact-of(accounts-db), impact-of(frontend)]** |
| if ledger-db went offline, which services would feel it? | impact-of 0.63 (next dependents-of 0.62) unsure (unsure) | rewritten: "if ledger-db is unavailable, what stops working?" → impact-of 1.00 (next dependents-of 0.61) | [impact-of(ledger-db)] | same |
| balancereader 開起來之前，哪些依賴要先就緒？ | startup-needs 0.66 (next dependents-of 0.65) unsure (unsure) | rewritten: "balancereader 啟動前需要哪些東西在跑？" → startup-needs 1.00 (next dependencies-of 0.60) | [startup-needs(balancereader)] | same |
| before starting transactionhistory, what needs to be healthy? | startup-needs 0.70 (next dependents-of 0.54) | untouched (confident, outside the band) | [startup-needs(transactionhistory)] | same |
| 從 istio-ingressgateway 進來的請求要怎樣才會走到 accounts-db？ | path 0.75 (next dependents-of 0.54) | untouched (confident, outside the band) | [path(istio-ingressgateway, accounts-db)] | same |
| trace the hops between contacts and accounts-db | path 0.54 (next dependents-of 0.47) unsure (unsure) | rewritten: "is there a path from contacts to accounts-db?" → path 1.00 (next dependents-of 0.50) | [path(contacts, accounts-db)] | same |
| Istio 監測到有請求經過的依賴是哪幾條？ | observed-edges 0.60 (next externals 0.48) | untouched (confident, outside the band) | [observed-edges()] | same |
| show the edges backed by live mesh telemetry | observed-edges 0.47 (next uncovered 0.47) unsure (unsure) | rewritten: "list the observed edges" → observed-edges 1.00 (next uncovered 0.62) | [observed-edges()] | same |
| 哪幾個服務背後有掛資料庫？ | db-users 0.81 (next dependencies-of 0.60) | untouched (confident, outside the band) | [db-users()] | same |
| which services open connections to accounts-db or ledger-db? | path 0.74 (next dependents-of 0.71) unsure (unsure) | rewording rejected (rewrite drifts from the question) → planner | [db-users()] | same |
| 要從零把整套系統架起來，順序該怎麼安排？ | deploy-order 0.57 (next startup-needs 0.44) | untouched (confident, outside the band) | [deploy-order()] | same |
| give me a rollout sequence that respects the dependencies | deploy-order 0.60 (next externals 0.45) | untouched (confident, outside the band) | [deploy-order()] | same |

## Every question

### frontend 會呼叫哪些服務？

- gold (dependencies-of): [frontend, ledgerwriter, balancereader, transactionhistory, userservice, contacts]
- plan: router dependencies-of 0.81 (next dependents-of 0.69) → [dependencies-of(frontend)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告，frontend 會呼叫以下服務：
> 
> - ledgerwriter
> - balancereader
> - transactionhistory
> - userservice
> - contacts
> 
> 這些呼叫都是同步的 HTTP 服務呼叫，且在運行時有觀察到請求流量。

**rag** — P 1.00, R 0.83, off-graph names 0 (not in the report either: 0)

> 根據報告，frontend 會呼叫以下服務：
> 
> - userservice
> - ledgerwriter
> - contacts
> - balancereader
> 
> 這些呼叫都是透過 HTTP 協議進行，且在運行時有觀察到相關請求。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中圖譜事實，frontend 服務會呼叫以下五個服務，且這些呼叫在執行期都有被觀察到：
> 
> - ledgerwriter（同步 HTTP 呼叫，觀察到 6 次請求）
> - balancereader（同步 HTTP 呼叫，觀察到 14 次請求）
> - transactionhistory（同步 HTTP 呼叫，觀察到 14 次請求）
> - userservice（同步 HTTP 呼叫，觀察到 4 次請求）
> - contacts（同步 HTTP 呼叫，觀察到 14 次請求）
> 
> 這些呼叫的證據來自 Istio 的執行期流量指標與程式碼及文件的宣告。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中圖譜事實，frontend 服務會呼叫以下五個服務，且這些呼叫在執行期都有被觀察到：
> 
> - ledgerwriter（同步 HTTP 呼叫，觀察到 6 次請求）
> - balancereader（同步 HTTP 呼叫，觀察到 14 次請求）
> - transactionhistory（同步 HTTP 呼叫，觀察到 14 次請求）
> - userservice（同步 HTTP 呼叫，觀察到 4 次請求）
> - contacts（同步 HTTP 呼叫，觀察到 14 次請求）
> 
> 這些呼叫的證據來自 Istio 的執行期流量指標與程式碼及文件的宣告。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中圖譜事實，frontend 服務會呼叫以下五個服務，且這些呼叫在執行期都有被觀察到：
> 
> - ledgerwriter（同步 HTTP 呼叫，觀察到 6 次請求）
> - balancereader（同步 HTTP 呼叫，觀察到 14 次請求）
> - transactionhistory（同步 HTTP 呼叫，觀察到 14 次請求）
> - userservice（同步 HTTP 呼叫，觀察到 4 次請求）
> - contacts（同步 HTTP 呼叫，觀察到 14 次請求）
> 
> 這些呼叫的證據來自 Istio 的執行期流量指標與程式碼及文件的宣告。

### Which services call ledgerwriter?

- gold (dependents-of): [frontend, ledgerwriter]
- plan: router dependents-of 0.90 (next dependencies-of 0.85) → [dependents-of(ledgerwriter)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the dependency analysis report, the service that calls ledgerwriter is:
> 
> - frontend
> 
> This is confirmed by runtime-observed synchronous invocation evidence showing frontend -> ledgerwriter calls. No other services are documented or observed calling ledgerwriter.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service calls ledgerwriter. This is a direct HTTP call documented and observed at runtime with high confidence.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter. This call is synchronous HTTP, observed at runtime with 6 requests recorded (istio_requests_total metric). No other services call ledgerwriter according to the graph facts.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter. This call is synchronous HTTP, observed at runtime with 6 requests recorded (istio_requests_total metric). No other services call ledgerwriter according to the graph facts.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter. This call is synchronous HTTP, observed at runtime with 6 requests recorded (istio_requests_total metric). No other services call ledgerwriter according to the graph facts.

### 如果 accounts-db 掛掉，哪些服務會受影響？

- gold (impact-of): [istio-ingressgateway, frontend, userservice, contacts, accounts-db]
- plan: router after rewrite "如果 accounts-db 掛了會影響誰？" impact-of 1.00 (next dependents-of 0.59) → [impact-of(accounts-db)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.60, off-graph names 0 (not in the report either: 0)

> 根據報告，accounts-db 是用來儲存使用者帳戶資訊和聯絡資料的資料庫。runtime 觀察到以下服務有與 accounts-db 的直接資料庫連線：
> 
> - userservice
> - contacts
> 
> 因此，如果 accounts-db 掛掉，userservice 和 contacts 這兩個服務會受到影響，因為它們依賴 accounts-db 來存取帳戶和聯絡人資料。其他服務則沒有直接依賴 accounts-db 的證據。

**rag** — P 1.00, R 0.60, off-graph names 0 (not in the report either: 0)

> 如果 accounts-db 掛掉，會受影響的服務有：
> 
> - userservice：依賴 accounts-db 作為資料庫來儲存使用者帳戶資訊，且在執行時有 TCP 連線被觀察到。
> - contacts：依賴 accounts-db 作為資料庫來儲存使用者聯絡資訊，且在執行時有 TCP 連線被觀察到。
> 
> 這兩個服務都直接呼叫 accounts-db，且依賴其資料庫功能，因此 accounts-db 掛掉會影響這兩個服務的正常運作。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 如果 accounts-db 掛掉，會受影響的服務有 4 個，依距離深度排序：
> 
> - 深度 1：userservice、contacts
> - 深度 2：frontend
> - 深度 3：istio-ingressgateway
> 
> 這表示這些服務直接或間接依賴 accounts-db，accounts-db 故障會影響它們的正常運作。（根據圖譜事實）

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 如果 accounts-db 掛掉，會受影響的服務有 4 個，依距離深度排序：
> 
> - 深度 1：userservice、contacts
> - 深度 2：frontend
> - 深度 3：istio-ingressgateway
> 
> 這表示這些服務直接或間接依賴 accounts-db，accounts-db 故障會影響它們的正常運作。（根據圖譜事實）

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 如果 accounts-db 掛掉，會受影響的服務有 4 個，依距離深度排序：
> 
> - 深度 1：userservice、contacts
> - 深度 2：frontend
> - 深度 3：istio-ingressgateway
> 
> 這表示這些服務直接或間接依賴 accounts-db，accounts-db 故障會影響它們的正常運作。（根據圖譜事實）

### What has to be running before frontend can serve a request?

- gold (startup-needs): [frontend, ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: router startup-needs 0.81 (next dependents-of 0.56) → [startup-needs(frontend)]
- plan before the refiner: the same queries

**report-only** — P 0.86, R 0.75, off-graph names 0 (not in the report either: 0)

> Before the frontend can serve a request, the following services and components must be running and ready, as they are runtime-observed dependencies of the frontend:
> 
> 1. **ledgerwriter** - The frontend calls ledgerwriter to process and validate financial transactions.
> 2. **balancereader** - The frontend calls balancereader to provide current account balance information.
> 3. **transactionhistory** - The frontend calls transactionhistory to retrieve past financial transactions.
> 4. **userservice** - The frontend calls userservice for authentication and user account management.
> 5. **contacts** - The frontend calls contacts to manage relationships between user accounts for fund transfers.
> 
> Additionally, the **istio-ingressgateway** must be running as it routes incoming requests to the frontend.
> 
> All these services are observed running with ready pods in the namespace, and their endpoints are available.
> 
> In summary, before frontend can serve a request, the following must be running and ready:
> - istio-ingressgateway
> - ledgerwriter
> - balancereader
> - transactionhistory
> - userservice
> - contacts

**rag** — P 0.86, R 0.75, off-graph names 0 (not in the report either: 0)

> Before the frontend can serve a request, the istio-ingressgateway must be running because it acts as the ingress gateway to the frontend. This is confirmed by the runtime-observed edge from istio-ingressgateway to frontend with a high confidence level and observed request counts.
> 
> Additionally, the frontend depends on several backend services to fulfill its requests, as evidenced by runtime-observed synchronous calls from frontend to these services:
> - userservice
> - balancereader
> - ledgerwriter
> - contacts
> - transactionhistory
> 
> These backend services should be running and reachable for the frontend to fully serve requests.
> 
> In summary, the following must be running before frontend can serve a request:
> 1. istio-ingressgateway (ingress gateway)
> 2. Backend services: userservice, balancereader, ledgerwriter, contacts, transactionhistory

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running (in implied startup order from deepest tier first):
> 
> - Databases (tier 4):
>   - ledger-db
>   - accounts-db
> 
> - Services (tier 3 and 2):
>   - balancereader (tier 3)
>   - ledgerwriter (tier 2)
>   - transactionhistory (tier 2)
>   - userservice (tier 2)
>   - contacts (tier 2)
> 
> These are all transitively needed by frontend (tier 1) to function fully, as confirmed by runtime-observed dependencies in the bank-of-anthos namespace.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running (in implied startup order from deepest tier first):
> 
> - Databases (tier 4):
>   - ledger-db
>   - accounts-db
> 
> - Services (tier 3 and 2):
>   - balancereader (tier 3)
>   - ledgerwriter (tier 2)
>   - transactionhistory (tier 2)
>   - userservice (tier 2)
>   - contacts (tier 2)
> 
> These are all transitively needed by frontend (tier 1) to function fully, as confirmed by runtime-observed dependencies in the bank-of-anthos namespace.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running (in implied startup order from deepest tier first):
> 
> - Databases (tier 4):
>   - ledger-db
>   - accounts-db
> 
> - Services (tier 3 and 2):
>   - balancereader (tier 3)
>   - ledgerwriter (tier 2)
>   - transactionhistory (tier 2)
>   - userservice (tier 2)
>   - contacts (tier 2)
> 
> These are all transitively needed by frontend (tier 1) to function fully, as confirmed by runtime-observed dependencies in the bank-of-anthos namespace.

### 哪些服務會直接存取資料庫？

- gold (db-users): [ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: router db-users 0.86 (next dependencies-of 0.56) → [db-users()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告，以下服務會直接存取資料庫：
> 
> 1. userservice 直接存取 accounts-db 資料庫  
> 2. contacts 直接存取 accounts-db 資料庫  
> 3. ledgerwriter 直接存取 ledger-db 資料庫  
> 4. balancereader 直接存取 ledger-db 資料庫  
> 5. transactionhistory 直接存取 ledger-db 資料庫  
> 
> 這些關係均有高信心的運行時 TCP 連線證據支持。

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告內容，以下服務會直接存取資料庫：
> 
> 1. userservice 直接存取 accounts-db 資料庫，用於儲存使用者帳戶資訊。
> 2. contacts 直接存取 accounts-db 資料庫，用於儲存使用者聯絡資訊。
> 3. ledgerwriter 直接存取 ledger-db 資料庫，用於記錄金融交易。
> 4. transactionhistory 直接存取 ledger-db 資料庫。
> 5. balancereader 直接存取 ledger-db 資料庫。
> 
> 這些服務與資料庫之間的連線均有高信心的運行時 TCP 連線觀察證據。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖與執行期觀察，以下服務會直接存取資料庫：
> 
> - ledgerwriter → ledger-db
> - balancereader → ledger-db
> - transactionhistory → ledger-db
> - userservice → accounts-db
> - contacts → accounts-db
> 
> 這些連線皆為直接呼叫（direct_call），且在執行期均有 TCP 連線被觀察到，證實其直接存取資料庫。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖與執行期觀察，以下服務會直接存取資料庫：
> 
> - ledgerwriter → ledger-db
> - balancereader → ledger-db
> - transactionhistory → ledger-db
> - userservice → accounts-db
> - contacts → accounts-db
> 
> 這些連線皆為直接呼叫（direct_call），且在執行期均有 TCP 連線被觀察到，證實其直接存取資料庫。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖與執行期觀察，以下服務會直接存取資料庫：
> 
> - ledgerwriter → ledger-db
> - balancereader → ledger-db
> - transactionhistory → ledger-db
> - userservice → accounts-db
> - contacts → accounts-db
> 
> 這些連線皆為直接呼叫（direct_call），且在執行期均有 TCP 連線被觀察到，證實其直接存取資料庫。

### Which dependencies were never confirmed by runtime traffic?

- gold (unobserved-edges): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router uncovered 0.82 (next uncovered 0.54) → [uncovered(), unobserved-edges()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 8 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the report, all documented synchronous and database dependencies listed have runtime evidence confirming their existence, except for asynchronous communication, which was not observed at all.
> 
> Specifically:
> 
> - All synchronous calls between services such as frontend -> ledgerwriter, frontend -> balancereader, ledgerwriter -> balancereader, frontend -> transactionhistory, frontend -> userservice, frontend -> contacts, and the ingress gateway -> frontend have runtime-observed edges.
> 
> - All database dependencies (userservice -> accounts-db, contacts -> accounts-db, ledgerwriter -> ledger-db, balancereader -> ledger-db, transactionhistory -> ledger-db) have runtime-observed TCP connections.
> 
> - No asynchronous communication dependencies or broker relationships were observed or documented.
> 
> Therefore, the dependencies never confirmed by runtime traffic are:
> 
> - Any asynchronous communication dependencies (none observed or documented).
> 
> - Some documented synchronous calls for which specific HTTP methods and endpoints are unknown, but the calls themselves are runtime observed.
> 
> Hence, no documented synchronous or database dependencies lack runtime confirmation; only asynchronous dependencies are missing runtime confirmation because none exist or were observed.

**rag** — the graph answers "nothing" here — judge by reading: this answer names 1 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the report, all documented internal service-to-service business edges (7/7) and all data layer datastore edges (5/5) were observed at runtime with 100% coverage. Runtime evidence is present for all these dependencies, including synchronous calls between frontend and backend services.
> 
> However, there is a noted gap in runtime evidence for external egress edges (external dependencies). No runtime evidence of external calls was observed in either HTTP or TCP queries. This means that any external dependencies expected are not confirmed by runtime traffic.
> 
> Summary:
> - Internal service-to-service dependencies: All confirmed by runtime traffic.
> - Database dependencies: All confirmed by runtime traffic.
> - External dependencies: None confirmed by runtime traffic (no runtime evidence observed).
> 
> Therefore, the dependencies never confirmed by runtime traffic are the external dependencies (calls to external hosts outside the mesh), for which no runtime evidence was observed.

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the report's graph facts and runtime coverage:
> 
> - All 7 business (service-to-service) edges were observed at runtime (100% coverage).
> - All 5 data layer (database) edges were observed at runtime (100% coverage).
> - There are no edges declared in code/docs without runtime observation.
> - No edges are mentioned only without usage signal.
> 
> Therefore, every dependency in this report was confirmed by runtime traffic. No dependencies lack runtime confirmation.

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the report's graph facts and runtime coverage:
> 
> - All 7 business (service-to-service) edges were observed at runtime (100% coverage).
> - All 5 data layer (database) edges were observed at runtime (100% coverage).
> - There are no edges declared in code/docs without runtime observation.
> - No edges are mentioned only without usage signal.
> 
> Therefore, every dependency in this report was confirmed by runtime traffic. No dependencies lack runtime confirmation.

**depweaver, reply only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the report's graph facts and runtime coverage:
> 
> - All 7 business (service-to-service) edges were observed at runtime (100% coverage).
> - All 5 data layer (database) edges were observed at runtime (100% coverage).
> - There are no edges declared in code/docs without runtime observation.
> - No edges are mentioned only without usage signal.
> 
> Therefore, every dependency in this report was confirmed by runtime traffic. No dependencies lack runtime confirmation.

### 圖上有哪些節點其實沒有部署起來？

- gold (undeployed): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router undeployed 0.62 (next deploy-order 0.51), second opinion AGREE → [undeployed()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 8 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告內容，所有在 namespace `bank-of-anthos` 中列出的服務（Service）和應用程式組件（Deployment 或 Pod）皆有被部署並且處於運行狀態。具體來說：
> 
> - 8 個服務（accounts-db、balancereader、contacts、frontend、ledger-db、ledgerwriter、transactionhistory、userservice）皆有對應的 Service，且 Pod 均為 Running 且 Ready。
> - 6 個 Deployment 也都被觀察到並且有運行中的 Pod（除了 accounts-db 和 ledger-db 是以 Pod 或 StatefulSet 形式存在，Deployment 未明確觀察到，但 Pod 是 Running 且 Ready）。
> - 報告中沒有指出任何節點（服務或應用）是未部署或未運行的。
> 
> 因此，圖上所有節點均已部署並運行中，沒有節點是未部署起來的。

**rag** — the graph answers "nothing" here — judge by reading: this answer names 8 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告內容，所有在 Kubernetes EndpointSlices 中觀察到的服務節點（accounts-db、balancereader、contacts、frontend、ledger-db、ledgerwriter、transactionhistory、userservice）都有對應的地址和埠，表示這些服務的 Pod 已經部署並運行中。
> 
> 唯一提到但缺少部署或運行細節的是 loadgenerator 服務：
> - 報告指出 loadgenerator 的監聽埠和部署狀態未被明確記錄。
> - 因此 loadgenerator 可能沒有完整部署或至少未被監控到運行狀態。
> 
> 結論：
> - 除了 loadgenerator 之外，圖上其他節點皆有部署起來且運行中。
> - loadgenerator 節點可能沒有部署起來或未運行。

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據圖中資訊，所有被參考的工作負載（節點）都有部署起來，沒有未部署的節點。
> 
> （依據 1. GRAPH FACTS 中 undeployed() 查詢結果：「every referenced workload is deployed」）

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據圖中資訊，所有被參考的工作負載（節點）都有部署起來，沒有未部署的節點。
> 
> （依據 1. GRAPH FACTS 中 undeployed() 查詢結果：「every referenced workload is deployed」）

**depweaver, reply only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據圖中資訊，所有被參考的工作負載（節點）都有部署起來，沒有未部署的節點。
> 
> （依據 1. GRAPH FACTS 中 undeployed() 查詢結果：「every referenced workload is deployed」）

### List every external host this system talks to.

- gold (externals): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router externals 0.66 (next dependencies-of 0.34) → [externals()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 2 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the dependency analysis report for the `bank-of-anthos` namespace, there is no evidence of any external hosts being contacted by the system. All observed and documented dependencies are internal to the namespace, involving services, databases, and components within the Kubernetes cluster.
> 
> Specifically:
> - All synchronous calls are between internal services.
> - All database connections are to internal databases (`accounts-db`, `ledger-db`).
> - No asynchronous communication or external brokers are observed.
> - No external HTTP or TCP endpoints are documented or runtime-observed.
> 
> Therefore, the system does not talk to any external hosts based on the available evidence.

**rag** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> No external hosts are observed or documented as being called by this system. Runtime evidence shows no external egress edges or traffic to external hosts. The system may make external calls, but none were observed in HTTP or TCP queries, and no ServiceEntry manifests for external hosts are declared. Therefore, based on available data, there are no known external hosts that this system talks to.

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the graph facts and runtime coverage in this report:
> 
> - There are no external hosts in the dependency graph.
> - No external egress edges were observed at runtime by Istio.
> - No external calls were detected in HTTP or TCP traffic.
> - No ServiceEntry manifests for external hosts are declared or observed.
> 
> Therefore, this system does not talk to any external hosts based on the current runtime and code evidence.

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the graph facts and runtime coverage in this report:
> 
> - There are no external hosts in the dependency graph.
> - No external egress edges were observed at runtime by Istio.
> - No external calls were detected in HTTP or TCP traffic.
> - No ServiceEntry manifests for external hosts are declared or observed.
> 
> Therefore, this system does not talk to any external hosts based on the current runtime and code evidence.

**depweaver, reply only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the graph facts and runtime coverage in this report:
> 
> - There are no external hosts in the dependency graph.
> - No external egress edges were observed at runtime by Istio.
> - No external calls were detected in HTTP or TCP traffic.
> - No ServiceEntry manifests for external hosts are declared or observed.
> 
> Therefore, this system does not talk to any external hosts based on the current runtime and code evidence.

### 部署順序應該怎麼排？

- gold (deploy-order): [istio-ingressgateway, frontend, ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: router deploy-order 0.76 (next undeployed 0.53) → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中各服務與資料庫的依賴關係，建議的部署順序如下：
> 
> 1. **accounts-db**（資料庫）
>    - 因為 userservice 和 contacts 服務都依賴 accounts-db。
> 
> 2. **ledger-db**（資料庫）
>    - 因為 balancereader、ledgerwriter 和 transactionhistory 服務都依賴 ledger-db。
> 
> 3. **userservice**（應用服務）
>    - 依賴 accounts-db。
> 
> 4. **contacts**（應用服務）
>    - 依賴 accounts-db。
> 
> 5. **balancereader**（應用服務）
>    - 依賴 ledger-db。
> 
> 6. **ledgerwriter**（應用服務）
>    - 依賴 balancereader 和 ledger-db。
> 
> 7. **transactionhistory**（應用服務）
>    - 依賴 ledger-db。
> 
> 8. **frontend**（應用服務）
>    - 依賴 ledgerwriter、balancereader、transactionhistory、userservice 和 contacts。
> 
> 9. **istio-ingressgateway**（入口網關）
>    - 依賴 frontend。
> 
> 此順序確保資料庫先啟動並可用，接著啟動依賴資料庫的後端服務，再啟動依賴後端服務的前端與入口網關。

**rag** — P 1.00, R 0.89, off-graph names 2 (not in the report either: 0)

> 根據系統中服務的配置與依賴關係，建議的部署順序如下：
> 
> 1. **accounts-db** 與 **ledger-db**：這兩個是資料庫服務，其他服務依賴它們的資料存取，應先部署並初始化。
> 
> 2. **populate-accounts-db** 與 **populate-ledger-db**：用於初始化資料庫的資料填充工作，應在資料庫部署後執行。
> 
> 3. **userservice**、**contacts**、**balancereader**、**transactionhistory**、**ledgerwriter**：這些是後端服務，依賴資料庫，應在資料庫及初始化完成後部署。
> 
> 4. **frontend**：前端服務，依賴後端服務，應在後端服務部署完成後部署。
> 
> 5. **loadgenerator**：負載產生器，依賴 frontend，應在 frontend 部署完成後部署。
> 
> 此順序確保資料庫先行啟動並準備好，後端服務能正常連接資料庫，前端服務能正常呼叫後端，最後負載產生器模擬流量。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 部署順序（由最深層 tier 開始，確保每個服務啟動時其依賴已就緒）如下：
> 
> - 第1步（tier 4）：ledger-db、accounts-db（資料庫層）
> - 第2步（tier 3）：balancereader
> - 第3步（tier 2）：ledgerwriter、transactionhistory、userservice、contacts
> - 第4步（tier 1）：frontend
> - 第5步（tier 0）：istio-ingressgateway
> 
> 這個順序是根據服務間的依賴深度計算得出，確保每個服務啟動時其所呼叫的服務已經在運行中。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 部署順序（由最深層 tier 開始，確保每個服務啟動時其依賴已就緒）如下：
> 
> - 第1步（tier 4）：ledger-db、accounts-db（資料庫層）
> - 第2步（tier 3）：balancereader
> - 第3步（tier 2）：ledgerwriter、transactionhistory、userservice、contacts
> - 第4步（tier 1）：frontend
> - 第5步（tier 0）：istio-ingressgateway
> 
> 這個順序是根據服務間的依賴深度計算得出，確保每個服務啟動時其所呼叫的服務已經在運行中。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 部署順序（由最深層 tier 開始，確保每個服務啟動時其依賴已就緒）如下：
> 
> - 第1步（tier 4）：ledger-db、accounts-db（資料庫層）
> - 第2步（tier 3）：balancereader
> - 第3步（tier 2）：ledgerwriter、transactionhistory、userservice、contacts
> - 第4步（tier 1）：frontend
> - 第5步（tier 0）：istio-ingressgateway
> 
> 這個順序是根據服務間的依賴深度計算得出，確保每個服務啟動時其所呼叫的服務已經在運行中。

### transactionhistory 和 ledger-db 之間有沒有關係？

- gold (path): [transactionhistory, ledger-db]
- plan: router path 0.74 (next subgraph 0.58) → [path(transactionhistory, ledger-db)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告，transactionhistory 與 ledger-db 之間存在關係：
> 
> - 類型：資料庫依賴（database）
> - 協議：TCP
> - 證據：在運行時觀察到 TCP 連線，且有 5191 次連線數（連線數非請求數）
> - 信心度：高 — 已在運行時確認
> - 部署狀態：未明確判定（可能是外部管理或 StatefulSet）
> 
> 因此，transactionhistory 服務在運行時確實與 ledger-db 資料庫有連線依賴。

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 有，transactionhistory 與 ledger-db 之間存在直接的資料庫依賴關係。根據多項報告內容：
> 
> - 依賴類型為資料庫（database）。
> - 透過 TCP 協議進行連線，且在執行時觀察到大量 TCP 連線（約 5191 個連線）。
> - 這種依賴關係是直接呼叫（direct_call）。
> - 相關配置與部署皆已存在且可被發現。
> - 交易歷史服務(transactionhistory)使用 ledger-db 來存取金融交易紀錄。
> - 相關證據包含程式碼標記（如 Repository、Entity）、Kubernetes 配置檔以及運行時的網路連線數據。
> 
> 因此，可以確定 transactionhistory 服務會直接連接並使用 ledger-db 資料庫。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 有，transactionhistory 與 ledger-db 之間有直接的資料庫依賴關係：
> 
> - transactionhistory 會透過 TCP 連線存取 ledger-db，這在執行期被觀察到，有 5191 次 TCP 連線（連線數，不是請求數）。
> - 這個依賴關係在程式碼中有宣告，且在執行期被 Istio 監控到，信心度高。
> - ledger-db 是用來儲存所有金融交易紀錄的資料庫，transactionhistory 服務用來檢索過去的金融交易。
> 
> 以上資訊來自執行期觀察與程式碼分析，信心度高。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 有，transactionhistory 與 ledger-db 之間有直接的資料庫依賴關係：
> 
> - transactionhistory 會透過 TCP 連線存取 ledger-db，這在執行期被觀察到，有 5191 次 TCP 連線（連線數，不是請求數）。
> - 這個依賴關係在程式碼中有宣告，且在執行期被 Istio 監控到，信心度高。
> - ledger-db 是用來儲存所有金融交易紀錄的資料庫，transactionhistory 服務用來檢索過去的金融交易。
> 
> 以上資訊來自執行期觀察與程式碼分析，信心度高。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 有，transactionhistory 與 ledger-db 之間有直接的資料庫依賴關係：
> 
> - transactionhistory 會透過 TCP 連線存取 ledger-db，這在執行期被觀察到，有 5191 次 TCP 連線（連線數，不是請求數）。
> - 這個依賴關係在程式碼中有宣告，且在執行期被 Istio 監控到，信心度高。
> - ledger-db 是用來儲存所有金融交易紀錄的資料庫，transactionhistory 服務用來檢索過去的金融交易。
> 
> 以上資訊來自執行期觀察與程式碼分析，信心度高。

### ledgerwriter 往下會連到哪些元件？

- gold (dependencies-of, hold-out sentence): [ledgerwriter, balancereader, ledger-db]
- plan: router dependencies-of 0.63 (next startup-needs 0.53), second opinion AGREE → [dependencies-of(ledgerwriter)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告，ledgerwriter 往下連接的元件有：
> 
> 1. balancereader（應用服務）
> 2. ledger-db（資料庫）
> 
> 這兩個連線皆有高信心的運行時觀察證據支持。

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告資料，ledgerwriter 往下會連到以下元件：
> 
> 1. ledger-db（資料庫）
>    - 依賴類型：database
>    - 通訊協定：TCP
>    - 連線數量：觀察到 5191 個 TCP 連線
>    - 證據：runtime 觀察、程式碼、文件
>    - 信心度：高
> 
> 2. balancereader（應用服務）
>    - 依賴類型：application
>    - 通訊協定：HTTP
>    - 證據：istio_requests_total metric 觀察到請求
>    - 信心度：高
> 
> 總結：ledgerwriter 會直接呼叫 ledger-db 資料庫以及 balancereader 服務。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ledgerwriter 往下連接的元件有兩個，都是直接依賴，且在執行期都有觀察到：
> 
> - balancereader（同步 HTTP 呼叫，觀察到 2 次請求）
> - ledger-db（資料庫連線，觀察到 5191 個 TCP 連線）
> 
> 這兩個元件是 ledgerwriter 的直接下游依賴。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ledgerwriter 往下連接的元件有兩個，都是直接依賴，且在執行期都有觀察到：
> 
> - balancereader（同步 HTTP 呼叫，觀察到 2 次請求）
> - ledger-db（資料庫連線，觀察到 5191 個 TCP 連線）
> 
> 這兩個元件是 ledgerwriter 的直接下游依賴。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ledgerwriter 往下連接的元件有兩個，都是直接依賴，且在執行期都有觀察到：
> 
> - balancereader（同步 HTTP 呼叫，觀察到 2 次請求）
> - ledger-db（資料庫連線，觀察到 5191 個 TCP 連線）
> 
> 這兩個元件是 ledgerwriter 的直接下游依賴。

### list everything frontend sends requests to

- gold (dependencies-of, hold-out sentence): [frontend, ledgerwriter, balancereader, transactionhistory, userservice, contacts]
- plan: llm planner → [dependencies-of(frontend)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service sends requests to the following services:
> 
> 1. ledgerwriter
> 2. balancereader
> 3. transactionhistory
> 4. userservice
> 5. contacts
> 
> These dependencies are confirmed by runtime-observed synchronous HTTP calls.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service sends requests to the following services:
> 
> - ledgerwriter
> - userservice
> - balancereader
> - contacts
> - transactionhistory
> 
> All these dependencies use HTTP protocol and are documented and deployed with runtime evidence observed. Specific HTTP methods and endpoints for these calls are not documented.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service sends requests to these services (all observed at runtime with HTTP protocol):
> 
> - ledgerwriter
> - balancereader
> - transactionhistory
> - userservice
> - contacts
> 
> All these dependencies are confirmed by runtime traffic (Istio metrics), code, and documentation.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service sends requests to these services (all observed at runtime with HTTP protocol):
> 
> - ledgerwriter
> - balancereader
> - transactionhistory
> - userservice
> - contacts
> 
> All these dependencies are confirmed by runtime traffic (Istio metrics), code, and documentation.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service sends requests to these services (all observed at runtime with HTTP protocol):
> 
> - ledgerwriter
> - balancereader
> - transactionhistory
> - userservice
> - contacts
> 
> All these dependencies are confirmed by runtime traffic (Istio metrics), code, and documentation.

### balancereader 的請求是從哪些服務來的？

- gold (dependents-of, hold-out sentence): [frontend, ledgerwriter, balancereader]
- plan: router after rewrite "balancereader 的上游是誰？" dependents-of 1.00 (next dependencies-of 0.86) → [dependents-of(balancereader)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的 Istio Runtime-Observed Edge Ledger 及同步依賴候選清單，balancereader 服務的請求來源有：
> 
> - frontend 服務
> - ledgerwriter 服務
> 
> 這兩個服務都有在運行時觀察到對 balancereader 的同步 HTTP 調用。

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據觀察到的 Istio 服務調用邊（runtime observed business edges）：
> 
> - 來自 frontend 服務的請求有 14 次。
> - 來自 ledgerwriter 服務的請求有 2 次。
> 
> 因此，balancereader 的請求主要來自 frontend 和 ledgerwriter 這兩個服務。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> balancereader 服務的請求來源有兩個服務，且這些請求都在執行期被觀察到：
> 
> - frontend → balancereader，觀察到 14 個 HTTP 請求
> - ledgerwriter → balancereader，觀察到 2 個 HTTP 請求
> 
> 這些資訊來自 Istio 的執行期流量監控與程式碼、文件的交叉驗證。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> balancereader 服務的請求來源有兩個服務，且這些請求都在執行期被觀察到：
> 
> - frontend → balancereader，觀察到 14 個 HTTP 請求
> - ledgerwriter → balancereader，觀察到 2 個 HTTP 請求
> 
> 這些資訊來自 Istio 的執行期流量監控與程式碼、文件的交叉驗證。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> balancereader 服務的請求來源有兩個服務，且這些請求都在執行期被觀察到：
> 
> - frontend → balancereader，觀察到 14 個 HTTP 請求
> - ledgerwriter → balancereader，觀察到 2 個 HTTP 請求
> 
> 這些資訊來自 Istio 的執行期流量監控與程式碼、文件的交叉驗證。

### name the services that send requests into userservice

- gold (dependents-of, hold-out sentence): [frontend, userservice]
- plan: router after rewrite "which services use userservice?" dependents-of 1.00 (next dependencies-of 0.94) → [dependents-of(userservice)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the dependency analysis report, there is one runtime-observed synchronous call into the userservice:
> 
> - frontend -> userservice
> 
> No other services are documented or observed to send requests into userservice.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The service that sends requests into userservice is the frontend service. This is supported by the observed runtime edge frontend -> userservice with high confidence from Istio request metrics. No other services were observed sending requests to userservice.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the service "frontend" sends requests into "userservice." This is confirmed by runtime observation of 4 HTTP requests from frontend to userservice (istio_requests_total metric). No other services are observed sending requests to userservice.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the service "frontend" sends requests into "userservice." This is confirmed by runtime observation of 4 HTTP requests from frontend to userservice (istio_requests_total metric). No other services are observed sending requests to userservice.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the service "frontend" sends requests into "userservice." This is confirmed by runtime observation of 4 HTTP requests from frontend to userservice (istio_requests_total metric). No other services are observed sending requests to userservice.

### accounts-db 當機的話，前端哪些功能會受牽連？

- gold (impact-of, hold-out sentence): [istio-ingressgateway, frontend, userservice, contacts, accounts-db]
- plan: router after rewrite "accounts-db 出問題誰會受影響？" impact-of 1.00 (next path 0.53) → [impact-of(accounts-db), impact-of(frontend)]
- plan before the refiner: llm planner → [impact-of(accounts-db)]

**report-only** — P 0.57, R 0.80, off-graph names 0 (not in the report either: 0)

> 根據報告，accounts-db 是用來儲存使用者帳戶資訊和聯絡人資料的資料庫，且有以下服務在運行時會直接連接 accounts-db：
> 
> - userservice
> - contacts
> 
> 而前端（frontend）服務會直接呼叫以下後端服務：
> 
> - userservice
> - contacts
> - ledgerwriter
> - balancereader
> - transactionhistory
> 
> 其中 userservice 和 contacts 會連接 accounts-db。
> 
> 因此，若 accounts-db 當機，會影響 userservice 和 contacts 的資料存取，進而影響 frontend 透過這兩個服務提供的功能。這些功能主要包含：
> 
> - 使用者認證與帳戶管理（userservice）
> - 管理使用者間的關係以進行轉帳（contacts）
> 
> 換句話說，前端的使用者登入、帳戶管理，以及轉帳相關的功能會受到 accounts-db 當機的牽連，可能無法正常運作。
> 
> 其他如查詢帳戶餘額（balancereader）、交易紀錄（transactionhistory）、交易處理（ledgerwriter）等功能，因不直接依賴 accounts-db，理論上不會直接受影響。

**rag** — P 1.00, R 0.80, off-graph names 0 (not in the report either: 0)

> 根據報告資料，accounts-db 資料庫主要負責儲存使用者帳戶資訊和聯絡資料，並且 userservice 與 contacts 兩個服務會直接透過 TCP 連線呼叫 accounts-db。
> 
> 前端（frontend）服務會透過 USERSERVICE_API_ADDR 和 CONTACTS_API_ADDR 這兩個環境變數與 userservice 和 contacts 服務互動。
> 
> 因此，當 accounts-db 當機時，userservice 和 contacts 服務將無法正常存取或更新使用者帳戶與聯絡資訊，這會影響前端以下功能：
> 
> - 使用者帳戶相關功能，例如登入（login）、使用者資料查詢（/users 路徑）
> - 聯絡人相關功能，例如查詢聯絡人資訊（/contacts/<username> 路徑）
> 
> 總結：accounts-db 當機會導致前端的使用者帳戶管理和聯絡人管理功能受牽連，可能無法正常使用。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據分析，accounts-db 當機會影響以下前端相關功能：
> 
> - 直接影響 userservice 和 contacts 兩個服務（深度 1）
> - 進而影響 frontend（深度 2）
> - 最終影響 istio-ingressgateway（深度 3）
> 
> 因為 frontend 透過 userservice 和 contacts 間接依賴 accounts-db，前端與使用者帳戶資訊及聯絡人相關的功能會受牽連。具體來說，任何需要查詢或操作使用者帳戶資料與聯絡人資料的前端功能都可能受影響。
> 
> 此結論基於 runtime 觀察到的 TCP 連線與服務依賴關係（graph facts）。

**depweaver** — P 1.00, R 0.80, off-graph names 0 (not in the report either: 0)

> accounts-db 當機會影響以下前端相關功能，因為它是多個服務的資料庫依賴：
> 
> - 直接受影響的服務：
>   - userservice（存取使用者帳戶資訊）
>   - contacts（存取使用者聯絡資訊）
> 
> - 間接受影響的服務：
>   - frontend（透過 userservice 和 contacts 間接依賴 accounts-db）
> 
> 因此，前端中依賴 userservice 和 contacts 的功能會受牽連，包含使用者帳戶資料和聯絡資訊相關的功能。這些功能若無法存取 accounts-db，將無法正常運作。
> 
> （依據圖譜中 accounts-db 的影響範圍與服務依賴關係，且 runtime 已觀察到這些連線）

**depweaver, reply only** — P 1.00, R 0.80, off-graph names 0 (not in the report either: 0)

> accounts-db 當機會影響以下前端相關功能，因為它是多個服務的資料庫依賴：
> 
> - 直接受影響的服務：
>   - userservice（存取使用者帳戶資訊）
>   - contacts（存取使用者聯絡資訊）
> 
> - 間接受影響的服務：
>   - frontend（透過 userservice 和 contacts 間接依賴 accounts-db）
> 
> 因此，前端中依賴 userservice 和 contacts 的功能會受牽連，包含使用者帳戶資料和聯絡資訊相關的功能。這些功能若無法存取 accounts-db，將無法正常運作。
> 
> （依據圖譜中 accounts-db 的影響範圍與服務依賴關係，且 runtime 已觀察到這些連線）

### if ledger-db went offline, which services would feel it?

- gold (impact-of, hold-out sentence): [istio-ingressgateway, frontend, ledgerwriter, balancereader, transactionhistory, ledger-db]
- plan: router after rewrite "if ledger-db is unavailable, what stops working?" impact-of 1.00 (next dependents-of 0.61) → [impact-of(ledger-db)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.67, off-graph names 0 (not in the report either: 0)

> If ledger-db went offline, the following services would be affected because they have runtime-observed database dependencies on ledger-db:
> 
> - ledgerwriter
> - balancereader
> - transactionhistory
> 
> These three services rely on ledger-db for storing or retrieving financial transaction records, so their functionality would be impacted if ledger-db is unavailable.

**rag** — P 1.00, R 0.67, off-graph names 1 (not in the report either: 1)

> If ledger-db went offline, the following services would feel the impact because they have high-confidence, runtime-observed database dependencies on ledger-db:
> 
> - ledgerwriter
> - balancereader
> - transactionhistory
> 
> These services all connect to ledger-db via TCP and rely on it for their database operations.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> If ledger-db went offline, the services that would be impacted (transitively depend on it) are:
> 
> - ledgerwriter (direct dependency)
> - balancereader (direct dependency)
> - transactionhistory (direct dependency)
> - frontend (depends on ledgerwriter, balancereader, transactionhistory)
> - istio-ingressgateway (depends on frontend)
> 
> This impact chain is confirmed by runtime-observed dependencies in the bank-of-anthos namespace.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> If ledger-db went offline, the services that would be impacted (transitively depend on it) are:
> 
> - ledgerwriter (direct dependency)
> - balancereader (direct dependency)
> - transactionhistory (direct dependency)
> - frontend (depends on ledgerwriter, balancereader, transactionhistory)
> - istio-ingressgateway (depends on frontend)
> 
> This impact chain is confirmed by runtime-observed dependencies in the bank-of-anthos namespace.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> If ledger-db went offline, the services that would be impacted (transitively depend on it) are:
> 
> - ledgerwriter (direct dependency)
> - balancereader (direct dependency)
> - transactionhistory (direct dependency)
> - frontend (depends on ledgerwriter, balancereader, transactionhistory)
> - istio-ingressgateway (depends on frontend)
> 
> This impact chain is confirmed by runtime-observed dependencies in the bank-of-anthos namespace.

### balancereader 開起來之前，哪些依賴要先就緒？

- gold (startup-needs, hold-out sentence): [balancereader, ledger-db]
- plan: router after rewrite "balancereader 啟動前需要哪些東西在跑？" startup-needs 1.00 (next dependencies-of 0.60) → [startup-needs(balancereader)]
- plan before the refiner: the same queries

**report-only** — P 0.50, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告，balancereader 服務啟動之前，以下依賴需要先就緒：
> 
> 1. ledger-db（資料庫）
>    - balancereader 會與 ledger-db 建立 TCP 連線以讀取帳戶餘額相關資料。
>    - ledger-db Pod 必須處於 Running 且 Ready 狀態。
> 
> 2. Kubernetes Namespace 中的基礎設施
>    - 包含網路、Istio sidecar 注入等，確保 balancereader 能正常與其他服務通訊。
> 
> balancereader 本身有 Deployment 和 Pod，Pod 需 Running 且 Ready。
> 
> 總結：
> - ledger-db（資料庫）必須先就緒（Pod Running 且 Ready）。
> - Kubernetes 網路與 Istio 基礎設施必須正常運作。
> 
> 其他服務（如 frontend、ledgerwriter 等）雖與 balancereader 有呼叫關係，但不屬於 balancereader 啟動前的必要依賴。

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告資訊，balancereader 服務在運行時有以下主要依賴：
> 
> 1. ledger-db（資料庫）：balancereader 直接透過 TCP 連線依賴 ledger-db，且在運行時觀察到大量 TCP 連線（5197 個連線），表示此資料庫必須先就緒才能讓 balancereader 正常運作。
> 
> 2. 其他服務：報告中未顯示 balancereader 依賴其他應用服務啟動。
> 
> 因此，balancereader 啟動之前，ledger-db 資料庫必須先就緒。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，balancereader 啟動前必須先有 ledger-db 就緒，因為 balancereader 直接依賴 ledger-db（深度 1）。
> 
> - balancereader 需要 ledger-db（資料庫）
> - ledger-db 是最底層（tier 4），balancereader 在 tier 3
> 
> 所以啟動順序是先啟動 ledger-db，再啟動 balancereader。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，balancereader 啟動前必須先有 ledger-db 就緒，因為 balancereader 直接依賴 ledger-db（深度 1）。
> 
> - balancereader 需要 ledger-db（資料庫）
> - ledger-db 是最底層（tier 4），balancereader 在 tier 3
> 
> 所以啟動順序是先啟動 ledger-db，再啟動 balancereader。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，balancereader 啟動前必須先有 ledger-db 就緒，因為 balancereader 直接依賴 ledger-db（深度 1）。
> 
> - balancereader 需要 ledger-db（資料庫）
> - ledger-db 是最底層（tier 4），balancereader 在 tier 3
> 
> 所以啟動順序是先啟動 ledger-db，再啟動 balancereader。

### before starting transactionhistory, what needs to be healthy?

- gold (startup-needs, hold-out sentence): [transactionhistory, ledger-db]
- plan: router startup-needs 0.70 (next dependents-of 0.54) → [startup-needs(transactionhistory)]
- plan before the refiner: the same queries

**report-only** — P 0.67, R 1.00, off-graph names 0 (not in the report either: 0)

> Before starting the transactionhistory service, the following components should be healthy and ready:
> 
> - The transactionhistory service itself (Deployment and Pod running and ready).
> - The ledger-db database service and its pod(s), since transactionhistory depends on ledger-db for retrieving past financial transactions (confirmed by runtime TCP connections).
> - The frontend service may also need to be healthy if it is the entry point for user requests that eventually reach transactionhistory, but this is indirect.
> 
> In summary, the critical dependency to be healthy before starting transactionhistory is the ledger-db database, along with the transactionhistory service's own readiness.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The transactionhistory service depends on the ledger-db database as an infrastructure dependency. For transactionhistory to start and operate properly, the ledger-db database should be healthy and accessible.
> 
> There is no explicit mention of other services that must be healthy before starting transactionhistory. However, since transactionhistory interacts directly with ledger-db (confirmed by runtime TCP connections), ensuring ledger-db is healthy is essential.
> 
> In summary:
> - ledger-db database needs to be healthy before starting transactionhistory.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before starting the transactionhistory service, the ledger-db database needs to be healthy and running. This is because transactionhistory depends directly on ledger-db (depth 1), as shown by the runtime-observed TCP connections between them. The implied startup order is that ledger-db starts before transactionhistory to ensure its dependencies are available.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before starting the transactionhistory service, the ledger-db database needs to be healthy and running. This is because transactionhistory depends directly on ledger-db (depth 1), as shown by the runtime-observed TCP connections between them. The implied startup order is that ledger-db starts before transactionhistory to ensure its dependencies are available.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before starting the transactionhistory service, the ledger-db database needs to be healthy and running. This is because transactionhistory depends directly on ledger-db (depth 1), as shown by the runtime-observed TCP connections between them. The implied startup order is that ledger-db starts before transactionhistory to ensure its dependencies are available.

### 從 istio-ingressgateway 進來的請求要怎樣才會走到 accounts-db？

- gold (path, hold-out sentence): [istio-ingressgateway, frontend, userservice, accounts-db]
- plan: router path 0.75 (next dependents-of 0.54) → [path(istio-ingressgateway, accounts-db)]
- plan before the refiner: the same queries

**report-only** — P 0.80, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告內容，從 istio-ingressgateway 進來的請求會先經過 frontend 服務，frontend 服務再呼叫其他後端服務。
> 
> 具體流程如下：
> 
> 1. istio-ingressgateway -> frontend  
>    這是入口流量進入系統的第一步，已被觀察到有 HTTP 請求。
> 
> 2. frontend -> userservice 或 frontend -> contacts  
>    frontend 會呼叫 userservice（處理認證和用戶管理）和 contacts（管理用戶間關係）等服務。
> 
> 3. userservice -> accounts-db 或 contacts -> accounts-db  
>    userservice 和 contacts 服務會透過 TCP 連線存取 accounts-db 資料庫。
> 
> 因此，從 istio-ingressgateway 進來的請求要走到 accounts-db，必須經過 frontend 服務，再由 frontend 呼叫 userservice 或 contacts，最後這兩個服務才會連接到 accounts-db。
> 
> 總結路徑：  
> istio-ingressgateway -> frontend -> (userservice 或 contacts) -> accounts-db
> 
> 這是唯一有觀察到的同步呼叫和資料庫連線路徑。

**rag** — P 0.80, R 1.00, off-graph names 1 (not in the report either: 0)

> 根據報告資料，istio-ingressgateway 是入口流量的起點，且有觀察到它與 frontend 服務之間有同步的 HTTP 依賴關係（frontend-ingress VirtualService 配置且有請求數據）。然而，istio-ingressgateway 並沒有直接與 accounts-db 互動的紀錄。
> 
> accounts-db 是一個資料庫，主要被 userservice 和 contacts 兩個服務以 TCP 連線方式存取。這兩個服務都有與 accounts-db 的直接資料庫依賴，且這些依賴在執行時被觀察到。
> 
> 因此，從 istio-ingressgateway 進來的請求若要存取 accounts-db，流程大致是：
> 
> 1. 請求先由 istio-ingressgateway 轉發到 frontend 服務。
> 2. frontend 服務可能會呼叫 userservice 或 contacts 服務（雖然報告中未直接觀察到 frontend -> userservice 或 contacts 的呼叫，但因為 userservice 和 contacts 是 accounts-db 的資料庫客戶端，且 frontend 是入口服務，推測請求會經由 frontend 轉給這些服務）。
> 3. userservice 或 contacts 服務再透過 TCP 連線直接存取 accounts-db。
> 
> 總結：istio-ingressgateway 的請求不會直接連到 accounts-db，而是透過 frontend，再由 userservice 或 contacts 服務以資料庫連線方式存取 accounts-db。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 從 graph 事實與路徑查詢可知，istio-ingressgateway 到 accounts-db 沒有直接邊，最短路徑是：
> 
> - istio-ingressgateway → frontend → userservice → accounts-db
> 
> 也就是說，請求必須先經過 frontend 服務，再由 frontend 呼叫 userservice，最後 userservice 才會連接到 accounts-db 資料庫。
> 
> 這條路徑的每個邊都在執行期被觀察到（runtime observed），有實際流量證據支持。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 從 graph 事實與路徑查詢可知，istio-ingressgateway 到 accounts-db 沒有直接邊，最短路徑是：
> 
> - istio-ingressgateway → frontend → userservice → accounts-db
> 
> 也就是說，請求必須先經過 frontend 服務，再由 frontend 呼叫 userservice，最後 userservice 才會連接到 accounts-db 資料庫。
> 
> 這條路徑的每個邊都在執行期被觀察到（runtime observed），有實際流量證據支持。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 從 graph 事實與路徑查詢可知，istio-ingressgateway 到 accounts-db 沒有直接邊，最短路徑是：
> 
> - istio-ingressgateway → frontend → userservice → accounts-db
> 
> 也就是說，請求必須先經過 frontend 服務，再由 frontend 呼叫 userservice，最後 userservice 才會連接到 accounts-db 資料庫。
> 
> 這條路徑的每個邊都在執行期被觀察到（runtime observed），有實際流量證據支持。

### trace the hops between contacts and accounts-db

- gold (path, hold-out sentence): [contacts, accounts-db]
- plan: router after rewrite "is there a path from contacts to accounts-db?" path 1.00 (next dependents-of 0.50) → [path(contacts, accounts-db)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The trace of hops between contacts and accounts-db is as follows:
> 
> - The contacts service directly calls the accounts-db database.
> - This is a direct database dependency over TCP.
> - The connection is confirmed at runtime with observed TCP connections between contacts and accounts-db.
> - There are no intermediate services between contacts and accounts-db in this dependency.
> 
> So, the path is simply:
> 
> contacts (application service) -> accounts-db (database)
> 
> This direct connection is documented, configured, deployed, and runtime-observed with high confidence.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The service "contacts" directly connects to the database "accounts-db" over TCP. This is a direct database dependency without intermediate hops.
> 
> Evidence:
> - Dependency type: database
> - Relationship role: direct_call
> - Protocol: TCP
> - Runtime observed: Yes, 2 TCP connections from contacts to accounts-db
> - Documented: Yes
> - Configured: Yes
> - Deployed: Yes
> - Confidence: High
> 
> Therefore, the trace of hops between contacts and accounts-db is a single direct hop:
> 
> contacts -> accounts-db (direct TCP database connection)

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The path from contacts to accounts-db is direct with 1 hop:
> 
> - contacts -> accounts-db (database edge)
> 
> This edge is runtime observed with 2 TCP connections confirmed by Istio metrics.
> 
> There is no path from accounts-db back to contacts.
> 
> So the trace is simply:
> contacts → accounts-db

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The path from contacts to accounts-db is direct with 1 hop:
> 
> - contacts -> accounts-db (database edge)
> 
> This edge is runtime observed with 2 TCP connections confirmed by Istio metrics.
> 
> There is no path from accounts-db back to contacts.
> 
> So the trace is simply:
> contacts → accounts-db

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The path from contacts to accounts-db is direct with 1 hop:
> 
> - contacts -> accounts-db (database edge)
> 
> This edge is runtime observed with 2 TCP connections confirmed by Istio metrics.
> 
> There is no path from accounts-db back to contacts.
> 
> So the trace is simply:
> contacts → accounts-db

### Istio 監測到有請求經過的依賴是哪幾條？

- gold (observed-edges, hold-out sentence): [istio-ingressgateway, frontend, ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: router observed-edges 0.60 (next externals 0.48) → [observed-edges()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.78, off-graph names 0 (not in the report either: 0)

> Istio 監測到有請求經過的同步依賴（runtime-observed synchronous invocations）共有7條，分別是：
> 
> 1. istio-ingressgateway -> frontend  
> 2. frontend -> ledgerwriter  
> 3. frontend -> balancereader  
> 4. ledgerwriter -> balancereader  
> 5. frontend -> transactionhistory  
> 6. frontend -> userservice  
> 7. frontend -> contacts  
> 
> 這些依賴皆有 Istio 的請求計數指標（istio_requests_total）作為證據，顯示在運行時確實有請求流經。

**rag** — P 1.00, R 0.78, off-graph names 0 (not in the report either: 0)

> Istio 監測到有請求經過的依賴（runtime observed）包括以下幾條：
> 
> 1. istio-ingressgateway -> frontend  
> 2. frontend -> balancereader  
> 3. frontend -> userservice  
> 4. frontend -> transactionhistory  
> 5. frontend -> contacts  
> 6. frontend -> ledgerwriter  
> 7. ledgerwriter -> balancereader  
> 
> 這些依賴皆有透過 istio_requests_total metric 觀察到請求流量，且信心度皆為高。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Istio 監測到有請求經過的依賴（runtime observed）共有12條，分別是：
> 
> - istio-ingressgateway -> frontend (76次請求)
> - frontend -> ledgerwriter (6次請求)
> - frontend -> balancereader (14次請求)
> - ledgerwriter -> balancereader (2次請求)
> - frontend -> transactionhistory (14次請求)
> - frontend -> userservice (4次請求)
> - frontend -> contacts (14次請求)
> - ledgerwriter -> ledger-db (5191個TCP連線)
> - balancereader -> ledger-db (5197個TCP連線)
> - transactionhistory -> ledger-db (5191個TCP連線)
> - userservice -> accounts-db (2個TCP連線)
> - contacts -> accounts-db (2個TCP連線)
> 
> 這些依賴皆有Istio的執行期流量觀察證據。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Istio 監測到有請求經過的依賴（runtime observed）共有12條，分別是：
> 
> - istio-ingressgateway -> frontend (76次請求)
> - frontend -> ledgerwriter (6次請求)
> - frontend -> balancereader (14次請求)
> - ledgerwriter -> balancereader (2次請求)
> - frontend -> transactionhistory (14次請求)
> - frontend -> userservice (4次請求)
> - frontend -> contacts (14次請求)
> - ledgerwriter -> ledger-db (5191個TCP連線)
> - balancereader -> ledger-db (5197個TCP連線)
> - transactionhistory -> ledger-db (5191個TCP連線)
> - userservice -> accounts-db (2個TCP連線)
> - contacts -> accounts-db (2個TCP連線)
> 
> 這些依賴皆有Istio的執行期流量觀察證據。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Istio 監測到有請求經過的依賴（runtime observed）共有12條，分別是：
> 
> - istio-ingressgateway -> frontend (76次請求)
> - frontend -> ledgerwriter (6次請求)
> - frontend -> balancereader (14次請求)
> - ledgerwriter -> balancereader (2次請求)
> - frontend -> transactionhistory (14次請求)
> - frontend -> userservice (4次請求)
> - frontend -> contacts (14次請求)
> - ledgerwriter -> ledger-db (5191個TCP連線)
> - balancereader -> ledger-db (5197個TCP連線)
> - transactionhistory -> ledger-db (5191個TCP連線)
> - userservice -> accounts-db (2個TCP連線)
> - contacts -> accounts-db (2個TCP連線)
> 
> 這些依賴皆有Istio的執行期流量觀察證據。

### show the edges backed by live mesh telemetry

- gold (observed-edges, hold-out sentence): [istio-ingressgateway, frontend, ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: router after rewrite "list the observed edges" observed-edges 1.00 (next uncovered 0.62) → [observed-edges()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 2 (not in the report either: 1)

> The runtime-observed synchronous service-to-service calls (edges) backed by live Istio mesh telemetry in the `bank-of-anthos` namespace are:
> 
> 1. istio-ingressgateway -> frontend  
>    - Protocol: HTTP  
>    - Evidence: istio_requests_total metric, VirtualService frontend-ingress
> 
> 2. frontend -> ledgerwriter  
>    - Protocol: HTTP  
>    - Evidence: istio_requests_total metric
> 
> 3. frontend -> balancereader  
>    - Protocol: HTTP  
>    - Evidence: istio_requests_total metric
> 
> 4. ledgerwriter -> balancereader  
>    - Protocol: HTTP  
>    - Evidence: istio_requests_total metric
> 
> 5. frontend -> transactionhistory  
>    - Protocol: HTTP  
>    - Evidence: istio_requests_total metric
> 
> 6. frontend -> userservice  
>    - Protocol: HTTP  
>    - Evidence: istio_requests_total metric
> 
> 7. frontend -> contacts  
>    - Protocol: HTTP  
>    - Evidence: istio_requests_total metric
> 
> Additionally, runtime-observed TCP connections (database dependencies) confirmed by mesh telemetry:
> 
> 1. userservice -> accounts-db  
>    - Protocol: TCP  
>    - Evidence: istio_tcp_connections_opened_total metric (2 connections)
> 
> 2. contacts -> accounts-db  
>    - Protocol: TCP  
>    - Evidence: istio_tcp_connections_opened_total metric (2 connections)
> 
> 3. ledgerwriter -> ledger-db  
>    - Protocol: TCP  
>    - Evidence: istio_tcp_connections_opened_total metric (5191 connections)
> 
> 4. balancereader -> ledger-db  
>    - Protocol: TCP  
>    - Evidence: istio_tcp_connections_opened_total metric (5197 connections)
> 
> 5. transactionhistory -> ledger-db  
>    - Protocol: TCP  
>    - Evidence: istio_tcp_connections_opened_total metric (5191 connections)
> 
> These edges represent the live mesh telemetry-observed dependencies in the system.

**rag** — P 1.00, R 0.67, off-graph names 0 (not in the report either: 0)

> The edges backed by live mesh telemetry (runtime-observed synchronous service-to-service calls) with observed request counts are:
> 
> 1. frontend -> balancereader: 14 requests  
> 2. frontend -> ledgerwriter: 6 requests  
> 3. frontend -> contacts: 14 requests  
> 4. frontend -> transactionhistory: 14 requests  
> 5. frontend -> userservice: 4 requests  
> 6. ledgerwriter -> balancereader: 2 requests  
> 
> All these edges have valid runtime evidence from Istio telemetry counters (istio_requests_total). No external egress edges were observed.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The edges backed by live mesh telemetry (runtime observed) in the bank-of-anthos namespace are:
> 
> - istio-ingressgateway -> frontend (76 requests)
> - frontend -> ledgerwriter (6 requests)
> - frontend -> balancereader (14 requests)
> - frontend -> transactionhistory (14 requests)
> - frontend -> userservice (4 requests)
> - frontend -> contacts (14 requests)
> - ledgerwriter -> balancereader (2 requests)
> - ledgerwriter -> ledger-db (5191 TCP connections)
> - balancereader -> ledger-db (5197 TCP connections)
> - transactionhistory -> ledger-db (5191 TCP connections)
> - userservice -> accounts-db (2 TCP connections)
> - contacts -> accounts-db (2 TCP connections)
> 
> All 12 business and datastore edges in this namespace were observed at runtime with telemetry evidence from Istio.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The edges backed by live mesh telemetry (runtime observed) in the bank-of-anthos namespace are:
> 
> - istio-ingressgateway -> frontend (76 requests)
> - frontend -> ledgerwriter (6 requests)
> - frontend -> balancereader (14 requests)
> - frontend -> transactionhistory (14 requests)
> - frontend -> userservice (4 requests)
> - frontend -> contacts (14 requests)
> - ledgerwriter -> balancereader (2 requests)
> - ledgerwriter -> ledger-db (5191 TCP connections)
> - balancereader -> ledger-db (5197 TCP connections)
> - transactionhistory -> ledger-db (5191 TCP connections)
> - userservice -> accounts-db (2 TCP connections)
> - contacts -> accounts-db (2 TCP connections)
> 
> All 12 business and datastore edges in this namespace were observed at runtime with telemetry evidence from Istio.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The edges backed by live mesh telemetry (runtime observed) in the bank-of-anthos namespace are:
> 
> - istio-ingressgateway -> frontend (76 requests)
> - frontend -> ledgerwriter (6 requests)
> - frontend -> balancereader (14 requests)
> - frontend -> transactionhistory (14 requests)
> - frontend -> userservice (4 requests)
> - frontend -> contacts (14 requests)
> - ledgerwriter -> balancereader (2 requests)
> - ledgerwriter -> ledger-db (5191 TCP connections)
> - balancereader -> ledger-db (5197 TCP connections)
> - transactionhistory -> ledger-db (5191 TCP connections)
> - userservice -> accounts-db (2 TCP connections)
> - contacts -> accounts-db (2 TCP connections)
> 
> All 12 business and datastore edges in this namespace were observed at runtime with telemetry evidence from Istio.

### 哪幾個服務背後有掛資料庫？

- gold (db-users, hold-out sentence): [ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: router db-users 0.81 (next dependencies-of 0.60) → [db-users()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告，以下服務背後有連接資料庫：
> 
> 1. userservice 連接 accounts-db 資料庫
> 2. contacts 連接 accounts-db 資料庫
> 3. ledgerwriter 連接 ledger-db 資料庫
> 4. balancereader 連接 ledger-db 資料庫
> 5. transactionhistory 連接 ledger-db 資料庫
> 
> 這些連接均有運行時的 TCP 連線證據支持。

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告內容，有掛資料庫的服務如下：
> 
> 1. userservice：背後連接 accounts-db 資料庫，用於儲存使用者帳戶資訊。
> 2. contacts：背後連接 accounts-db 資料庫，用於儲存使用者聯絡資訊。
> 3. ledgerwriter：背後連接 ledger-db 資料庫，用於記錄金融交易。
> 4. balancereader：背後連接 ledger-db 資料庫。
> 5. transactionhistory：背後連接 ledger-db 資料庫，用於取得過去金融交易紀錄。
> 
> 資料庫本身有兩個：
> - accounts-db：儲存使用者帳戶和聯絡資訊。
> - ledger-db：儲存所有金融交易紀錄。
> 
> 以上服務皆有與資料庫的 TCP 連線觀察到，且文件中有記載。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的圖譜事實與執行期觀察，以下服務背後有連接資料庫：
> 
> - ledgerwriter 連接 ledger-db
> - balancereader 連接 ledger-db
> - transactionhistory 連接 ledger-db
> - userservice 連接 accounts-db
> - contacts 連接 accounts-db
> 
> 這些連線皆有執行期的 TCP 連線數據觀察到，信心度高。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的圖譜事實與執行期觀察，以下服務背後有連接資料庫：
> 
> - ledgerwriter 連接 ledger-db
> - balancereader 連接 ledger-db
> - transactionhistory 連接 ledger-db
> - userservice 連接 accounts-db
> - contacts 連接 accounts-db
> 
> 這些連線皆有執行期的 TCP 連線數據觀察到，信心度高。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的圖譜事實與執行期觀察，以下服務背後有連接資料庫：
> 
> - ledgerwriter 連接 ledger-db
> - balancereader 連接 ledger-db
> - transactionhistory 連接 ledger-db
> - userservice 連接 accounts-db
> - contacts 連接 accounts-db
> 
> 這些連線皆有執行期的 TCP 連線數據觀察到，信心度高。

### which services open connections to accounts-db or ledger-db?

- gold (db-users, hold-out sentence): [ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: llm planner → [db-users()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that open connections to the databases are:
> 
> - For accounts-db:
>   - userservice
>   - contacts
> 
> - For ledger-db:
>   - ledgerwriter
>   - balancereader
>   - transactionhistory
> 
> These connections are confirmed by runtime-observed TCP connections.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that open connections to the accounts-db are:
> - userservice
> - contacts
> 
> The services that open connections to the ledger-db are:
> - ledgerwriter
> - transactionhistory
> - balancereader

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that open connections to the databases are:
> 
> - To accounts-db:
>   - userservice (2 TCP connections observed)
>   - contacts (2 TCP connections observed)
> 
> - To ledger-db:
>   - ledgerwriter (5191 TCP connections observed)
>   - balancereader (5197 TCP connections observed)
>   - transactionhistory (5191 TCP connections observed)
> 
> All these connections were observed at runtime with high confidence (from Istio metrics).

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that open connections to the databases are:
> 
> - To accounts-db:
>   - userservice (2 TCP connections observed)
>   - contacts (2 TCP connections observed)
> 
> - To ledger-db:
>   - ledgerwriter (5191 TCP connections observed)
>   - balancereader (5197 TCP connections observed)
>   - transactionhistory (5191 TCP connections observed)
> 
> All these connections were observed at runtime with high confidence (from Istio metrics).

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that open connections to the databases are:
> 
> - To accounts-db:
>   - userservice (2 TCP connections observed)
>   - contacts (2 TCP connections observed)
> 
> - To ledger-db:
>   - ledgerwriter (5191 TCP connections observed)
>   - balancereader (5197 TCP connections observed)
>   - transactionhistory (5191 TCP connections observed)
> 
> All these connections were observed at runtime with high confidence (from Istio metrics).

### 要從零把整套系統架起來，順序該怎麼安排？

- gold (deploy-order, hold-out sentence): [istio-ingressgateway, frontend, ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: router deploy-order 0.57 (next startup-needs 0.44) → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.89, off-graph names 0 (not in the report either: 0)

> 根據報告中系統組件的部署狀況與相依關係，從零開始架設整套 bank-of-anthos 系統，建議的部署順序如下：
> 
> 1. **部署資料庫組件（accounts-db、ledger-db）**  
>    - 這兩個資料庫是其他服務的基礎依賴，必須先部署並確保運行正常。  
>    - accounts-db 用於存放使用者帳戶資訊與聯絡資料。  
>    - ledger-db 用於存放所有金融交易紀錄。
> 
> 2. **部署後端應用服務**  
>    按照相依關係，先部署不依賴其他服務的後端服務，再部署依賴其他服務的：  
>    - userservice（依賴 accounts-db）  
>    - contacts（依賴 accounts-db）  
>    - balancereader（依賴 ledger-db）  
>    - transactionhistory（依賴 ledger-db）  
>    - ledgerwriter（依賴 balancereader 與 ledger-db）
> 
> 3. **部署前端服務（frontend）**  
>    - frontend 依賴多個後端服務（ledgerwriter、balancereader、transactionhistory、userservice、contacts），必須在這些後端服務部署並運行後再部署。
> 
> 4. **部署 Istio Ingress Gateway 與相關網路設定**  
>    - 確保外部流量能夠進入 frontend 服務。
> 
> 5. **驗證整體系統運作**  
>    - 確認所有服務間的同步呼叫與資料庫連線正常。  
>    - 確認 Pod 狀態皆為 Running 且 Ready。
> 
> 此順序依據服務間的同步呼叫與資料庫依賴關係，確保基礎資料庫與後端服務先行部署，前端與入口網關最後部署，以避免服務啟動時找不到依賴。

**rag** — P 1.00, R 0.89, off-graph names 8 (not in the report either: 0)

> 從零架設整套系統，建議的順序如下，依據服務間的依賴關係與資料庫初始化流程安排：
> 
> 1. **初始化資料庫**
>    - 先部署並初始化兩個主要資料庫：
>      - `accounts-db`（帳戶資料庫）
>      - `ledger-db`（交易帳本資料庫）
>    - 使用對應的初始化工作（populate jobs）：
>      - `populate-accounts-db`
>      - `populate-ledger-db`
>    - 這些初始化工作會使用對應的 ConfigMap（如 `environment-config`, `accounts-db-config`, `demo-data-config`, `ledger-db-config`）來設定環境變數與資料。
> 
> 2. **部署資料庫服務**
>    - 確保 `accounts-db` 和 `ledger-db` 服務正常運作，並且資料庫已經初始化完成。
> 
> 3. **部署後端服務**
>    - 依序部署依賴資料庫的後端服務：
>      - `userservice`（使用者服務）
>      - `contacts`（聯絡人服務）
>      - `ledgerwriter`（交易寫入服務）
>      - `balancereader`（餘額讀取服務）
>      - `transactionhistory`（交易歷史服務）
>    - 這些服務會注入相應的 ConfigMap（如 `environment-config`, `accounts-db-config`, `ledger-db-config`, `service-api-config`）來設定環境變數與服務端點。
> 
> 4. **部署前端服務**
>    - 部署 `frontend` 服務，並注入必要的 ConfigMap（如 `demo-data-config`, `oauth-config`, `environment-config`, `service-api-config`）。
> 
> 5. **部署負載產生器**
>    - 部署 `loadgenerator`，用於模擬流量，並設定其連接到 `frontend`。
> 
> 此順序確保資料庫先行建立並初始化，後端服務依賴資料庫可正常啟動，最後前端與負載產生器部署完成整個系統的運作環境。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 從零部署這套系統的順序（由底層服務開始，確保依賴都已啟動）如下，依據圖中部署階層（tier）與相依關係：
> 
> 1. 最底層資料庫（tier 4）：
>    - ledger-db
>    - accounts-db
> 
> 2. 中間層讀取服務（tier 3）：
>    - balancereader
> 
> 3. 中間層寫入與歷史服務（tier 2）：
>    - ledgerwriter
>    - transactionhistory
>    - userservice
>    - contacts
> 
> 4. 前端服務（tier 1）：
>    - frontend
> 
> 5. 入口閘道（tier 0）：
>    - istio-ingressgateway
> 
> 這樣的順序確保每個服務啟動時，其所依賴的服務已經可用。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 從零部署這套系統的順序（由底層服務開始，確保依賴都已啟動）如下，依據圖中部署階層（tier）與相依關係：
> 
> 1. 最底層資料庫（tier 4）：
>    - ledger-db
>    - accounts-db
> 
> 2. 中間層讀取服務（tier 3）：
>    - balancereader
> 
> 3. 中間層寫入與歷史服務（tier 2）：
>    - ledgerwriter
>    - transactionhistory
>    - userservice
>    - contacts
> 
> 4. 前端服務（tier 1）：
>    - frontend
> 
> 5. 入口閘道（tier 0）：
>    - istio-ingressgateway
> 
> 這樣的順序確保每個服務啟動時，其所依賴的服務已經可用。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 從零部署這套系統的順序（由底層服務開始，確保依賴都已啟動）如下，依據圖中部署階層（tier）與相依關係：
> 
> 1. 最底層資料庫（tier 4）：
>    - ledger-db
>    - accounts-db
> 
> 2. 中間層讀取服務（tier 3）：
>    - balancereader
> 
> 3. 中間層寫入與歷史服務（tier 2）：
>    - ledgerwriter
>    - transactionhistory
>    - userservice
>    - contacts
> 
> 4. 前端服務（tier 1）：
>    - frontend
> 
> 5. 入口閘道（tier 0）：
>    - istio-ingressgateway
> 
> 這樣的順序確保每個服務啟動時，其所依賴的服務已經可用。

### give me a rollout sequence that respects the dependencies

- gold (deploy-order, hold-out sentence): [istio-ingressgateway, frontend, ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: router deploy-order 0.60 (next externals 0.45) → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Based on the dependency analysis report for the `bank-of-anthos` microservices, the rollout sequence should respect both application service dependencies and database dependencies. Here is a recommended rollout order:
> 
> 1. **accounts-db**  
>    - Database storing user account information.  
>    - Must be available before services that depend on it.
> 
> 2. **ledger-db**  
>    - Database storing financial transaction records.  
>    - Must be available before services that depend on it.
> 
> 3. **userservice**  
>    - Depends on accounts-db (database).  
>    - Handles authentication and user account management.
> 
> 4. **contacts**  
>    - Depends on accounts-db (database).  
>    - Manages user relationships for fund transfers.
> 
> 5. **balancereader**  
>    - Depends on ledger-db (database).  
>    - Provides current account balance information.
> 
> 6. **transactionhistory**  
>    - Depends on ledger-db (database).  
>    - Retrieves past financial transactions.
> 
> 7. **ledgerwriter**  
>    - Depends on ledger-db (database) and balancereader (application service).  
>    - Processes and validates financial transactions.
> 
> 8. **frontend**  
>    - Depends on ledgerwriter, balancereader, transactionhistory, userservice, and contacts (all application services).  
>    - Serves the web UI and acts as the entry point.
> 
> 9. **istio-ingressgateway**  
>    - Acts as ingress to frontend.  
>    - Should be ready after frontend is deployed.
> 
> This sequence ensures that databases are ready before dependent services start, and that backend services are available before frontend and ingress gateway.
> 
> Summary rollout order:  
> accounts-db → ledger-db → userservice → contacts → balancereader → transactionhistory → ledgerwriter → frontend → istio-ingressgateway

**rag** — P 1.00, R 0.78, off-graph names 1 (not in the report either: 1)

> Based on the documented and runtime-confirmed dependencies among services and databases, a rollout sequence respecting dependencies would be:
> 
> 1. Deploy databases first:
>    - accounts-db (used by userservice and contacts)
>    - ledger-db (used by balancereader, transactionhistory, ledgerwriter)
> 
> 2. Deploy services that depend on accounts-db:
>    - userservice
>    - contacts
> 
> 3. Deploy services that depend on ledger-db:
>    - balancereader
>    - transactionhistory
>    - ledgerwriter
> 
> This sequence ensures that all database dependencies are available before the services that rely on them start, preventing connection failures. Since no other service-to-service dependencies are explicitly documented or observed at runtime, this order respects the known infrastructure dependencies.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The rollout sequence respecting the dependencies (deepest tier first so every service finds what it calls already running) is:
> 
> 1. Tier 4: ledger-db, accounts-db (databases)
> 2. Tier 3: balancereader
> 3. Tier 2: ledgerwriter, transactionhistory, userservice, contacts
> 4. Tier 1: frontend
> 5. Tier 0: istio-ingressgateway
> 
> This order ensures that each service's dependencies are already deployed before it starts.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The rollout sequence respecting the dependencies (deepest tier first so every service finds what it calls already running) is:
> 
> 1. Tier 4: ledger-db, accounts-db (databases)
> 2. Tier 3: balancereader
> 3. Tier 2: ledgerwriter, transactionhistory, userservice, contacts
> 4. Tier 1: frontend
> 5. Tier 0: istio-ingressgateway
> 
> This order ensures that each service's dependencies are already deployed before it starts.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The rollout sequence respecting the dependencies (deepest tier first so every service finds what it calls already running) is:
> 
> 1. Tier 4: ledger-db, accounts-db (databases)
> 2. Tier 3: balancereader
> 3. Tier 2: ledgerwriter, transactionhistory, userservice, contacts
> 4. Tier 1: frontend
> 5. Tier 0: istio-ingressgateway
> 
> This order ensures that each service's dependencies are already deployed before it starts.


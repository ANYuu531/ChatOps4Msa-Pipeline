# Pure LLM vs the grounded pipeline

- archive: `docs/experiments/archives/824657585331372043-1790044430313.json` (GoogleCloudPlatform/bank-of-anthos, runtime)
- model: `gpt-4.1-mini`, temperature 0; 26 questions × 4 arms
- routing: T/M/H 0.51/0.10/0.80; question-refiner=true
- `depweaver-before` is the pipeline as it was until 2026-11-12 (router, else planner); `depweaver` adds the question refiner. When both run the same queries the answer is the same call, asked once.
- gold answers: the graph query engine's own result for the labelled query
- report given to arm 1: 19775 of 19775 characters

Precision, recall and F1 are over the 7 questions whose graph answer names at least one node. The 3 whose graph answer is "nothing" are **not** scored automatically — counting names cannot tell a useful "they are unrelated, X and Y are the ones that use it" from a list of everything — they are read by hand in the detail below; the last column is how many services each arm named there beyond the ones the question itself spells.

| arm | precision | recall | F1 | off-graph names / question | of those, not in the report | names beyond the question, "nothing" questions |
|---|---|---|---|---|---|---|
| report-only | 1.000 | 0.943 | 0.964 | 0.00 | 0.00 | 8, 8, 0 |
| rag | 0.982 | 0.885 | 0.925 | 0.30 | 0.00 | 0, 8, 0 |
| depweaver-before | 0.984 | 1.000 | 0.992 | 0.00 | 0.00 | 0, 0, 0 |
| depweaver | 0.984 | 1.000 | 0.992 | 0.00 | 0.00 | 0, 0, 0 |
| depweaver, reply only | 0.984 | 1.000 | 0.992 | 0.00 | 0.00 | 0, 0, 0 |

## Hold-out sentences

16 sentences of the 2026-09-14 router hold-out for this project: one expected intent, a non-empty node set as the engine's answer for it. They were written to be phrased unlike the router's examples; the refiner had a say on **8** of them and the queries that were run differ on **1**. Kept apart from the table above so that one stays comparable with the earlier rounds.

| arm | precision | recall | F1 | off-graph names / question | of those, not in the report | names beyond the question, "nothing" questions |
|---|---|---|---|---|---|---|
| report-only | 0.929 | 0.960 | 0.935 | 0.13 | 0.00 | — |
| rag | 0.988 | 0.911 | 0.942 | 0.81 | 0.25 | — |
| depweaver-before | 1.000 | 0.988 | 0.993 | 0.00 | 0.00 | — |
| depweaver | 1.000 | 0.988 | 0.993 | 0.00 | 0.00 | — |
| depweaver, reply only | 1.000 | 0.988 | 0.993 | 0.00 | 0.00 | — |

- chat calls: 107 (393140 prompt + 11485 completion tokens)

## What the refiner changed

Of 26 questions: a rewording was tried on 9 unsure ones and used on 8; **the queries that were run differ on 1**. On every other question `depweaver` and `depweaver-before` are the same answer.

| question | router alone | what the refiner did | queries before | queries now |
|---|---|---|---|---|
| frontend 會呼叫哪些服務？ | dependencies-of 0.81 (next dependents-of 0.69) | untouched (confident) | [dependencies-of(frontend)] | same |
| Which services call ledgerwriter? | dependents-of 0.90 (next dependencies-of 0.85) | untouched (confident) | [dependents-of(ledgerwriter)] | same |
| 如果 accounts-db 掛掉，哪些服務會受影響？ | impact-of 0.70 (next dependents-of 0.64) unsure (unsure) | rewritten: "如果 accounts-db 掛了會影響誰？" → impact-of 1.00 (next dependents-of 0.59) | [impact-of(accounts-db)] | same |
| What has to be running before frontend can serve a request? | startup-needs 0.81 (next dependents-of 0.56) | untouched (confident) | [startup-needs(frontend)] | same |
| 哪些服務會直接存取資料庫？ | db-users 0.86 (next dependencies-of 0.56) | untouched (confident) | [db-users()] | same |
| Which dependencies were never confirmed by runtime traffic? | uncovered 0.82 (next uncovered 0.54) | untouched (confident) | [uncovered(), unobserved-edges()] | same |
| 圖上有哪些節點其實沒有部署起來？ | undeployed 0.62 (next deploy-order 0.51) | untouched (confident) | [undeployed()] | same |
| List every external host this system talks to. | externals 0.66 (next dependencies-of 0.34) | untouched (confident) | [externals()] | same |
| 部署順序應該怎麼排？ | deploy-order 0.76 (next undeployed 0.53) | untouched (confident) | [deploy-order()] | same |
| transactionhistory 和 ledger-db 之間有沒有關係？ | path 0.74 (next subgraph 0.58) | untouched (confident) | [path(transactionhistory, ledger-db)] | same |
| ledgerwriter 往下會連到哪些元件？ | dependencies-of 0.63 (next startup-needs 0.53) | untouched (confident) | [dependencies-of(ledgerwriter)] | same |
| list everything frontend sends requests to | path 0.60 (next dependencies-of 0.59) unsure (unsure) | untouched (the step does not apply) → planner | [dependencies-of(frontend)] | same |
| balancereader 的請求是從哪些服務來的？ | dependents-of 0.73 (next dependencies-of 0.69) unsure (unsure) | rewritten: "balancereader 的上游是誰？" → dependents-of 1.00 (next dependencies-of 0.86) | [dependents-of(balancereader)] | same |
| name the services that send requests into userservice | dependents-of 0.76 (next dependencies-of 0.73) unsure (unsure) | rewritten: "which services use userservice?" → dependents-of 1.00 (next dependencies-of 0.94) | [dependents-of(userservice)] | same |
| accounts-db 當機的話，前端哪些功能會受牽連？ | path 0.63 (next dependents-of 0.62) unsure (unsure) | rewritten: "如果 accounts-db 掛了會影響誰？" → impact-of 1.00 (next dependents-of 0.59) | [impact-of(accounts-db)] | **[impact-of(accounts-db), impact-of(frontend)]** |
| if ledger-db went offline, which services would feel it? | impact-of 0.63 (next dependents-of 0.62) unsure (unsure) | rewritten: "if ledger-db is unavailable, what stops working?" → impact-of 1.00 (next dependents-of 0.61) | [impact-of(ledger-db)] | same |
| balancereader 開起來之前，哪些依賴要先就緒？ | startup-needs 0.66 (next dependents-of 0.65) unsure (unsure) | rewritten: "balancereader 啟動前需要哪些東西在跑？" → startup-needs 1.00 (next dependencies-of 0.60) | [startup-needs(balancereader)] | same |
| before starting transactionhistory, what needs to be healthy? | startup-needs 0.70 (next dependents-of 0.54) | untouched (confident) | [startup-needs(transactionhistory)] | same |
| 從 istio-ingressgateway 進來的請求要怎樣才會走到 accounts-db？ | path 0.75 (next dependents-of 0.54) | untouched (confident) | [path(istio-ingressgateway, accounts-db)] | same |
| trace the hops between contacts and accounts-db | path 0.54 (next dependents-of 0.47) unsure (unsure) | rewritten: "is there a path from contacts to accounts-db?" → path 1.00 (next dependents-of 0.50) | [path(contacts, accounts-db)] | same |
| Istio 監測到有請求經過的依賴是哪幾條？ | observed-edges 0.60 (next externals 0.48) | untouched (confident) | [observed-edges()] | same |
| show the edges backed by live mesh telemetry | observed-edges 0.47 (next uncovered 0.47) unsure (unsure) | rewritten: "list the observed edges" → observed-edges 1.00 (next uncovered 0.62) | [observed-edges()] | same |
| 哪幾個服務背後有掛資料庫？ | db-users 0.81 (next dependencies-of 0.60) | untouched (confident) | [db-users()] | same |
| which services open connections to accounts-db or ledger-db? | path 0.74 (next dependents-of 0.71) unsure (unsure) | rewording rejected (rewrite drifts from the question) → planner | [db-users()] | same |
| 要從零把整套系統架起來，順序該怎麼安排？ | deploy-order 0.57 (next startup-needs 0.44) | untouched (confident) | [deploy-order()] | same |
| give me a rollout sequence that respects the dependencies | deploy-order 0.60 (next externals 0.45) | untouched (confident) | [deploy-order()] | same |

## Every question

### frontend 會呼叫哪些服務？

- gold (dependencies-of): [frontend, ledgerwriter, balancereader, transactionhistory, userservice, contacts]
- plan: router dependencies-of 0.81 (next dependents-of 0.69) → [dependencies-of(frontend)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告，frontend 會呼叫以下服務：
> 
> 1. ledgerwriter
> 2. balancereader
> 3. transactionhistory
> 4. userservice
> 5. contacts
> 
> 這些呼叫都是同步的 HTTP 服務呼叫，且在運行時有被觀察到。

**rag** — P 1.00, R 0.83, off-graph names 0 (not in the report either: 0)

> 根據報告，frontend 會呼叫以下服務：
> 
> - userservice
> - ledgerwriter
> - contacts
> - balancereader
> 
> 這些呼叫都是透過 HTTP 協議進行，且在運行時有觀察到實際請求。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中圖譜的事實，frontend 服務會呼叫以下服務（全部為同步 HTTP 呼叫，且在執行期都有觀察到流量）：
> 
> - ledgerwriter
> - balancereader
> - transactionhistory
> - userservice
> - contacts
> 
> 這些呼叫都有執行期的請求紀錄，證實確實存在呼叫行為。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中圖譜的事實，frontend 服務會呼叫以下服務（全部為同步 HTTP 呼叫，且在執行期都有觀察到流量）：
> 
> - ledgerwriter
> - balancereader
> - transactionhistory
> - userservice
> - contacts
> 
> 這些呼叫都有執行期的請求紀錄，證實確實存在呼叫行為。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中圖譜的事實，frontend 服務會呼叫以下服務（全部為同步 HTTP 呼叫，且在執行期都有觀察到流量）：
> 
> - ledgerwriter
> - balancereader
> - transactionhistory
> - userservice
> - contacts
> 
> 這些呼叫都有執行期的請求紀錄，證實確實存在呼叫行為。

### Which services call ledgerwriter?

- gold (dependents-of): [frontend, ledgerwriter]
- plan: router dependents-of 0.90 (next dependencies-of 0.85) → [dependents-of(ledgerwriter)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the dependency analysis report, the service that calls ledgerwriter is:
> 
> - frontend
> 
> This is confirmed by runtime-observed synchronous invocation evidence. No other services are documented or observed to call ledgerwriter directly.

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

> 根據報告，accounts-db 是用來儲存使用者帳戶資訊和聯絡人資料的資料庫。runtime 觀察到以下服務有與 accounts-db 的 TCP 連線依賴：
> 
> - userservice
> - contacts
> 
> 因此，如果 accounts-db 掛掉，userservice 和 contacts 這兩個服務會受到影響，因為它們需要存取 accounts-db 來完成其功能。其他服務沒有直接依賴 accounts-db 的證據。

**rag** — P 1.00, R 0.60, off-graph names 0 (not in the report either: 0)

> 根據報告資料，accounts-db 是一個資料庫，負責儲存使用者帳戶資訊和聯絡資料。以下服務有直接依賴 accounts-db：
> 
> 1. userservice：有高信心的直接資料庫依賴，透過 TCP 連線與 accounts-db 互動，用於儲存使用者帳戶資訊。
> 2. contacts：同樣有高信心的直接資料庫依賴，透過 TCP 連線與 accounts-db 互動，用於儲存使用者聯絡資訊。
> 
> 因此，如果 accounts-db 掛掉，userservice 和 contacts 這兩個服務會受到影響，因為它們無法存取所需的帳戶和聯絡資料庫。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 如果 accounts-db 掛掉，會受影響的服務有 4 個，依距離深度排序如下：
> 
> - 深度 1：userservice、contacts
> - 深度 2：frontend
> - 深度 3：istio-ingressgateway
> 
> 這表示這些服務直接或間接依賴 accounts-db，accounts-db 故障會影響它們的正常運作。此資訊來自依賴圖的計算結果。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 如果 accounts-db 掛掉，會受影響的服務有 4 個，依距離深度排序如下：
> 
> - 深度 1：userservice、contacts
> - 深度 2：frontend
> - 深度 3：istio-ingressgateway
> 
> 這表示這些服務直接或間接依賴 accounts-db，accounts-db 故障會影響它們的正常運作。此資訊來自依賴圖的計算結果。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 如果 accounts-db 掛掉，會受影響的服務有 4 個，依距離深度排序如下：
> 
> - 深度 1：userservice、contacts
> - 深度 2：frontend
> - 深度 3：istio-ingressgateway
> 
> 這表示這些服務直接或間接依賴 accounts-db，accounts-db 故障會影響它們的正常運作。此資訊來自依賴圖的計算結果。

### What has to be running before frontend can serve a request?

- gold (startup-needs): [frontend, ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: router startup-needs 0.81 (next dependents-of 0.56) → [startup-needs(frontend)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend can serve a request, the following services and databases must be running and ready:
> 
> 1. **balancereader** service — frontend calls balancereader to get current account balance information.
> 2. **ledgerwriter** service — frontend calls ledgerwriter to process and validate financial transactions.
> 3. **transactionhistory** service — frontend calls transactionhistory to retrieve past financial transactions.
> 4. **userservice** service — frontend calls userservice for authentication and user account management.
> 5. **contacts** service — frontend calls contacts to manage user account relationships for fund transfers.
> 
> Additionally, these backend services depend on their respective databases, which must also be running:
> 
> - **accounts-db** database — used by userservice and contacts.
> - **ledger-db** database — used by ledgerwriter, balancereader, and transactionhistory.
> 
> In summary, the frontend depends on the backend services (balancereader, ledgerwriter, transactionhistory, userservice, contacts), and those services depend on the databases (accounts-db and ledger-db). All these components must be running and ready before the frontend can fully serve requests.

**rag** — P 0.88, R 0.88, off-graph names 0 (not in the report either: 0)

> Before the frontend can serve a request, the istio-ingressgateway must be running because it acts as the ingress gateway to the frontend. This is confirmed by the runtime-observed edge from istio-ingressgateway to frontend with 76 observed requests.
> 
> Additionally, the frontend depends on several backend services to fulfill its operations, as evidenced by runtime-observed synchronous calls from frontend to these services:
> - userservice (4 requests observed)
> - balancereader (14 requests observed)
> - ledgerwriter (6 requests observed)
> - contacts (14 requests observed)
> - transactionhistory (14 requests observed)
> 
> Therefore, for the frontend to fully serve a request, the following must be running:
> - istio-ingressgateway (ingress gateway)
> - userservice
> - balancereader
> - ledgerwriter
> - contacts
> - transactionhistory
> 
> Also, the backend services balancereader, ledgerwriter, and transactionhistory depend on the ledger-db database, which must be accessible for their operations.
> 
> In summary, the istio-ingressgateway and all these backend services (userservice, balancereader, ledgerwriter, contacts, transactionhistory) along with the ledger-db database must be running before the frontend can serve a request.

**depweaver-before** — P 0.89, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running and reachable, according to the dependency graph and implied startup order:
> 
> - Databases (deepest tier, must be ready first):
>   - ledger-db
>   - accounts-db
> 
> - Services that depend on the databases (next tier):
>   - balancereader
> 
> - Services that depend on balancereader and databases (next tier):
>   - ledgerwriter
>   - transactionhistory
>   - userservice
>   - contacts
> 
> - Then the frontend service itself can start and serve requests.
> 
> This order ensures that all services frontend depends on are already running and available. The ingress gateway depends on frontend but is not required before frontend starts.
> 
> This is confirmed by the graph tiers and the startup order:  
> [ledger-db, accounts-db] → [balancereader] → [ledgerwriter, transactionhistory, userservice, contacts] → [frontend] → [istio-ingressgateway]

**depweaver** — P 0.89, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running and reachable, according to the dependency graph and implied startup order:
> 
> - Databases (deepest tier, must be ready first):
>   - ledger-db
>   - accounts-db
> 
> - Services that depend on the databases (next tier):
>   - balancereader
> 
> - Services that depend on balancereader and databases (next tier):
>   - ledgerwriter
>   - transactionhistory
>   - userservice
>   - contacts
> 
> - Then the frontend service itself can start and serve requests.
> 
> This order ensures that all services frontend depends on are already running and available. The ingress gateway depends on frontend but is not required before frontend starts.
> 
> This is confirmed by the graph tiers and the startup order:  
> [ledger-db, accounts-db] → [balancereader] → [ledgerwriter, transactionhistory, userservice, contacts] → [frontend] → [istio-ingressgateway]

**depweaver, reply only** — P 0.89, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running and reachable, according to the dependency graph and implied startup order:
> 
> - Databases (deepest tier, must be ready first):
>   - ledger-db
>   - accounts-db
> 
> - Services that depend on the databases (next tier):
>   - balancereader
> 
> - Services that depend on balancereader and databases (next tier):
>   - ledgerwriter
>   - transactionhistory
>   - userservice
>   - contacts
> 
> - Then the frontend service itself can start and serve requests.
> 
> This order ensures that all services frontend depends on are already running and available. The ingress gateway depends on frontend but is not required before frontend starts.
> 
> This is confirmed by the graph tiers and the startup order:  
> [ledger-db, accounts-db] → [balancereader] → [ledgerwriter, transactionhistory, userservice, contacts] → [frontend] → [istio-ingressgateway]

### 哪些服務會直接存取資料庫？

- gold (db-users): [ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: router db-users 0.86 (next dependencies-of 0.56) → [db-users()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的觀察與證據，以下服務會直接存取資料庫：
> 
> 1. userservice 直接存取 accounts-db 資料庫  
> 2. contacts 直接存取 accounts-db 資料庫  
> 3. ledgerwriter 直接存取 ledger-db 資料庫  
> 4. balancereader 直接存取 ledger-db 資料庫  
> 5. transactionhistory 直接存取 ledger-db 資料庫  
> 
> 這些關係均有高信心的運行時 TCP 連線證據支持。

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告資料，下列服務會直接存取資料庫：
> 
> 1. userservice 直接存取 accounts-db 資料庫，用於儲存使用者帳戶資訊。
> 2. contacts 直接存取 accounts-db 資料庫，用於儲存使用者聯絡資訊。
> 3. ledgerwriter 直接存取 ledger-db 資料庫，用於記錄金融交易。
> 4. transactionhistory 直接存取 ledger-db 資料庫。
> 5. balancereader 直接存取 ledger-db 資料庫。
> 
> 這些服務與資料庫之間的連線皆有高信心的運行時 TCP 連線觀察證據。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖與執行期觀察，以下服務會直接存取資料庫：
> 
> - ledgerwriter → ledger-db
> - balancereader → ledger-db
> - transactionhistory → ledger-db
> - userservice → accounts-db
> - contacts → accounts-db
> 
> 這些連線都是透過 TCP 連接，且在執行期都有被觀察到，信心等級高。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖與執行期觀察，以下服務會直接存取資料庫：
> 
> - ledgerwriter → ledger-db
> - balancereader → ledger-db
> - transactionhistory → ledger-db
> - userservice → accounts-db
> - contacts → accounts-db
> 
> 這些連線都是透過 TCP 連接，且在執行期都有被觀察到，信心等級高。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖與執行期觀察，以下服務會直接存取資料庫：
> 
> - ledgerwriter → ledger-db
> - balancereader → ledger-db
> - transactionhistory → ledger-db
> - userservice → accounts-db
> - contacts → accounts-db
> 
> 這些連線都是透過 TCP 連接，且在執行期都有被觀察到，信心等級高。

### Which dependencies were never confirmed by runtime traffic?

- gold (unobserved-edges): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router uncovered 0.82 (next uncovered 0.54) → [uncovered(), unobserved-edges()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 8 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the report, all documented synchronous and database dependencies listed have runtime evidence confirming their existence, except for asynchronous communication dependencies, which were not observed or documented at all.
> 
> Specifically:
> 
> - All synchronous service-to-service calls listed (e.g., frontend to ledgerwriter, frontend to balancereader, ledgerwriter to balancereader, frontend to transactionhistory, frontend to userservice, frontend to contacts) have runtime-observed edges with request counts.
> 
> - All database dependencies (userservice -> accounts-db, contacts -> accounts-db, ledgerwriter -> ledger-db, balancereader -> ledger-db, transactionhistory -> ledger-db) have runtime-observed TCP connection counts.
> 
> - No asynchronous communication dependencies or broker relationships were observed or documented.
> 
> - Some documented synchronous calls have unknown HTTP methods and endpoints, but their runtime invocation is confirmed.
> 
> Therefore, no documented dependencies were completely unconfirmed by runtime traffic, except asynchronous dependencies which do not exist in this system per the report.

**rag** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the report, all documented infrastructure dependencies between services and databases were confirmed by runtime traffic, with high confidence. Specifically:
> 
> - All 7 business service-to-service edges were observed at runtime (100% coverage).
> - All 5 data layer (database) edges were observed at runtime (100% coverage).
> 
> However, there is a noted gap in runtime evidence for external dependencies (external egress edges). No runtime evidence of external calls was observed in either HTTP or TCP queries. This means:
> 
> - External dependencies were not confirmed by runtime traffic.
> - The report recommends applying ServiceEntry manifests for expected external hosts and driving traffic to collect runtime evidence.
> 
> In summary, all internal service and database dependencies were confirmed by runtime traffic, but no external dependencies were confirmed at runtime.

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the report's graph facts and runtime coverage:
> 
> - All 7 business (service-to-service) edges were observed at runtime (100% coverage).
> - All 5 data layer (database) edges were observed at runtime (100% coverage).
> - There are no edges declared in code/docs without runtime observation.
> - There are no edges mentioned only without usage signal.
> 
> Therefore, every dependency in this report was confirmed by runtime traffic. No dependencies lack runtime confirmation.

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the report's graph facts and runtime coverage:
> 
> - All 7 business (service-to-service) edges were observed at runtime (100% coverage).
> - All 5 data layer (database) edges were observed at runtime (100% coverage).
> - There are no edges declared in code/docs without runtime observation.
> - There are no edges mentioned only without usage signal.
> 
> Therefore, every dependency in this report was confirmed by runtime traffic. No dependencies lack runtime confirmation.

**depweaver, reply only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the report's graph facts and runtime coverage:
> 
> - All 7 business (service-to-service) edges were observed at runtime (100% coverage).
> - All 5 data layer (database) edges were observed at runtime (100% coverage).
> - There are no edges declared in code/docs without runtime observation.
> - There are no edges mentioned only without usage signal.
> 
> Therefore, every dependency in this report was confirmed by runtime traffic. No dependencies lack runtime confirmation.

### 圖上有哪些節點其實沒有部署起來？

- gold (undeployed): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router undeployed 0.62 (next deploy-order 0.51) → [undeployed()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 8 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告內容，所有列出的節點（服務）在 namespace `bank-of-anthos` 中都有部署且運行中。具體來說：
> 
> - 8 個服務（accounts-db、balancereader、contacts、frontend、ledger-db、ledgerwriter、transactionhistory、userservice）皆有對應的 Service 和 Pod（或 Deployment + Pod）存在，且 Pod 狀態均為 Running 且 Ready。
> - 沒有發現任何節點是未部署或未運行的。
> 
> 因此，圖上所有節點均已部署並運行中，沒有節點是未部署的。

**rag** — the graph answers "nothing" here — judge by reading: this answer names 8 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告內容，所有在 Kubernetes 中觀察到的服務（accounts-db、balancereader、contacts、frontend、ledger-db、ledgerwriter、transactionhistory、userservice）都有對應的部署（Deployment）和 Pod，且 EndpointSlices 完整映射，表示這些節點確實有部署並運行。
> 
> 唯一提到但未明確部署或運行的節點是 loadgenerator：
> - loadgenerator 服務存在，但其監聽端口和部署狀態未被明確記錄或觀察到。
> - 報告指出 loadgenerator 未包含在運行時觀察的組件中，且缺少監聽端口和部署狀態的證據。
> 
> 因此，圖上節點中只有 loadgenerator 可能沒有實際部署起來或至少未被監測到運行狀態。其他節點皆有部署並運行。

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據圖中資訊，所有被參考的工作負載（節點）都有部署起來，沒有未部署的節點。
> 
> 這是由「undeployed()」查詢結果確認的，報告明確指出「every referenced workload is deployed」。

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據圖中資訊，所有被參考的工作負載（節點）都有部署起來，沒有未部署的節點。
> 
> 這是由「undeployed()」查詢結果確認的，報告明確指出「every referenced workload is deployed」。

**depweaver, reply only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據圖中資訊，所有被參考的工作負載（節點）都有部署起來，沒有未部署的節點。
> 
> 這是由「undeployed()」查詢結果確認的，報告明確指出「every referenced workload is deployed」。

### List every external host this system talks to.

- gold (externals): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router externals 0.66 (next dependencies-of 0.34) → [externals()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the dependency analysis report for the `bank-of-anthos` namespace, there is no evidence or documentation of this system communicating with any external hosts. All observed and documented dependencies are internal to the namespace, involving services, databases, and components within the system.
> 
> Therefore, the system does not talk to any external hosts based on the available evidence.

**rag** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> No external hosts are observed or documented as being called by this system. Runtime evidence shows no external egress edges or traffic to external hosts. The system may make external calls, but none were observed in HTTP or TCP queries, and no ServiceEntry manifests for external hosts are declared. Therefore, based on available data, there are no known external hosts that this system talks to.

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the graph facts and runtime coverage in this report:
> 
> - There are no external hosts in the dependency graph.
> - No external egress edges were observed at runtime by Istio.
> - No external calls are declared or documented with usage signals.
> - The system only communicates internally among its services and databases.
> 
> Therefore, this system does not talk to any external hosts based on the current runtime and code evidence.

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the graph facts and runtime coverage in this report:
> 
> - There are no external hosts in the dependency graph.
> - No external egress edges were observed at runtime by Istio.
> - No external calls are declared or documented with usage signals.
> - The system only communicates internally among its services and databases.
> 
> Therefore, this system does not talk to any external hosts based on the current runtime and code evidence.

**depweaver, reply only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the graph facts and runtime coverage in this report:
> 
> - There are no external hosts in the dependency graph.
> - No external egress edges were observed at runtime by Istio.
> - No external calls are declared or documented with usage signals.
> - The system only communicates internally among its services and databases.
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
>    - 因為 userservice 和 contacts 皆依賴 accounts-db。
> 
> 2. **ledger-db**（資料庫）
>    - 因為 ledgerwriter、balancereader 和 transactionhistory 皆依賴 ledger-db。
> 
> 3. **userservice**（應用服務）
>    - 依賴 accounts-db。
> 
> 4. **contacts**（應用服務）
>    - 依賴 accounts-db。
> 
> 5. **ledgerwriter**（應用服務）
>    - 依賴 ledger-db 和 balancereader。
> 
> 6. **balancereader**（應用服務）
>    - 依賴 ledger-db。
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
> 此順序確保資料庫先行部署，後續服務依賴的資料庫已可用，再依序部署依賴關係的應用服務，最後部署前端與入口網關。

**rag** — P 1.00, R 0.89, off-graph names 2 (not in the report either: 0)

> 根據系統中服務的配置與依賴關係，建議的部署順序如下：
> 
> 1. **accounts-db** 與 **ledger-db**：這兩個是資料庫服務，其他服務依賴它們的資料存取，因此應先部署。
> 
> 2. **populate-accounts-db** 與 **populate-ledger-db**：初始化資料庫的資料填充工作，應在資料庫部署後執行。
> 
> 3. **userservice**、**contacts**、**balancereader**、**transactionhistory**、**ledgerwriter**：這些是後端服務，依賴資料庫，應在資料庫和初始化完成後部署。
> 
> 4. **frontend**：前端服務，依賴後端服務，應在後端服務部署完成後部署。
> 
> 5. **loadgenerator**：負載產生器，依賴 frontend，應最後部署以進行測試或負載模擬。
> 
> 此順序確保基礎資料庫先就緒，後端服務能正常連接資料庫，前端能正常呼叫後端，最後進行負載測試。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據依賴圖的深度層級，建議的部署順序（由最底層開始）如下：
> 
> - 第1步（第4層）：ledger-db、accounts-db（資料庫層）
> - 第2步（第3層）：balancereader
> - 第3步（第2層）：ledgerwriter、transactionhistory、userservice、contacts
> - 第4步（第1層）：frontend
> - 第5步（第0層）：istio-ingressgateway
> 
> 此順序確保每個服務啟動時，其所依賴的服務已經在運行中。 (依據：Graph Facts)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據依賴圖的深度層級，建議的部署順序（由最底層開始）如下：
> 
> - 第1步（第4層）：ledger-db、accounts-db（資料庫層）
> - 第2步（第3層）：balancereader
> - 第3步（第2層）：ledgerwriter、transactionhistory、userservice、contacts
> - 第4步（第1層）：frontend
> - 第5步（第0層）：istio-ingressgateway
> 
> 此順序確保每個服務啟動時，其所依賴的服務已經在運行中。 (依據：Graph Facts)

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據依賴圖的深度層級，建議的部署順序（由最底層開始）如下：
> 
> - 第1步（第4層）：ledger-db、accounts-db（資料庫層）
> - 第2步（第3層）：balancereader
> - 第3步（第2層）：ledgerwriter、transactionhistory、userservice、contacts
> - 第4步（第1層）：frontend
> - 第5步（第0層）：istio-ingressgateway
> 
> 此順序確保每個服務啟動時，其所依賴的服務已經在運行中。 (依據：Graph Facts)

### transactionhistory 和 ledger-db 之間有沒有關係？

- gold (path): [transactionhistory, ledger-db]
- plan: router path 0.74 (next subgraph 0.58) → [path(transactionhistory, ledger-db)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告，transactionhistory 與 ledger-db 之間存在關係：
> 
> - 類型：資料庫依賴
> - 協議：TCP
> - 證據：在運行時觀察到 TCP 連線（5191 次連線）
> - 信心度：高，已在運行時確認
> - 部署狀態：ledger-db 可能是 StatefulSet 或外部管理，未明確為 Deployment
> 
> 因此，transactionhistory 服務在運行時確實與 ledger-db 資料庫有連線依賴。

**rag** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 0)

> 有，transactionhistory 與 ledger-db 之間存在直接的資料庫依賴關係。根據多項報告和程式碼證據：
> 
> - 依賴類型為資料庫（database）。
> - 透過 TCP 協議進行直接呼叫（direct_call）。
> - 在執行時觀察到大量 TCP 連線（約 5191 個連線）。
> - 兩者皆有配置相關的 ConfigMap（ledger-db-config）。
> - transactionhistory 使用 JPA Repository 與 Entity，證明實際操作資料庫。
> - 相關文件與 Kubernetes 配置皆有記載此依賴。
> 
> 因此，可以確定 transactionhistory 服務會直接連接並使用 ledger-db 來存取金融交易紀錄。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 有，transactionhistory 與 ledger-db 之間有直接的資料庫依賴關係：
> 
> - transactionhistory 會透過 TCP 連線存取 ledger-db，這在執行期被觀察到，有 5191 次 TCP 連線（連線數，不是請求數）。
> - 此依賴在程式碼中有宣告，且在執行期被 Istio 監控到，信心度高。
> - ledger-db 是用來儲存所有金融交易紀錄的資料庫，transactionhistory 服務用來檢索過去的金融交易。
> 
> （依據執行期觀察與程式碼證據）

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 有，transactionhistory 與 ledger-db 之間有直接的資料庫依賴關係：
> 
> - transactionhistory 會透過 TCP 連線存取 ledger-db，這在執行期被觀察到，有 5191 次 TCP 連線（連線數，不是請求數）。
> - 此依賴在程式碼中有宣告，且在執行期被 Istio 監控到，信心度高。
> - ledger-db 是用來儲存所有金融交易紀錄的資料庫，transactionhistory 服務用來檢索過去的金融交易。
> 
> （依據執行期觀察與程式碼證據）

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 有，transactionhistory 與 ledger-db 之間有直接的資料庫依賴關係：
> 
> - transactionhistory 會透過 TCP 連線存取 ledger-db，這在執行期被觀察到，有 5191 次 TCP 連線（連線數，不是請求數）。
> - 此依賴在程式碼中有宣告，且在執行期被 Istio 監控到，信心度高。
> - ledger-db 是用來儲存所有金融交易紀錄的資料庫，transactionhistory 服務用來檢索過去的金融交易。
> 
> （依據執行期觀察與程式碼證據）

### ledgerwriter 往下會連到哪些元件？

- gold (dependencies-of, hold-out sentence): [ledgerwriter, balancereader, ledger-db]
- plan: router dependencies-of 0.63 (next startup-needs 0.53) → [dependencies-of(ledgerwriter)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告，ledgerwriter 往下連接的元件有：
> 
> 1. balancereader（應用服務）
> 2. ledger-db（資料庫）
> 
> 這兩個連線皆有高信心的運行時觀察證據，ledgerwriter 會透過 HTTP 呼叫 balancereader，並且透過 TCP 連線存取 ledger-db。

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
>    - 證據：istio_requests_total 指標觀察到請求
>    - 信心度：高
> 
> 總結：ledgerwriter 會直接呼叫 ledger-db（資料庫）和 balancereader（應用服務）。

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
> All these dependencies use HTTP protocol and are documented, deployed, discoverable, and runtime observed with high confidence based on istio_requests_total metrics.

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

> 根據報告中的運行時觀察，balancereader 服務的請求來源有：
> 
> - frontend 服務
> - ledgerwriter 服務
> 
> 這兩個服務都有與 balancereader 的同步 HTTP 調用的運行時證據。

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

> According to the dependency analysis report, there is no runtime-observed or documented evidence of any service sending requests into the userservice. The report lists userservice as a service that receives requests from the frontend service, but no other services are indicated as calling userservice.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The service that sends requests into userservice is the frontend service. This is supported by the observed runtime edge from frontend to userservice with high confidence based on istio_requests_total metrics. No other services were observed sending requests to userservice.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only one service sends requests into userservice:
> 
> - frontend
> 
> This is confirmed by runtime observation of 4 HTTP requests from frontend to userservice (istio_requests_total metric). No other services were observed sending requests to userservice. (Source: GRAPH FACTS, runtime edge frontend -> userservice)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only one service sends requests into userservice:
> 
> - frontend
> 
> This is confirmed by runtime observation of 4 HTTP requests from frontend to userservice (istio_requests_total metric). No other services were observed sending requests to userservice. (Source: GRAPH FACTS, runtime edge frontend -> userservice)

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only one service sends requests into userservice:
> 
> - frontend
> 
> This is confirmed by runtime observation of 4 HTTP requests from frontend to userservice (istio_requests_total metric). No other services were observed sending requests to userservice. (Source: GRAPH FACTS, runtime edge frontend -> userservice)

### accounts-db 當機的話，前端哪些功能會受牽連？

- gold (impact-of, hold-out sentence): [istio-ingressgateway, frontend, userservice, contacts, accounts-db]
- plan: router after rewrite "如果 accounts-db 掛了會影響誰？" impact-of 1.00 (next dependents-of 0.59) → [impact-of(accounts-db), impact-of(frontend)]
- plan before the refiner: llm planner → [impact-of(accounts-db)]

**report-only** — P 0.57, R 0.80, off-graph names 0 (not in the report either: 0)

> 根據報告分析，accounts-db 是用來儲存使用者帳戶資訊和聯絡人資料的資料庫，且有以下服務在運行時會直接連接 accounts-db：
> 
> - userservice
> - contacts
> 
> 而前端（frontend）服務在運作時，會直接呼叫以下後端服務：
> 
> - userservice
> - contacts
> - ledgerwriter
> - balancereader
> - transactionhistory
> 
> 其中 userservice 和 contacts 會連接 accounts-db。
> 
> 因此，若 accounts-db 當機，會影響 userservice 和 contacts 的資料存取，進而影響前端透過這兩個服務提供的功能。這些功能主要包含：
> 
> - 使用者認證與帳戶管理（userservice）
> - 管理使用者間的聯絡人關係，用於轉帳（contacts）
> 
> 換句話說，前端的使用者登入、帳戶管理，以及轉帳相關的聯絡人管理功能會受到牽連，可能無法正常運作。
> 
> 其他前端功能如查詢帳戶餘額（balancereader）、交易紀錄（transactionhistory）、交易處理（ledgerwriter）等，因不直接依賴 accounts-db，理論上不會因 accounts-db 當機而受影響。

**rag** — P 1.00, R 0.80, off-graph names 0 (not in the report either: 0)

> 根據報告資料：
> 
> - accounts-db 是用來儲存使用者帳戶資訊和聯絡資料的資料庫。
> - userservice 和 contacts 兩個服務會直接透過 TCP 連線呼叫 accounts-db，分別負責使用者帳戶資訊和聯絡資訊的存取。
> - 前端 (frontend) 會透過 USERSERVICE_API_ADDR 和 CONTACTS_API_ADDR 來呼叫 userservice 和 contacts 服務。
> 
> 因此，當 accounts-db 當機時，userservice 和 contacts 服務將無法正常存取帳戶和聯絡資料，進而影響前端對以下功能的使用：
> 
> - 使用者帳戶相關功能（如登入、使用者資料查詢與管理）
> - 聯絡人相關功能（如查詢和管理聯絡人）
> 
> 總結：accounts-db 當機會導致前端的使用者帳戶管理和聯絡人管理功能受牽連，無法正常運作。

**depweaver-before** — P 1.00, R 0.80, off-graph names 0 (not in the report either: 0)

> 根據報告中 accounts-db 的影響範圍，當 accounts-db 當機時，會影響以下服務及功能：
> 
> - 直接依賴 accounts-db 的服務：
>   - userservice（用戶服務）
>   - contacts（聯絡人服務）
> 
> - 間接依賴 accounts-db 的服務：
>   - frontend（前端服務），透過 userservice 和 contacts 間接依賴 accounts-db
> 
> 因此，frontend 會受到影響的功能主要是那些需要透過 userservice 和 contacts 存取或操作用戶帳戶資訊與聯絡人資料的功能。具體功能包括：
> 
> - 使用者帳戶相關操作（如登入、查詢用戶資料）
> - 聯絡人資訊查詢或管理
> 
> 這是因為 frontend 透過 userservice 和 contacts 服務呼叫 accounts-db 的資料庫連線，accounts-db 當機會導致這些呼叫失敗，進而影響前端相關功能。
> 
> （依據：GRAPH FACTS 中 accounts-db 的影響節點，以及 runtime 觀察到的連線關係）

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
> 因此，frontend 依賴的功能中，涉及使用者帳戶和聯絡資訊的功能會受牽連。具體來說，任何需要查詢或更新使用者帳戶資料與聯絡資料的前端功能都可能受影響。
> 
> 這些依賴關係是根據 runtime 觀察到的 TCP 連線與程式碼文件確認的，信心高且有實際流量覆蓋。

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
> 因此，frontend 依賴的功能中，涉及使用者帳戶和聯絡資訊的功能會受牽連。具體來說，任何需要查詢或更新使用者帳戶資料與聯絡資料的前端功能都可能受影響。
> 
> 這些依賴關係是根據 runtime 觀察到的 TCP 連線與程式碼文件確認的，信心高且有實際流量覆蓋。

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
> These services rely on ledger-db for storing or retrieving financial transaction records, so their functionality would be impacted.

**rag** — P 1.00, R 0.67, off-graph names 1 (not in the report either: 1)

> If ledger-db went offline, the following services would be affected because they have high-confidence, runtime-observed database dependencies on ledger-db:
> 
> - ledgerwriter
> - balancereader
> - transactionhistory
> 
> These services all connect to ledger-db via TCP and rely on it for their database operations. Therefore, their functionality would be impacted if ledger-db were unavailable.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> If ledger-db went offline, the services that would be impacted (transitively depend on it) are:
> 
> - ledgerwriter (direct dependency)
> - balancereader (direct dependency)
> - transactionhistory (direct dependency)
> - frontend (depends on ledgerwriter, balancereader, transactionhistory)
> - istio-ingressgateway (depends on frontend)
> 
> This impact chain is confirmed by runtime-observed dependencies and connection counts.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> If ledger-db went offline, the services that would be impacted (transitively depend on it) are:
> 
> - ledgerwriter (direct dependency)
> - balancereader (direct dependency)
> - transactionhistory (direct dependency)
> - frontend (depends on ledgerwriter, balancereader, transactionhistory)
> - istio-ingressgateway (depends on frontend)
> 
> This impact chain is confirmed by runtime-observed dependencies and connection counts.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> If ledger-db went offline, the services that would be impacted (transitively depend on it) are:
> 
> - ledgerwriter (direct dependency)
> - balancereader (direct dependency)
> - transactionhistory (direct dependency)
> - frontend (depends on ledgerwriter, balancereader, transactionhistory)
> - istio-ingressgateway (depends on frontend)
> 
> This impact chain is confirmed by runtime-observed dependencies and connection counts.

### balancereader 開起來之前，哪些依賴要先就緒？

- gold (startup-needs, hold-out sentence): [balancereader, ledger-db]
- plan: router after rewrite "balancereader 啟動前需要哪些東西在跑？" startup-needs 1.00 (next dependencies-of 0.60) → [startup-needs(balancereader)]
- plan before the refiner: the same queries

**report-only** — P 0.50, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告，balancereader 服務在 Kubernetes namespace bank-of-anthos 中有部署且運行中。balancereader 的依賴主要有以下幾個：
> 
> 1. ledger-db（資料庫）
>    - balancereader 會透過 TCP 連線存取 ledger-db。
>    - 這個連線在運行時被觀察到，表示 ledger-db 必須先就緒，balancereader 才能正常連接。
> 
> 2. 其他服務
>    - 報告中沒有顯示 balancereader 依賴其他應用服務（例如 userservice、contacts 等）在啟動前就緒。
> 
> 3. 基礎設施
>    - Kubernetes 中 balancereader 的 Service、Deployment、Pod 都必須正常運行。
>    - 另外，Istio sidecar 注入已確認，網路和服務網格也需正常。
> 
> 綜合以上，balancereader 開啟之前，至少需要以下依賴先就緒：
> 
> - ledger-db 資料庫服務（Pod running 且 ready）
> - Kubernetes 中 balancereader 自身的 Deployment 和 Pod 可用
> - 相關網路和服務網格基礎設施正常
> 
> 沒有其他應用服務被明確標示為 balancereader 的啟動前依賴。

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告內容，balancereader 服務主要依賴的是 ledger-db 資料庫。具體資訊如下：
> 
> - balancereader 與 ledger-db 之間存在高信心的資料庫依賴，且在執行時觀察到大量 TCP 連線（約 5197 個連線）。
> - ledger-db 是以 StatefulSet 或外部管理方式部署，且已部署且可被發現。
> - balancereader 服務本身有對外提供 HTTP 端點，如 /balances/{accountId} 等。
> 
> 因此，balancereader 啟動之前，ledger-db 資料庫必須先就緒並可連線，才能確保 balancereader 正常運作。
> 
> 結論：
> - ledger-db 資料庫必須先就緒。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，balancereader 啟動前必須先有 ledger-db 就緒，因為 balancereader 直接依賴 ledger-db（深度 1）。
> 
> - balancereader 需要的服務（depth 1）：ledger-db
> - ledger-db 是資料庫節點，屬於最底層 tier 4
> - 啟動順序是從最底層開始：ledger-db → balancereader → 其他服務
> 
> 所以，balancereader 開起來之前，ledger-db 必須先部署並就緒。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，balancereader 啟動前必須先有 ledger-db 就緒，因為 balancereader 直接依賴 ledger-db（深度 1）。
> 
> - balancereader 需要的服務（depth 1）：ledger-db
> - ledger-db 是資料庫節點，屬於最底層 tier 4
> - 啟動順序是從最底層開始：ledger-db → balancereader → 其他服務
> 
> 所以，balancereader 開起來之前，ledger-db 必須先部署並就緒。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，balancereader 啟動前必須先有 ledger-db 就緒，因為 balancereader 直接依賴 ledger-db（深度 1）。
> 
> - balancereader 需要的服務（depth 1）：ledger-db
> - ledger-db 是資料庫節點，屬於最底層 tier 4
> - 啟動順序是從最底層開始：ledger-db → balancereader → 其他服務
> 
> 所以，balancereader 開起來之前，ledger-db 必須先部署並就緒。

### before starting transactionhistory, what needs to be healthy?

- gold (startup-needs, hold-out sentence): [transactionhistory, ledger-db]
- plan: router startup-needs 0.70 (next dependents-of 0.54) → [startup-needs(transactionhistory)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before starting the transactionhistory service, the following components need to be healthy and running:
> 
> - The transactionhistory service itself (Deployment and Pod).
> - The ledger-db database, since transactionhistory depends on ledger-db for retrieving past financial transactions (confirmed by runtime TCP connections).
> - The Kubernetes namespace components (Pods and Services) should be running and ready, including any infrastructure like Istio sidecars that support service communication.
> 
> In summary, transactionhistory requires its own deployment to be healthy and the ledger-db database to be available and responsive.

**rag** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 1)

> Before starting the transactionhistory service, the ledger-db database needs to be healthy and accessible. This is because transactionhistory has a high-confidence, runtime-observed database dependency on ledger-db, as evidenced by thousands of TCP connections observed between transactionhistory and ledger-db. Ensuring ledger-db is healthy is critical for transactionhistory to function properly.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before starting the transactionhistory service, the ledger-db database needs to be healthy and running. This is because transactionhistory depends directly on ledger-db (depth 1), so ledger-db must be available for transactionhistory to function fully. This dependency is confirmed by runtime-observed TCP connections (5191 connections) from transactionhistory to ledger-db.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before starting the transactionhistory service, the ledger-db database needs to be healthy and running. This is because transactionhistory depends directly on ledger-db (depth 1), so ledger-db must be available for transactionhistory to function fully. This dependency is confirmed by runtime-observed TCP connections (5191 connections) from transactionhistory to ledger-db.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before starting the transactionhistory service, the ledger-db database needs to be healthy and running. This is because transactionhistory depends directly on ledger-db (depth 1), so ledger-db must be available for transactionhistory to function fully. This dependency is confirmed by runtime-observed TCP connections (5191 connections) from transactionhistory to ledger-db.

### 從 istio-ingressgateway 進來的請求要怎樣才會走到 accounts-db？

- gold (path, hold-out sentence): [istio-ingressgateway, frontend, userservice, accounts-db]
- plan: router path 0.75 (next dependents-of 0.54) → [path(istio-ingressgateway, accounts-db)]
- plan before the refiner: the same queries

**report-only** — P 0.80, R 1.00, off-graph names 0 (not in the report either: 0)

> 從 istio-ingressgateway 進來的請求若要走到 accounts-db，路徑會是：
> 
> 1. 請求先由 istio-ingressgateway 進入，根據 VirtualService 配置轉發到 frontend 服務。
> 2. frontend 服務會同步呼叫 userservice 或 contacts 服務（runtime 有觀察到這些呼叫）。
> 3. userservice 和 contacts 服務會透過 TCP 連線存取 accounts-db 資料庫。
> 
> 因此，請求必須經過 frontend，再由 frontend 呼叫 userservice 或 contacts，最後這兩個服務才會連接 accounts-db。沒有直接從 istio-ingressgateway 或 frontend 直接連到 accounts-db 的路徑。

**rag** — P 0.80, R 1.00, off-graph names 1 (not in the report either: 0)

> 根據報告資料，istio-ingressgateway 是入口流量的起點，且有觀察到它與 frontend 服務之間有 HTTP 的同步依賴關係（frontend-ingress VirtualService 配置且有運行時請求紀錄）。然而，istio-ingressgateway 並沒有直接與 accounts-db 連線。
> 
> accounts-db 是一個資料庫，userservice 和 contacts 兩個服務會直接以 TCP 連線方式存取 accounts-db。這兩個服務都沒有被觀察到直接從 istio-ingressgateway 接收請求。
> 
> 因此，從 istio-ingressgateway 進來的請求若要存取 accounts-db，流程應該是：
> 
> 1. 請求先由 istio-ingressgateway 轉發到 frontend 服務（有觀察到請求流量）。
> 2. frontend 服務再呼叫 userservice 或 contacts 服務（雖然報告中沒有直接觀察到 frontend -> userservice 或 contacts 的呼叫，但因為 userservice 和 contacts 是存取 accounts-db 的服務，且 frontend 是入口服務，合理推測 frontend 會呼叫這些服務）。
> 3. userservice 或 contacts 服務再以 TCP 連線方式存取 accounts-db。
> 
> 總結：從 istio-ingressgateway 進來的請求要走到 accounts-db，必須經過 frontend 服務，再由 frontend 呼叫 userservice 或 contacts，最後由這兩個服務連接 accounts-db。istio-ingressgateway 不會直接連接 accounts-db。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 從 graph 事實與路徑查詢可知，istio-ingressgateway 到 accounts-db 沒有直接邊，最短路徑是：
> 
> - istio-ingressgateway → frontend → userservice → accounts-db
> 
> 也就是說，請求必須先經過 frontend 服務，再由 frontend 呼叫 userservice，最後 userservice 才會連接 accounts-db 資料庫。
> 
> 重點：
> 
> - istio-ingressgateway 到 frontend 有 HTTP 同步呼叫，runtime 観察到 76 次請求。
> - frontend 到 userservice 也有呼叫（runtime 観察到）。
> - userservice 到 accounts-db 是資料庫連線（TCP），runtime 観察到 2 次連線。
> 
> 因此，請求要走到 accounts-db，必須經過這三個服務依序轉發呼叫。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 從 graph 事實與路徑查詢可知，istio-ingressgateway 到 accounts-db 沒有直接邊，最短路徑是：
> 
> - istio-ingressgateway → frontend → userservice → accounts-db
> 
> 也就是說，請求必須先經過 frontend 服務，再由 frontend 呼叫 userservice，最後 userservice 才會連接 accounts-db 資料庫。
> 
> 重點：
> 
> - istio-ingressgateway 到 frontend 有 HTTP 同步呼叫，runtime 観察到 76 次請求。
> - frontend 到 userservice 也有呼叫（runtime 観察到）。
> - userservice 到 accounts-db 是資料庫連線（TCP），runtime 観察到 2 次連線。
> 
> 因此，請求要走到 accounts-db，必須經過這三個服務依序轉發呼叫。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 從 graph 事實與路徑查詢可知，istio-ingressgateway 到 accounts-db 沒有直接邊，最短路徑是：
> 
> - istio-ingressgateway → frontend → userservice → accounts-db
> 
> 也就是說，請求必須先經過 frontend 服務，再由 frontend 呼叫 userservice，最後 userservice 才會連接 accounts-db 資料庫。
> 
> 重點：
> 
> - istio-ingressgateway 到 frontend 有 HTTP 同步呼叫，runtime 観察到 76 次請求。
> - frontend 到 userservice 也有呼叫（runtime 観察到）。
> - userservice 到 accounts-db 是資料庫連線（TCP），runtime 観察到 2 次連線。
> 
> 因此，請求要走到 accounts-db，必須經過這三個服務依序轉發呼叫。

### trace the hops between contacts and accounts-db

- gold (path, hold-out sentence): [contacts, accounts-db]
- plan: router after rewrite "is there a path from contacts to accounts-db?" path 1.00 (next dependents-of 0.50) → [path(contacts, accounts-db)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The trace of hops between contacts and accounts-db is direct and consists of the following:
> 
> - The contacts service directly calls the accounts-db database.
> - This is a database dependency over TCP protocol.
> - Runtime evidence confirms this with observed TCP connections from contacts to accounts-db.
> - There are no intermediate services between contacts and accounts-db in this dependency.
> 
> So the hop is:
> 
> contacts (application_service) --> accounts-db (database) over TCP
> 
> This is supported by documentation, configuration, and runtime-observed TCP connections.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The service "contacts" directly connects to the database "accounts-db" over TCP. This is a direct database dependency with no intermediate hops.
> 
> Evidence:
> - Runtime observed TCP connections from contacts to accounts-db (2 connections).
> - Documented direct_call relationship with dependency type database.
> - Both contacts and accounts-db are deployed and observed in the current namespace.
> - The purpose is storing user contact information.
> 
> Therefore, the trace of hops between contacts and accounts-db is a single direct hop:
> contacts -> accounts-db (database connection over TCP).

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The path from contacts to accounts-db is direct with 1 hop:
> 
> - contacts -> accounts-db (database edge)
> 
> This edge is runtime-observed with 2 TCP connections confirmed by Istio metrics. There is no reverse path from accounts-db to contacts.
> 
> So the trace is simply:
> contacts → accounts-db

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The path from contacts to accounts-db is direct with 1 hop:
> 
> - contacts -> accounts-db (database edge)
> 
> This edge is runtime-observed with 2 TCP connections confirmed by Istio metrics. There is no reverse path from accounts-db to contacts.
> 
> So the trace is simply:
> contacts → accounts-db

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The path from contacts to accounts-db is direct with 1 hop:
> 
> - contacts -> accounts-db (database edge)
> 
> This edge is runtime-observed with 2 TCP connections confirmed by Istio metrics. There is no reverse path from accounts-db to contacts.
> 
> So the trace is simply:
> contacts → accounts-db

### Istio 監測到有請求經過的依賴是哪幾條？

- gold (observed-edges, hold-out sentence): [istio-ingressgateway, frontend, ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: router observed-edges 0.60 (next externals 0.48) → [observed-edges()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Istio 監測到有請求經過的同步依賴（runtime-observed synchronous invocations）有以下幾條：
> 
> 1. istio-ingressgateway -> frontend  
> 2. frontend -> ledgerwriter  
> 3. frontend -> balancereader  
> 4. ledgerwriter -> balancereader  
> 5. frontend -> transactionhistory  
> 6. frontend -> userservice  
> 7. frontend -> contacts  
> 
> 此外，Istio 也監測到以下資料庫連線（TCP connections）：
> 
> - userservice -> accounts-db  
> - contacts -> accounts-db  
> - ledgerwriter -> ledger-db  
> - balancereader -> ledger-db  
> - transactionhistory -> ledger-db  
> 
> 這些都是有實際運行時請求或連線被觀察到的依賴。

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

> Istio 監測到有請求經過的依賴（runtime observed edges）共有12條，分別是：
> 
> 1. istio-ingressgateway -> frontend (76 requests)
> 2. frontend -> ledgerwriter (6 requests)
> 3. frontend -> balancereader (14 requests)
> 4. ledgerwriter -> balancereader (2 requests)
> 5. frontend -> transactionhistory (14 requests)
> 6. frontend -> userservice (4 requests)
> 7. frontend -> contacts (14 requests)
> 8. ledgerwriter -> ledger-db (5191 TCP connections)
> 9. balancereader -> ledger-db (5197 TCP connections)
> 10. transactionhistory -> ledger-db (5191 TCP connections)
> 11. userservice -> accounts-db (2 TCP connections)
> 12. contacts -> accounts-db (2 TCP connections)
> 
> 這些依賴皆有 Istio runtime 監測到請求或連線，覆蓋率為100%。 (來源：graph facts、runtime coverage)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Istio 監測到有請求經過的依賴（runtime observed edges）共有12條，分別是：
> 
> 1. istio-ingressgateway -> frontend (76 requests)
> 2. frontend -> ledgerwriter (6 requests)
> 3. frontend -> balancereader (14 requests)
> 4. ledgerwriter -> balancereader (2 requests)
> 5. frontend -> transactionhistory (14 requests)
> 6. frontend -> userservice (4 requests)
> 7. frontend -> contacts (14 requests)
> 8. ledgerwriter -> ledger-db (5191 TCP connections)
> 9. balancereader -> ledger-db (5197 TCP connections)
> 10. transactionhistory -> ledger-db (5191 TCP connections)
> 11. userservice -> accounts-db (2 TCP connections)
> 12. contacts -> accounts-db (2 TCP connections)
> 
> 這些依賴皆有 Istio runtime 監測到請求或連線，覆蓋率為100%。 (來源：graph facts、runtime coverage)

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Istio 監測到有請求經過的依賴（runtime observed edges）共有12條，分別是：
> 
> 1. istio-ingressgateway -> frontend (76 requests)
> 2. frontend -> ledgerwriter (6 requests)
> 3. frontend -> balancereader (14 requests)
> 4. ledgerwriter -> balancereader (2 requests)
> 5. frontend -> transactionhistory (14 requests)
> 6. frontend -> userservice (4 requests)
> 7. frontend -> contacts (14 requests)
> 8. ledgerwriter -> ledger-db (5191 TCP connections)
> 9. balancereader -> ledger-db (5197 TCP connections)
> 10. transactionhistory -> ledger-db (5191 TCP connections)
> 11. userservice -> accounts-db (2 TCP connections)
> 12. contacts -> accounts-db (2 TCP connections)
> 
> 這些依賴皆有 Istio runtime 監測到請求或連線，覆蓋率為100%。 (來源：graph facts、runtime coverage)

### show the edges backed by live mesh telemetry

- gold (observed-edges, hold-out sentence): [istio-ingressgateway, frontend, ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: router after rewrite "list the observed edges" observed-edges 1.00 (next uncovered 0.62) → [observed-edges()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 0)

> The following synchronous service-to-service and database edges are backed by live Istio mesh telemetry (runtime-observed):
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
> 8. userservice -> accounts-db  
>    - Protocol: TCP (database connection)  
>    - Evidence: istio_tcp_connections_opened_total metric (2 connections observed)
> 
> 9. contacts -> accounts-db  
>    - Protocol: TCP (database connection)  
>    - Evidence: istio_tcp_connections_opened_total metric (2 connections observed)
> 
> 10. ledgerwriter -> ledger-db  
>     - Protocol: TCP (database connection)  
>     - Evidence: istio_tcp_connections_opened_total metric (5191 connections observed)
> 
> 11. balancereader -> ledger-db  
>     - Protocol: TCP (database connection)  
>     - Evidence: istio_tcp_connections_opened_total metric (5197 connections observed)
> 
> 12. transactionhistory -> ledger-db  
>     - Protocol: TCP (database connection)  
>     - Evidence: istio_tcp_connections_opened_total metric (5191 connections observed)
> 
> These edges have high confidence as they are confirmed by runtime telemetry data collected from the Istio service mesh.

**rag** — P 1.00, R 0.67, off-graph names 0 (not in the report either: 0)

> The edges backed by live mesh telemetry (runtime-observed synchronous service-to-service calls) with request counts are:
> 
> 1. frontend -> balancereader (14 requests)
> 2. frontend -> ledgerwriter (6 requests)
> 3. frontend -> contacts (14 requests)
> 4. frontend -> transactionhistory (14 requests)
> 5. frontend -> userservice (4 requests)
> 6. ledgerwriter -> balancereader (2 requests)
> 
> All these edges have runtime evidence from Istio telemetry (istio_requests_total counters). No external or asynchronous edges were observed.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The edges backed by live mesh telemetry (runtime observed) in the bank-of-anthos namespace are these 12 edges:
> 
> - istio-ingressgateway -> frontend [sync-http] (76 requests)
> - frontend -> ledgerwriter [sync-http] (6 requests)
> - frontend -> balancereader [sync-http] (14 requests)
> - frontend -> transactionhistory [sync-http] (14 requests)
> - frontend -> userservice [sync-http] (4 requests)
> - frontend -> contacts [sync-http] (14 requests)
> - ledgerwriter -> balancereader [sync-http] (2 requests)
> - ledgerwriter -> ledger-db [db] (5191 TCP connections)
> - balancereader -> ledger-db [db] (5197 TCP connections)
> - transactionhistory -> ledger-db [db] (5191 TCP connections)
> - userservice -> accounts-db [db] (2 TCP connections)
> - contacts -> accounts-db [db] (2 TCP connections)
> 
> All these edges have runtime evidence from Istio metrics (requests or TCP connections).

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The edges backed by live mesh telemetry (runtime observed) in the bank-of-anthos namespace are these 12 edges:
> 
> - istio-ingressgateway -> frontend [sync-http] (76 requests)
> - frontend -> ledgerwriter [sync-http] (6 requests)
> - frontend -> balancereader [sync-http] (14 requests)
> - frontend -> transactionhistory [sync-http] (14 requests)
> - frontend -> userservice [sync-http] (4 requests)
> - frontend -> contacts [sync-http] (14 requests)
> - ledgerwriter -> balancereader [sync-http] (2 requests)
> - ledgerwriter -> ledger-db [db] (5191 TCP connections)
> - balancereader -> ledger-db [db] (5197 TCP connections)
> - transactionhistory -> ledger-db [db] (5191 TCP connections)
> - userservice -> accounts-db [db] (2 TCP connections)
> - contacts -> accounts-db [db] (2 TCP connections)
> 
> All these edges have runtime evidence from Istio metrics (requests or TCP connections).

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The edges backed by live mesh telemetry (runtime observed) in the bank-of-anthos namespace are these 12 edges:
> 
> - istio-ingressgateway -> frontend [sync-http] (76 requests)
> - frontend -> ledgerwriter [sync-http] (6 requests)
> - frontend -> balancereader [sync-http] (14 requests)
> - frontend -> transactionhistory [sync-http] (14 requests)
> - frontend -> userservice [sync-http] (4 requests)
> - frontend -> contacts [sync-http] (14 requests)
> - ledgerwriter -> balancereader [sync-http] (2 requests)
> - ledgerwriter -> ledger-db [db] (5191 TCP connections)
> - balancereader -> ledger-db [db] (5197 TCP connections)
> - transactionhistory -> ledger-db [db] (5191 TCP connections)
> - userservice -> accounts-db [db] (2 TCP connections)
> - contacts -> accounts-db [db] (2 TCP connections)
> 
> All these edges have runtime evidence from Istio metrics (requests or TCP connections).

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
> 1. userservice：連接 accounts-db 資料庫，負責使用者帳戶資訊的存取。
> 2. contacts：連接 accounts-db 資料庫，負責使用者聯絡資訊的存取。
> 3. ledgerwriter：連接 ledger-db 資料庫，負責記錄金融交易。
> 4. balancereader：連接 ledger-db 資料庫，負責讀取餘額資料。
> 5. transactionhistory：連接 ledger-db 資料庫，負責檢索過去的金融交易紀錄。
> 
> 資料庫本身有兩個：
> - accounts-db：存放使用者帳戶和聯絡資訊。
> - ledger-db：存放所有金融交易紀錄。
> 
> 以上服務皆有與資料庫的 TCP 連線觀察到，且文件中有記載。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的圖譜事實與執行期觀察，以下服務背後有連接資料庫：
> 
> - ledgerwriter 連接 ledger-db（金融交易紀錄資料庫）
> - balancereader 連接 ledger-db
> - transactionhistory 連接 ledger-db
> - userservice 連接 accounts-db（使用者帳戶資料庫）
> - contacts 連接 accounts-db
> 
> 這些連線皆有執行期的 TCP 連線觀察到，信心高且有文件與程式碼佐證。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的圖譜事實與執行期觀察，以下服務背後有連接資料庫：
> 
> - ledgerwriter 連接 ledger-db（金融交易紀錄資料庫）
> - balancereader 連接 ledger-db
> - transactionhistory 連接 ledger-db
> - userservice 連接 accounts-db（使用者帳戶資料庫）
> - contacts 連接 accounts-db
> 
> 這些連線皆有執行期的 TCP 連線觀察到，信心高且有文件與程式碼佐證。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的圖譜事實與執行期觀察，以下服務背後有連接資料庫：
> 
> - ledgerwriter 連接 ledger-db（金融交易紀錄資料庫）
> - balancereader 連接 ledger-db
> - transactionhistory 連接 ledger-db
> - userservice 連接 accounts-db（使用者帳戶資料庫）
> - contacts 連接 accounts-db
> 
> 這些連線皆有執行期的 TCP 連線觀察到，信心高且有文件與程式碼佐證。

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
> These connections are confirmed by runtime TCP connection observations.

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

**report-only** — P 1.00, R 0.89, off-graph names 1 (not in the report either: 0)

> 根據報告中各服務的角色與相依關係，從零架設整套系統的建議順序如下：
> 
> 1. **部署資料庫服務（accounts-db、ledger-db）**  
>    - 這兩個資料庫是其他服務的基礎依賴，必須先啟動並確保可用。  
>    - accounts-db 用於存放使用者帳戶資訊，ledger-db 用於存放交易紀錄。
> 
> 2. **部署後端應用服務**  
>    按照相依關係依序部署：  
>    - **userservice**：負責使用者認證與帳戶管理，且會連接 accounts-db。  
>    - **contacts**：管理使用者間的關係，也會連接 accounts-db。  
>    - **ledgerwriter**：處理交易並寫入 ledger-db，且會呼叫 balancereader。  
>    - **balancereader**：提供帳戶餘額資訊，會連接 ledger-db。  
>    - **transactionhistory**：提供交易歷史查詢，會連接 ledger-db。
> 
> 3. **部署前端服務（frontend）**  
>    - frontend 會呼叫多個後端服務（ledgerwriter、balancereader、transactionhistory、userservice、contacts），因此必須在後端服務都部署且運作正常後再部署。
> 
> 4. **設定 Istio Ingress Gateway 與 VirtualService（frontend-ingress）**  
>    - 讓外部流量能透過 ingress gateway 進入 frontend。
> 
> 總結順序：  
> **accounts-db、ledger-db → userservice、contacts、ledgerwriter、balancereader、transactionhistory → frontend → Istio ingress gateway**
> 
> 此順序可確保服務啟動時，其依賴的資料庫與後端服務皆已就緒，避免啟動錯誤或連線失敗。

**rag** — P 1.00, R 0.89, off-graph names 8 (not in the report either: 0)

> 從零架設整套系統，建議的順序如下，依據服務的依賴關係與配置需求安排：
> 
> 1. **建立資料庫服務**
>    - 先部署 `ledger-db`（存放所有金融交易紀錄的資料庫）
>    - 再部署 `accounts-db`（帳戶相關資料庫）
> 
> 2. **初始化資料庫內容**
>    - 執行 `populate-ledger-db`，初始化 `ledger-db` 的資料
>    - 執行 `populate-accounts-db`，初始化 `accounts-db` 的資料
> 
> 3. **部署後端服務**
>    - 部署 `ledgerwriter`（交易寫入服務，依賴 `ledger-db`）
>    - 部署 `transactionhistory`（交易歷史服務，依賴 `ledger-db`）
>    - 部署 `balancereader`（餘額讀取服務，依賴 `ledger-db`）
>    - 部署 `userservice`（使用者服務，依賴 `accounts-db`）
>    - 部署 `contacts`（聯絡人服務，依賴 `accounts-db`）
> 
> 4. **部署前端服務**
>    - 部署 `frontend`（前端介面，依賴多個後端服務）
> 
> 5. **部署輔助服務**
>    - 部署 `loadgenerator`（負載產生器，依賴 `frontend`）
> 
> 6. **確認所有服務的 ConfigMap 配置**
>    - 確保各服務注入正確的 ConfigMap，如 `environment-config`、`service-api-config`、`ledger-db-config`、`accounts-db-config`、`demo-data-config`、`oauth-config` 等
> 
> 此順序確保資料庫先行建立並初始化，後端服務依賴的資料庫可用，前端與負載產生器最後部署以完成整體系統架構。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 從零部署整套系統的順序（由底層往上層）如下，確保每個服務啟動時，其依賴的服務已經在運行：
> 
> 1. 最底層資料庫（tier 4）：
>    - ledger-db
>    - accounts-db
> 
> 2. 中間層讀取服務（tier 3）：
>    - balancereader
> 
> 3. 中間層寫入及其他服務（tier 2）：
>    - ledgerwriter
>    - transactionhistory
>    - userservice
>    - contacts
> 
> 4. 前端服務（tier 1）：
>    - frontend
> 
> 5. 入口網關（tier 0）：
>    - istio-ingressgateway
> 
> 這個順序是根據服務間的相依深度計算得出，確保每個服務啟動時，其所呼叫的服務已經可用。 (依據 GRAPH FACTS 中 deploy-order() 查詢結果)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 從零部署整套系統的順序（由底層往上層）如下，確保每個服務啟動時，其依賴的服務已經在運行：
> 
> 1. 最底層資料庫（tier 4）：
>    - ledger-db
>    - accounts-db
> 
> 2. 中間層讀取服務（tier 3）：
>    - balancereader
> 
> 3. 中間層寫入及其他服務（tier 2）：
>    - ledgerwriter
>    - transactionhistory
>    - userservice
>    - contacts
> 
> 4. 前端服務（tier 1）：
>    - frontend
> 
> 5. 入口網關（tier 0）：
>    - istio-ingressgateway
> 
> 這個順序是根據服務間的相依深度計算得出，確保每個服務啟動時，其所呼叫的服務已經可用。 (依據 GRAPH FACTS 中 deploy-order() 查詢結果)

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 從零部署整套系統的順序（由底層往上層）如下，確保每個服務啟動時，其依賴的服務已經在運行：
> 
> 1. 最底層資料庫（tier 4）：
>    - ledger-db
>    - accounts-db
> 
> 2. 中間層讀取服務（tier 3）：
>    - balancereader
> 
> 3. 中間層寫入及其他服務（tier 2）：
>    - ledgerwriter
>    - transactionhistory
>    - userservice
>    - contacts
> 
> 4. 前端服務（tier 1）：
>    - frontend
> 
> 5. 入口網關（tier 0）：
>    - istio-ingressgateway
> 
> 這個順序是根據服務間的相依深度計算得出，確保每個服務啟動時，其所呼叫的服務已經可用。 (依據 GRAPH FACTS 中 deploy-order() 查詢結果)

### give me a rollout sequence that respects the dependencies

- gold (deploy-order, hold-out sentence): [istio-ingressgateway, frontend, ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: router deploy-order 0.60 (next externals 0.45) → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Based on the dependency analysis report, the rollout sequence should respect the following dependency order:
> 
> 1. Databases first:
>    - accounts-db (used by userservice and contacts)
>    - ledger-db (used by ledgerwriter, balancereader, transactionhistory)
> 
> 2. Backend services that depend on databases:
>    - userservice (depends on accounts-db)
>    - contacts (depends on accounts-db)
>    - ledgerwriter (depends on ledger-db and balancereader)
>    - balancereader (depends on ledger-db)
>    - transactionhistory (depends on ledger-db)
> 
> 3. Frontend service that depends on multiple backend services:
>    - frontend (depends on ledgerwriter, balancereader, transactionhistory, userservice, contacts)
> 
> 4. Istio ingress gateway (routes traffic to frontend)
> 
> So a safe rollout sequence is:
> 
> 1. accounts-db
> 2. ledger-db
> 3. userservice
> 4. contacts
> 5. balancereader
> 6. ledgerwriter
> 7. transactionhistory
> 8. frontend
> 9. istio-ingressgateway
> 
> This sequence ensures that all database services are available before the application services that depend on them, and that backend services are ready before the frontend and ingress gateway receive traffic.

**rag** — P 1.00, R 0.78, off-graph names 2 (not in the report either: 2)

> Based on the documented and runtime-confirmed dependencies, a rollout sequence respecting the dependencies would be:
> 
> 1. Deploy the databases first:
>    - accounts-db
>    - ledger-db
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
> This sequence ensures that database dependencies are available before the services that rely on them start. Among services, those depending on accounts-db come before those depending on ledger-db, as there is no cross-dependency between these service groups indicated.
> 
> Summary rollout order:
> 1. accounts-db and ledger-db (databases)
> 2. userservice and contacts (depend on accounts-db)
> 3. balancereader, transactionhistory, ledgerwriter (depend on ledger-db)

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


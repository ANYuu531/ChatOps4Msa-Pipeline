# Pure LLM vs the grounded pipeline

- archive: `docs/experiments/archives/824657585331372043-1790044430313.json` (GoogleCloudPlatform/bank-of-anthos, runtime)
- model: `gpt-4.1-mini`, temperature 0; 10 questions × 4 arms
- routing: T/M/H 0.51/0.10/0.80; question-refiner=true, band 0.06/0.02
- `depweaver-before` is the pipeline as it was until 2026-11-12 (router, else planner); `depweaver` adds the question refiner. When both run the same queries the answer is the same call, asked once.
- gold answers: the graph query engine's own result for the labelled query
- report given to arm 1: 19775 of 19775 characters

Precision, recall and F1 are over the 7 questions whose graph answer names at least one node. The 3 whose graph answer is "nothing" are **not** scored automatically — counting names cannot tell a useful "they are unrelated, X and Y are the ones that use it" from a list of everything — they are read by hand in the detail below; the last column is how many services each arm named there beyond the ones the question itself spells.

| arm | precision | recall | F1 | off-graph names / question | of those, not in the report | names beyond the question, "nothing" questions |
|---|---|---|---|---|---|---|
| report-only | 0.984 | 0.943 | 0.956 | 0.30 | 0.00 | 8, 8, 8 |
| rag | 0.982 | 0.885 | 0.925 | 0.40 | 0.00 | 0, 8, 0 |
| depweaver-before | 1.000 | 1.000 | 1.000 | 0.10 | 0.00 | 0, 0, 0 |
| depweaver | 1.000 | 1.000 | 1.000 | 0.10 | 0.00 | 0, 0, 0 |

- chat calls: 35 (145581 prompt + 4039 completion tokens)

## What the refiner changed

Of 10 questions: a rewording was tried on 1 unsure ones and used on 1; a second opinion was asked on 1 marginal routes and overruled 0; **the queries that were run differ on 0**. On every other question `depweaver` and `depweaver-before` are the same answer.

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
> 這些呼叫都是同步的 HTTP 服務呼叫，且在運行時有被觀察到。具體的 HTTP 方法和端點路徑未被記錄，但呼叫關係確實存在。

**rag** — P 1.00, R 0.83, off-graph names 0 (not in the report either: 0)

> 根據報告資料，frontend 會呼叫以下服務：
> 
> - userservice
> - ledgerwriter
> - contacts
> - balancereader
> 
> 這些呼叫都是透過 HTTP 協議進行，且在運行時有觀察到相關請求。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中圖譜的事實，frontend 會呼叫以下服務（全部為同步 HTTP 呼叫，且在執行期有觀察到）：
> 
> - ledgerwriter（6 次請求）
> - balancereader（14 次請求）
> - transactionhistory（14 次請求）
> - userservice（4 次請求）
> - contacts（14 次請求）
> 
> 這些呼叫都有程式碼、文件和執行期的證據支持。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中圖譜的事實，frontend 會呼叫以下服務（全部為同步 HTTP 呼叫，且在執行期有觀察到）：
> 
> - ledgerwriter（6 次請求）
> - balancereader（14 次請求）
> - transactionhistory（14 次請求）
> - userservice（4 次請求）
> - contacts（14 次請求）
> 
> 這些呼叫都有程式碼、文件和執行期的證據支持。

### Which services call ledgerwriter?

- gold (dependents-of): [frontend, ledgerwriter]
- plan: router dependents-of 0.90 (next dependencies-of 0.85) → [dependents-of(ledgerwriter)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 0)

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

### 如果 accounts-db 掛掉，哪些服務會受影響？

- gold (impact-of): [istio-ingressgateway, frontend, userservice, contacts, accounts-db]
- plan: router after rewrite "如果 accounts-db 掛了會影響誰？" impact-of 1.00 (next dependents-of 0.59) → [impact-of(accounts-db)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.60, off-graph names 0 (not in the report either: 0)

> 根據報告，accounts-db 是用來儲存使用者帳戶資訊和聯絡資料的資料庫，且有以下服務在運行時與 accounts-db 有直接的資料庫連線依賴：
> 
> - userservice
> - contacts
> 
> 這兩個服務在運行時都會透過 TCP 連線存取 accounts-db。
> 
> 因此，如果 accounts-db 掛掉，userservice 和 contacts 這兩個服務會受到影響，可能無法正常存取或更新使用者帳戶和聯絡資料。其他服務則沒有直接依賴 accounts-db 的證據，理論上不會直接受到影響。

**rag** — P 1.00, R 0.60, off-graph names 0 (not in the report either: 0)

> 根據報告資料，accounts-db 是一個資料庫，負責儲存使用者帳戶資訊和聯絡資料。以下服務有直接的資料庫依賴於 accounts-db：
> 
> - userservice：有高信心的直接呼叫依賴，透過 TCP 連線與 accounts-db 互動，用於儲存使用者帳戶資訊。
> - contacts：同樣有高信心的直接呼叫依賴，透過 TCP 連線與 accounts-db 互動，用於儲存使用者聯絡資訊。
> 
> 因此，如果 accounts-db 掛掉，userservice 和 contacts 這兩個服務會受到影響，因為它們無法存取所需的帳戶和聯絡資料庫。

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

### What has to be running before frontend can serve a request?

- gold (startup-needs): [frontend, ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: router startup-needs 0.81 (next dependents-of 0.56) → [startup-needs(frontend)]
- plan before the refiner: the same queries

**report-only** — P 0.89, R 1.00, off-graph names 1 (not in the report either: 0)

> Before the frontend can serve a request, the following services and dependencies must be running and ready:
> 
> 1. **frontend** service itself must be running and ready (confirmed running and ready pods).
> 2. Backend services that frontend calls synchronously at runtime:
>    - **ledgerwriter**
>    - **balancereader**
>    - **transactionhistory**
>    - **userservice**
>    - **contacts**
> 3. Databases accessed indirectly via backend services:
>    - **ledger-db** (accessed by ledgerwriter, balancereader, transactionhistory)
>    - **accounts-db** (accessed by userservice and contacts)
> 
> Additionally, the ingress gateway (istio-ingressgateway) must be running to route external requests to the frontend.
> 
> In summary, the runtime-observed synchronous dependencies and database connections indicate that frontend depends on these backend services and their databases to serve requests properly.

**rag** — P 0.88, R 0.88, off-graph names 1 (not in the report either: 0)

> Before the frontend can serve a request, the istio-ingressgateway must be running because it acts as the ingress gateway to the frontend. This is confirmed by the runtime-observed edge from istio-ingressgateway to frontend with 76 observed requests, indicating that requests enter the system through the ingress gateway before reaching the frontend.
> 
> Additionally, the frontend depends on several backend services to fulfill its operations, as evidenced by runtime-observed synchronous calls from frontend to these services:
> - userservice
> - balancereader
> - ledgerwriter
> - contacts
> - transactionhistory
> 
> These backend services should be running and reachable for the frontend to fully serve requests that require their functionality.
> 
> In summary, at minimum:
> - istio-ingressgateway must be running to route incoming requests to frontend.
> - frontend service itself must be running.
> - Backend services (userservice, balancereader, ledgerwriter, contacts, transactionhistory) should be running to support frontend operations.
> 
> Also, the ledger-db database is accessed by balancereader, ledgerwriter, and transactionhistory, so the database should be available for those services to function properly, indirectly supporting frontend requests that depend on those services.

**depweaver-before** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running (in implied startup order from deepest tier first):
> 
> - Databases (tier 4):
>   - ledger-db
>   - accounts-db
> 
> - Services (tier 3):
>   - balancereader
> 
> - Services (tier 2):
>   - ledgerwriter
>   - transactionhistory
>   - userservice
>   - contacts
> 
> - Then the frontend service itself (tier 1)
> 
> This order ensures that all dependencies the frontend calls synchronously are available for it to function fully. This is based on runtime-observed dependencies and deployment status in the bank-of-anthos namespace.

**depweaver** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running (in implied startup order from deepest tier first):
> 
> - Databases (tier 4):
>   - ledger-db
>   - accounts-db
> 
> - Services (tier 3):
>   - balancereader
> 
> - Services (tier 2):
>   - ledgerwriter
>   - transactionhistory
>   - userservice
>   - contacts
> 
> - Then the frontend service itself (tier 1)
> 
> This order ensures that all dependencies the frontend calls synchronously are available for it to function fully. This is based on runtime-observed dependencies and deployment status in the bank-of-anthos namespace.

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
> 這些關係均有運行時 TCP 連線數據支持，信心度高。

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告資料，下列服務會直接存取資料庫：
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
> 這些連線皆為直接呼叫（direct_call），且在執行期均有 TCP 連線被觀察到，證實其存取行為。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖與執行期觀察，以下服務會直接存取資料庫：
> 
> - ledgerwriter → ledger-db
> - balancereader → ledger-db
> - transactionhistory → ledger-db
> - userservice → accounts-db
> - contacts → accounts-db
> 
> 這些連線皆為直接呼叫（direct_call），且在執行期均有 TCP 連線被觀察到，證實其存取行為。

### Which dependencies were never confirmed by runtime traffic?

- gold (unobserved-edges): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router uncovered 0.82 (next uncovered 0.54) → [uncovered(), unobserved-edges()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 8 service(s) the question did not, off-graph names 1 (not in the report either: 0)

> According to the report, all documented synchronous and database dependencies listed have runtime evidence confirming their existence, except for asynchronous communication, which was not observed at all.
> 
> Specifically:
> 
> - All synchronous service-to-service calls listed (e.g., frontend to ledgerwriter, frontend to balancereader, ledgerwriter to balancereader, frontend to transactionhistory, frontend to userservice, frontend to contacts) have runtime-observed edges with request counts.
> 
> - All database dependencies (userservice -> accounts-db, contacts -> accounts-db, ledgerwriter -> ledger-db, balancereader -> ledger-db, transactionhistory -> ledger-db) have runtime-observed TCP connections.
> 
> - No asynchronous communication dependencies were observed or documented.
> 
> Therefore, the dependencies never confirmed by runtime traffic are:
> 
> - Any asynchronous communication dependencies (none observed or documented).
> 
> - Some documented synchronous calls for which specific HTTP methods and endpoints are unknown, but the calls themselves are runtime observed.
> 
> Hence, no documented synchronous or database dependencies lack runtime traffic confirmation; only asynchronous dependencies are missing runtime confirmation.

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

> All dependencies in this report were confirmed by runtime traffic. Specifically:
> 
> - 7 out of 7 business (service-to-service) edges were observed at runtime (100% coverage).
> - 5 out of 5 data layer (database) edges were observed at runtime (100% coverage).
> - No edges were unobserved or missing runtime evidence.
> 
> This means every declared dependency has runtime confirmation from Istio metrics or TCP connections.

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> All dependencies in this report were confirmed by runtime traffic. Specifically:
> 
> - 7 out of 7 business (service-to-service) edges were observed at runtime (100% coverage).
> - 5 out of 5 data layer (database) edges were observed at runtime (100% coverage).
> - No edges were unobserved or missing runtime evidence.
> 
> This means every declared dependency has runtime confirmation from Istio metrics or TCP connections.

### 圖上有哪些節點其實沒有部署起來？

- gold (undeployed): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router undeployed 0.62 (next deploy-order 0.51), second opinion AGREE → [undeployed()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 8 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告內容，所有在 namespace `bank-of-anthos` 中列出的服務（Service）和應用程式組件（Deployment 或 Pod）皆有被觀察到且狀態為 Running 且 Ready。具體來說：
> 
> - 8 個服務（accounts-db、balancereader、contacts、frontend、ledger-db、ledgerwriter、transactionhistory、userservice）皆有服務和 Pod（或 Deployment）被觀察到，且 Pod 狀態均為 Running 且 Ready。
> - accounts-db 和 ledger-db 是以 Pod（可能是 StatefulSet）形式存在，沒有 Deployment，但 Pod 已運行且 Ready。
> - 6 個 Deployment 皆有對應的 Pod 運行中。
> 
> 報告中提到的唯一未部署或未觀察到的組件是：
> 
> - loadgenerator：文件中提及存在，但沒有在 Kubernetes namespace 中觀察到服務、Deployment 或 Pod。
> - Cloud SQL Proxy：文件提及使用，但沒有觀察到其作為獨立運行的組件。
> - 其他未觀察到的異步通信代理或緩存組件。
> 
> 結論：圖上所有主要節點（accounts-db、balancereader、contacts、frontend、ledger-db、ledgerwriter、transactionhistory、userservice）均已部署並運行，唯獨 loadgenerator 和 Cloud SQL Proxy 未被觀察到部署。

**rag** — the graph answers "nothing" here — judge by reading: this answer names 8 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告內容，所有在 Kubernetes EndpointSlices 中觀察到的服務節點（accounts-db、balancereader、contacts、frontend、ledger-db、ledgerwriter、transactionhistory、userservice）都有對應的地址和埠，表示這些服務的 Pod 已經部署並運行。
> 
> 不過，loadgenerator 服務雖然在代碼目錄和配置中有提及，但報告指出其監聽埠和部署狀態未被明確記錄，且在運行時觀察中未包含 loadgenerator，暗示 loadgenerator 可能沒有實際部署起來或未運行。
> 
> 因此，圖上唯一可能沒有部署起來的節點是：
> 
> - loadgenerator
> 
> 其他節點皆有部署並運行的證據。

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據圖中資訊，所有被參考的工作負載（節點）都有部署起來，沒有未部署的節點。
> 
> 這是由查詢結果「undeployed()」確認的，報告明確指出「every referenced workload is deployed」。

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據圖中資訊，所有被參考的工作負載（節點）都有部署起來，沒有未部署的節點。
> 
> 這是由查詢結果「undeployed()」確認的，報告明確指出「every referenced workload is deployed」。

### List every external host this system talks to.

- gold (externals): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router externals 0.66 (next dependencies-of 0.34) → [externals()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 8 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the dependency analysis report for the `bank-of-anthos` namespace, there is no evidence of any external hosts being contacted by the system. 
> 
> All observed dependencies are internal to the namespace and include:
> - Internal microservices (e.g., frontend, ledgerwriter, balancereader, userservice, contacts, transactionhistory)
> - Internal databases (accounts-db, ledger-db)
> 
> No external service calls or external hosts are documented or observed at runtime.

**rag** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> No external hosts are observed or documented as being called by this system. 
> 
> - Runtime evidence shows no external egress edges or traffic to external hosts.
> - No ServiceEntry manifests for external hosts are declared.
> - HTTPS external calls without ServiceEntry would appear in TCP queries, but those are empty.
> - Static analysis found no unknown external hosts in code.
> - Some external dependencies like Google Cloud SQL are documented as optional cloud services, but runtime calls are unknown.
> 
> Therefore, the system currently has no confirmed external hosts it talks to.

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the graph facts and runtime coverage in this report:
> 
> - There are no external hosts in the dependency graph.
> - No external egress edges were observed at runtime by Istio.
> - No external calls are declared or observed in code or documentation with usage signals.
> 
> Therefore, this system does not talk to any external hosts based on the current runtime and static evidence.

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the graph facts and runtime coverage in this report:
> 
> - There are no external hosts in the dependency graph.
> - No external egress edges were observed at runtime by Istio.
> - No external calls are declared or observed in code or documentation with usage signals.
> 
> Therefore, this system does not talk to any external hosts based on the current runtime and static evidence.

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
>    - balancereader、ledgerwriter 和 transactionhistory 服務都依賴 ledger-db。
> 
> 3. **userservice**
>    - 依賴 accounts-db。
> 
> 4. **contacts**
>    - 依賴 accounts-db。
> 
> 5. **balancereader**
>    - 依賴 ledger-db。
> 
> 6. **ledgerwriter**
>    - 依賴 balancereader 和 ledger-db。
> 
> 7. **transactionhistory**
>    - 依賴 ledger-db。
> 
> 8. **frontend**
>    - 依賴 ledgerwriter、balancereader、transactionhistory、userservice 和 contacts。
> 
> 9. **istio-ingressgateway**
>    - 作為入口，最後部署以接收外部流量。
> 
> 此順序確保資料庫先行部署，後續服務依賴的資料庫已可用，再依序部署應用服務，最後部署前端與入口網關。

**rag** — P 1.00, R 0.89, off-graph names 2 (not in the report either: 0)

> 根據提供的資訊，部署順序建議依賴關係和資料庫初始化順序來安排，通常先部署資料庫服務，再部署依賴資料庫的應用服務，最後部署前端和負載產生器。具體順序如下：
> 
> 1. 部署資料庫相關服務：
>    - accounts-db
>    - ledger-db
> 
> 2. 執行資料庫初始化工作（populate jobs）：
>    - populate-accounts-db
>    - populate-ledger-db
> 
> 3. 部署後端服務：
>    - ledgerwriter
>    - transactionhistory
>    - balancereader
>    - userservice
>    - contacts
> 
> 4. 部署前端服務：
>    - frontend
> 
> 5. 部署負載產生器：
>    - loadgenerator
> 
> 此順序確保資料庫先就緒並初始化完成，後端服務能正常連接資料庫，最後前端和負載產生器依賴的服務也已可用。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 部署順序（由最深層 tier 開始，確保每個服務啟動時其依賴已在運行）如下：
> 
> - 第1步（tier 4）：ledger-db、accounts-db（資料庫層）
> - 第2步（tier 3）：balancereader
> - 第3步（tier 2）：ledgerwriter、transactionhistory、userservice、contacts
> - 第4步（tier 1）：frontend
> - 第5步（tier 0）：istio-ingressgateway
> 
> 這個順序是根據服務間的依賴深度計算得出，確保每個服務啟動時其所呼叫的服務已經可用。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 部署順序（由最深層 tier 開始，確保每個服務啟動時其依賴已在運行）如下：
> 
> - 第1步（tier 4）：ledger-db、accounts-db（資料庫層）
> - 第2步（tier 3）：balancereader
> - 第3步（tier 2）：ledgerwriter、transactionhistory、userservice、contacts
> - 第4步（tier 1）：frontend
> - 第5步（tier 0）：istio-ingressgateway
> 
> 這個順序是根據服務間的依賴深度計算得出，確保每個服務啟動時其所呼叫的服務已經可用。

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
> - 信心度：高 — 在運行時被確認
> - 部署狀態：未明確判定（可能是外部管理或 StatefulSet）
> 
> 因此，transactionhistory 服務在運行時確實與 ledger-db 資料庫有連線依賴。

**rag** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 0)

> 有，transactionhistory 與 ledger-db 之間存在直接的資料庫依賴關係。根據多項報告和程式碼證據：
> 
> - 依賴類型為資料庫（database）。
> - 透過 TCP 協議直接連線到 ledger-db。
> - 在執行時觀察到大量 TCP 連線（約 5191 個連線）。
> - 兩者皆有配置相關的 ConfigMap（ledger-db-config）。
> - transactionhistory 內有標記為 Repository 和 Entity 的程式碼，證明其確實使用資料庫。
> - 相關依賴關係在文件中有明確記載，且信心度高。
> 
> 總結：transactionhistory 服務會直接連接並使用 ledger-db 來存取金融交易紀錄。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 有，transactionhistory 與 ledger-db 之間有直接的資料庫依賴關係：
> 
> - transactionhistory 會透過 TCP 連線存取 ledger-db。
> - 這個連線在執行期被觀察到，共有 5191 個 TCP 連線（連線數，不是請求數）。
> - 依賴關係由程式碼與執行期證據雙重確認，信心度高。
> - ledger-db 是用來儲存所有金融交易紀錄的資料庫。
> 
> （以上資訊來自執行期觀察與程式碼分析）

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 有，transactionhistory 與 ledger-db 之間有直接的資料庫依賴關係：
> 
> - transactionhistory 會透過 TCP 連線存取 ledger-db。
> - 這個連線在執行期被觀察到，共有 5191 個 TCP 連線（連線數，不是請求數）。
> - 依賴關係由程式碼與執行期證據雙重確認，信心度高。
> - ledger-db 是用來儲存所有金融交易紀錄的資料庫。
> 
> （以上資訊來自執行期觀察與程式碼分析）


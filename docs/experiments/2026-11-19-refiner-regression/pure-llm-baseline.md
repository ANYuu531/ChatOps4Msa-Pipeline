# Pure LLM vs the grounded pipeline

- archive: `dep-reports/824657585331372043-1790046661712.json` (GoogleCloudPlatform/bank-of-anthos, greenfield)
- model: `gpt-4.1-mini`, temperature 0; 10 questions × 4 arms
- routing: T/M/H 0.51/0.10/0.80; question-refiner=true, band 0.06/0.02
- `depweaver-before` is the pipeline as it was until 2026-11-12 (router, else planner); `depweaver` adds the question refiner. When both run the same queries the answer is the same call, asked once.
- gold answers: the graph query engine's own result for the labelled query
- report given to arm 1: 21199 of 21199 characters

Precision, recall and F1 are over the 8 questions whose graph answer names at least one node. The 2 whose graph answer is "nothing" are **not** scored automatically — counting names cannot tell a useful "they are unrelated, X and Y are the ones that use it" from a list of everything — they are read by hand in the detail below; the last column is how many services each arm named there beyond the ones the question itself spells.

| arm | precision | recall | F1 | off-graph names / question | of those, not in the report | names beyond the question, "nothing" questions |
|---|---|---|---|---|---|---|
| report-only | 0.861 | 0.722 | 0.779 | 0.00 | 0.00 | 9, 0 |
| rag | 0.982 | 0.814 | 0.882 | 1.10 | 0.10 | 9, 9 |
| depweaver-before | 1.000 | 0.963 | 0.978 | 0.10 | 0.10 | 0, 0 |
| depweaver | 1.000 | 0.963 | 0.978 | 0.10 | 0.10 | 0, 0 |

- chat calls: 35 (153145 prompt + 4365 completion tokens)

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

- gold (dependencies-of): [userservice, contacts, ledgerwriter, transactionhistory, balancereader, frontend]
- plan: router dependencies-of 0.81 (next dependents-of 0.69) → [dependencies-of(frontend)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告，frontend 會呼叫以下服務：
> 
> - userservice
> - contacts
> - balancereader
> - transactionhistory
> - ledgerwriter
> 
> 這些呼叫都是透過 HTTP 協議進行，但具體的 HTTP 方法和端點路徑未明確記載。

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告資料，frontend 會呼叫以下服務：
> 
> - userservice
> - contacts
> - balancereader
> - ledgerwriter
> - transactionhistory
> 
> 這些呼叫都是透過 HTTP 協議進行的直接應用程式呼叫，雖然具體的 HTTP 方法和端點路徑未明確記錄，但在 Bank of Anthos Overview 的交易流程序列圖中有文件記載，且在配置中有相關的服務地址環境變數（如 USERSERVICE_API_ADDR、CONTACTS_API_ADDR 等）。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態分析（code+doc），frontend 會呼叫以下五個服務，都是同步 HTTP 呼叫，且在程式碼與文件中有宣告，但尚未在執行期觀察到呼叫：
> 
> - ledgerwriter
> - userservice
> - balancereader
> - transactionhistory
> - contacts
> 
> 這些依賴關係的證據主要來自 src/frontend/frontend.py 的程式碼行。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態分析（code+doc），frontend 會呼叫以下五個服務，都是同步 HTTP 呼叫，且在程式碼與文件中有宣告，但尚未在執行期觀察到呼叫：
> 
> - ledgerwriter
> - userservice
> - balancereader
> - transactionhistory
> - contacts
> 
> 這些依賴關係的證據主要來自 src/frontend/frontend.py 的程式碼行。

### Which services call ledgerwriter?

- gold (dependents-of): [ledgerwriter, frontend]
- plan: router dependents-of 0.90 (next dependencies-of 0.85) → [dependents-of(ledgerwriter)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the dependency analysis report, the service "frontend" calls the "ledgerwriter" service. No other services are documented or observed to call "ledgerwriter."

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the provided information, the service that calls ledgerwriter is:
> 
> - frontend
> 
> This is a direct HTTP application call from frontend to ledgerwriter, documented with high confidence based on the Bank of Anthos Overview and Transaction Flow sequence diagram.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter. This is a synchronous HTTP call declared in code and documentation but not observed at runtime (greenfield mode). The evidence includes src/frontend/frontend.py line 663 and the Bank of Anthos Overview transaction flow diagram.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter. This is a synchronous HTTP call declared in code and documentation but not observed at runtime (greenfield mode). The evidence includes src/frontend/frontend.py line 663 and the Bank of Anthos Overview transaction flow diagram.

### 如果 accounts-db 掛掉，哪些服務會受影響？

- gold (impact-of): [accounts-db, userservice, contacts, loadgenerator, frontend]
- plan: router after rewrite "如果 accounts-db 掛了會影響誰？" impact-of 1.00 (next dependents-of 0.59) → [impact-of(accounts-db)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.60, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態依賴分析，如果 accounts-db 掛掉，會受影響的服務有：
> 
> - userservice：依賴 accounts-db 來管理使用者帳戶資料。
> - contacts：依賴 accounts-db 來存取使用者聯絡資訊。
> 
> 這兩個服務都需要連接 accounts-db 資料庫，若該資料庫不可用，這些服務將無法正常存取或更新相關資料。

**rag** — P 1.00, R 0.60, off-graph names 0 (not in the report either: 0)

> 根據報告資料，accounts-db 是用來儲存使用者帳戶資訊及相關資料的資料庫，並且有以下服務依賴它：
> 
> - userservice：依賴 accounts-db 作為資料庫，從程式碼與文件中宣告，但目前未觀察到執行時連線。
> - contacts：同樣依賴 accounts-db 作為資料庫，從程式碼與文件中宣告，但目前未觀察到執行時連線。
> 
> 因此，如果 accounts-db 掛掉，userservice 和 contacts 這兩個服務會受到影響，因為它們需要存取 accounts-db 來取得或更新使用者帳戶相關資料。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 如果 accounts-db 掛掉，會受影響的服務有 4 個，依距離遠近排序如下：
> 
> - 直接受影響（深度 1）：userservice、contacts
> - 間接受影響（深度 2）：frontend
> - 間接受影響（深度 3）：loadgenerator
> 
> 這是根據依賴圖計算的傳遞影響範圍（graph facts）。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 如果 accounts-db 掛掉，會受影響的服務有 4 個，依距離遠近排序如下：
> 
> - 直接受影響（深度 1）：userservice、contacts
> - 間接受影響（深度 2）：frontend
> - 間接受影響（深度 3）：loadgenerator
> 
> 這是根據依賴圖計算的傳遞影響範圍（graph facts）。

### What has to be running before frontend can serve a request?

- gold (startup-needs): [accounts-db, userservice, contacts, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, accountsdb, ledgerdb, postgresql]
- plan: router startup-needs 0.81 (next dependents-of 0.56) → [startup-needs(frontend)]
- plan before the refiner: the same queries

**report-only** — P 0.89, R 0.73, off-graph names 0 (not in the report either: 0)

> Before the frontend can serve a request, the following services and databases need to be running because frontend depends on them according to the documented synchronous dependencies:
> 
> 1. userservice — for authentication and user account management.
> 2. contacts — for user contact information.
> 3. balancereader — to provide current account balance information.
> 4. transactionhistory — to retrieve past financial transactions.
> 5. ledgerwriter — to validate and record financial transactions.
> 
> Additionally, the loadgenerator service may simulate traffic to the frontend but is not a prerequisite for frontend serving requests.
> 
> Each of these services may depend on their respective databases:
> 
> - userservice and contacts depend on accounts-db database.
> - balancereader, transactionhistory, and ledgerwriter depend on ledger-db database.
> 
> Therefore, the accounts-db and ledger-db databases must also be running to support these services.
> 
> In summary, for frontend to serve a request, the following must be running:
> 
> - userservice
> - contacts
> - balancereader
> - transactionhistory
> - ledgerwriter
> - accounts-db (supporting userservice and contacts)
> - ledger-db (supporting balancereader, transactionhistory, ledgerwriter)
> 
> No runtime invocation evidence is available, but this dependency chain is documented with high confidence.

**rag** — P 0.86, R 0.55, off-graph names 1 (not in the report either: 1)

> Before the frontend service can serve a request, the following services need to be running and accessible because frontend depends on them for its functionality (all dependencies are HTTP application calls):
> 
> - userservice (for user-related operations)
> - balancereader (for balance querying)
> - transactionhistory (for transaction history)
> - contacts (for contact management)
> - ledgerwriter (likely for ledger updates)
> 
> Additionally, the loadgenerator calls frontend, so it should be considered part of the system but not a prerequisite for frontend to serve requests.
> 
> No runtime traffic was observed yet, but these dependencies are documented with high confidence in the Bank of Anthos overview and transaction flow diagrams.
> 
> Therefore, for frontend to serve requests properly, the backend services userservice, balancereader, transactionhistory, contacts, and ledgerwriter should be running and reachable.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running (transitive dependencies):
> 
> - Direct dependencies (depth 1):
>   - ledgerwriter
>   - userservice
>   - balancereader
>   - transactionhistory
>   - contacts
> 
> - Their dependent databases (depth 2):
>   - ledger-db
>   - ledgerdb
>   - accounts-db
>   - accountsdb
> 
> - The underlying database system (depth 3):
>   - postgresql
> 
> This implies the startup or deployment order should be:
> 1. Databases: accounts-db, ledger-db, accountsdb, ledgerdb, postgresql
> 2. balancereader
> 3. userservice, contacts, ledgerwriter, transactionhistory
> 4. frontend
> 
> This order ensures all dependencies are reachable for frontend to work fully.
> 
> (Source: Graph facts, startup-needs(frontend) query)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running (transitive dependencies):
> 
> - Direct dependencies (depth 1):
>   - ledgerwriter
>   - userservice
>   - balancereader
>   - transactionhistory
>   - contacts
> 
> - Their dependent databases (depth 2):
>   - ledger-db
>   - ledgerdb
>   - accounts-db
>   - accountsdb
> 
> - The underlying database system (depth 3):
>   - postgresql
> 
> This implies the startup or deployment order should be:
> 1. Databases: accounts-db, ledger-db, accountsdb, ledgerdb, postgresql
> 2. balancereader
> 3. userservice, contacts, ledgerwriter, transactionhistory
> 4. frontend
> 
> This order ensures all dependencies are reachable for frontend to work fully.
> 
> (Source: Graph facts, startup-needs(frontend) query)

### 哪些服務會直接存取資料庫？

- gold (db-users): [accounts-db, userservice, contacts, ledgerwriter, transactionhistory, balancereader, ledger-db, accountsdb, ledgerdb, postgresql]
- plan: router db-users 0.86 (next dependencies-of 0.56) → [db-users()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.70, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態依賴分析，以下服務會直接存取資料庫：
> 
> 1. userservice 直接存取 accounts-db 資料庫。
> 2. contacts 直接存取 accounts-db 資料庫。
> 3. ledgerwriter 直接存取 ledger-db 資料庫。
> 4. balancereader 直接存取 ledger-db 資料庫。
> 5. transactionhistory 直接存取 ledger-db 資料庫。
> 
> 這些關係在文件和程式碼中都有中度到高度的信心支持，但沒有運行時的直接觀察證據。

**rag** — P 1.00, R 0.70, off-graph names 0 (not in the report either: 0)

> 根據報告內容，以下服務會直接存取資料庫：
> 
> 1. userservice 直接存取 accounts-db（用戶帳戶資料庫）
> 2. contacts 直接存取 accounts-db（用戶帳戶資料庫）
> 3. ledgerwriter 直接存取 ledger-db（交易紀錄資料庫）
> 4. balancereader 直接存取 ledger-db（交易紀錄資料庫）
> 5. transactionhistory 直接存取 ledger-db（交易紀錄資料庫）
> 
> 這些關係皆為直接呼叫（direct_call），使用 TCP 協議，且在文件中有高信心的記錄，但具體的資料庫操作與端點路徑未明確記載。

**depweaver-before** — P 1.00, R 0.70, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖與說明，以下服務會直接存取資料庫（database）：
> 
> - userservice → accounts-db
> - contacts → accounts-db
> - ledgerwriter → ledger-db
> - transactionhistory → ledger-db
> - balancereader → ledger-db
> 
> 這些關係都是以 TCP 協定直接呼叫資料庫，且有文件與程式碼宣告的高信心，但在本次靜態分析中未觀察到執行期流量。

**depweaver** — P 1.00, R 0.70, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖與說明，以下服務會直接存取資料庫（database）：
> 
> - userservice → accounts-db
> - contacts → accounts-db
> - ledgerwriter → ledger-db
> - transactionhistory → ledger-db
> - balancereader → ledger-db
> 
> 這些關係都是以 TCP 協定直接呼叫資料庫，且有文件與程式碼宣告的高信心，但在本次靜態分析中未觀察到執行期流量。

### Which dependencies were never confirmed by runtime traffic?

- gold (unobserved-edges): [accounts-db, userservice, contacts, loadgenerator, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, accountsdb, ledgerdb, postgresql]
- plan: router uncovered 0.82 (next uncovered 0.54) → [uncovered(), unobserved-edges()]
- plan before the refiner: the same queries

**report-only** — P 0.00, R 0.00, off-graph names 0 (not in the report either: 0)

> None of the dependencies were confirmed by runtime traffic. The report states that no runtime invocation evidence was observed for any service-to-service calls or database connections. All dependencies are documented and configured in source code and manifests, but runtime observed statuses are unknown due to the greenfield static analysis with no cluster queried.

**rag** — P 1.00, R 0.92, off-graph names 0 (not in the report either: 0)

> The following dependencies were declared in code or documentation but were never confirmed by runtime traffic (0% runtime coverage observed):
> 
> Service-to-service edges (business edges) with no runtime traffic observed:
> - ledgerwriter -> balancereader
> - frontend -> ledgerwriter
> - frontend -> userservice
> - frontend -> balancereader
> - frontend -> transactionhistory
> - frontend -> contacts
> - loadgenerator -> frontend
> 
> Datastore edges with no runtime connection observed:
> - userservice -> accounts-db
> - contacts -> accounts-db
> - ledgerwriter -> ledger-db
> - transactionhistory -> ledger-db
> - balancereader -> ledger-db
> - userservice -> accountsdb
> - contacts -> accountsdb
> - ledgerwriter -> ledgerdb
> - balancereader -> ledgerdb
> - transactionhistory -> ledgerdb
> 
> All these dependencies have medium confidence based on code/docs but no runtime evidence.

**depweaver-before** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 1)

> All dependencies in this report were never confirmed by runtime traffic because this is a greenfield static analysis with no runtime or cluster evidence collected.
> 
> Specifically, these 19 edges are declared in code/docs but have no runtime observation:
> 
> - ledgerwriter -> balancereader (sync-http)
> - frontend -> ledgerwriter (sync-http)
> - frontend -> userservice (sync-http)
> - frontend -> balancereader (sync-http)
> - frontend -> transactionhistory (sync-http)
> - frontend -> contacts (sync-http)
> - loadgenerator -> frontend (sync-http)
> - userservice -> accounts-db (db)
> - contacts -> accounts-db (db)
> - ledgerwriter -> ledger-db (db)
> - transactionhistory -> ledger-db (db)
> - balancereader -> ledger-db (db)
> - userservice -> accountsdb (db)
> - contacts -> accountsdb (db)
> - ledgerwriter -> ledgerdb (db)
> - balancereader -> ledgerdb (db)
> - transactionhistory -> ledgerdb (db)
> - accounts-db -> postgresql (db)
> - ledger-db -> postgresql (db)
> 
> No service-to-service or service-to-database edges were observed at runtime (0% coverage).
> 
> This is confirmed by the runtime coverage section and the graph facts.

**depweaver** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 1)

> All dependencies in this report were never confirmed by runtime traffic because this is a greenfield static analysis with no runtime or cluster evidence collected.
> 
> Specifically, these 19 edges are declared in code/docs but have no runtime observation:
> 
> - ledgerwriter -> balancereader (sync-http)
> - frontend -> ledgerwriter (sync-http)
> - frontend -> userservice (sync-http)
> - frontend -> balancereader (sync-http)
> - frontend -> transactionhistory (sync-http)
> - frontend -> contacts (sync-http)
> - loadgenerator -> frontend (sync-http)
> - userservice -> accounts-db (db)
> - contacts -> accounts-db (db)
> - ledgerwriter -> ledger-db (db)
> - transactionhistory -> ledger-db (db)
> - balancereader -> ledger-db (db)
> - userservice -> accountsdb (db)
> - contacts -> accountsdb (db)
> - ledgerwriter -> ledgerdb (db)
> - balancereader -> ledgerdb (db)
> - transactionhistory -> ledgerdb (db)
> - accounts-db -> postgresql (db)
> - ledger-db -> postgresql (db)
> 
> No service-to-service or service-to-database edges were observed at runtime (0% coverage).
> 
> This is confirmed by the runtime coverage section and the graph facts.

### 圖上有哪些節點其實沒有部署起來？

- gold (undeployed): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router undeployed 0.62 (next deploy-order 0.51), second opinion AGREE → [undeployed()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 9 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告內容，目前所有列出的微服務節點（frontend、userservice、contacts、ledgerwriter、balancereader、transactionhistory、loadgenerator、accounts-db、ledger-db）都沒有在 Kubernetes 命名空間中被觀察到部署起來（Observed in current namespace: No）。報告明確指出這是綠地（greenfield）靜態分析，沒有查詢任何叢集，因此沒有任何服務被實際部署或運行的證據。
> 
> 總結：
> - 所有節點均未部署起來（至少在本次分析的命名空間中未觀察到部署）。
> - 這包括應用服務和資料庫服務。

**rag** — the graph answers "nothing" here — judge by reading: this answer names 9 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告內容，這是綜合靜態分析（greenfield）結果，沒有實際查詢 Kubernetes 叢集，因此無法直接觀察哪些節點有實際部署或運行。
> 
> 不過，從 Istio 的運行時流量覆蓋率來看，所有宣告的服務間呼叫邊（7 條）都沒有流量被觀察到（0/7），資料層的 TCP 連線也完全沒有被觀察到（0/10）。這表示雖然服務和資料庫都已宣告並有部署設定，但實際上可能沒有被啟動或沒有產生流量。
> 
> 因此，無法確定哪些節點「沒有部署起來」，但可以推測：
> 
> - 所有服務（如 ledgerwriter、balancereader、frontend、userservice、transactionhistory、contacts、loadgenerator）都可能尚未啟動或未產生流量。
> - 所有資料庫服務（accounts-db、ledger-db）也可能尚未啟動或未被連接。
> 
> 總結：報告沒有直接指出哪些節點未部署，但從無流量和無連線的狀況推測，這些節點可能尚未啟動或未運行。

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 本報告是在 greenfield 模式下執行的，沒有查詢任何叢集或部署狀態，因此所有節點的部署狀態都是未知的，無法判斷哪些節點沒有部署起來。
> 
> 具體來說：
> - 報告中所有 14 個節點（5 個資料庫，9 個服務）部署狀態均未知。
> - 沒有任何節點被標示為已部署或未部署。
> - 這是因為沒有執行期或叢集層面的觀察資料（Istio、Kubernetes等）。
> 
> 若要知道哪些節點實際部署，需在有叢集環境並執行流量觀察後重新分析。

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 本報告是在 greenfield 模式下執行的，沒有查詢任何叢集或部署狀態，因此所有節點的部署狀態都是未知的，無法判斷哪些節點沒有部署起來。
> 
> 具體來說：
> - 報告中所有 14 個節點（5 個資料庫，9 個服務）部署狀態均未知。
> - 沒有任何節點被標示為已部署或未部署。
> - 這是因為沒有執行期或叢集層面的觀察資料（Istio、Kubernetes等）。
> 
> 若要知道哪些節點實際部署，需在有叢集環境並執行流量觀察後重新分析。

### List every external host this system talks to.

- gold (externals): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router externals 0.66 (next dependencies-of 0.34) → [externals()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> The dependency analysis report does not document or observe any external hosts that this system talks to. All dependencies listed are internal to the microservice system or its databases. There is no evidence of communication with external hosts outside the documented microservices and databases.

**rag** — the graph answers "nothing" here — judge by reading: this answer names 9 service(s) the question did not, off-graph names 1 (not in the report either: 0)

> The system communicates with the following external hosts (services) based on environment variable resolutions and configuration:
> 
> - balancereader
> - transactionhistory
> - contacts
> - userservice
> - ledgerwriter
> - ledgermonolith-service
> - frontend
> - ledger-db
> - accounts-db
> - kopf (for pgpool.py script)
> 
> These hosts represent the microservices and databases the system interacts with. There is no evidence of communication with external systems outside these hosts.

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> This report shows no external hosts in the system's dependency graph. All dependencies are internal services or databases within the system. (Source: GRAPH FACTS, query externals())

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> This report shows no external hosts in the system's dependency graph. All dependencies are internal services or databases within the system. (Source: GRAPH FACTS, query externals())

### 部署順序應該怎麼排？

- gold (deploy-order): [accounts-db, userservice, contacts, loadgenerator, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, accountsdb, ledgerdb, postgresql]
- plan: router deploy-order 0.76 (next undeployed 0.53) → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.75, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態依賴關係，建議的部署順序如下：
> 
> 1. **accounts-db**（資料庫）  
>    - 因為 userservice 和 contacts 服務都依賴 accounts-db。
> 
> 2. **ledger-db**（資料庫）  
>    - 因為 ledgerwriter、balancereader 和 transactionhistory 服務都依賴 ledger-db。
> 
> 3. **userservice**  
>    - 依賴 accounts-db。
> 
> 4. **contacts**  
>    - 依賴 accounts-db。
> 
> 5. **ledgerwriter**  
>    - 依賴 ledger-db。
> 
> 6. **balancereader**  
>    - 依賴 ledger-db。
> 
> 7. **transactionhistory**  
>    - 依賴 ledger-db。
> 
> 8. **frontend**  
>    - 依賴 userservice、contacts、balancereader、transactionhistory、ledgerwriter。
> 
> 9. **loadgenerator**  
>    - 依賴 frontend。
> 
> 此順序確保所有資料庫先行部署，接著部署依賴資料庫的服務，再部署依賴這些服務的前端與負載產生器。

**rag** — P 1.00, R 0.75, off-graph names 8 (not in the report either: 0)

> 根據提供的 Kubernetes 配置與服務依賴關係，建議的部署順序如下：
> 
> 1. **accounts-db**  
>    - 因為多個服務（userservice、contacts、populate-accounts-db）依賴 accounts-db-config 和 environment-config。  
>    - 先部署資料庫服務，確保資料庫可用。
> 
> 2. **ledger-db**  
>    - 其他服務如 ledgerwriter、transactionhistory、balancereader 依賴 ledger-db-config 和 environment-config。  
>    - 也需要先部署。
> 
> 3. **populate-accounts-db** 和 **populate-ledger-db**  
>    - 這些是初始化資料庫的工作負載，需在資料庫服務部署後執行以初始化資料。
> 
> 4. **userservice** 和 **contacts**  
>    - 這兩個服務依賴 accounts-db-config 和 environment-config，且是應用層服務。
> 
> 5. **ledgerwriter**、**transactionhistory**、**balancereader**  
>    - 這些服務依賴 ledger-db-config 和 environment-config，屬於帳本相關服務。
> 
> 6. **frontend**  
>    - 依賴多個 ConfigMap（demo-data-config、oauth-config、environment-config、service-api-config），且是前端入口。
> 
> 7. **loadgenerator**  
>    - 依賴 frontend 主機，通常用於負載測試，應在前端服務可用後部署。
> 
> 總結部署順序：  
> accounts-db → ledger-db → populate-accounts-db & populate-ledger-db → userservice & contacts → ledgerwriter & transactionhistory & balancereader → frontend → loadgenerator
> 
> 此順序確保資料庫先行部署並初始化，應用服務依賴的資料庫可用，最後部署前端與負載產生器。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 部署順序依照相依深度（深層 tier 先部署）如下：
> 
> - 第1步（tier 4）：accounts-db、ledger-db、accountsdb、ledgerdb、postgresql（資料庫層）
> - 第2步（tier 3）：balancereader
> - 第3步（tier 2）：userservice、contacts、ledgerwriter、transactionhistory
> - 第4步（tier 1）：frontend
> - 第5步（tier 0）：loadgenerator
> 
> 這樣的順序確保每個服務啟動時，其所依賴的服務已經在運行中。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 部署順序依照相依深度（深層 tier 先部署）如下：
> 
> - 第1步（tier 4）：accounts-db、ledger-db、accountsdb、ledgerdb、postgresql（資料庫層）
> - 第2步（tier 3）：balancereader
> - 第3步（tier 2）：userservice、contacts、ledgerwriter、transactionhistory
> - 第4步（tier 1）：frontend
> - 第5步（tier 0）：loadgenerator
> 
> 這樣的順序確保每個服務啟動時，其所依賴的服務已經在運行中。

### transactionhistory 和 ledger-db 之間有沒有關係？

- gold (path): [transactionhistory, ledger-db]
- plan: router path 0.74 (next subgraph 0.58) → [path(transactionhistory, ledger-db)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據依賴分析報告，transactionhistory 與 ledger-db 之間存在關係：
> 
> - transactionhistory 是一個應用服務，負責檢索過去的金融交易。
> - ledger-db 是一個資料庫，存儲所有金融交易記錄。
> - transactionhistory 直接呼叫 ledger-db（依賴類型為資料庫，通訊協定為 TCP）。
> - 此依賴在文件和程式碼中都有中度信心的證據支持，但沒有運行時觀察到的證據。
> 
> 因此，可以確定 transactionhistory 與 ledger-db 之間有資料庫依賴關係。

**rag** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 0)

> 根據報告內容，transactionhistory 和 ledger-db 之間確實存在關係：
> 
> - transactionhistory 依賴 ledger-db 作為資料庫，這是一種直接呼叫（direct_call）的資料庫依賴，使用 TCP 協議。
> - 這個依賴在文件和程式碼中都有記錄，信心度為中到高，但在運行時尚未觀察到實際流量。
> - transactionhistory 的配置中包含了對 ledger-db 的設定（例如使用了 ledger-db-config ConfigMap）。
> - ledger-db 是用來儲存所有金融交易紀錄的資料庫。
> 
> 總結：transactionhistory 服務會透過資料庫連接使用 ledger-db 來取得過去的金融交易資料，兩者之間存在明確的資料庫依賴關係。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 有的，transactionhistory 與 ledger-db 之間存在一條資料庫依賴邊(transactionhistory -> ledger-db)，
> 
> - 依賴類型：資料庫 (database)
> - 依據：程式碼與文件中皆有宣告，且有使用證據（例如 k8s 配置檔 src/ledger/transactionhistory/k8s/base/transactionhistory.yaml 與 Bank of Anthos Overview 文件中的交易流程序列圖）
> - 執行期觀察：無（此為靜態綜合分析，未觀察到執行期流量）
> - 角色：transactionhistory 服務會存取 ledger-db 來取得過去的金融交易紀錄
> 
> 此關係為高信心度的宣告依賴，但尚未有執行期連線觀察。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 有的，transactionhistory 與 ledger-db 之間存在一條資料庫依賴邊(transactionhistory -> ledger-db)，
> 
> - 依賴類型：資料庫 (database)
> - 依據：程式碼與文件中皆有宣告，且有使用證據（例如 k8s 配置檔 src/ledger/transactionhistory/k8s/base/transactionhistory.yaml 與 Bank of Anthos Overview 文件中的交易流程序列圖）
> - 執行期觀察：無（此為靜態綜合分析，未觀察到執行期流量）
> - 角色：transactionhistory 服務會存取 ledger-db 來取得過去的金融交易紀錄
> 
> 此關係為高信心度的宣告依賴，但尚未有執行期連線觀察。


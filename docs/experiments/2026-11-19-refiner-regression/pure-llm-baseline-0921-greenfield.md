# Pure LLM vs the grounded pipeline

- archive: `docs/experiments/archives/824657585331372043-1788872505120.json` (GoogleCloudPlatform/bank-of-anthos, greenfield)
- model: `gpt-4.1-mini`, temperature 0; 10 questions × 4 arms
- routing: T/M/H 0.51/0.10/0.80; question-refiner=true, band 0.06/0.02
- `depweaver-before` is the pipeline as it was until 2026-11-12 (router, else planner); `depweaver` adds the question refiner. When both run the same queries the answer is the same call, asked once.
- gold answers: the graph query engine's own result for the labelled query
- report given to arm 1: 16275 of 16275 characters

Precision, recall and F1 are over the 7 questions whose graph answer names at least one node. The 3 whose graph answer is "nothing" are **not** scored automatically — counting names cannot tell a useful "they are unrelated, X and Y are the ones that use it" from a list of everything — they are read by hand in the detail below; the last column is how many services each arm named there beyond the ones the question itself spells.

| arm | precision | recall | F1 | off-graph names / question | of those, not in the report | names beyond the question, "nothing" questions |
|---|---|---|---|---|---|---|
| report-only | 0.770 | 0.698 | 0.730 | 0.30 | 0.00 | 0, 0, 0 |
| rag | 0.971 | 0.908 | 0.933 | 0.10 | 0.00 | 9, 9, 2 |
| depweaver-before | 1.000 | 1.000 | 1.000 | 0.20 | 0.10 | 0, 0, 0 |
| depweaver | 1.000 | 1.000 | 1.000 | 0.20 | 0.10 | 0, 0, 0 |

- chat calls: 35 (128229 prompt + 3982 completion tokens)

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
> 這些呼叫都是透過 HTTP 協議進行，但具體的 HTTP 方法和端點路徑未被文件明確記載。

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告，frontend 會呼叫以下服務：
> 
> - userservice
> - contacts
> - ledgerwriter
> - balancereader
> - transactionhistory
> 
> 這些呼叫都是透過 HTTP 協議進行的，且在設定中有對應的環境變數指向這些服務的主機名稱，例如 USERSERVICE_API_ADDR 指向 userservice，CONTACTS_API_ADDR 指向 contacts，TRANSACTIONS_API_ADDR 指向 ledgerwriter，BALANCES_API_ADDR 指向 balancereader，HISTORY_API_ADDR 指向 transactionhistory。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的靜態分析（無執行期流量觀察），frontend 服務會呼叫以下五個服務（同步 HTTP 呼叫）：
> 
> - ledgerwriter
> - userservice
> - balancereader
> - transactionhistory
> - contacts
> 
> 這些呼叫皆由程式碼與文件共同宣告，但尚未在執行期被觀察到（綠地模式，無流量覆蓋）。參考來源為 src/frontend/frontend.py 程式碼行。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的靜態分析（無執行期流量觀察），frontend 服務會呼叫以下五個服務（同步 HTTP 呼叫）：
> 
> - ledgerwriter
> - userservice
> - balancereader
> - transactionhistory
> - contacts
> 
> 這些呼叫皆由程式碼與文件共同宣告，但尚未在執行期被觀察到（綠地模式，無流量覆蓋）。參考來源為 src/frontend/frontend.py 程式碼行。

### Which services call ledgerwriter?

- gold (dependents-of): [ledgerwriter, frontend]
- plan: router dependents-of 0.90 (next dependencies-of 0.85) → [dependents-of(ledgerwriter)]
- plan before the refiner: the same queries

**report-only** — P 0.50, R 0.50, off-graph names 0 (not in the report either: 0)

> According to the dependency analysis report, there is no documented or configured service that calls the ledgerwriter service. The report lists synchronous dependency candidates involving ledgerwriter only as a caller to the ledger-db database, but no service-to-service calls to ledgerwriter are documented or observed.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service calls the ledgerwriter service. This is a direct application call over HTTP, documented with high confidence but without runtime observed evidence.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter.
> 
> - Edge: frontend -> ledgerwriter
> - Type: synchronous HTTP call
> - Confidence: documented in code and docs
> - Runtime observed: no (no traffic observed)
> - Evidence: code at src/frontend/frontend.py:663 and Bank of Anthos Overview wiki page
> 
> No other services call ledgerwriter according to this report.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter.
> 
> - Edge: frontend -> ledgerwriter
> - Type: synchronous HTTP call
> - Confidence: documented in code and docs
> - Runtime observed: no (no traffic observed)
> - Evidence: code at src/frontend/frontend.py:663 and Bank of Anthos Overview wiki page
> 
> No other services call ledgerwriter according to this report.

### 如果 accounts-db 掛掉，哪些服務會受影響？

- gold (impact-of): [accounts-db, userservice, contacts, frontend]
- plan: router after rewrite "如果 accounts-db 掛了會影響誰？" impact-of 1.00 (next dependents-of 0.59) → [impact-of(accounts-db)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.75, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態依賴分析，如果 accounts-db 掛掉，會受影響的服務有：
> 
> - userservice：依賴 accounts-db 來管理用戶帳戶和認證。
> - contacts：依賴 accounts-db 來存取用戶聯絡資訊。
> 
> 這兩個服務都需要連接 accounts-db 資料庫，因此 accounts-db 掛掉會導致它們無法正常存取所需的資料，進而影響其功能。

**rag** — P 1.00, R 0.75, off-graph names 0 (not in the report either: 0)

> 根據報告資料，accounts-db 是用來儲存使用者帳戶資訊和聯絡資料的資料庫。以下服務有依賴 accounts-db：
> 
> - userservice：管理使用者帳戶和認證，並簽發 JWT。
> - contacts：管理聯絡人資訊。
> 
> 這兩個服務都宣告有直接連接 accounts-db 的資料庫依賴，且在文件中有明確記載，但目前沒有觀察到實際運行時的連線流量。
> 
> 因此，如果 accounts-db 掛掉，userservice 和 contacts 這兩個服務將會受到影響，因為它們需要存取 accounts-db 來取得使用者帳戶和聯絡人資料。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，若 accounts-db 掛掉，會影響以下服務：
> 
> - userservice（直接依賴 accounts-db）
> - contacts（直接依賴 accounts-db）
> - frontend（間接依賴 accounts-db，透過 userservice 和 contacts）
> 
> 這些服務會因為 accounts-db 無法使用而受到影響。此資訊來自依賴圖譜的傳遞影響分析。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，若 accounts-db 掛掉，會影響以下服務：
> 
> - userservice（直接依賴 accounts-db）
> - contacts（直接依賴 accounts-db）
> - frontend（間接依賴 accounts-db，透過 userservice 和 contacts）
> 
> 這些服務會因為 accounts-db 無法使用而受到影響。此資訊來自依賴圖譜的傳遞影響分析。

### What has to be running before frontend can serve a request?

- gold (startup-needs): [accounts-db, userservice, contacts, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, postgresql]
- plan: router startup-needs 0.81 (next dependents-of 0.56) → [startup-needs(frontend)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.89, off-graph names 0 (not in the report either: 0)

> Before the frontend can serve a request, the following backend services and databases should be running, as the frontend depends on them to fulfill user requests:
> 
> 1. userservice — manages user accounts and authentication.
> 2. contacts — stores and retrieves user contact information.
> 3. balancereader — provides current account balance information.
> 4. transactionhistory — retrieves past financial transaction records.
> 5. ledgerwriter — processes and records financial transactions.
> 
> Additionally, the following databases must be available because these services depend on them:
> 
> - accounts-db — used by userservice and contacts.
> - ledger-db — used by ledgerwriter and balancereader.
> 
> Thus, for the frontend to serve requests properly, the userservice, contacts, balancereader, transactionhistory, ledgerwriter services, and the accounts-db and ledger-db databases need to be running.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following backend services it depends on should be running and reachable, as the frontend routes user requests to them:
> 
> - userservice
> - contacts
> - ledgerwriter
> - balancereader
> - transactionhistory
> 
> Additionally, the frontend relies on configured environment variables pointing to these services' addresses (e.g., USERSERVICE_API_ADDR, CONTACTS_API_ADDR, etc.), so those services must be deployed and accessible.
> 
> Also, the databases used by these backend services (accounts-db, ledger-db, postgresql) should be running to ensure the backend services function properly, although the frontend itself does not directly connect to databases.
> 
> In summary, the backend services userservice, contacts, ledgerwriter, balancereader, and transactionhistory must be running and reachable before frontend can serve requests effectively.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running and reachable, according to the dependency graph and startup order:
> 
> - Tier 3 (deepest, start first):
>   - accounts-db (database)
>   - ledger-db (database)
>   - postgresql (database)
> 
> - Tier 2:
>   - balancereader (service)
> 
> - Tier 1:
>   - userservice (service)
>   - contacts (service)
>   - ledgerwriter (service)
>   - transactionhistory (service)
> 
> These are all transitively needed by frontend (tier 0) to function fully. The implied startup order is from deepest tier to frontend, ensuring all dependencies are available before frontend starts serving requests. This is based on static code and documentation analysis (no runtime observed calls).

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running and reachable, according to the dependency graph and startup order:
> 
> - Tier 3 (deepest, start first):
>   - accounts-db (database)
>   - ledger-db (database)
>   - postgresql (database)
> 
> - Tier 2:
>   - balancereader (service)
> 
> - Tier 1:
>   - userservice (service)
>   - contacts (service)
>   - ledgerwriter (service)
>   - transactionhistory (service)
> 
> These are all transitively needed by frontend (tier 0) to function fully. The implied startup order is from deepest tier to frontend, ensuring all dependencies are available before frontend starts serving requests. This is based on static code and documentation analysis (no runtime observed calls).

### 哪些服務會直接存取資料庫？

- gold (db-users): [accounts-db, userservice, contacts, ledgerwriter, balancereader, ledger-db, postgresql]
- plan: router db-users 0.86 (next dependencies-of 0.56) → [db-users()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.86, off-graph names 0 (not in the report either: 0)

> 根據分析報告，以下服務會直接存取資料庫：
> 
> 1. userservice 直接存取 accounts-db 資料庫。
> 2. contacts 直接存取 accounts-db 資料庫。
> 3. ledgerwriter 直接存取 ledger-db 資料庫。
> 4. balancereader 直接存取 ledger-db 資料庫。
> 
> 這些關係均為文件中有記載且配置的同步依賴，但無運行時證據。

**rag** — P 1.00, R 0.71, off-graph names 0 (not in the report either: 0)

> 根據報告內容，以下服務會直接存取資料庫：
> 
> 1. userservice 直接存取 accounts-db 資料庫，用於儲存和檢索使用者資料。
> 2. contacts 直接存取 accounts-db 資料庫。
> 3. ledgerwriter 直接存取 ledger-db 資料庫。
> 
> 這些關係均為直接呼叫（direct_call），依據文件和程式碼證據確認，但目前沒有觀察到執行時的連線流量。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴關係圖與文件宣告，以下服務會直接存取資料庫（database）：
> 
> - userservice：存取 accounts-db 與 postgresql
> - contacts：存取 accounts-db
> - ledgerwriter：存取 ledger-db 與 postgresql
> - balancereader：存取 ledger-db
> 
> 這些資料庫存取關係均為文件中宣告，尚未有執行期流量觀察到連線。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴關係圖與文件宣告，以下服務會直接存取資料庫（database）：
> 
> - userservice：存取 accounts-db 與 postgresql
> - contacts：存取 accounts-db
> - ledgerwriter：存取 ledger-db 與 postgresql
> - balancereader：存取 ledger-db
> 
> 這些資料庫存取關係均為文件中宣告，尚未有執行期流量觀察到連線。

### Which dependencies were never confirmed by runtime traffic?

- gold (unobserved-edges): [accounts-db, userservice, contacts, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, postgresql]
- plan: router uncovered 0.82 (next uncovered 0.54) → [uncovered(), unobserved-edges()]
- plan before the refiner: the same queries

**report-only** — P 0.00, R 0.00, off-graph names 1 (not in the report either: 0)

> No dependencies were confirmed by runtime traffic. The report states that no runtime-observed synchronous invocations or database connections were collected because no cluster or namespace was queried (greenfield analysis). Therefore, all documented dependencies remain unconfirmed by runtime traffic.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The following dependencies were never confirmed by runtime traffic (0 observed runtime edges):
> 
> Service-to-service (business) edges not observed at runtime:
> - ledgerwriter -> balancereader
> - frontend -> ledgerwriter
> - frontend -> userservice
> - frontend -> balancereader
> - frontend -> transactionhistory
> - frontend -> contacts
> 
> Datastore (database) edges not observed at runtime:
> - userservice -> accounts-db
> - contacts -> accounts-db
> - ledgerwriter -> ledger-db
> - balancereader -> ledger-db
> - userservice -> postgresql
> - ledgerwriter -> postgresql
> 
> In summary, no runtime traffic was observed for any of these declared dependencies; all are documented and configured but runtime invocation is unknown or not observed.

**depweaver-before** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 0)

> All dependencies in this report were never confirmed by runtime traffic because this is a greenfield (static) run with no runtime or cluster evidence collected. Specifically, these 12 edges are declared in code/docs but not observed at runtime:
> 
> - ledgerwriter -> balancereader (sync-http)
> - frontend -> ledgerwriter (sync-http)
> - frontend -> userservice (sync-http)
> - frontend -> balancereader (sync-http)
> - frontend -> transactionhistory (sync-http)
> - frontend -> contacts (sync-http)
> - userservice -> accounts-db (database)
> - contacts -> accounts-db (database)
> - ledgerwriter -> ledger-db (database)
> - balancereader -> ledger-db (database)
> - userservice -> postgresql (database)
> - ledgerwriter -> postgresql (database)
> 
> No runtime-observed edges exist in this analysis. All runtime invocation statuses are unknown due to the lack of runtime traffic data. (Source: Graph facts, Runtime coverage, Report sections on uncovered edges and confidence summary)

**depweaver** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 0)

> All dependencies in this report were never confirmed by runtime traffic because this is a greenfield (static) run with no runtime or cluster evidence collected. Specifically, these 12 edges are declared in code/docs but not observed at runtime:
> 
> - ledgerwriter -> balancereader (sync-http)
> - frontend -> ledgerwriter (sync-http)
> - frontend -> userservice (sync-http)
> - frontend -> balancereader (sync-http)
> - frontend -> transactionhistory (sync-http)
> - frontend -> contacts (sync-http)
> - userservice -> accounts-db (database)
> - contacts -> accounts-db (database)
> - ledgerwriter -> ledger-db (database)
> - balancereader -> ledger-db (database)
> - userservice -> postgresql (database)
> - ledgerwriter -> postgresql (database)
> 
> No runtime-observed edges exist in this analysis. All runtime invocation statuses are unknown due to the lack of runtime traffic data. (Source: Graph facts, Runtime coverage, Report sections on uncovered edges and confidence summary)

### 圖上有哪些節點其實沒有部署起來？

- gold (undeployed): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router undeployed 0.62 (next deploy-order 0.51), second opinion AGREE → [undeployed()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告內容，本次分析是綠地（greenfield）靜態分析，沒有查詢任何 Kubernetes 叢集或命名空間，因此無法得知任何服務是否實際部署或運行。
> 
> 報告中明確指出：
> - 「Observed in current namespace: No (no cluster queried)」對所有服務皆適用。
> - 「Deployment status unknown」或「Runtime observed: Unknown」多次出現。
> - 沒有任何運行時觀察到的服務調用或連線。
> 
> 因此，無法判定哪些節點（服務）沒有部署起來，只能說所有節點的部署狀態均未知。若要確認部署狀態，需在實際叢集環境中執行分析。

**rag** — the graph answers "nothing" here — judge by reading: this answer names 9 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告內容，這是一個綠地（greenfield）靜態分析，沒有實際查詢 Kubernetes 叢集，也沒有取得任何運行時流量或連線的證據。因此，無法確定哪些節點（服務）實際有部署起來。
> 
> 不過，從運行時覆蓋率（runtime coverage）部分可知，Istio 沒有觀察到任何服務間的呼叫（0/6 business edges），也沒有觀察到任何資料庫連線（0/6 datastore edges）。這表示目前沒有任何服務被實際呼叫或連線，可能是因為系統尚未部署或尚未啟動流量。
> 
> 總結：
> 
> - 所有列出的服務節點（如 frontend、ledgerwriter、balancereader、userservice、contacts、transactionhistory、accounts-db、ledger-db、postgresql 等）在靜態分析中都有文件和配置證據，但沒有運行時證據顯示它們已經部署並運行。
> - 因此，無法直接判定哪些節點「沒有部署起來」，只能說目前沒有運行時證據顯示它們已經啟動。
> 
> 若要確認哪些節點實際部署，建議部署系統並重新執行分析以收集運行時資料。

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 本報告是在 greenfield 模式下執行的，沒有查詢任何 Kubernetes 叢集，因此所有節點的部署狀態都是未知的，無法判斷哪些節點沒有部署起來。
> 
> 依據 1. GRAPH FACTS 的 undeployed() 查詢結果：
> - 所有節點的部署狀態均為未知（greenfield 靜態分析，無叢集資料）
> 
> 所以，報告中沒有任何節點被確認為未部署。若要得知部署狀態，需要在有叢集的環境下重新執行分析。

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 本報告是在 greenfield 模式下執行的，沒有查詢任何 Kubernetes 叢集，因此所有節點的部署狀態都是未知的，無法判斷哪些節點沒有部署起來。
> 
> 依據 1. GRAPH FACTS 的 undeployed() 查詢結果：
> - 所有節點的部署狀態均為未知（greenfield 靜態分析，無叢集資料）
> 
> 所以，報告中沒有任何節點被確認為未部署。若要得知部署狀態，需要在有叢集的環境下重新執行分析。

### List every external host this system talks to.

- gold (externals): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router externals 0.66 (next dependencies-of 0.34) → [externals()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> The analysis report does not document or observe any external hosts that this system talks to. All dependencies and communications described are internal to the microservices and databases within the system. There is no evidence of external host communication in the provided report.

**rag** — the graph answers "nothing" here — judge by reading: this answer names 9 service(s) the question did not, off-graph names 1 (not in the report either: 0)

> The system does not talk to any external hosts. All service-to-service dependencies are internal and resolved to internal Kubernetes service hosts such as contacts, userservice, frontend, ledgerwriter, balancereader, transactionhistory, accounts-db, ledger-db, ledgermonolith-service, and kopf.
> 
> No unresolved or external hosts appear in the code or configuration. The analysis confirms no unknown edges or external hosts are present.
> 
> Summary: No external hosts are contacted by this system according to the available static evidence.

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 1 (not in the report either: 1)

> This report shows no external hosts in the system's dependency graph.
> 
> - The query for externals() returned no external hosts.
> - All dependencies are internal services or databases within the repository.
> - No external cloud services or third-party hosts are directly called by the services in this analysis.
> 
> If you want to find external hosts, you would need runtime observations or additional configuration evidence beyond this greenfield static analysis.

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 1 (not in the report either: 1)

> This report shows no external hosts in the system's dependency graph.
> 
> - The query for externals() returned no external hosts.
> - All dependencies are internal services or databases within the repository.
> - No external cloud services or third-party hosts are directly called by the services in this analysis.
> 
> If you want to find external hosts, you would need runtime observations or additional configuration evidence beyond this greenfield static analysis.

### 部署順序應該怎麼排？

- gold (deploy-order): [accounts-db, userservice, contacts, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, postgresql]
- plan: router deploy-order 0.76 (next undeployed 0.53) → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 0.89, R 0.89, off-graph names 2 (not in the report either: 0)

> 根據報告中的靜態依賴關係與組件角色，建議的部署順序如下：
> 
> 1. **資料庫層**  
>    - `accounts-db`（存放使用者帳戶與聯絡人資料）  
>    - `ledger-db`（存放所有交易紀錄）
> 
> 2. **後端服務層**  
>    - `userservice`（管理使用者帳號與認證，依賴 `accounts-db`）  
>    - `contacts`（管理使用者聯絡人，依賴 `accounts-db`）  
>    - `ledgerwriter`（處理交易並寫入 `ledger-db`）  
>    - `balancereader`（讀取帳戶餘額，依賴 `ledger-db`）  
>    - `transactionhistory`（查詢交易歷史）
> 
> 3. **前端服務**  
>    - `frontend`（作為使用者入口，依賴多個後端服務）
> 
> 4. **輔助與測試組件**  
>    - `cloud-sql-proxy`（提供安全連接至 Cloud SQL，視需求部署）  
>    - `loadgenerator`（模擬使用者流量，用於測試）  
>    - `blackbox-exporter`（監控指標匯出）
> 
> 此順序確保資料庫先行啟動，後端服務能正常連接資料庫，最後前端服務與輔助組件部署。

**rag** — P 0.80, R 0.89, off-graph names 0 (not in the report either: 0)

> 根據系統中服務的依賴關係與資料庫連結，建議的部署順序如下：
> 
> 1. 資料庫服務：
>    - accounts-db（帳戶資料庫）
>    - ledger-db（帳本資料庫）
> 
> 2. 基礎服務：
>    - userservice（使用者服務）
>    - contacts（聯絡人服務）
> 
> 3. 帳本相關服務：
>    - balancereader（餘額讀取服務，依賴 ledger-db）
>    - ledgerwriter（帳本寫入服務）
>    - transactionhistory（交易歷史服務）
> 
> 4. monolith 服務：
>    - ledgermonolith（帳本單體服務，依賴多個帳本相關服務與使用者服務）
> 
> 5. 前端與負載產生：
>    - frontend（前端服務）
>    - loadgenerator（負載產生器）
> 
> 此順序確保資料庫先行啟動，基礎服務與帳本服務依序部署，最後部署前端與負載產生器，避免服務啟動時找不到依賴的服務或資料庫。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 部署順序（由深層 tier 開始，確保每個服務啟動時其依賴已就緒）如下：
> 
> - 第1步（tier 3）：accounts-db、ledger-db、postgresql（資料庫層）
> - 第2步（tier 2）：balancereader
> - 第3步（tier 1）：userservice、contacts、ledgerwriter、transactionhistory
> - 第4步（tier 0）：frontend
> 
> 這是根據服務間的呼叫深度計算出的硬依賴順序，確保每個服務啟動時其依賴服務已經運行。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 部署順序（由深層 tier 開始，確保每個服務啟動時其依賴已就緒）如下：
> 
> - 第1步（tier 3）：accounts-db、ledger-db、postgresql（資料庫層）
> - 第2步（tier 2）：balancereader
> - 第3步（tier 1）：userservice、contacts、ledgerwriter、transactionhistory
> - 第4步（tier 0）：frontend
> 
> 這是根據服務間的呼叫深度計算出的硬依賴順序，確保每個服務啟動時其依賴服務已經運行。

### transactionhistory 和 ledger-db 之間有沒有關係？

- gold (path): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router path 0.74 (next subgraph 0.58) → [path(transactionhistory, ledger-db)]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據依賴分析報告，transactionhistory（交易歷史服務）和 ledger-db（分類帳資料庫）之間沒有直接記錄的同步呼叫或資料庫依賴關係。報告中並未提及 transactionhistory 直接連接或依賴 ledger-db。
> 
> 因此，根據目前的靜態文件和配置證據，transactionhistory 和 ledger-db 之間沒有明確的關係。

**rag** — the graph answers "nothing" here — judge by reading: this answer names 2 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告資料，transactionhistory 服務的角色是「檢索帳戶的過去金融交易記錄」，且在文件中有提及其配置和存在（高信心），但沒有在目前命名空間中觀察到其運行時證據。
> 
> 關於 transactionhistory 與 ledger-db 的關係，報告中並未直接指出 transactionhistory 依賴 ledger-db。ledger-db 是一個用於存儲所有金融交易記錄的資料庫，ledgerwriter 和 balancereader 兩個服務都被文件和代碼證據確認直接調用 ledger-db，但沒有類似證據顯示 transactionhistory 直接調用 ledger-db。
> 
> 因此，根據現有資料，transactionhistory 與 ledger-db 之間沒有明確的直接關係或依賴。

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實：
> 
> - transactionhistory 與 ledger-db 之間沒有直接的邊，也沒有任何方向的有向路徑。
> 
> 也就是說，transactionhistory 與 ledger-db 之間在此依賴圖中沒有關係。
> 
> 此結論基於靜態分析（code/docs），且無執行期觀察到的連線或呼叫。

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實：
> 
> - transactionhistory 與 ledger-db 之間沒有直接的邊，也沒有任何方向的有向路徑。
> 
> 也就是說，transactionhistory 與 ledger-db 之間在此依賴圖中沒有關係。
> 
> 此結論基於靜態分析（code/docs），且無執行期觀察到的連線或呼叫。


# Pure LLM vs the grounded pipeline

- archive: `docs/experiments/archives/824657585331372043-1790046661712.json` (GoogleCloudPlatform/bank-of-anthos, greenfield)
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
| depweaver-before | 1.000 | 0.963 | 0.978 | 0.00 | 0.00 | 0, 0 |
| depweaver | 1.000 | 0.963 | 0.978 | 0.00 | 0.00 | 0, 0 |

- chat calls: 35 (153246 prompt + 4352 completion tokens)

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
> 這些呼叫都是透過 HTTP 協議進行，但具體的 HTTP 方法和端點路徑未明確記錄。

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告資料，frontend 會呼叫以下服務：
> 
> - userservice
> - contacts
> - balancereader
> - ledgerwriter
> - transactionhistory
> 
> 這些呼叫都是透過 HTTP 協議進行的直接應用程式呼叫，雖然具體的 HTTP 方法和端點路徑未明確記錄，但在 Bank of Anthos Overview 的交易流程序列圖中有文件記載，且在配置中有相關的服務地址環境變數（如 USERSERVICE_API_ADDR、CONTACTS_API_ADDR 等）供 frontend 使用。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態分析（code+doc），frontend 會呼叫以下服務（同步 HTTP 呼叫）：
> 
> - ledgerwriter
> - userservice
> - balancereader
> - transactionhistory
> - contacts
> 
> 這些呼叫都是在程式碼和文件中有宣告，但在本次綠地模式（greenfield）執行中沒有觀察到實際執行期流量。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態分析（code+doc），frontend 會呼叫以下服務（同步 HTTP 呼叫）：
> 
> - ledgerwriter
> - userservice
> - balancereader
> - transactionhistory
> - contacts
> 
> 這些呼叫都是在程式碼和文件中有宣告，但在本次綠地模式（greenfield）執行中沒有觀察到實際執行期流量。

### Which services call ledgerwriter?

- gold (dependents-of): [ledgerwriter, frontend]
- plan: router dependents-of 0.90 (next dependencies-of 0.85) → [dependents-of(ledgerwriter)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the dependency analysis report, there is no documented or observed service that calls the ledgerwriter service. The report lists ledgerwriter as an application service but does not show any synchronous or asynchronous calls to it from other services. The only documented calls from frontend include calls to ledgerwriter, but no other services call ledgerwriter.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the report passages, the service that calls ledgerwriter is:
> 
> - frontend
> 
> This is a direct HTTP application call from frontend to ledgerwriter, documented with high confidence. No other services are documented as calling ledgerwriter.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter. This is a synchronous HTTP call declared in code and documentation but not observed at runtime in this analysis.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter. This is a synchronous HTTP call declared in code and documentation but not observed at runtime in this analysis.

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

> 如果 accounts-db 掛掉，會受影響的服務有：
> 
> - userservice：依賴 accounts-db 作為資料庫，存取使用者帳戶資訊。
> - contacts：依賴 accounts-db 作為資料庫，存取使用者聯絡資訊。
> 
> 這兩個服務都在程式碼和文件中宣告了對 accounts-db 的資料庫依賴，且在配置中注入了 accounts-db 的設定，但目前沒有觀察到運行時連線流量。accounts-db 是用來儲存使用者帳戶和相關資料的資料庫，若它不可用，userservice 和 contacts 服務將無法正常存取帳戶和聯絡資料，功能會受到影響。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 如果 accounts-db 掛掉，會受影響的服務有 4 個，依距離遠近排序如下：
> 
> - 直接受影響（深度 1）：userservice、contacts
> - 間接受影響（深度 2）：frontend
> - 間接受影響（深度 3）：loadgenerator
> 
> 這是根據依賴圖計算的結果，accounts-db 是這些服務的資料庫依賴節點。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 如果 accounts-db 掛掉，會受影響的服務有 4 個，依距離遠近排序如下：
> 
> - 直接受影響（深度 1）：userservice、contacts
> - 間接受影響（深度 2）：frontend
> - 間接受影響（深度 3）：loadgenerator
> 
> 這是根據依賴圖計算的結果，accounts-db 是這些服務的資料庫依賴節點。

### What has to be running before frontend can serve a request?

- gold (startup-needs): [accounts-db, userservice, contacts, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, accountsdb, ledgerdb, postgresql]
- plan: router startup-needs 0.81 (next dependents-of 0.56) → [startup-needs(frontend)]
- plan before the refiner: the same queries

**report-only** — P 0.89, R 0.73, off-graph names 0 (not in the report either: 0)

> Before the frontend can serve a request, the following services and dependencies need to be running based on the documented synchronous dependencies:
> 
> 1. **userservice** - for authentication and user account management.
> 2. **contacts** - to store and retrieve user contact information.
> 3. **balancereader** - to provide current account balance information.
> 4. **transactionhistory** - to retrieve past financial transactions.
> 5. **ledgerwriter** - to validate and record financial transactions.
> 
> Additionally, the **loadgenerator** service can simulate user traffic by calling the frontend, but it is not a prerequisite for frontend to serve requests.
> 
> Each of these services depends on their respective databases:
> 
> - **userservice** and **contacts** depend on **accounts-db**.
> - **ledgerwriter**, **balancereader**, and **transactionhistory** depend on **ledger-db**.
> 
> Therefore, the databases **accounts-db** and **ledger-db** must also be running to support these services.
> 
> In summary, for the frontend to serve a request properly, the following must be running:
> 
> - userservice (with accounts-db)
> - contacts (with accounts-db)
> - balancereader (with ledger-db)
> - transactionhistory (with ledger-db)
> - ledgerwriter (with ledger-db)
> 
> All these services listen on port 8080 (except databases on 5432), and the frontend listens on port 8080.

**rag** — P 0.86, R 0.55, off-graph names 1 (not in the report either: 1)

> Before the frontend service can serve a request, the following services should be running and accessible because frontend depends on them for its functionality (all dependencies are documented as direct HTTP calls):
> 
> - userservice (for user-related data)
> - balancereader (for balance querying)
> - transactionhistory (for transaction history)
> - contacts (for contact management)
> - ledgerwriter (likely for ledger updates)
> 
> Additionally, the loadgenerator is documented as calling frontend, so frontend should be ready to serve requests from it as well.
> 
> No runtime invocation evidence is observed yet, but these dependencies are documented and configured as necessary for frontend to fulfill its role as the web UI and entry point for users.
> 
> Therefore, at minimum, the backend services userservice, balancereader, transactionhistory, contacts, and ledgerwriter should be running before frontend can properly serve requests.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running and reachable, as they are transitively needed by frontend:
> 
> - Direct dependencies (depth 1):
>   - ledgerwriter
>   - userservice
>   - balancereader
>   - transactionhistory
>   - contacts
> 
> - Their dependencies (depth 2):
>   - ledger-db
>   - ledgerdb
>   - accounts-db
>   - accountsdb
> 
> - Further dependency (depth 3):
>   - postgresql
> 
> This implies the startup or deployment order should start with the databases at the deepest tier, then the intermediate services, and finally the frontend. This ensures all dependencies are available for frontend to function fully. (Source: Graph facts, startup-needs(frontend) query)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running and reachable, as they are transitively needed by frontend:
> 
> - Direct dependencies (depth 1):
>   - ledgerwriter
>   - userservice
>   - balancereader
>   - transactionhistory
>   - contacts
> 
> - Their dependencies (depth 2):
>   - ledger-db
>   - ledgerdb
>   - accounts-db
>   - accountsdb
> 
> - Further dependency (depth 3):
>   - postgresql
> 
> This implies the startup or deployment order should start with the databases at the deepest tier, then the intermediate services, and finally the frontend. This ensures all dependencies are available for frontend to function fully. (Source: Graph facts, startup-needs(frontend) query)

### 哪些服務會直接存取資料庫？

- gold (db-users): [accounts-db, userservice, contacts, ledgerwriter, transactionhistory, balancereader, ledger-db, accountsdb, ledgerdb, postgresql]
- plan: router db-users 0.86 (next dependencies-of 0.56) → [db-users()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.70, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態分析與文件記載，以下服務會直接存取資料庫：
> 
> 1. userservice 直接存取 accounts-db 資料庫。
> 2. contacts 直接存取 accounts-db 資料庫。
> 3. ledgerwriter 直接存取 ledger-db 資料庫。
> 4. balancereader 直接存取 ledger-db 資料庫。
> 5. transactionhistory 直接存取 ledger-db 資料庫。
> 
> 這些關係在文件與程式碼中都有中度至高度信心的證據支持，但沒有實際的執行時觀察資料。

**rag** — P 1.00, R 0.70, off-graph names 0 (not in the report either: 0)

> 根據報告內容，以下服務會直接存取資料庫：
> 
> 1. userservice 直接存取 accounts-db（用戶帳戶資料庫）
> 2. contacts 直接存取 accounts-db（用戶帳戶資料庫）
> 3. ledgerwriter 直接存取 ledger-db（交易紀錄資料庫）
> 4. balancereader 直接存取 ledger-db（交易紀錄資料庫）
> 5. transactionhistory 直接存取 ledger-db（交易紀錄資料庫）
> 
> 這些關係皆為直接呼叫（direct_call），使用 TCP 協議，且在文件中有明確記載，但具體的資料庫操作與端點路徑未明確說明。

**depweaver-before** — P 1.00, R 0.70, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴關係圖，以下服務會直接存取資料庫（database）：
> 
> - userservice → accounts-db
> - contacts → accounts-db
> - ledgerwriter → ledger-db
> - transactionhistory → ledger-db
> - balancereader → ledger-db
> 
> 這些關係都是以 TCP 協定直接呼叫資料庫，且有文件與程式碼宣告的高信心度，但在本次靜態分析中未觀察到執行期流量。

**depweaver** — P 1.00, R 0.70, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴關係圖，以下服務會直接存取資料庫（database）：
> 
> - userservice → accounts-db
> - contacts → accounts-db
> - ledgerwriter → ledger-db
> - transactionhistory → ledger-db
> - balancereader → ledger-db
> 
> 這些關係都是以 TCP 協定直接呼叫資料庫，且有文件與程式碼宣告的高信心度，但在本次靜態分析中未觀察到執行期流量。

### Which dependencies were never confirmed by runtime traffic?

- gold (unobserved-edges): [accounts-db, userservice, contacts, loadgenerator, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, accountsdb, ledgerdb, postgresql]
- plan: router uncovered 0.82 (next uncovered 0.54) → [uncovered(), unobserved-edges()]
- plan before the refiner: the same queries

**report-only** — P 0.00, R 0.00, off-graph names 0 (not in the report either: 0)

> None of the dependencies were confirmed by runtime traffic. The report states that no runtime invocation evidence was observed for any synchronous service-to-service calls or database connections. All dependencies are documented and configured in source code and manifests, but runtime observed statuses are Unknown due to the greenfield static analysis with no cluster queried.

**rag** — P 1.00, R 0.92, off-graph names 0 (not in the report either: 0)

> The following dependencies were declared in code or documentation but never confirmed by runtime traffic (0% runtime coverage observed):
> 
> **Service-to-service edges (business edges):**
> - ledgerwriter -> balancereader
> - frontend -> ledgerwriter
> - frontend -> userservice
> - frontend -> balancereader
> - frontend -> transactionhistory
> - frontend -> contacts
> - loadgenerator -> frontend
> 
> **Datastore edges (database connections):**
> - userservice -> accounts-db (also referenced as accountsdb)
> - contacts -> accounts-db (also referenced as accountsdb)
> - ledgerwriter -> ledger-db (also referenced as ledgerdb)
> - transactionhistory -> ledger-db (also referenced as ledgerdb)
> - balancereader -> ledger-db (also referenced as ledgerdb)
> 
> All these dependencies have medium confidence based on static evidence but no runtime invocation or connection was observed.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> All dependencies in this report were never confirmed by runtime traffic because this is a greenfield static analysis with no runtime or cluster evidence collected.
> 
> Specifically:
> - 19 edges declared in code/docs with usage evidence but not observed at runtime.
> - These include all service-to-service calls like frontend -> ledgerwriter, frontend -> userservice, ledgerwriter -> balancereader, loadgenerator -> frontend, etc.
> - All datastore edges like userservice -> accounts-db, ledgerwriter -> ledger-db, balancereader -> ledger-db, and others were also not observed at runtime.
> - Infrastructure dependencies such as ledger-db -> postgresql and contacts -> accountsdb are declared but not runtime observed.
> 
> In summary, 0 out of 19 edges have runtime confirmation; all are declared-only, unverified by traffic.
> 
> The complete list of these unobserved dependencies is attached in the file `query-results.md`.
> 
> ### Query: uncovered()
> Coverage was NOT measured: this is a greenfield (static) run with no cluster and no traffic. Every edge below is declared in code/docs and unverified; they are the targets a runtime run would try to exercise:
> - declared, unverified: ledgerwriter -> balancereader
> - declared, unverified: frontend -> ledgerwriter
> - declared, unverified: frontend -> userservice
> - declared, unverified: frontend -> balancereader
> - declared, unverified: frontend -> transactionhistory
> - declared, unverified: frontend -> contacts
> - declared, unverified: loadgenerator -> frontend
> - declared datastore edge, unverified: userservice -> accounts-db
> - declared datastore edge, unverified: contacts -> accounts-db
> - declared datastore edge, unverified: ledgerwriter -> ledger-db
> - declared datastore edge, unverified: transactionhistory -> ledger-db
> - declared datastore edge, unverified: balancereader -> ledger-db
> - declared datastore edge, unverified: userservice -> accountsdb
> - declared datastore edge, unverified: contacts -> accountsdb
> - declared datastore edge, unverified: ledgerwriter -> ledgerdb
> - declared datastore edge, unverified: balancereader -> ledgerdb
> - declared datastore edge, unverified: transactionhistory -> ledgerdb
> 
> ### Query: unobserved-edges()
> 19 edge(s):
> - ledgerwriter -> balancereader [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: src/ledger/ledgerwriter/src/main/java/anthos/samples/bankofanthos/ledgerwriter/LedgerWriterController.java:86
> - frontend -> ledgerwriter [sync-http]; confidence=documented; provenance=code+doc; runtime observed: no; provenance ref: code: src/frontend/frontend.py:663 (+1 more)
> - frontend -> userservice [sync-http]; confidence=documented; provenance=code+doc; runtime observed: no; provenance ref: code: src/frontend/frontend.py:665 (+3 more)
> - frontend -> balancereader [sync-http]; confidence=documented; provenance=code+doc; runtime observed: no; provenance ref: code: src/frontend/frontend.py:667 (+2 more)
> - frontend -> transactionhistory [sync-http]; confidence=documented; provenance=code+doc; runtime observed: no; provenance ref: code: src/frontend/frontend.py:669 (+2 more)
> - frontend -> contacts [sync-http]; confidence=documented; provenance=code+doc; runtime observed: no; provenance ref: code: src/frontend/frontend.py:673 (+2 more)
> - userservice -> accounts-db [db]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: src/accounts/userservice/k8s/base/userservice.yaml (+2 more)
> - contacts -> accounts-db [db]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: src/accounts/contacts/k8s/base/contacts.yaml (+2 more)
> - ledgerwriter -> ledger-db [db]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: src/ledger/ledgerwriter/k8s/base/ledgerwriter.yaml (+2 more)
> - transactionhistory -> ledger-db [db]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: src/ledger/transactionhistory/k8s/base/transactionhistory.yaml (+2 more)
> - balancereader -> ledger-db [db]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: src/ledger/balancereader/k8s/base/balancereader.yaml (+2 more)
> - userservice -> accountsdb [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: Bank of Anthos Overview, Transaction Flow sequence diagram
> - contacts -> accountsdb [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: Bank of Anthos Overview, Transaction Flow sequence diagram
> - ledgerwriter -> ledgerdb [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: Bank of Anthos Overview, Transaction Flow sequence diagram
> - balancereader -> ledgerdb [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: Bank of Anthos Overview, Transaction Flow sequence diagram
> - transactionhistory -> ledgerdb [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: Bank of Anthos Overview, Transaction Flow sequence diagram
> - loadgenerator -> frontend [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: kubernetes-manifests/loadgenerator.yaml
> - accounts-db -> postgresql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ["Bank of Anthos Overview documentation, section 'Accounts Database'","kubernetes-manifests/accounts-db.yaml"]
> - ledger-db -> postgresql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ["Bank of Anthos Overview documentation, section 'Ledger Database'","kubernetes-manifests/ledger-db.yaml"]
> 
> 

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> All dependencies in this report were never confirmed by runtime traffic because this is a greenfield static analysis with no runtime or cluster evidence collected.
> 
> Specifically:
> - 19 edges declared in code/docs with usage evidence but not observed at runtime.
> - These include all service-to-service calls like frontend -> ledgerwriter, frontend -> userservice, ledgerwriter -> balancereader, loadgenerator -> frontend, etc.
> - All datastore edges like userservice -> accounts-db, ledgerwriter -> ledger-db, balancereader -> ledger-db, and others were also not observed at runtime.
> - Infrastructure dependencies such as ledger-db -> postgresql and contacts -> accountsdb are declared but not runtime observed.
> 
> In summary, 0 out of 19 edges have runtime confirmation; all are declared-only, unverified by traffic.
> 
> The complete list of these unobserved dependencies is attached in the file `query-results.md`.
> 
> ### Query: uncovered()
> Coverage was NOT measured: this is a greenfield (static) run with no cluster and no traffic. Every edge below is declared in code/docs and unverified; they are the targets a runtime run would try to exercise:
> - declared, unverified: ledgerwriter -> balancereader
> - declared, unverified: frontend -> ledgerwriter
> - declared, unverified: frontend -> userservice
> - declared, unverified: frontend -> balancereader
> - declared, unverified: frontend -> transactionhistory
> - declared, unverified: frontend -> contacts
> - declared, unverified: loadgenerator -> frontend
> - declared datastore edge, unverified: userservice -> accounts-db
> - declared datastore edge, unverified: contacts -> accounts-db
> - declared datastore edge, unverified: ledgerwriter -> ledger-db
> - declared datastore edge, unverified: transactionhistory -> ledger-db
> - declared datastore edge, unverified: balancereader -> ledger-db
> - declared datastore edge, unverified: userservice -> accountsdb
> - declared datastore edge, unverified: contacts -> accountsdb
> - declared datastore edge, unverified: ledgerwriter -> ledgerdb
> - declared datastore edge, unverified: balancereader -> ledgerdb
> - declared datastore edge, unverified: transactionhistory -> ledgerdb
> 
> ### Query: unobserved-edges()
> 19 edge(s):
> - ledgerwriter -> balancereader [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: src/ledger/ledgerwriter/src/main/java/anthos/samples/bankofanthos/ledgerwriter/LedgerWriterController.java:86
> - frontend -> ledgerwriter [sync-http]; confidence=documented; provenance=code+doc; runtime observed: no; provenance ref: code: src/frontend/frontend.py:663 (+1 more)
> - frontend -> userservice [sync-http]; confidence=documented; provenance=code+doc; runtime observed: no; provenance ref: code: src/frontend/frontend.py:665 (+3 more)
> - frontend -> balancereader [sync-http]; confidence=documented; provenance=code+doc; runtime observed: no; provenance ref: code: src/frontend/frontend.py:667 (+2 more)
> - frontend -> transactionhistory [sync-http]; confidence=documented; provenance=code+doc; runtime observed: no; provenance ref: code: src/frontend/frontend.py:669 (+2 more)
> - frontend -> contacts [sync-http]; confidence=documented; provenance=code+doc; runtime observed: no; provenance ref: code: src/frontend/frontend.py:673 (+2 more)
> - userservice -> accounts-db [db]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: src/accounts/userservice/k8s/base/userservice.yaml (+2 more)
> - contacts -> accounts-db [db]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: src/accounts/contacts/k8s/base/contacts.yaml (+2 more)
> - ledgerwriter -> ledger-db [db]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: src/ledger/ledgerwriter/k8s/base/ledgerwriter.yaml (+2 more)
> - transactionhistory -> ledger-db [db]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: src/ledger/transactionhistory/k8s/base/transactionhistory.yaml (+2 more)
> - balancereader -> ledger-db [db]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: src/ledger/balancereader/k8s/base/balancereader.yaml (+2 more)
> - userservice -> accountsdb [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: Bank of Anthos Overview, Transaction Flow sequence diagram
> - contacts -> accountsdb [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: Bank of Anthos Overview, Transaction Flow sequence diagram
> - ledgerwriter -> ledgerdb [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: Bank of Anthos Overview, Transaction Flow sequence diagram
> - balancereader -> ledgerdb [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: Bank of Anthos Overview, Transaction Flow sequence diagram
> - transactionhistory -> ledgerdb [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: Bank of Anthos Overview, Transaction Flow sequence diagram
> - loadgenerator -> frontend [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: kubernetes-manifests/loadgenerator.yaml
> - accounts-db -> postgresql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ["Bank of Anthos Overview documentation, section 'Accounts Database'","kubernetes-manifests/accounts-db.yaml"]
> - ledger-db -> postgresql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ["Bank of Anthos Overview documentation, section 'Ledger Database'","kubernetes-manifests/ledger-db.yaml"]
> 
> 

### 圖上有哪些節點其實沒有部署起來？

- gold (undeployed): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router undeployed 0.62 (next deploy-order 0.51), second opinion AGREE → [undeployed()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 9 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告內容，目前所有列出的微服務節點（frontend、userservice、contacts、ledgerwriter、balancereader、transactionhistory、loadgenerator、accounts-db、ledger-db）都沒有在目前的 Kubernetes 命名空間中被觀察到部署起來（Observed in current namespace: No）。報告明確指出這是綠地（greenfield）靜態分析，沒有查詢任何叢集，因此沒有任何服務被實際部署或運行的證據。
> 
> 總結：
> - 所有節點皆未部署起來（或至少未被觀察到部署）。
> - 這包括應用服務和資料庫服務。

**rag** — the graph answers "nothing" here — judge by reading: this answer names 9 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告內容，這是綠地（greenfield）靜態分析，沒有實際查詢 Kubernetes 叢集，因此無法直接觀察到哪些節點有在運行。
> 
> 不過，從 Istio 監控的執行時流量覆蓋率來看，所有宣告的服務間呼叫邊（7 條）都沒有流量（0/7），資料層的 TCP 連線也完全沒有觀察到（0/10）。這表示雖然服務和資料庫都已宣告並部署，但目前沒有任何流量或連線證據顯示它們已經啟動並運作。
> 
> 因此，可以推斷以下節點可能尚未真正部署起來或尚未開始運作：
> 
> - ledgerwriter
> - balancereader
> - frontend
> - userservice
> - transactionhistory
> - contacts
> - loadgenerator
> - accounts-db
> - ledger-db
> 
> 總結：所有主要服務和資料庫節點都沒有觀察到運行流量或連線，暗示它們可能尚未部署或尚未啟動。

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 本報告是在 greenfield 模式下執行的，沒有查詢任何叢集或部署狀態，因此所有節點的部署狀態都是未知的，無法判斷哪些節點沒有部署起來。
> 
> 具體來說：
> - 報告中所有 14 個節點（5 個資料庫，9 個服務）部署狀態均為未知。
> - 沒有任何節點被標示為已部署或未部署。
> 
> 若要得知節點的實際部署狀態，需要在有叢集的環境下重新執行分析並收集執行期資料。

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 本報告是在 greenfield 模式下執行的，沒有查詢任何叢集或部署狀態，因此所有節點的部署狀態都是未知的，無法判斷哪些節點沒有部署起來。
> 
> 具體來說：
> - 報告中所有 14 個節點（5 個資料庫，9 個服務）部署狀態均為未知。
> - 沒有任何節點被標示為已部署或未部署。
> 
> 若要得知節點的實際部署狀態，需要在有叢集的環境下重新執行分析並收集執行期資料。

### List every external host this system talks to.

- gold (externals): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router externals 0.66 (next dependencies-of 0.34) → [externals()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> The dependency analysis report does not document or observe any external hosts that this system talks to. All dependencies described are internal to the microservice system, including internal application services and databases. There is no evidence of communication with external hosts outside the system.

**rag** — the graph answers "nothing" here — judge by reading: this answer names 9 service(s) the question did not, off-graph names 1 (not in the report either: 0)

> Based on the provided evidence, there is no indication that this system talks to any external hosts outside its own microservices and infrastructure components. All resolved environment variables and service calls point to internal hosts within the system, such as:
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
> No external hosts or third-party services are documented or configured in the provided data.

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> This report shows no external hosts in the system's dependency graph. All dependencies are internal services or databases within the system. (Source: GRAPH FACTS, Query externals())

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> This report shows no external hosts in the system's dependency graph. All dependencies are internal services or databases within the system. (Source: GRAPH FACTS, Query externals())

### 部署順序應該怎麼排？

- gold (deploy-order): [accounts-db, userservice, contacts, loadgenerator, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, accountsdb, ledgerdb, postgresql]
- plan: router deploy-order 0.76 (next undeployed 0.53) → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.75, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態依賴關係，建議的部署順序如下：
> 
> 1. **資料庫服務先行部署**：
>    - `accounts-db`（存放使用者帳戶資料）
>    - `ledger-db`（存放金融交易紀錄）
> 
> 2. **後端應用服務部署**（依賴資料庫）：
>    - `userservice`（依賴 `accounts-db`）
>    - `contacts`（依賴 `accounts-db`）
>    - `ledgerwriter`（依賴 `ledger-db`）
>    - `balancereader`（依賴 `ledger-db`）
>    - `transactionhistory`（依賴 `ledger-db`）
> 
> 3. **前端及流量模擬服務部署**：
>    - `frontend`（依賴多個後端服務：`userservice`、`contacts`、`balancereader`、`transactionhistory`、`ledgerwriter`）
>    - `loadgenerator`（依賴 `frontend`）
> 
> 此順序確保資料庫先可用，後端服務能正常連接資料庫，最後前端及流量模擬服務才能正常呼叫後端服務。

**rag** — P 1.00, R 0.75, off-graph names 8 (not in the report either: 0)

> 根據提供的資訊，部署順序建議依照服務間的依賴關係來安排，先部署被依賴的基礎服務，再部署依賴它們的服務。以下是合理的部署順序建議：
> 
> 1. **accounts-db**（帳戶資料庫）  
>    - 其他服務如 userservice、contacts 依賴 accounts-db-config 和 environment-config。
> 
> 2. **ledger-db**（帳本資料庫）  
>    - balancereader、transactionhistory、ledgerwriter 等服務依賴 ledger-db-config 和 environment-config。
> 
> 3. **populate-accounts-db** 和 **populate-ledger-db**（初始化資料庫的作業）  
>    - 這些初始化作業依賴 accounts-db-config、ledger-db-config、demo-data-config 和 environment-config。
> 
> 4. **userservice**  
>    - 依賴 accounts-db-config 和 environment-config。
> 
> 5. **contacts**  
>    - 依賴 accounts-db-config 和 environment-config。
> 
> 6. **balancereader**  
>    - 依賴 ledger-db-config 和 environment-config。
> 
> 7. **transactionhistory**  
>    - 依賴 ledger-db-config 和 environment-config。
> 
> 8. **ledgerwriter**  
>    - 依賴 ledger-db-config、service-api-config 和 environment-config。
> 
> 9. **frontend**  
>    - 依賴 demo-data-config、oauth-config、environment-config 和 service-api-config。
> 
> 10. **loadgenerator**  
>     - 依賴 frontend 主機。
> 
> 此順序確保資料庫和初始化作業先就緒，接著是後端服務，最後是前端和負載產生器。部署時也要確保 ConfigMap 已正確建立並可供各服務使用。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 部署順序（由深層 tier 開始，確保每個服務啟動時其依賴已就緒）如下：
> 
> 1. tier 4（最底層資料庫與資料庫服務）：
>    - accounts-db
>    - ledger-db
>    - accountsdb
>    - ledgerdb
>    - postgresql
> 
> 2. tier 3：
>    - balancereader
> 
> 3. tier 2：
>    - userservice
>    - contacts
>    - ledgerwriter
>    - transactionhistory
> 
> 4. tier 1：
>    - frontend
> 
> 5. tier 0（入口服務）：
>    - loadgenerator
> 
> 這個順序是根據依賴深度計算得出，確保每個服務啟動時其所呼叫的服務已經在運行中。 (來源：GRAPH FACTS)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 部署順序（由深層 tier 開始，確保每個服務啟動時其依賴已就緒）如下：
> 
> 1. tier 4（最底層資料庫與資料庫服務）：
>    - accounts-db
>    - ledger-db
>    - accountsdb
>    - ledgerdb
>    - postgresql
> 
> 2. tier 3：
>    - balancereader
> 
> 3. tier 2：
>    - userservice
>    - contacts
>    - ledgerwriter
>    - transactionhistory
> 
> 4. tier 1：
>    - frontend
> 
> 5. tier 0（入口服務）：
>    - loadgenerator
> 
> 這個順序是根據依賴深度計算得出，確保每個服務啟動時其所呼叫的服務已經在運行中。 (來源：GRAPH FACTS)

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
> - 此依賴在文件和程式碼中都有記錄，但沒有運行時觀察到的證據。
> - 信心水平為高（靜態分析），但運行時調用狀態未知。
> 
> 總結：transactionhistory 與 ledger-db 之間有明確的靜態依賴關係，transactionhistory 會訪問 ledger-db 以取得交易歷史資料。

**rag** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 0)

> 根據報告內容，transactionhistory 和 ledger-db 之間確實存在關係：
> 
> - transactionhistory 依賴 ledger-db 作為資料庫，這是一種直接呼叫（direct_call）的資料庫依賴，使用 TCP 協議。
> - 這個依賴在文件和程式碼中都有記錄，信心等級為中到高，但在運行時尚未觀察到實際流量。
> - transactionhistory 的配置中包含了對 ledger-db 的設定（例如使用了 ledger-db-config ConfigMap）。
> - ledger-db 是用來存儲所有金融交易記錄的資料庫。
> 
> 總結：transactionhistory 服務會連接並使用 ledger-db 資料庫來取得過去的金融交易資料。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 有的，transactionhistory 與 ledger-db 之間存在一條資料庫依賴邊(transactionhistory -> ledger-db)，
> 
> - 依賴類型：資料庫 (database)
> - 依據：程式碼與文件中皆有宣告，且有使用證據（如 k8s 配置檔與系統架構文件）
> - 執行期觀察：無（此為靜態綜合分析，未觀察到執行期流量）
> - 角色：transactionhistory 服務會存取 ledger-db 來取得過去的金融交易紀錄
> - 參考：src/ledger/transactionhistory/k8s/base/transactionhistory.yaml、Bank of Anthos Overview 文件中的交易流程序列圖
> 
> 此依賴關係是高信心的宣告依賴，但尚未有執行期連線觀察紀錄。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 有的，transactionhistory 與 ledger-db 之間存在一條資料庫依賴邊(transactionhistory -> ledger-db)，
> 
> - 依賴類型：資料庫 (database)
> - 依據：程式碼與文件中皆有宣告，且有使用證據（如 k8s 配置檔與系統架構文件）
> - 執行期觀察：無（此為靜態綜合分析，未觀察到執行期流量）
> - 角色：transactionhistory 服務會存取 ledger-db 來取得過去的金融交易紀錄
> - 參考：src/ledger/transactionhistory/k8s/base/transactionhistory.yaml、Bank of Anthos Overview 文件中的交易流程序列圖
> 
> 此依賴關係是高信心的宣告依賴，但尚未有執行期連線觀察紀錄。


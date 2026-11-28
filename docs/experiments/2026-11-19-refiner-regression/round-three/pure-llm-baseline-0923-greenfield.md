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
| rag | 0.982 | 0.814 | 0.882 | 0.50 | 0.10 | 9, 9 |
| depweaver-before | 1.000 | 0.963 | 0.978 | 0.20 | 0.20 | 0, 0 |
| depweaver | 1.000 | 0.963 | 0.978 | 0.20 | 0.20 | 0, 0 |

- chat calls: 35 (153247 prompt + 4175 completion tokens)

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

> 根據報告中的靜態分析，frontend 會呼叫以下服務：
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
> 這些呼叫都是透過 HTTP 協議進行的直接呼叫（direct_call），但具體的 HTTP 方法和端點路徑未明確記錄。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態分析（code+doc），frontend 會呼叫以下服務（同步 HTTP）：
> 
> - ledgerwriter
> - userservice
> - balancereader
> - transactionhistory
> - contacts
> 
> 這些呼叫都是在程式碼中宣告並有文件說明，但在本次綠地模式（greenfield）執行中沒有觀察到實際執行期流量。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態分析（code+doc），frontend 會呼叫以下服務（同步 HTTP）：
> 
> - ledgerwriter
> - userservice
> - balancereader
> - transactionhistory
> - contacts
> 
> 這些呼叫都是在程式碼中宣告並有文件說明，但在本次綠地模式（greenfield）執行中沒有觀察到實際執行期流量。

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

> Only the service frontend calls ledgerwriter. This call is a synchronous HTTP call, documented in code and docs, but not observed at runtime (greenfield mode). The evidence references include src/frontend/frontend.py:663 and the Bank of Anthos Overview transaction flow diagram.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the service frontend calls ledgerwriter. This call is a synchronous HTTP call, documented in code and docs, but not observed at runtime (greenfield mode). The evidence references include src/frontend/frontend.py:663 and the Bank of Anthos Overview transaction flow diagram.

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
> 這兩個服務都需要連接 accounts-db 資料庫，若該資料庫不可用，這些服務的相關功能將會受到影響。

**rag** — P 1.00, R 0.60, off-graph names 0 (not in the report either: 0)

> 根據報告資料，accounts-db 是用來儲存使用者帳戶資訊及相關資料的資料庫。以下服務有依賴 accounts-db：
> 
> - userservice：依賴 accounts-db 作為資料庫，從程式碼與文件中皆有宣告，但目前未觀察到執行時連線。
> - contacts：依賴 accounts-db 作為資料庫，從程式碼與文件中皆有宣告，但目前未觀察到執行時連線。
> 
> 因此，如果 accounts-db 掛掉，userservice 和 contacts 這兩個服務會受到影響，因為它們需要存取 accounts-db 來取得或更新使用者帳戶相關資料。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，若 accounts-db 掛掉，會影響以下服務（依距離排序）：
> 
> - 直接受影響（深度1）：userservice、contacts
> - 間接受影響（深度2）：frontend
> - 更遠層級影響（深度3）：loadgenerator
> 
> 這表示這些服務在功能上依賴 accounts-db 的資料，accounts-db 無法使用會造成它們的運作受阻。此依賴是由程式碼宣告且有使用證據，但在本次分析中未觀察到執行期流量。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，若 accounts-db 掛掉，會影響以下服務（依距離排序）：
> 
> - 直接受影響（深度1）：userservice、contacts
> - 間接受影響（深度2）：frontend
> - 更遠層級影響（深度3）：loadgenerator
> 
> 這表示這些服務在功能上依賴 accounts-db 的資料，accounts-db 無法使用會造成它們的運作受阻。此依賴是由程式碼宣告且有使用證據，但在本次分析中未觀察到執行期流量。

### What has to be running before frontend can serve a request?

- gold (startup-needs): [accounts-db, userservice, contacts, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, accountsdb, ledgerdb, postgresql]
- plan: router startup-needs 0.81 (next dependents-of 0.56) → [startup-needs(frontend)]
- plan before the refiner: the same queries

**report-only** — P 0.89, R 0.73, off-graph names 0 (not in the report either: 0)

> Before the frontend can serve a request, the following services and databases need to be running, as the frontend depends on them for its operations:
> 
> - userservice (manages authentication and user account management)
> - contacts (stores and retrieves user contact information)
> - balancereader (provides current account balance information)
> - transactionhistory (retrieves past financial transactions)
> - ledgerwriter (validates and records financial transactions)
> 
> Additionally, the loadgenerator service may simulate traffic to the frontend but is not a prerequisite for serving requests.
> 
> Each of these services may depend on their respective databases:
> 
> - userservice and contacts depend on accounts-db (stores user account information)
> - ledgerwriter, balancereader, and transactionhistory depend on ledger-db (stores financial transaction records)
> 
> Therefore, for the frontend to serve requests properly, the following must be running:
> 
> - userservice
> - contacts
> - balancereader
> - transactionhistory
> - ledgerwriter
> - accounts-db
> - ledger-db
> 
> This ensures that all backend services and databases the frontend calls are available.

**rag** — P 0.86, R 0.55, off-graph names 1 (not in the report either: 1)

> Before the frontend service can serve a request, the following services should be running and accessible because frontend depends on them for its functionality (all dependencies are documented as direct HTTP calls):
> 
> - userservice (for user-related operations)
> - balancereader (for balance querying)
> - transactionhistory (for transaction history)
> - contacts (for contact management)
> - ledgerwriter (likely for ledger updates)
> 
> Additionally, the loadgenerator is documented as calling frontend, so frontend should be ready to serve requests from it.
> 
> No runtime invocation evidence is observed yet, but these dependencies are documented and expected to be deployed and reachable for frontend to function properly. Also, the frontend exposes multiple HTTP endpoints (e.g., /login, /signup, /payment), which likely rely on these backend services.
> 
> In summary, the backend services userservice, balancereader, transactionhistory, contacts, and ledgerwriter need to be running before frontend can serve requests effectively.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running and reachable, according to the dependency graph's startup needs:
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
> - The underlying database server (depth 3):
>   - postgresql
> 
> These must be started in the order from the deepest tier first (databases), then the services, and finally frontend, so that frontend can fully function. This is a static analysis (greenfield mode) with no runtime observation but is documented in code and manifests.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running and reachable, according to the dependency graph's startup needs:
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
> - The underlying database server (depth 3):
>   - postgresql
> 
> These must be started in the order from the deepest tier first (databases), then the services, and finally frontend, so that frontend can fully function. This is a static analysis (greenfield mode) with no runtime observation but is documented in code and manifests.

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
> 這些關係都是以 TCP 協定直接呼叫資料庫，且有文件與程式碼宣告支持，但在本次靜態分析中未觀察到執行期流量。

**depweaver** — P 1.00, R 0.70, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴關係圖，以下服務會直接存取資料庫（database）：
> 
> - userservice → accounts-db
> - contacts → accounts-db
> - ledgerwriter → ledger-db
> - transactionhistory → ledger-db
> - balancereader → ledger-db
> 
> 這些關係都是以 TCP 協定直接呼叫資料庫，且有文件與程式碼宣告支持，但在本次靜態分析中未觀察到執行期流量。

### Which dependencies were never confirmed by runtime traffic?

- gold (unobserved-edges): [accounts-db, userservice, contacts, loadgenerator, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, accountsdb, ledgerdb, postgresql]
- plan: router uncovered 0.82 (next uncovered 0.54) → [uncovered(), unobserved-edges()]
- plan before the refiner: the same queries

**report-only** — P 0.00, R 0.00, off-graph names 0 (not in the report either: 0)

> None of the dependencies were confirmed by runtime traffic. The report states that no runtime invocation evidence was observed for any synchronous service-to-service calls or database connections. All dependencies are documented and configured in source code and manifests, but runtime invocation confidence is unknown due to lack of runtime telemetry or network flow data.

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
> All these dependencies have medium confidence based on static evidence but no runtime invocation or connection was observed.

**depweaver-before** — P 1.00, R 1.00, off-graph names 2 (not in the report either: 2)

> This report is a greenfield static analysis with no runtime traffic observed. Therefore, all 19 dependencies (edges) in the graph were declared in code or documentation but never confirmed by runtime traffic. Examples include:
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
> - accounts-db -> postgresql (db)
> - ledger-db -> postgresql (db)
> 
> All these edges have "runtime observed: no" status. The full list of these 19 unobserved edges is attached as `query-results.md` in the thread.
> 
> In summary: No dependencies were confirmed by runtime traffic in this analysis. All are declared-only, awaiting runtime validation.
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

**depweaver** — P 1.00, R 1.00, off-graph names 2 (not in the report either: 2)

> This report is a greenfield static analysis with no runtime traffic observed. Therefore, all 19 dependencies (edges) in the graph were declared in code or documentation but never confirmed by runtime traffic. Examples include:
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
> - accounts-db -> postgresql (db)
> - ledger-db -> postgresql (db)
> 
> All these edges have "runtime observed: no" status. The full list of these 19 unobserved edges is attached as `query-results.md` in the thread.
> 
> In summary: No dependencies were confirmed by runtime traffic in this analysis. All are declared-only, awaiting runtime validation.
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

> 根據報告內容，目前所有列出的微服務節點（frontend、userservice、contacts、ledgerwriter、balancereader、transactionhistory、loadgenerator、accounts-db、ledger-db）都沒有在 Kubernetes 命名空間中被觀察到部署起來（Observed in current namespace: No）。報告明確指出這是綠地（greenfield）靜態分析，沒有查詢任何叢集，因此沒有任何服務被實際部署或運行的證據。
> 
> 總結：
> - 所有節點目前都沒有部署起來。
> - 這包括應用服務和資料庫服務。

**rag** — the graph answers "nothing" here — judge by reading: this answer names 9 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告內容，這是綠地（greenfield）靜態分析，沒有實際查詢 Kubernetes 叢集，因此無法直接觀察到哪些節點有在運行。
> 
> 不過從 Istio 監控的 runtime traffic 覆蓋率來看，所有宣告的服務間呼叫邊（7 條）都沒有流量（0/7），資料庫連線邊（10 條）也都沒有連線（0/10）。這表示雖然服務和資料庫都已宣告並有部署設定，但實際上沒有流量或連線被觀察到，可能是服務尚未啟動或尚未被使用。
> 
> 因此，可以推測以下節點可能沒有真正部署起來或尚未啟動：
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
> 總結：報告中所有主要服務和資料庫節點都沒有觀察到運行流量，暗示這些節點可能尚未部署或尚未啟動。

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 本報告是在 greenfield 模式下執行的，沒有查詢任何叢集或部署狀態，因此所有節點的部署狀態都是未知的，無法判定哪些節點沒有部署起來。
> 
> 依據 1. GRAPH FACTS：
> - 部署狀態對所有節點都是未知（undeployed() 查詢結果）。
> - 沒有任何節點被標示為已部署或未部署。
> 
> 若要知道哪些節點實際有部署，需在有叢集的環境下重新執行分析並收集執行期資料。

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 本報告是在 greenfield 模式下執行的，沒有查詢任何叢集或部署狀態，因此所有節點的部署狀態都是未知的，無法判定哪些節點沒有部署起來。
> 
> 依據 1. GRAPH FACTS：
> - 部署狀態對所有節點都是未知（undeployed() 查詢結果）。
> - 沒有任何節點被標示為已部署或未部署。
> 
> 若要知道哪些節點實際有部署，需在有叢集的環境下重新執行分析並收集執行期資料。

### List every external host this system talks to.

- gold (externals): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router externals 0.66 (next dependencies-of 0.34) → [externals()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> The analyzed system does not document or show any external hosts that it talks to. All dependencies and communications are internal between the documented microservices and databases within the system. There is no evidence of calls to external hosts outside the system in the provided dependency analysis report.

**rag** — the graph answers "nothing" here — judge by reading: this answer names 9 service(s) the question did not, off-graph names 1 (not in the report either: 0)

> The system communicates with the following external hosts (services) based on environment variable resolutions and documented service calls:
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
> These hosts represent the external services or databases that the system components interact with.

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> This report shows no external hosts in the system's dependency graph. All dependencies are internal services or databases within the system.
> 
> (Source: GRAPH FACTS, Query externals())

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> This report shows no external hosts in the system's dependency graph. All dependencies are internal services or databases within the system.
> 
> (Source: GRAPH FACTS, Query externals())

### 部署順序應該怎麼排？

- gold (deploy-order): [accounts-db, userservice, contacts, loadgenerator, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, accountsdb, ledgerdb, postgresql]
- plan: router deploy-order 0.76 (next undeployed 0.53) → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.75, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態依賴關係與基礎設施依賴，建議的部署順序如下：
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
> 此順序確保資料庫先行部署，後續服務依賴的資料庫已可用，再依序部署依賴資料庫的服務，最後部署依賴多個服務的前端與負載產生器。

**rag** — P 1.00, R 0.75, off-graph names 2 (not in the report either: 0)

> 根據提供的資訊，部署順序建議依照服務間的依賴關係來安排，先部署被依賴的基礎服務，再部署依賴它們的服務。以下是合理的部署順序建議：
> 
> 1. **資料庫服務**：
>    - accounts-db（帳戶資料庫）
>    - ledger-db（帳本資料庫）
> 
> 2. **資料庫初始化工作（populate jobs）**：
>    - populate-accounts-db
>    - populate-ledger-db
> 
> 3. **核心後端服務**：
>    - ledgerwriter（帳本寫入服務）
>    - balancereader（餘額讀取服務）
>    - transactionhistory（交易歷史服務）
>    - userservice（使用者服務）
>    - contacts（聯絡人服務）
> 
> 4. **前端服務**：
>    - frontend
> 
> 5. **負載產生器**：
>    - loadgenerator
> 
> 此順序確保資料庫先就緒並初始化，核心後端服務可正常連接資料庫，最後部署前端與負載產生器。若有其他服務或特殊需求，請依實際依賴調整。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 部署順序（由深層 tier 開始，確保每個服務啟動時其依賴已就緒）如下：
> 
> - 第1步（tier 4）：accounts-db、ledger-db、accountsdb、ledgerdb、postgresql（資料庫層）
> - 第2步（tier 3）：balancereader
> - 第3步（tier 2）：userservice、contacts、ledgerwriter、transactionhistory
> - 第4步（tier 1）：frontend
> - 第5步（tier 0）：loadgenerator
> 
> 這個順序是根據依賴深度計算的硬依賴關係，不是實際啟動時間。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 部署順序（由深層 tier 開始，確保每個服務啟動時其依賴已就緒）如下：
> 
> - 第1步（tier 4）：accounts-db、ledger-db、accountsdb、ledgerdb、postgresql（資料庫層）
> - 第2步（tier 3）：balancereader
> - 第3步（tier 2）：userservice、contacts、ledgerwriter、transactionhistory
> - 第4步（tier 1）：frontend
> - 第5步（tier 0）：loadgenerator
> 
> 這個順序是根據依賴深度計算的硬依賴關係，不是實際啟動時間。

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
> - 信心水平為高（靜態分析），中等（基礎設施依賴）。
> 
> 總結：transactionhistory 與 ledger-db 之間有明確的資料庫依賴關係。

**rag** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 0)

> 根據報告內容，transactionhistory 和 ledger-db 之間確實存在關係：
> 
> - transactionhistory 依賴 ledger-db 作為資料庫，這是一種直接呼叫（direct_call）的資料庫依賴，使用 TCP 協議。
> - 這個依賴在文件和程式碼中都有記錄，信心等級為中到高，但在運行時尚未觀察到實際流量。
> - transactionhistory 的配置中包含了對 ledger-db 的設定（例如使用了 ledger-db-config ConfigMap）。
> - ledger-db 是用來存儲所有金融交易記錄的資料庫。
> 
> 總結：transactionhistory 服務會連接並使用 ledger-db 資料庫來取得過去的金融交易資料，兩者之間存在明確的資料庫依賴關係。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 有的，transactionhistory 與 ledger-db 之間存在關係：
> 
> - transactionhistory 依賴 ledger-db，這是一個資料庫依賴（database edge）。
> - 這個依賴是由程式碼和文件中宣告的，有使用證據，但在本次分析的執行期沒有觀察到實際流量。
> - 依賴的證據來源包括 transactionhistory 的 Kubernetes 設定檔（src/ledger/transactionhistory/k8s/base/transactionhistory.yaml）和 Bank of Anthos Overview 的交易流程序列圖。
> - ledger-db 的角色是儲存所有金融交易紀錄，transactionhistory 服務則是用來檢索過去的金融交易。
> 
> 總結：transactionhistory 透過資料庫連線依賴 ledger-db，但本次分析未觀察到執行期的連線流量，屬於「宣告於程式碼/文件且有使用證據，但未執行期觀察到」的關係。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 有的，transactionhistory 與 ledger-db 之間存在關係：
> 
> - transactionhistory 依賴 ledger-db，這是一個資料庫依賴（database edge）。
> - 這個依賴是由程式碼和文件中宣告的，有使用證據，但在本次分析的執行期沒有觀察到實際流量。
> - 依賴的證據來源包括 transactionhistory 的 Kubernetes 設定檔（src/ledger/transactionhistory/k8s/base/transactionhistory.yaml）和 Bank of Anthos Overview 的交易流程序列圖。
> - ledger-db 的角色是儲存所有金融交易紀錄，transactionhistory 服務則是用來檢索過去的金融交易。
> 
> 總結：transactionhistory 透過資料庫連線依賴 ledger-db，但本次分析未觀察到執行期的連線流量，屬於「宣告於程式碼/文件且有使用證據，但未執行期觀察到」的關係。


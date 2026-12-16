# Pure LLM vs the grounded pipeline

- archive: `docs/experiments/archives/824657585331372043-1790046661712.json` (GoogleCloudPlatform/bank-of-anthos, greenfield)
- model: `gpt-4.1-mini`, temperature 0; 10 questions × 4 arms
- routing: T/M/H 0.51/0.10/0.80; question-refiner=true
- `depweaver-before` is the pipeline as it was until 2026-11-12 (router, else planner); `depweaver` adds the question refiner. When both run the same queries the answer is the same call, asked once.
- gold answers: the graph query engine's own result for the labelled query
- report given to arm 1: 21199 of 21199 characters

Precision, recall and F1 are over the 8 questions whose graph answer names at least one node. The 2 whose graph answer is "nothing" are **not** scored automatically — counting names cannot tell a useful "they are unrelated, X and Y are the ones that use it" from a list of everything — they are read by hand in the detail below; the last column is how many services each arm named there beyond the ones the question itself spells.

| arm | precision | recall | F1 | off-graph names / question | of those, not in the report | names beyond the question, "nothing" questions |
|---|---|---|---|---|---|---|
| report-only | 0.861 | 0.722 | 0.779 | 0.00 | 0.00 | 9, 0 |
| rag | 0.986 | 0.862 | 0.914 | 0.20 | 0.10 | 8, 9 |
| depweaver-before | 1.000 | 0.988 | 0.993 | 0.00 | 0.00 | 14, 0 |
| depweaver | 1.000 | 0.988 | 0.993 | 0.00 | 0.00 | 14, 0 |
| depweaver, reply only | 1.000 | 0.988 | 0.993 | 0.00 | 0.00 | 14, 0 |

- chat calls: 33 (137923 prompt + 3321 completion tokens)

## What the refiner changed

Of 10 questions: a rewording was tried on 1 unsure ones and used on 1; **the queries that were run differ on 0**. On every other question `depweaver` and `depweaver-before` are the same answer.

| question | router alone | what the refiner did | queries before | queries now |
|---|---|---|---|---|
| Which services does frontend call? | dependencies-of 0.86 (next dependents-of 0.85) | untouched (confident) | [dependencies-of(frontend)] | same |
| Which services call ledgerwriter? | dependents-of 0.90 (next dependencies-of 0.85) | untouched (confident) | [dependents-of(ledgerwriter)] | same |
| If accounts-db goes down, which services are affected? | dependents-of 0.68 (next impact-of 0.66) unsure (unsure) | rewritten: "who is affected if accounts-db fails?" → impact-of 1.00 (next dependents-of 0.74) | [impact-of(accounts-db)] | same |
| What has to be running before frontend can serve a request? | startup-needs 0.81 (next dependents-of 0.56) | untouched (confident) | [startup-needs(frontend)] | same |
| Which services access a database directly? | db-users 0.78 (next dependents-of 0.48) | untouched (confident) | [db-users()] | same |
| Which dependencies were never confirmed by runtime traffic? | uncovered 0.82 (next uncovered 0.54) | untouched (confident) | [uncovered(), unobserved-edges()] | same |
| Which nodes on the graph are not actually deployed? | undeployed 0.63 (next uncovered 0.44) | untouched (confident) | [undeployed()] | same |
| List every external host this system talks to. | externals 0.66 (next dependencies-of 0.34) | untouched (confident) | [externals()] | same |
| What order should the services be deployed in? | deploy-order 0.81 (next undeployed 0.58) | untouched (confident) | [deploy-order()] | same |
| Is there any relation between transactionhistory and ledger-db? | path 0.78 (next dependents-of 0.61) | untouched (confident) | [path(transactionhistory, ledger-db)] | same |

## Every question

### Which services does frontend call?

- gold (dependencies-of): [userservice, contacts, ledgerwriter, transactionhistory, balancereader, frontend]
- plan: router dependencies-of 0.86 (next dependents-of 0.85) → [dependencies-of(frontend)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the dependency analysis report, the frontend service calls the following services:
> 
> - userservice
> - contacts
> - balancereader
> - transactionhistory
> - ledgerwriter
> 
> These calls are documented as synchronous HTTP direct calls, but specific HTTP methods and endpoint paths are not explicitly documented.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service calls the following services:
> 
> - userservice
> - contacts
> - ledgerwriter
> - balancereader
> - transactionhistory
> 
> These calls are direct HTTP application dependencies documented with high confidence, though specific HTTP methods and endpoint paths are not explicitly documented.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service calls these 5 services (all synchronous HTTP calls, documented but not observed at runtime):
> 
> - ledgerwriter
> - userservice
> - balancereader
> - transactionhistory
> - contacts
> 
> This is based on code and documentation evidence (e.g., src/frontend/frontend.py lines 663-673) but no runtime traffic was observed since this is a greenfield run.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service calls these 5 services (all synchronous HTTP calls, documented but not observed at runtime):
> 
> - ledgerwriter
> - userservice
> - balancereader
> - transactionhistory
> - contacts
> 
> This is based on code and documentation evidence (e.g., src/frontend/frontend.py lines 663-673) but no runtime traffic was observed since this is a greenfield run.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service calls these 5 services (all synchronous HTTP calls, documented but not observed at runtime):
> 
> - ledgerwriter
> - userservice
> - balancereader
> - transactionhistory
> - contacts
> 
> This is based on code and documentation evidence (e.g., src/frontend/frontend.py lines 663-673) but no runtime traffic was observed since this is a greenfield run.

### Which services call ledgerwriter?

- gold (dependents-of): [ledgerwriter, frontend]
- plan: router dependents-of 0.90 (next dependencies-of 0.85) → [dependents-of(ledgerwriter)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the dependency analysis report, the service "frontend" calls the "ledgerwriter" service. This is documented as a synchronous HTTP direct call dependency with high confidence based on the Bank of Anthos Overview and Transaction Flow sequence diagram. No other services are documented to call "ledgerwriter."

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the report passages, the service that calls ledgerwriter is:
> 
> - frontend
> 
> This is a direct HTTP application call from frontend to ledgerwriter, documented with high confidence based on the Bank of Anthos Overview and Transaction Flow sequence diagram.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter. This call is a synchronous HTTP call, documented in code and docs, but not observed at runtime (greenfield mode). The evidence includes src/frontend/frontend.py:663 and the Bank of Anthos Overview transaction flow diagram.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter. This call is a synchronous HTTP call, documented in code and docs, but not observed at runtime (greenfield mode). The evidence includes src/frontend/frontend.py:663 and the Bank of Anthos Overview transaction flow diagram.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter. This call is a synchronous HTTP call, documented in code and docs, but not observed at runtime (greenfield mode). The evidence includes src/frontend/frontend.py:663 and the Bank of Anthos Overview transaction flow diagram.

### If accounts-db goes down, which services are affected?

- gold (impact-of): [accounts-db, userservice, contacts, loadgenerator, frontend]
- plan: router after rewrite "who is affected if accounts-db fails?" impact-of 1.00 (next dependents-of 0.74) → [impact-of(accounts-db)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.60, off-graph names 0 (not in the report either: 0)

> If accounts-db goes down, the services affected are:
> 
> - userservice (depends on accounts-db for user account information)
> - contacts (depends on accounts-db for user contact information)
> 
> These two services have documented and configured database dependencies on accounts-db.

**rag** — P 1.00, R 0.60, off-graph names 0 (not in the report either: 0)

> If accounts-db goes down, the services affected would be:
> 
> - userservice: It has a direct database dependency on accounts-db.
> - contacts: It also has a direct database dependency on accounts-db.
> 
> Both userservice and contacts rely on accounts-db to store or retrieve user account and contact information, so their functionality would be impacted if accounts-db is unavailable.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> If accounts-db goes down, the services affected (transitively depending on it) are:
> 
> - userservice (direct dependency)
> - contacts (direct dependency)
> - frontend (depends on userservice and contacts)
> - loadgenerator (depends on frontend)
> 
> This impact chain is based on declared dependencies in code/docs but not observed at runtime (greenfield mode). (Source: Graph Facts)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> If accounts-db goes down, the services affected (transitively depending on it) are:
> 
> - userservice (direct dependency)
> - contacts (direct dependency)
> - frontend (depends on userservice and contacts)
> - loadgenerator (depends on frontend)
> 
> This impact chain is based on declared dependencies in code/docs but not observed at runtime (greenfield mode). (Source: Graph Facts)

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> If accounts-db goes down, the services affected (transitively depending on it) are:
> 
> - userservice (direct dependency)
> - contacts (direct dependency)
> - frontend (depends on userservice and contacts)
> - loadgenerator (depends on frontend)
> 
> This impact chain is based on declared dependencies in code/docs but not observed at runtime (greenfield mode). (Source: Graph Facts)

### What has to be running before frontend can serve a request?

- gold (startup-needs): [accounts-db, userservice, contacts, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, accountsdb, ledgerdb, postgresql]
- plan: router startup-needs 0.81 (next dependents-of 0.56) → [startup-needs(frontend)]
- plan before the refiner: the same queries

**report-only** — P 0.89, R 0.73, off-graph names 0 (not in the report either: 0)

> Before the frontend can serve a request, the following services and databases need to be running, as the frontend depends on them for its operations:
> 
> 1. userservice — manages authentication and user account management.
> 2. contacts — stores and retrieves user contact information.
> 3. balancereader — provides current account balance information.
> 4. transactionhistory — retrieves past financial transactions.
> 5. ledgerwriter — validates and records financial transactions.
> 6. accounts-db — database storing user account information, used by userservice and contacts.
> 7. ledger-db — database storing all financial transaction records, used by ledgerwriter, balancereader, and transactionhistory.
> 
> Additionally, the loadgenerator service may simulate traffic to the frontend but is not a prerequisite for serving requests.
> 
> Thus, for the frontend to serve requests properly, the userservice, contacts, balancereader, transactionhistory, ledgerwriter services, and the accounts-db and ledger-db databases should be running.

**rag** — P 0.89, R 0.73, off-graph names 1 (not in the report either: 1)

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
> No runtime evidence confirms these calls yet, but the documentation and configuration indicate these dependencies must be available for frontend to fully serve user requests. Also, the databases backing these services (accounts-db, ledger-db) should be running to support those services, though frontend does not connect to them directly.
> 
> In summary, the backend services userservice, balancereader, transactionhistory, contacts, and ledgerwriter must be running before frontend can serve a request properly.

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
> This implies the startup or deployment order should start with the deepest tier first (databases), then the services, and finally frontend. This ensures all dependencies are available for frontend to function fully. (Source: Graph facts, startup-needs(frontend) query)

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
> This implies the startup or deployment order should start with the deepest tier first (databases), then the services, and finally frontend. This ensures all dependencies are available for frontend to function fully. (Source: Graph facts, startup-needs(frontend) query)

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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
> This implies the startup or deployment order should start with the deepest tier first (databases), then the services, and finally frontend. This ensures all dependencies are available for frontend to function fully. (Source: Graph facts, startup-needs(frontend) query)

### Which services access a database directly?

- gold (db-users): [accounts-db, userservice, contacts, ledgerwriter, transactionhistory, balancereader, ledger-db, accountsdb, ledgerdb, postgresql]
- plan: router db-users 0.78 (next dependents-of 0.48) → [db-users()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.70, off-graph names 0 (not in the report either: 0)

> The following services access a database directly according to the documented dependencies:
> 
> 1. userservice accesses the accounts-db database.
> 2. contacts accesses the accounts-db database.
> 3. ledgerwriter accesses the ledger-db database.
> 4. balancereader accesses the ledger-db database.
> 5. transactionhistory accesses the ledger-db database.
> 
> These database dependencies are documented and configured but not observed at runtime in this static analysis.

**rag** — P 1.00, R 0.90, off-graph names 0 (not in the report either: 0)

> The services that access a database directly are:
> 
> - userservice (accesses accountsdb / accounts-db)
> - contacts (accesses accountsdb / accounts-db)
> - ledgerwriter (accesses ledgerdb / ledger-db)
> - balancereader (accesses ledgerdb / ledger-db)
> - transactionhistory (accesses ledgerdb / ledger-db)
> 
> These dependencies are documented with medium confidence based on code and documentation evidence, though no runtime database connections were observed.

**depweaver-before** — P 1.00, R 0.90, off-graph names 0 (not in the report either: 0)

> The following services access a database directly, according to the declared dependencies in code and documentation (no runtime observed connections):
> 
> - userservice accesses accounts-db and accountsdb databases
> - contacts accesses accounts-db and accountsdb databases
> - ledgerwriter accesses ledger-db and ledgerdb databases
> - transactionhistory accesses ledger-db and ledgerdb databases
> - balancereader accesses ledger-db and ledgerdb databases
> 
> All these database edges are TCP connections declared with medium confidence from code and documentation but not observed at runtime in this report.

**depweaver** — P 1.00, R 0.90, off-graph names 0 (not in the report either: 0)

> The following services access a database directly, according to the declared dependencies in code and documentation (no runtime observed connections):
> 
> - userservice accesses accounts-db and accountsdb databases
> - contacts accesses accounts-db and accountsdb databases
> - ledgerwriter accesses ledger-db and ledgerdb databases
> - transactionhistory accesses ledger-db and ledgerdb databases
> - balancereader accesses ledger-db and ledgerdb databases
> 
> All these database edges are TCP connections declared with medium confidence from code and documentation but not observed at runtime in this report.

**depweaver, reply only** — P 1.00, R 0.90, off-graph names 0 (not in the report either: 0)

> The following services access a database directly, according to the declared dependencies in code and documentation (no runtime observed connections):
> 
> - userservice accesses accounts-db and accountsdb databases
> - contacts accesses accounts-db and accountsdb databases
> - ledgerwriter accesses ledger-db and ledgerdb databases
> - transactionhistory accesses ledger-db and ledgerdb databases
> - balancereader accesses ledger-db and ledgerdb databases
> 
> All these database edges are TCP connections declared with medium confidence from code and documentation but not observed at runtime in this report.

### Which dependencies were never confirmed by runtime traffic?

- gold (unobserved-edges): [accounts-db, userservice, contacts, loadgenerator, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, accountsdb, ledgerdb, postgresql]
- plan: router uncovered 0.82 (next uncovered 0.54) → [uncovered(), unobserved-edges()]
- plan before the refiner: the same queries

**report-only** — P 0.00, R 0.00, off-graph names 0 (not in the report either: 0)

> None of the dependencies were confirmed by runtime traffic. The report states that no runtime invocation evidence was observed for any service-to-service calls or database connections. All dependencies are documented and configured in source code and manifests, but runtime observed statuses are unknown due to the greenfield static analysis with no cluster queried.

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

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> There are 19 dependencies declared in code/docs but never confirmed by runtime traffic (no runtime observation). They are:
> 
> 1. ledgerwriter -> balancereader (sync-http)
> 2. frontend -> ledgerwriter (sync-http)
> 3. frontend -> userservice (sync-http)
> 4. frontend -> balancereader (sync-http)
> 5. frontend -> transactionhistory (sync-http)
> 6. frontend -> contacts (sync-http)
> 7. loadgenerator -> frontend (sync-http)
> 8. userservice -> accounts-db (db)
> 9. contacts -> accounts-db (db)
> 10. ledgerwriter -> ledger-db (db)
> 11. transactionhistory -> ledger-db (db)
> 12. balancereader -> ledger-db (db)
> 13. userservice -> accountsdb (db)
> 14. contacts -> accountsdb (db)
> 15. ledgerwriter -> ledgerdb (db)
> 16. balancereader -> ledgerdb (db)
> 17. transactionhistory -> ledgerdb (db)
> 18. accounts-db -> postgresql (db)
> 19. ledger-db -> postgresql (db)
> 
> All these edges are declared but have no runtime traffic observed yet. Details with provenance are in the attached file `query-results.md`.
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
> ### Query: uncovered()
> These edges are all in another list of this file; not repeated.
> 
> 

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> There are 19 dependencies declared in code/docs but never confirmed by runtime traffic (no runtime observation). They are:
> 
> 1. ledgerwriter -> balancereader (sync-http)
> 2. frontend -> ledgerwriter (sync-http)
> 3. frontend -> userservice (sync-http)
> 4. frontend -> balancereader (sync-http)
> 5. frontend -> transactionhistory (sync-http)
> 6. frontend -> contacts (sync-http)
> 7. loadgenerator -> frontend (sync-http)
> 8. userservice -> accounts-db (db)
> 9. contacts -> accounts-db (db)
> 10. ledgerwriter -> ledger-db (db)
> 11. transactionhistory -> ledger-db (db)
> 12. balancereader -> ledger-db (db)
> 13. userservice -> accountsdb (db)
> 14. contacts -> accountsdb (db)
> 15. ledgerwriter -> ledgerdb (db)
> 16. balancereader -> ledgerdb (db)
> 17. transactionhistory -> ledgerdb (db)
> 18. accounts-db -> postgresql (db)
> 19. ledger-db -> postgresql (db)
> 
> All these edges are declared but have no runtime traffic observed yet. Details with provenance are in the attached file `query-results.md`.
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
> ### Query: uncovered()
> These edges are all in another list of this file; not repeated.
> 
> 

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> There are 19 dependencies declared in code/docs but never confirmed by runtime traffic (no runtime observation). They are:
> 
> 1. ledgerwriter -> balancereader (sync-http)
> 2. frontend -> ledgerwriter (sync-http)
> 3. frontend -> userservice (sync-http)
> 4. frontend -> balancereader (sync-http)
> 5. frontend -> transactionhistory (sync-http)
> 6. frontend -> contacts (sync-http)
> 7. loadgenerator -> frontend (sync-http)
> 8. userservice -> accounts-db (db)
> 9. contacts -> accounts-db (db)
> 10. ledgerwriter -> ledger-db (db)
> 11. transactionhistory -> ledger-db (db)
> 12. balancereader -> ledger-db (db)
> 13. userservice -> accountsdb (db)
> 14. contacts -> accountsdb (db)
> 15. ledgerwriter -> ledgerdb (db)
> 16. balancereader -> ledgerdb (db)
> 17. transactionhistory -> ledgerdb (db)
> 18. accounts-db -> postgresql (db)
> 19. ledger-db -> postgresql (db)
> 
> All these edges are declared but have no runtime traffic observed yet. Details with provenance are in the attached file `query-results.md`.

### Which nodes on the graph are not actually deployed?

- gold (undeployed): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router undeployed 0.63 (next uncovered 0.44) → [undeployed()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 9 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the report, no components are observed as deployed in the current Kubernetes namespace because this is a greenfield static analysis with no cluster queried. Therefore, all documented components including frontend, userservice, contacts, accounts-db, ledgerwriter, balancereader, transactionhistory, ledger-db, and loadgenerator are not actually deployed as per the available evidence.

**rag** — the graph answers "nothing" here — judge by reading: this answer names 8 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the report, none of the synchronous service calls or dependencies are confirmed as deployed. Specifically, the following nodes or services are noted as "Deployed: No" or "Deployed: Not determined":
> 
> - loadgenerator -> frontend (Deployed: No)
> - frontend -> balancereader (Deployed: No)
> - frontend -> userservice (Deployed: No)
> - frontend -> contacts (Deployed: No)
> - frontend -> transactionhistory (Deployed: No)
> - ledgerwriter -> ledger-db (Deployed: No)
> - The ledger-db database itself is "Not determined" (externally managed or StatefulSet rather than Deployment)
> 
> In summary, the services and their dependencies are documented and configured but not confirmed as deployed in the environment analyzed (greenfield static analysis).

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 14 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> This report is a greenfield (static) analysis with no cluster queried, so deployment state is unknown for every node. No nodes are confirmed as deployed or undeployed.
> 
> All 14 nodes have unknown deployment status:
> - accounts-db
> - ledger-db
> - accountsdb
> - ledgerdb
> - postgresql
> - balancereader
> - userservice
> - contacts
> - ledgerwriter
> - transactionhistory
> - frontend
> - loadgenerator
> - ledgermonolith
> - ui-tests
> 
> (From the graph facts: deployment state is unknown for every node.)

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 14 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> This report is a greenfield (static) analysis with no cluster queried, so deployment state is unknown for every node. No nodes are confirmed as deployed or undeployed.
> 
> All 14 nodes have unknown deployment status:
> - accounts-db
> - ledger-db
> - accountsdb
> - ledgerdb
> - postgresql
> - balancereader
> - userservice
> - contacts
> - ledgerwriter
> - transactionhistory
> - frontend
> - loadgenerator
> - ledgermonolith
> - ui-tests
> 
> (From the graph facts: deployment state is unknown for every node.)

**depweaver, reply only** — the graph answers "nothing" here — judge by reading: this answer names 14 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> This report is a greenfield (static) analysis with no cluster queried, so deployment state is unknown for every node. No nodes are confirmed as deployed or undeployed.
> 
> All 14 nodes have unknown deployment status:
> - accounts-db
> - ledger-db
> - accountsdb
> - ledgerdb
> - postgresql
> - balancereader
> - userservice
> - contacts
> - ledgerwriter
> - transactionhistory
> - frontend
> - loadgenerator
> - ledgermonolith
> - ui-tests
> 
> (From the graph facts: deployment state is unknown for every node.)

### List every external host this system talks to.

- gold (externals): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router externals 0.66 (next dependencies-of 0.34) → [externals()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> The dependency analysis report does not document or observe any external hosts that this system talks to. All dependencies listed are internal microservices or databases within the system. There is no evidence of communication with external hosts outside the documented components.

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
> These hosts correspond to various microservices and databases within the system environment. There is no evidence of communication with external systems outside these hosts.

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> This report shows no external hosts in the system's dependency graph. All dependencies are internal services or databases within the system.
> 
> (Source: GRAPH FACTS, Query externals())

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> This report shows no external hosts in the system's dependency graph. All dependencies are internal services or databases within the system.
> 
> (Source: GRAPH FACTS, Query externals())

**depweaver, reply only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> This report shows no external hosts in the system's dependency graph. All dependencies are internal services or databases within the system.
> 
> (Source: GRAPH FACTS, Query externals())

### What order should the services be deployed in?

- gold (deploy-order): [accounts-db, userservice, contacts, loadgenerator, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, accountsdb, ledgerdb, postgresql]
- plan: router deploy-order 0.81 (next undeployed 0.58) → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.75, off-graph names 0 (not in the report either: 0)

> Based on the documented dependencies and roles of the services in the Bank of Anthos system, the recommended deployment order is as follows:
> 
> 1. **accounts-db**  
>    - This database stores user account information and is a dependency for userservice and contacts.
> 
> 2. **ledger-db**  
>    - This database stores financial transaction records and is a dependency for ledgerwriter, balancereader, and transactionhistory.
> 
> 3. **userservice**  
>    - Depends on accounts-db for user account management.
> 
> 4. **contacts**  
>    - Depends on accounts-db for user contact information.
> 
> 5. **ledgerwriter**  
>    - Depends on ledger-db to validate and record financial transactions.
> 
> 6. **balancereader**  
>    - Depends on ledger-db to provide current account balances.
> 
> 7. **transactionhistory**  
>    - Depends on ledger-db to retrieve past transactions.
> 
> 8. **frontend**  
>    - Depends on userservice, contacts, balancereader, transactionhistory, and ledgerwriter to serve the web UI and user requests.
> 
> 9. **loadgenerator**  
>    - Depends on frontend to simulate user traffic.
> 
> This order ensures that all database services are available before the application services that depend on them, and that backend services are ready before the frontend and load generator start.

**rag** — P 1.00, R 0.75, off-graph names 0 (not in the report either: 0)

> The report does not explicitly specify a deployment order for the services. However, based on the documented dependencies, a reasonable deployment order can be inferred to ensure that database services are available before the application services that depend on them.
> 
> From the static analysis:
> 
> - Database services such as `accounts-db` and `ledger-db` are dependencies for multiple services.
> - Application services like `userservice`, `contacts`, `ledgerwriter`, `transactionhistory`, `balancereader`, and `frontend` depend on these databases.
> - The `frontend` service depends on several backend services including `userservice`, `ledgerwriter`, `balancereader`, `transactionhistory`, and `contacts`.
> - The `loadgenerator` depends on `frontend`.
> 
> A suggested deployment order would be:
> 
> 1. Deploy database services (`accounts-db`, `ledger-db`) first, as they are foundational dependencies.
> 2. Deploy backend services that depend on the databases (`userservice`, `contacts`, `ledgerwriter`, `transactionhistory`, `balancereader`).
> 3. Deploy the `frontend` service, which depends on the backend services.
> 4. Deploy the `loadgenerator` service last, as it depends on the `frontend`.
> 
> This order respects the dependency graph inferred from the documentation and code references, ensuring that services are available when their dependents start.
> 
> Note: Since no runtime or deployment evidence is available (greenfield mode), this order is based on static dependency analysis and typical microservice deployment practices.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The recommended deployment order, starting from the deepest tier so each service finds its dependencies already running, is:
> 
> 1. Tier 4 (deepest): accounts-db, ledger-db, accountsdb, ledgerdb, postgresql (databases)
> 2. Tier 3: balancereader
> 3. Tier 2: userservice, contacts, ledgerwriter, transactionhistory
> 4. Tier 1: frontend
> 5. Tier 0 (entry point): loadgenerator
> 
> This order ensures all dependencies are available when a service starts.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The recommended deployment order, starting from the deepest tier so each service finds its dependencies already running, is:
> 
> 1. Tier 4 (deepest): accounts-db, ledger-db, accountsdb, ledgerdb, postgresql (databases)
> 2. Tier 3: balancereader
> 3. Tier 2: userservice, contacts, ledgerwriter, transactionhistory
> 4. Tier 1: frontend
> 5. Tier 0 (entry point): loadgenerator
> 
> This order ensures all dependencies are available when a service starts.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The recommended deployment order, starting from the deepest tier so each service finds its dependencies already running, is:
> 
> 1. Tier 4 (deepest): accounts-db, ledger-db, accountsdb, ledgerdb, postgresql (databases)
> 2. Tier 3: balancereader
> 3. Tier 2: userservice, contacts, ledgerwriter, transactionhistory
> 4. Tier 1: frontend
> 5. Tier 0 (entry point): loadgenerator
> 
> This order ensures all dependencies are available when a service starts.

### Is there any relation between transactionhistory and ledger-db?

- gold (path): [transactionhistory, ledger-db]
- plan: router path 0.78 (next dependents-of 0.61) → [path(transactionhistory, ledger-db)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Yes, there is a documented relation between the transactionhistory service and the ledger-db database. The transactionhistory service directly calls the ledger-db database over TCP to retrieve past financial transaction records. This dependency is well documented and configured in the source code and manifests, though no runtime invocation evidence is available.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Yes, there is a documented relation between transactionhistory and ledger-db. The transactionhistory service has a direct_call dependency on the ledger-db database over TCP. This dependency is documented with high confidence based on the Bank of Anthos Overview and the Transaction Flow sequence diagram. However, it is not confirmed if this dependency is currently deployed or runtime observed. The transactionhistory service uses ledger-db to retrieve past financial transactions.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Yes, there is a documented direct database dependency from transactionhistory to ledger-db:
> 
> - transactionhistory -> ledger-db [database edge]
> - Confidence: High (documented in code and docs)
> - Provenance: code in src/ledger/transactionhistory/k8s/base/transactionhistory.yaml and Bank of Anthos Overview documentation
> - Runtime observed: No (no runtime traffic observed in this greenfield run)
> 
> So transactionhistory depends on ledger-db to store or retrieve financial transaction records, but this was not observed at runtime in this analysis.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Yes, there is a documented direct database dependency from transactionhistory to ledger-db:
> 
> - transactionhistory -> ledger-db [database edge]
> - Confidence: High (documented in code and docs)
> - Provenance: code in src/ledger/transactionhistory/k8s/base/transactionhistory.yaml and Bank of Anthos Overview documentation
> - Runtime observed: No (no runtime traffic observed in this greenfield run)
> 
> So transactionhistory depends on ledger-db to store or retrieve financial transaction records, but this was not observed at runtime in this analysis.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Yes, there is a documented direct database dependency from transactionhistory to ledger-db:
> 
> - transactionhistory -> ledger-db [database edge]
> - Confidence: High (documented in code and docs)
> - Provenance: code in src/ledger/transactionhistory/k8s/base/transactionhistory.yaml and Bank of Anthos Overview documentation
> - Runtime observed: No (no runtime traffic observed in this greenfield run)
> 
> So transactionhistory depends on ledger-db to store or retrieve financial transaction records, but this was not observed at runtime in this analysis.


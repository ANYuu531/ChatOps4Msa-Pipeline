# Pure LLM vs the grounded pipeline

- archive: `docs/experiments/archives/824657585331372043-1788872505120.json` (GoogleCloudPlatform/bank-of-anthos, greenfield)
- model: `gpt-4.1-mini`, temperature 0; 10 questions × 4 arms
- routing: T/M/H 0.51/0.10/0.80; question-refiner=true
- `depweaver-before` is the pipeline as it was until 2026-11-12 (router, else planner); `depweaver` adds the question refiner. When both run the same queries the answer is the same call, asked once.
- gold answers: the graph query engine's own result for the labelled query
- report given to arm 1: 16275 of 16275 characters

Precision, recall and F1 are over the 7 questions whose graph answer names at least one node. The 3 whose graph answer is "nothing" are **not** scored automatically — counting names cannot tell a useful "they are unrelated, X and Y are the ones that use it" from a list of everything — they are read by hand in the detail below; the last column is how many services each arm named there beyond the ones the question itself spells.

| arm | precision | recall | F1 | off-graph names / question | of those, not in the report | names beyond the question, "nothing" questions |
|---|---|---|---|---|---|---|
| report-only | 0.984 | 0.896 | 0.936 | 0.10 | 0.00 | 0, 0, 2 |
| rag | 1.000 | 0.917 | 0.951 | 0.20 | 0.00 | 9, 9, 2 |
| depweaver-before | 1.000 | 1.000 | 1.000 | 0.10 | 0.10 | 12, 0, 0 |
| depweaver | 1.000 | 1.000 | 1.000 | 0.10 | 0.10 | 12, 0, 0 |
| depweaver, reply only | 1.000 | 1.000 | 1.000 | 0.10 | 0.10 | 12, 0, 0 |

- chat calls: 33 (119234 prompt + 3484 completion tokens)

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
> These calls are documented as synchronous HTTP calls, but the exact HTTP methods and endpoints are not specified.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service calls the following services:
> 
> - userservice (for user authentication)
> - contacts (for contact management)
> - balancereader (to retrieve account balance)
> - transactionhistory (to retrieve transaction history)
> - ledgerwriter (to submit transactions)
> 
> These calls are direct HTTP calls as documented in the Bank of Anthos Overview wiki page, although the exact HTTP methods and endpoints are not documented.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service calls these five services, all documented in code and docs but not observed at runtime (greenfield run):
> 
> - ledgerwriter (sync-http)
> - userservice (sync-http)
> - balancereader (sync-http)
> - transactionhistory (sync-http)
> - contacts (sync-http)
> 
> All calls use HTTP protocol; methods and endpoints are not documented. This is based on code references in src/frontend/frontend.py and the Bank of Anthos Overview wiki page.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service calls these five services, all documented in code and docs but not observed at runtime (greenfield run):
> 
> - ledgerwriter (sync-http)
> - userservice (sync-http)
> - balancereader (sync-http)
> - transactionhistory (sync-http)
> - contacts (sync-http)
> 
> All calls use HTTP protocol; methods and endpoints are not documented. This is based on code references in src/frontend/frontend.py and the Bank of Anthos Overview wiki page.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service calls these five services, all documented in code and docs but not observed at runtime (greenfield run):
> 
> - ledgerwriter (sync-http)
> - userservice (sync-http)
> - balancereader (sync-http)
> - transactionhistory (sync-http)
> - contacts (sync-http)
> 
> All calls use HTTP protocol; methods and endpoints are not documented. This is based on code references in src/frontend/frontend.py and the Bank of Anthos Overview wiki page.

### Which services call ledgerwriter?

- gold (dependents-of): [ledgerwriter, frontend]
- plan: router dependents-of 0.90 (next dependencies-of 0.85) → [dependents-of(ledgerwriter)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the dependency analysis report, there is no documented or configured service that calls the ledgerwriter service. The report lists synchronous dependency candidates for calls made by frontend to ledgerwriter, but no other services are documented as calling ledgerwriter.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the report, the service that calls ledgerwriter is:
> 
> - frontend
> 
> This is a direct application call over HTTP from frontend to ledgerwriter, documented with high confidence but without runtime observed evidence.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter.
> 
> - Edge: frontend -> ledgerwriter
> - Type: synchronous HTTP call
> - Confidence: documented in code and docs
> - Runtime observed: no (greenfield run, no traffic)
> - Evidence: code at src/frontend/frontend.py:663 and Bank of Anthos Overview wiki page
> 
> No other services call ledgerwriter according to this report.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter.
> 
> - Edge: frontend -> ledgerwriter
> - Type: synchronous HTTP call
> - Confidence: documented in code and docs
> - Runtime observed: no (greenfield run, no traffic)
> - Evidence: code at src/frontend/frontend.py:663 and Bank of Anthos Overview wiki page
> 
> No other services call ledgerwriter according to this report.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter.
> 
> - Edge: frontend -> ledgerwriter
> - Type: synchronous HTTP call
> - Confidence: documented in code and docs
> - Runtime observed: no (greenfield run, no traffic)
> - Evidence: code at src/frontend/frontend.py:663 and Bank of Anthos Overview wiki page
> 
> No other services call ledgerwriter according to this report.

### If accounts-db goes down, which services are affected?

- gold (impact-of): [accounts-db, userservice, contacts, frontend]
- plan: router after rewrite "who is affected if accounts-db fails?" impact-of 1.00 (next dependents-of 0.74) → [impact-of(accounts-db)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.75, off-graph names 0 (not in the report either: 0)

> If accounts-db goes down, the services affected are:
> 
> - userservice (depends on accounts-db for user account information and authentication)
> - contacts (depends on accounts-db for storing and retrieving user contact information)
> 
> These two services have documented and configured database dependencies on accounts-db.

**rag** — P 1.00, R 0.75, off-graph names 0 (not in the report either: 0)

> If accounts-db goes down, the services affected would be:
> 
> - userservice: It depends on accounts-db as a database to manage user accounts and authentication.
> - contacts: It depends on accounts-db as a database to store and retrieve user contact information for fund transfers.
> 
> This is based on documented dependencies and roles:
> - userservice -> accounts-db (database dependency)
> - contacts -> accounts-db (database dependency)
> 
> Both dependencies are documented with high confidence but have no runtime evidence observed yet. Nonetheless, since accounts-db stores user account information and contact details, these two services rely on it and would be impacted if accounts-db is down.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> If accounts-db goes down, the services affected are:
> 
> - userservice (direct dependency)
> - contacts (direct dependency)
> - frontend (indirect dependency via userservice and contacts)
> 
> This is based on the dependency graph showing userservice and contacts depend on accounts-db, and frontend depends on userservice and contacts (graph fact, depth 1 and 2). Runtime coverage is not observed, but documentation confirms these dependencies.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> If accounts-db goes down, the services affected are:
> 
> - userservice (direct dependency)
> - contacts (direct dependency)
> - frontend (indirect dependency via userservice and contacts)
> 
> This is based on the dependency graph showing userservice and contacts depend on accounts-db, and frontend depends on userservice and contacts (graph fact, depth 1 and 2). Runtime coverage is not observed, but documentation confirms these dependencies.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> If accounts-db goes down, the services affected are:
> 
> - userservice (direct dependency)
> - contacts (direct dependency)
> - frontend (indirect dependency via userservice and contacts)
> 
> This is based on the dependency graph showing userservice and contacts depend on accounts-db, and frontend depends on userservice and contacts (graph fact, depth 1 and 2). Runtime coverage is not observed, but documentation confirms these dependencies.

### What has to be running before frontend can serve a request?

- gold (startup-needs): [accounts-db, userservice, contacts, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, postgresql]
- plan: router startup-needs 0.81 (next dependents-of 0.56) → [startup-needs(frontend)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.89, off-graph names 0 (not in the report either: 0)

> Before the frontend can serve a request, the following services and components need to be running and accessible, based on documented synchronous dependencies:
> 
> - userservice (for user account management and authentication)
> - contacts (for user contact information)
> - balancereader (for current account balance information)
> - transactionhistory (for retrieving past transaction records)
> - ledgerwriter (for processing and recording financial transactions)
> 
> Additionally, the databases that these services depend on should be running:
> 
> - accounts-db (used by userservice and contacts)
> - ledger-db (used by ledgerwriter and balancereader)
> 
> Since the frontend depends on these backend services to fulfill user requests, they must be operational before the frontend can properly serve requests.

**rag** — P 1.00, R 0.67, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following backend services it depends on should be running and reachable, as the frontend routes requests to them:
> 
> - userservice
> - contacts
> - ledgerwriter
> - balancereader
> - transactionhistory
> 
> Additionally, the frontend relies on configured environment variables pointing to these services' API addresses (e.g., USERSERVICE_API_ADDR, CONTACTS_API_ADDR, etc.), so those services must be deployed and accessible at those addresses.
> 
> No runtime evidence was observed, but the static analysis and documentation indicate these dependencies must be available for the frontend to function properly.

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
> Only after these are running can the frontend (tier 0) fully operate, as it depends directly on ledgerwriter, userservice, balancereader, transactionhistory, and contacts, which in turn depend on the databases.
> 
> This startup order ensures all dependencies are available for frontend to serve requests. (Source: Graph facts, tier and startup order)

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
> Only after these are running can the frontend (tier 0) fully operate, as it depends directly on ledgerwriter, userservice, balancereader, transactionhistory, and contacts, which in turn depend on the databases.
> 
> This startup order ensures all dependencies are available for frontend to serve requests. (Source: Graph facts, tier and startup order)

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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
> Only after these are running can the frontend (tier 0) fully operate, as it depends directly on ledgerwriter, userservice, balancereader, transactionhistory, and contacts, which in turn depend on the databases.
> 
> This startup order ensures all dependencies are available for frontend to serve requests. (Source: Graph facts, tier and startup order)

### Which services access a database directly?

- gold (db-users): [accounts-db, userservice, contacts, ledgerwriter, balancereader, ledger-db, postgresql]
- plan: router db-users 0.78 (next dependents-of 0.48) → [db-users()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.86, off-graph names 0 (not in the report either: 0)

> The services that access a database directly are:
> 
> 1. userservice — accesses accounts-db (user account information and contact details)
> 2. contacts — accesses accounts-db (user account information and contact details)
> 3. ledgerwriter — accesses ledger-db (financial transaction records)
> 4. balancereader — accesses ledger-db (financial transaction records)
> 
> These database dependencies are documented and configured but have no runtime evidence available.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that access a database directly are:
> 
> - userservice (accesses accounts-db and postgresql)
> - contacts (accesses accounts-db)
> - ledgerwriter (accesses ledger-db and postgresql)
> - balancereader (accesses ledger-db)
> 
> These dependencies are documented with medium to high confidence but were not observed at runtime.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that access a database directly, according to the documented dependencies (all declared in code/docs but not observed at runtime), are:
> 
> - userservice accesses:
>   - accounts-db
>   - postgresql
> 
> - contacts accesses:
>   - accounts-db
> 
> - ledgerwriter accesses:
>   - ledger-db
>   - postgresql
> 
> - balancereader accesses:
>   - ledger-db
> 
> These are all database edges declared with medium confidence from documentation (Bank of Anthos Overview wiki page and Kubernetes manifests). No runtime connections were observed in this greenfield analysis.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that access a database directly, according to the documented dependencies (all declared in code/docs but not observed at runtime), are:
> 
> - userservice accesses:
>   - accounts-db
>   - postgresql
> 
> - contacts accesses:
>   - accounts-db
> 
> - ledgerwriter accesses:
>   - ledger-db
>   - postgresql
> 
> - balancereader accesses:
>   - ledger-db
> 
> These are all database edges declared with medium confidence from documentation (Bank of Anthos Overview wiki page and Kubernetes manifests). No runtime connections were observed in this greenfield analysis.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that access a database directly, according to the documented dependencies (all declared in code/docs but not observed at runtime), are:
> 
> - userservice accesses:
>   - accounts-db
>   - postgresql
> 
> - contacts accesses:
>   - accounts-db
> 
> - ledgerwriter accesses:
>   - ledger-db
>   - postgresql
> 
> - balancereader accesses:
>   - ledger-db
> 
> These are all database edges declared with medium confidence from documentation (Bank of Anthos Overview wiki page and Kubernetes manifests). No runtime connections were observed in this greenfield analysis.

### Which dependencies were never confirmed by runtime traffic?

- gold (unobserved-edges): [accounts-db, userservice, contacts, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, postgresql]
- plan: router uncovered 0.82 (next uncovered 0.54) → [uncovered(), unobserved-edges()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.89, off-graph names 0 (not in the report either: 0)

> All documented dependencies in this report were never confirmed by runtime traffic because no runtime evidence was collected or available. Specifically, none of the synchronous service-to-service invocations or database connections were observed at runtime. This includes:
> 
> - frontend -> userservice (HTTP)
> - frontend -> contacts (HTTP)
> - frontend -> balancereader (HTTP)
> - frontend -> transactionhistory (HTTP)
> - frontend -> ledgerwriter (HTTP)
> - userservice -> accounts-db (TCP database)
> - contacts -> accounts-db (TCP database)
> - ledgerwriter -> ledger-db (TCP database)
> - balancereader -> ledger-db (TCP database)
> 
> In summary, all these dependencies are documented and configured but have unknown runtime invocation status due to the greenfield (static) analysis with no cluster queried.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The following dependencies were declared in code or documentation but never confirmed by runtime traffic (0 observed runtime edges):
> 
> Service-to-service (business) edges not observed at runtime:
> - ledgerwriter -> balancereader
> - frontend -> ledgerwriter
> - frontend -> userservice
> - frontend -> balancereader
> - frontend -> transactionhistory
> - frontend -> contacts
> 
> Data layer (database) edges not observed at runtime:
> - userservice -> accounts-db
> - contacts -> accounts-db
> - ledgerwriter -> ledger-db
> - balancereader -> ledger-db
> - userservice -> postgresql
> - ledgerwriter -> postgresql
> 
> All these dependencies have documentation and configuration evidence but no runtime invocation observed yet.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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
> No runtime-observed edges exist in this analysis. All runtime invocation statuses are unknown due to the lack of runtime traffic data. (Source: GRAPH FACTS, RUNTIME COVERAGE, and report sections on uncovered edges and confidence summary)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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
> No runtime-observed edges exist in this analysis. All runtime invocation statuses are unknown due to the lack of runtime traffic data. (Source: GRAPH FACTS, RUNTIME COVERAGE, and report sections on uncovered edges and confidence summary)

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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
> No runtime-observed edges exist in this analysis. All runtime invocation statuses are unknown due to the lack of runtime traffic data. (Source: GRAPH FACTS, RUNTIME COVERAGE, and report sections on uncovered edges and confidence summary)

### Which nodes on the graph are not actually deployed?

- gold (undeployed): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router undeployed 0.63 (next uncovered 0.44) → [undeployed()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> The analysis was performed in greenfield mode without querying any Kubernetes cluster or namespace, so no runtime deployment evidence is available. Therefore, it is unknown whether any of the nodes (components) are actually deployed. The report explicitly states:
> 
> - "Observed in current namespace: No (no cluster queried)" for all components.
> - "Deployed: Unknown (no cluster queried)" for all synchronous dependency candidates.
> - Runtime invocation confidence: Unknown.
> 
> In summary, the deployment status of all nodes is unknown; none are confirmed as deployed based on the available evidence.

**rag** — the graph answers "nothing" here — judge by reading: this answer names 9 service(s) the question did not, off-graph names 1 (not in the report either: 0)

> The report indicates a greenfield (static-only) analysis with no cluster or runtime evidence collected. Therefore, the deployment status of all services and databases is unknown or not determined. Specifically:
> 
> - Databases such as ledger-db, postgresql, and accounts-db are documented as dependencies but their deployment status is "Not determined" (possibly externally managed or StatefulSets rather than Deployments).
> - Application services like frontend, ledgerwriter, balancereader, userservice, contacts, and transactionhistory have unknown deployment status since no cluster was queried.
> - No runtime or cluster evidence is available to confirm actual deployment of any nodes.
> 
> In summary, none of the nodes on the graph are confirmed as deployed; their deployment status is unknown or not determined based on the static analysis alone.

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 12 service(s) the question did not, off-graph names 1 (not in the report either: 1)

> This report is a greenfield (static) analysis with no cluster queried, so deployment status is unknown for every node. No nodes are confirmed as deployed or undeployed.
> 
> - Deployment state is unknown for all 12 nodes.
> - No runtime or cluster evidence was collected to determine deployment.
> - The report recommends deploying the system and re-running analysis with a namespace to get deployment evidence.
> 
> Nodes in the graph are: accounts-db, userservice, contacts, loadgenerator, ledgerwriter, transactionhistory, balancereader, ledger-db, ledgermonolith, frontend, ui-tests, postgresql. All have unknown deployment status.

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 12 service(s) the question did not, off-graph names 1 (not in the report either: 1)

> This report is a greenfield (static) analysis with no cluster queried, so deployment status is unknown for every node. No nodes are confirmed as deployed or undeployed.
> 
> - Deployment state is unknown for all 12 nodes.
> - No runtime or cluster evidence was collected to determine deployment.
> - The report recommends deploying the system and re-running analysis with a namespace to get deployment evidence.
> 
> Nodes in the graph are: accounts-db, userservice, contacts, loadgenerator, ledgerwriter, transactionhistory, balancereader, ledger-db, ledgermonolith, frontend, ui-tests, postgresql. All have unknown deployment status.

**depweaver, reply only** — the graph answers "nothing" here — judge by reading: this answer names 12 service(s) the question did not, off-graph names 1 (not in the report either: 1)

> This report is a greenfield (static) analysis with no cluster queried, so deployment status is unknown for every node. No nodes are confirmed as deployed or undeployed.
> 
> - Deployment state is unknown for all 12 nodes.
> - No runtime or cluster evidence was collected to determine deployment.
> - The report recommends deploying the system and re-running analysis with a namespace to get deployment evidence.
> 
> Nodes in the graph are: accounts-db, userservice, contacts, loadgenerator, ledgerwriter, transactionhistory, balancereader, ledger-db, ledgermonolith, frontend, ui-tests, postgresql. All have unknown deployment status.

### List every external host this system talks to.

- gold (externals): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router externals 0.66 (next dependencies-of 0.34) → [externals()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> The analysis report does not document or observe any external hosts that this system talks to. All dependencies and communications described are internal to the microservices and databases within the system. There is no evidence of calls to external hosts outside the documented components.

**rag** — the graph answers "nothing" here — judge by reading: this answer names 9 service(s) the question did not, off-graph names 1 (not in the report either: 0)

> According to the provided evidence, there are no external hosts that this system talks to. All service-to-service calls and dependencies are internal and resolved to hosts within the Kubernetes cluster, such as contacts, userservice, frontend, ledgerwriter, balancereader, transactionhistory, accounts-db, ledger-db, ledgermonolith-service, and kopf.
> 
> No unresolved or external hosts appear in the code or configuration, and no unknown edges remain. The system's dependencies on cloud services like Google Kubernetes Engine (GKE), Cloud SQL, Cloud Trace, and observability backends are documented but these are cloud services rather than external hosts directly called by the microservices.
> 
> Therefore, the system does not communicate with any external hosts outside its defined internal services and cloud infrastructure.

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> This system does not talk to any external hosts.
> 
> - The graph contains no external hosts (Graph Facts).
> - All dependencies are internal services or databases within the system.
> - No external host edges were found in code, docs, or runtime evidence.

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> This system does not talk to any external hosts.
> 
> - The graph contains no external hosts (Graph Facts).
> - All dependencies are internal services or databases within the system.
> - No external host edges were found in code, docs, or runtime evidence.

**depweaver, reply only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> This system does not talk to any external hosts.
> 
> - The graph contains no external hosts (Graph Facts).
> - All dependencies are internal services or databases within the system.
> - No external host edges were found in code, docs, or runtime evidence.

### What order should the services be deployed in?

- gold (deploy-order): [accounts-db, userservice, contacts, ledgerwriter, transactionhistory, balancereader, ledger-db, frontend, postgresql]
- plan: router deploy-order 0.81 (next undeployed 0.58) → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 0.89, R 0.89, off-graph names 1 (not in the report either: 0)

> Based on the documented dependencies and roles of the services in the Bank of Anthos system, the recommended deployment order is as follows:
> 
> 1. **accounts-db** and **ledger-db** (databases)  
>    - These databases store user account information, contact details, and financial transaction records. They should be deployed first to ensure that dependent services have their data stores available.
> 
> 2. **userservice** and **contacts** (application services depending on accounts-db)  
>    - Both depend on the accounts-db database, so they should be deployed after accounts-db is ready.
> 
> 3. **ledgerwriter** and **balancereader** (application services depending on ledger-db)  
>    - These services depend on the ledger-db database and should be deployed after ledger-db is available.
> 
> 4. **transactionhistory** (application service)  
>    - It retrieves past financial transactions and likely depends on ledger-db as well, so deploy after ledger-db and related services.
> 
> 5. **frontend** (application service)  
>    - Acts as the entry point and depends on userservice, contacts, balancereader, transactionhistory, and ledgerwriter. Deploy after these backend services are ready.
> 
> 6. **cloud-sql-proxy** (gateway)  
>    - Provides secure connections to Cloud SQL instances; deploy it alongside or before services that require database access if applicable.
> 
> 7. **loadgenerator** (application service)  
>    - Used for testing and simulating user traffic; deploy last after the system is operational.
> 
> This order ensures that databases are available before services that depend on them, and backend services are ready before the frontend and load generator.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The report does not explicitly specify a deployment order for the services. However, based on the documented dependencies, a reasonable deployment order can be inferred to ensure that dependent services and databases are available when needed:
> 
> 1. Deploy databases first:
>    - accounts-db (used by userservice and contacts)
>    - postgresql (used by userservice and ledgerwriter)
>    - ledger-db (used by ledgerwriter and balancereader)
> 
> 2. Deploy backend services that depend on databases:
>    - userservice (depends on accounts-db and postgresql)
>    - contacts (depends on accounts-db)
>    - ledgerwriter (depends on ledger-db and postgresql)
>    - balancereader (depends on ledger-db)
> 
> 3. Deploy other backend services:
>    - transactionhistory (called by frontend)
>    
> 4. Deploy frontend service last:
>    - frontend (depends on userservice, ledgerwriter, balancereader, transactionhistory, contacts)
> 
> This order ensures that databases are available before services that depend on them, and backend services are available before the frontend routes requests to them.
> 
> Note: Since no runtime deployment evidence is available, this inferred order is based on static dependency documentation only.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The recommended deployment order, starting from the deepest tier so that each service finds its dependencies already running, is:
> 
> 1. Tier 3 (deepest): accounts-db, ledger-db, postgresql (databases)
> 2. Tier 2: balancereader
> 3. Tier 1: userservice, contacts, ledgerwriter, transactionhistory
> 4. Tier 0 (entry point): frontend
> 
> This order ensures that database services start first, followed by backend services, and finally the frontend. (Source: Graph facts, deploy-order query)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The recommended deployment order, starting from the deepest tier so that each service finds its dependencies already running, is:
> 
> 1. Tier 3 (deepest): accounts-db, ledger-db, postgresql (databases)
> 2. Tier 2: balancereader
> 3. Tier 1: userservice, contacts, ledgerwriter, transactionhistory
> 4. Tier 0 (entry point): frontend
> 
> This order ensures that database services start first, followed by backend services, and finally the frontend. (Source: Graph facts, deploy-order query)

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The recommended deployment order, starting from the deepest tier so that each service finds its dependencies already running, is:
> 
> 1. Tier 3 (deepest): accounts-db, ledger-db, postgresql (databases)
> 2. Tier 2: balancereader
> 3. Tier 1: userservice, contacts, ledgerwriter, transactionhistory
> 4. Tier 0 (entry point): frontend
> 
> This order ensures that database services start first, followed by backend services, and finally the frontend. (Source: Graph facts, deploy-order query)

### Is there any relation between transactionhistory and ledger-db?

- gold (path): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router path 0.78 (next dependents-of 0.61) → [path(transactionhistory, ledger-db)]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 2 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the dependency analysis report, there is no documented or configured direct relation between the transactionhistory service and the ledger-db database. The report lists ledgerwriter and balancereader as services that depend on ledger-db, but transactionhistory is not shown to have a dependency on ledger-db. Therefore, based on the available documentation and configuration, no relation between transactionhistory and ledger-db is identified.

**rag** — the graph answers "nothing" here — judge by reading: this answer names 2 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> Based on the provided information, there is no direct documented or observed dependency or relation between the transactionhistory service and the ledger-db database. The transactionhistory component is documented as an application service that retrieves past financial transaction records for accounts, but no explicit connection to ledger-db is mentioned in the reports or code evidence.
> 
> In contrast, ledgerwriter and balancereader services have documented direct database dependencies on ledger-db, but transactionhistory does not appear in those dependency listings.
> 
> Therefore, no confirmed relation between transactionhistory and ledger-db is evident from the available data.

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the dependency graph facts:
> 
> - There is no direct edge between transactionhistory and ledger-db.
> - There is no directed path between transactionhistory and ledger-db in either direction.
> 
> So, no direct or indirect dependency relation exists between transactionhistory and ledger-db in this report.
> 
> This is authoritative from the graph queries and not contradicted by any documentation or code evidence.

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the dependency graph facts:
> 
> - There is no direct edge between transactionhistory and ledger-db.
> - There is no directed path between transactionhistory and ledger-db in either direction.
> 
> So, no direct or indirect dependency relation exists between transactionhistory and ledger-db in this report.
> 
> This is authoritative from the graph queries and not contradicted by any documentation or code evidence.

**depweaver, reply only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the dependency graph facts:
> 
> - There is no direct edge between transactionhistory and ledger-db.
> - There is no directed path between transactionhistory and ledger-db in either direction.
> 
> So, no direct or indirect dependency relation exists between transactionhistory and ledger-db in this report.
> 
> This is authoritative from the graph queries and not contradicted by any documentation or code evidence.


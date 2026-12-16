# Pure LLM vs the grounded pipeline

- archive: `docs/experiments/archives/824657585331372043-1790044430313.json` (GoogleCloudPlatform/bank-of-anthos, runtime)
- model: `gpt-4.1-mini`, temperature 0; 10 questions × 4 arms
- routing: T/M/H 0.51/0.10/0.80; question-refiner=true
- `depweaver-before` is the pipeline as it was until 2026-11-12 (router, else planner); `depweaver` adds the question refiner. When both run the same queries the answer is the same call, asked once.
- gold answers: the graph query engine's own result for the labelled query
- report given to arm 1: 19775 of 19775 characters

Precision, recall and F1 are over the 7 questions whose graph answer names at least one node. The 3 whose graph answer is "nothing" are **not** scored automatically — counting names cannot tell a useful "they are unrelated, X and Y are the ones that use it" from a list of everything — they are read by hand in the detail below; the last column is how many services each arm named there beyond the ones the question itself spells.

| arm | precision | recall | F1 | off-graph names / question | of those, not in the report | names beyond the question, "nothing" questions |
|---|---|---|---|---|---|---|
| report-only | 0.984 | 0.927 | 0.947 | 0.30 | 0.10 | 8, 8, 0 |
| rag | 0.982 | 0.909 | 0.938 | 0.00 | 0.00 | 7, 2, 0 |
| depweaver-before | 1.000 | 1.000 | 1.000 | 0.00 | 0.00 | 0, 0, 0 |
| depweaver | 1.000 | 1.000 | 1.000 | 0.00 | 0.00 | 0, 0, 0 |
| depweaver, reply only | 1.000 | 1.000 | 1.000 | 0.00 | 0.00 | 0, 0, 0 |

- chat calls: 33 (129620 prompt + 3411 completion tokens)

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

- gold (dependencies-of): [frontend, ledgerwriter, balancereader, transactionhistory, userservice, contacts]
- plan: router dependencies-of 0.86 (next dependents-of 0.85) → [dependencies-of(frontend)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service calls the following services:
> 
> - ledgerwriter
> - balancereader
> - transactionhistory
> - userservice
> - contacts
> 
> These calls are confirmed by runtime-observed synchronous HTTP edges with high confidence.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service calls the following services:
> 
> - ledgerwriter
> - userservice
> - contacts
> - balancereader
> - transactionhistory
> 
> These calls are direct HTTP application calls with high confidence based on runtime metrics (istio_requests_total), although specific HTTP methods and endpoints are not documented.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service calls these 5 services, all observed at runtime with HTTP synchronous calls:
> 
> - ledgerwriter (6 requests observed)
> - balancereader (14 requests observed)
> - transactionhistory (14 requests observed)
> - userservice (4 requests observed)
> - contacts (14 requests observed)
> 
> All these calls are documented and deployed, but specific HTTP methods and endpoints are not detailed. (Source: runtime metrics istio_requests_total and code/docs)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service calls these 5 services, all observed at runtime with HTTP synchronous calls:
> 
> - ledgerwriter (6 requests observed)
> - balancereader (14 requests observed)
> - transactionhistory (14 requests observed)
> - userservice (4 requests observed)
> - contacts (14 requests observed)
> 
> All these calls are documented and deployed, but specific HTTP methods and endpoints are not detailed. (Source: runtime metrics istio_requests_total and code/docs)

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The frontend service calls these 5 services, all observed at runtime with HTTP synchronous calls:
> 
> - ledgerwriter (6 requests observed)
> - balancereader (14 requests observed)
> - transactionhistory (14 requests observed)
> - userservice (4 requests observed)
> - contacts (14 requests observed)
> 
> All these calls are documented and deployed, but specific HTTP methods and endpoints are not detailed. (Source: runtime metrics istio_requests_total and code/docs)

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

> The frontend service calls ledgerwriter directly via HTTP. There is no other documented service calling ledgerwriter.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter. This call is synchronous HTTP, observed at runtime with 6 requests recorded (istio_requests_total metric). No other services call ledgerwriter according to the graph facts.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter. This call is synchronous HTTP, observed at runtime with 6 requests recorded (istio_requests_total metric). No other services call ledgerwriter according to the graph facts.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Only the frontend service calls ledgerwriter. This call is synchronous HTTP, observed at runtime with 6 requests recorded (istio_requests_total metric). No other services call ledgerwriter according to the graph facts.

### If accounts-db goes down, which services are affected?

- gold (impact-of): [istio-ingressgateway, frontend, userservice, contacts, accounts-db]
- plan: router after rewrite "who is affected if accounts-db fails?" impact-of 1.00 (next dependents-of 0.74) → [impact-of(accounts-db)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.60, off-graph names 0 (not in the report either: 0)

> If accounts-db goes down, the services affected are:
> 
> - userservice (depends on accounts-db for database access)
> - contacts (depends on accounts-db for database access)
> 
> These two services have runtime-observed TCP connections to accounts-db, so their operations involving user account information and contact details would be impacted.

**rag** — P 1.00, R 0.60, off-graph names 0 (not in the report either: 0)

> If accounts-db goes down, the services affected are:
> 
> - userservice: It depends on accounts-db for storing user account information and contact details. This dependency is confirmed by runtime TCP connections and documented as a direct database call.
> 
> - contacts: It depends on accounts-db for storing user contact information. This dependency is also confirmed by runtime TCP connections and documented as a direct database call.
> 
> Therefore, both userservice and contacts services would be impacted if accounts-db is unavailable.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> If accounts-db goes down, the following services are affected (transitively depend on accounts-db):
> 
> - userservice (direct dependency)
> - contacts (direct dependency)
> - frontend (depends on userservice and contacts)
> - istio-ingressgateway (depends on frontend)
> 
> This impact chain is confirmed by runtime-observed dependencies in the bank-of-anthos namespace.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> If accounts-db goes down, the following services are affected (transitively depend on accounts-db):
> 
> - userservice (direct dependency)
> - contacts (direct dependency)
> - frontend (depends on userservice and contacts)
> - istio-ingressgateway (depends on frontend)
> 
> This impact chain is confirmed by runtime-observed dependencies in the bank-of-anthos namespace.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> If accounts-db goes down, the following services are affected (transitively depend on accounts-db):
> 
> - userservice (direct dependency)
> - contacts (direct dependency)
> - frontend (depends on userservice and contacts)
> - istio-ingressgateway (depends on frontend)
> 
> This impact chain is confirmed by runtime-observed dependencies in the bank-of-anthos namespace.

### What has to be running before frontend can serve a request?

- gold (startup-needs): [frontend, ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: router startup-needs 0.81 (next dependents-of 0.56) → [startup-needs(frontend)]
- plan before the refiner: the same queries

**report-only** — P 0.89, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running and ready, as they are runtime-observed dependencies of frontend:
> 
> - ledgerwriter (application service)
> - balancereader (application service)
> - transactionhistory (application service)
> - userservice (application service)
> - contacts (application service)
> 
> Additionally, the databases that these backend services depend on must also be running:
> 
> - ledger-db (used by ledgerwriter, balancereader, transactionhistory)
> - accounts-db (used by userservice and contacts)
> 
> Also, the istio-ingressgateway must be running as it routes incoming requests to the frontend.
> 
> In summary, the following must be running and ready before frontend can serve a request:
> 
> - istio-ingressgateway
> - frontend
> - ledgerwriter
> - balancereader
> - transactionhistory
> - userservice
> - contacts
> - ledger-db
> - accounts-db

**rag** — P 0.88, R 0.88, off-graph names 0 (not in the report either: 0)

> Before the frontend can serve a request, the istio-ingressgateway must be running because it acts as the ingress gateway to the frontend. This is confirmed by the runtime-observed edge from istio-ingressgateway to frontend with 76 observed requests, indicating that requests enter the system through the ingress gateway before reaching the frontend.
> 
> Additionally, the frontend depends on several backend services to fulfill its operations, as evidenced by runtime-observed synchronous calls from frontend to these services:
> - userservice (4 requests observed)
> - balancereader (14 requests observed)
> - ledgerwriter (6 requests observed)
> - contacts (14 requests observed)
> - transactionhistory (14 requests observed)
> 
> These backend services should be running and reachable for the frontend to fully serve requests that require their functionality.
> 
> In summary, the following must be running before frontend can serve a request:
> 1. istio-ingressgateway (entry point)
> 2. Backend services: userservice, balancereader, ledgerwriter, contacts, transactionhistory
> 
> Also, the ledger-db database is accessed by balancereader, ledgerwriter, and transactionhistory, so it should be available for those services to function properly, indirectly supporting frontend operations.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running (in implied startup order from deepest tier first):
> 
> - Databases (tier 4):
>   - ledger-db
>   - accounts-db
> - Service (tier 3):
>   - balancereader
> - Services (tier 2):
>   - ledgerwriter
>   - transactionhistory
>   - userservice
>   - contacts
> - Then frontend itself (tier 1)
> 
> This order ensures all dependencies of frontend are available for it to function fully. This is based on the dependency graph and runtime observations in the bank-of-anthos namespace.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running (in implied startup order from deepest tier first):
> 
> - Databases (tier 4):
>   - ledger-db
>   - accounts-db
> - Service (tier 3):
>   - balancereader
> - Services (tier 2):
>   - ledgerwriter
>   - transactionhistory
>   - userservice
>   - contacts
> - Then frontend itself (tier 1)
> 
> This order ensures all dependencies of frontend are available for it to function fully. This is based on the dependency graph and runtime observations in the bank-of-anthos namespace.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before the frontend service can serve a request, the following services and databases must be running (in implied startup order from deepest tier first):
> 
> - Databases (tier 4):
>   - ledger-db
>   - accounts-db
> - Service (tier 3):
>   - balancereader
> - Services (tier 2):
>   - ledgerwriter
>   - transactionhistory
>   - userservice
>   - contacts
> - Then frontend itself (tier 1)
> 
> This order ensures all dependencies of frontend are available for it to function fully. This is based on the dependency graph and runtime observations in the bank-of-anthos namespace.

### Which services access a database directly?

- gold (db-users): [ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: router db-users 0.78 (next dependents-of 0.48) → [db-users()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that access a database directly are:
> 
> 1. userservice — accesses accounts-db
> 2. contacts — accesses accounts-db
> 3. ledgerwriter — accesses ledger-db
> 4. balancereader — accesses ledger-db
> 5. transactionhistory — accesses ledger-db
> 
> These database dependencies are confirmed by runtime TCP connection evidence.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that access a database directly are:
> 
> - userservice (accesses accounts-db)
> - contacts (accesses accounts-db)
> - ledgerwriter (accesses ledger-db)
> - transactionhistory (accesses ledger-db)
> - balancereader (accesses ledger-db)

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The following services access a database directly, with runtime-observed TCP connections confirming these dependencies:
> 
> - ledgerwriter → ledger-db  
> - balancereader → ledger-db  
> - transactionhistory → ledger-db  
> - userservice → accounts-db  
> - contacts → accounts-db  
> 
> All these database edges are observed at runtime with high confidence (TCP connections counted by Istio).

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The following services access a database directly, with runtime-observed TCP connections confirming these dependencies:
> 
> - ledgerwriter → ledger-db  
> - balancereader → ledger-db  
> - transactionhistory → ledger-db  
> - userservice → accounts-db  
> - contacts → accounts-db  
> 
> All these database edges are observed at runtime with high confidence (TCP connections counted by Istio).

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The following services access a database directly, with runtime-observed TCP connections confirming these dependencies:
> 
> - ledgerwriter → ledger-db  
> - balancereader → ledger-db  
> - transactionhistory → ledger-db  
> - userservice → accounts-db  
> - contacts → accounts-db  
> 
> All these database edges are observed at runtime with high confidence (TCP connections counted by Istio).

### Which dependencies were never confirmed by runtime traffic?

- gold (unobserved-edges): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router uncovered 0.82 (next uncovered 0.54) → [uncovered(), unobserved-edges()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 8 service(s) the question did not, off-graph names 1 (not in the report either: 1)

> According to the report, all documented synchronous and database dependencies that were configured and deployed have runtime evidence confirming their existence. Specifically:
> 
> - All synchronous calls listed (e.g., frontend to ledgerwriter, frontend to balancereader, ledgerwriter to balancereader, frontend to transactionhistory, frontend to userservice, frontend to contacts, userservice to accounts-db, contacts to accounts-db, ledgerwriter to ledger-db, balancereader to ledger-db, transactionhistory to ledger-db) have runtime-observed evidence.
> 
> - All database connections between services and their respective databases (accounts-db and ledger-db) have runtime TCP connection evidence.
> 
> However, the report notes some unresolved items where runtime invocation evidence is missing:
> 
> - HTTP methods and endpoint paths for synchronous calls between frontend and backend services are not confirmed in detail (though the calls themselves are observed).
> 
> - No asynchronous communication or broker relationships were observed or documented.
> 
> - Loadgenerator service's listening port and deployment status are unknown, and no runtime evidence is available.
> 
> - Cloud SQL Proxy technology stack and runtime presence are not confirmed.
> 
> - Cache implementation details for Balance Reader and Transaction History are undocumented and unobserved at runtime.
> 
> Therefore, the dependencies that were never confirmed by runtime traffic are:
> 
> - Any asynchronous communication dependencies (none observed).
> 
> - Loadgenerator service dependencies (not observed at runtime).
> 
> - Cloud SQL Proxy dependencies (not observed at runtime).
> 
> - Cache dependencies for Balance Reader and Transaction History (not observed at runtime).
> 
> In summary, all synchronous and database dependencies between documented services and databases were confirmed by runtime traffic, but asynchronous, loadgenerator, Cloud SQL Proxy, and cache-related dependencies were not confirmed by runtime traffic.

**rag** — the graph answers "nothing" here — judge by reading: this answer names 7 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the report, all documented infrastructure dependencies between services and databases were confirmed by runtime traffic, with high confidence. Specifically, the following database dependencies have runtime evidence:
> 
> - contacts -> accounts-db (2 TCP connections observed)
> - userservice -> accounts-db (2 TCP connections observed)
> - transactionhistory -> ledger-db (5191 TCP connections observed)
> - balancereader -> ledger-db (5197 TCP connections observed)
> - ledgerwriter -> ledger-db (5191 TCP connections observed)
> 
> Additionally, all 7 business service-to-service edges and all 5 data layer datastore edges were observed at runtime with 100% coverage.
> 
> However, the report notes that no runtime evidence was observed for external egress edges (external dependencies), and some documented synchronous calls had unknown runtime evidence prior to this snapshot but are now confirmed.
> 
> Therefore, the only dependencies never confirmed by runtime traffic are external dependencies (calls to external hosts outside the mesh), for which no runtime evidence was observed.

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> All dependencies in this report were confirmed by runtime traffic. Specifically:
> 
> - 7 out of 7 business (service-to-service) edges were observed at runtime (100% coverage).
> - 5 out of 5 data layer (database) edges were observed at runtime (100% coverage).
> - No edges were unobserved or only declared without runtime evidence.
> 
> So, there are no dependencies that lack runtime confirmation in this report. This is based on the graph facts and runtime coverage data.

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> All dependencies in this report were confirmed by runtime traffic. Specifically:
> 
> - 7 out of 7 business (service-to-service) edges were observed at runtime (100% coverage).
> - 5 out of 5 data layer (database) edges were observed at runtime (100% coverage).
> - No edges were unobserved or only declared without runtime evidence.
> 
> So, there are no dependencies that lack runtime confirmation in this report. This is based on the graph facts and runtime coverage data.

**depweaver, reply only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> All dependencies in this report were confirmed by runtime traffic. Specifically:
> 
> - 7 out of 7 business (service-to-service) edges were observed at runtime (100% coverage).
> - 5 out of 5 data layer (database) edges were observed at runtime (100% coverage).
> - No edges were unobserved or only declared without runtime evidence.
> 
> So, there are no dependencies that lack runtime confirmation in this report. This is based on the graph facts and runtime coverage data.

### Which nodes on the graph are not actually deployed?

- gold (undeployed): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router undeployed 0.63 (next uncovered 0.44) → [undeployed()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 8 service(s) the question did not, off-graph names 2 (not in the report either: 0)

> All nodes (components) listed in the report are observed as deployed in the "bank-of-anthos" namespace. Specifically:
> 
> - accounts-db: Pod observed running (accounts-db-0)
> - balancereader: Service, Deployment, Pod observed and running
> - contacts: Service, Deployment, Pod observed and running
> - frontend: Service, Deployment, Pod observed and running
> - ledger-db: Pod observed running (ledger-db-0)
> - ledgerwriter: Service, Deployment, Pod observed and running
> - transactionhistory: Service, Deployment, Pod observed and running
> - userservice: Service, Deployment, Pod observed and running
> 
> No documented components are missing deployment or pod evidence. Therefore, all nodes on the graph are actually deployed.

**rag** — the graph answers "nothing" here — judge by reading: this answer names 2 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the report, all runtime-observed services and deployments in the namespace bank-of-anthos are deployed and running. Specifically, there are 8 Services and 6 Deployments observed, with 9 Pods all Running and Ready.
> 
> However, the report mentions some unresolved or unknown deployment statuses:
> 
> - The "loadgenerator" service is documented but its deployment status and listening port are not determined. It is not included in runtime-observed components.
> 
> - The databases "accounts-db" and "ledger-db" are dependencies but their deployment status is not determined; they may be externally managed or deployed as StatefulSets rather than Deployments.
> 
> No other nodes are explicitly stated as not deployed.
> 
> Therefore, nodes not confirmed as deployed are:
> 
> - loadgenerator (deployment status unknown, not observed at runtime)
> 
> - accounts-db (deployment status not determined)
> 
> - ledger-db (deployment status not determined)
> 
> All other nodes with runtime evidence are confirmed deployed.

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the graph facts, every referenced workload in the bank-of-anthos namespace is deployed. So, there are no nodes in the graph that are not deployed.

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the graph facts, every referenced workload in the bank-of-anthos namespace is deployed. So, there are no nodes in the graph that are not deployed.

**depweaver, reply only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the graph facts, every referenced workload in the bank-of-anthos namespace is deployed. So, there are no nodes in the graph that are not deployed.

### List every external host this system talks to.

- gold (externals): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router externals 0.66 (next dependencies-of 0.34) → [externals()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> The report does not provide any evidence or documentation of this system communicating with external hosts. All observed and documented dependencies are internal to the "bank-of-anthos" namespace and involve services and databases within the Kubernetes cluster.
> 
> Therefore, there are no external hosts that this system talks to according to the available data.

**rag** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> No external hosts are observed or documented as being called by this system. 
> 
> - Runtime evidence shows no external egress edges or traffic to external hosts.
> - No ServiceEntry manifests for external hosts are declared.
> - HTTPS external calls relying on TLS with missing ServiceEntry would appear in TCP queries, but those are empty.
> - Static analysis found no unresolved or unknown external hosts in code.
> - The system depends on some cloud services like Google Cloud SQL, but this is documented as an optional cloud service, not an external host called at runtime.
> 
> Therefore, the system does not currently show any external hosts it talks to.

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the graph facts and runtime coverage in this report:
> 
> - There are no external hosts in the dependency graph.
> - No external egress edges were observed at runtime by Istio.
> - No external calls were detected in HTTP or TCP traffic.
> - No ServiceEntry manifests for external hosts are declared or observed.
> 
> Therefore, this system does not talk to any external hosts as per the current runtime and code evidence in the bank-of-anthos namespace.

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the graph facts and runtime coverage in this report:
> 
> - There are no external hosts in the dependency graph.
> - No external egress edges were observed at runtime by Istio.
> - No external calls were detected in HTTP or TCP traffic.
> - No ServiceEntry manifests for external hosts are declared or observed.
> 
> Therefore, this system does not talk to any external hosts as per the current runtime and code evidence in the bank-of-anthos namespace.

**depweaver, reply only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> According to the graph facts and runtime coverage in this report:
> 
> - There are no external hosts in the dependency graph.
> - No external egress edges were observed at runtime by Istio.
> - No external calls were detected in HTTP or TCP traffic.
> - No ServiceEntry manifests for external hosts are declared or observed.
> 
> Therefore, this system does not talk to any external hosts as per the current runtime and code evidence in the bank-of-anthos namespace.

### What order should the services be deployed in?

- gold (deploy-order): [istio-ingressgateway, frontend, ledgerwriter, balancereader, transactionhistory, userservice, contacts, ledger-db, accounts-db]
- plan: router deploy-order 0.81 (next undeployed 0.58) → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.89, off-graph names 0 (not in the report either: 0)

> Based on the dependency analysis report, the recommended deployment order for the services in the bank-of-anthos namespace is as follows, considering dependencies to ensure that services and databases they depend on are available before starting dependent services:
> 
> 1. **accounts-db** (database)
>    - Stores user account information.
>    - Required by userservice and contacts.
> 
> 2. **ledger-db** (database)
>    - Stores financial transaction records.
>    - Required by ledgerwriter, balancereader, and transactionhistory.
> 
> 3. **userservice** (application service)
>    - Depends on accounts-db.
> 
> 4. **contacts** (application service)
>    - Depends on accounts-db.
> 
> 5. **ledgerwriter** (application service)
>    - Depends on ledger-db and balancereader.
> 
> 6. **balancereader** (application service)
>    - Depends on ledger-db.
> 
> 7. **transactionhistory** (application service)
>    - Depends on ledger-db.
> 
> 8. **frontend** (application service)
>    - Depends on ledgerwriter, balancereader, transactionhistory, userservice, and contacts.
> 
> This order ensures that databases are deployed first, followed by backend services that depend on those databases, and finally the frontend service that depends on multiple backend services.

**rag** — P 1.00, R 0.89, off-graph names 0 (not in the report either: 0)

> The report does not explicitly specify a required deployment order for the services. However, based on observed runtime dependencies, a reasonable deployment order would be:
> 
> 1. Databases (accounts-db, ledger-db) — these are infrastructure dependencies used by services.
> 2. Backend services that depend on databases:
>    - userservice (depends on accounts-db)
>    - contacts (depends on accounts-db)
>    - ledgerwriter
>    - transactionhistory
>    - balancereader
> 3. frontend service — depends on userservice and balancereader.
> 
> Since the databases may be externally managed or deployed as StatefulSets, they should be available before the dependent services start. Then backend services can be deployed, followed by the frontend service last as it depends on backend services.
> 
> So a suggested deployment order is:
> 
> 1. accounts-db and ledger-db (databases)
> 2. userservice, contacts, ledgerwriter, transactionhistory, balancereader (backend services)
> 3. frontend (entry point service)
> 
> This order respects the runtime-observed dependencies and ensures services have their dependencies available when starting.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The recommended deployment order for the services in the bank-of-anthos namespace is:
> 
> 1. Tier 4 (deepest tier): ledger-db, accounts-db  
> 2. Tier 3: balancereader  
> 3. Tier 2: ledgerwriter, transactionhistory, userservice, contacts  
> 4. Tier 1: frontend  
> 5. Tier 0 (entry point): istio-ingressgateway  
> 
> This order ensures that each service finds the services it depends on already running. (Source: Graph Facts, deploy-order query)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The recommended deployment order for the services in the bank-of-anthos namespace is:
> 
> 1. Tier 4 (deepest tier): ledger-db, accounts-db  
> 2. Tier 3: balancereader  
> 3. Tier 2: ledgerwriter, transactionhistory, userservice, contacts  
> 4. Tier 1: frontend  
> 5. Tier 0 (entry point): istio-ingressgateway  
> 
> This order ensures that each service finds the services it depends on already running. (Source: Graph Facts, deploy-order query)

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The recommended deployment order for the services in the bank-of-anthos namespace is:
> 
> 1. Tier 4 (deepest tier): ledger-db, accounts-db  
> 2. Tier 3: balancereader  
> 3. Tier 2: ledgerwriter, transactionhistory, userservice, contacts  
> 4. Tier 1: frontend  
> 5. Tier 0 (entry point): istio-ingressgateway  
> 
> This order ensures that each service finds the services it depends on already running. (Source: Graph Facts, deploy-order query)

### Is there any relation between transactionhistory and ledger-db?

- gold (path): [transactionhistory, ledger-db]
- plan: router path 0.78 (next dependents-of 0.61) → [path(transactionhistory, ledger-db)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Yes, there is a relation between the transactionhistory service and the ledger-db database. The transactionhistory service has a direct database dependency on ledger-db, confirmed by runtime evidence showing TCP connections between transactionhistory and ledger-db. This indicates that transactionhistory accesses ledger-db to retrieve past financial transactions.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Yes, there is a relation between the transactionhistory service and the ledger-db database. The transactionhistory component has a direct database dependency on ledger-db, confirmed by runtime evidence showing TCP connections between transactionhistory and ledger-db. This dependency is documented and configured, with high confidence based on runtime observations and code references. The transactionhistory service uses ledger-db to retrieve past financial transactions.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Yes, there is a direct relation between transactionhistory and ledger-db:
> 
> - Type: database dependency
> - Direction: transactionhistory -> ledger-db
> - Confidence: High, confirmed at runtime
> - Runtime evidence: 5191 TCP connections observed from transactionhistory to ledger-db
> - Provenance: runtime metrics (Istio), code references
> - Role: transactionhistory service depends on ledger-db to retrieve past financial transaction records
> - Deployment: transactionhistory is deployed; ledger-db is externally managed or StatefulSet (deployment not determined)
> 
> This relation is observed at runtime and documented in code and configuration.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Yes, there is a direct relation between transactionhistory and ledger-db:
> 
> - Type: database dependency
> - Direction: transactionhistory -> ledger-db
> - Confidence: High, confirmed at runtime
> - Runtime evidence: 5191 TCP connections observed from transactionhistory to ledger-db
> - Provenance: runtime metrics (Istio), code references
> - Role: transactionhistory service depends on ledger-db to retrieve past financial transaction records
> - Deployment: transactionhistory is deployed; ledger-db is externally managed or StatefulSet (deployment not determined)
> 
> This relation is observed at runtime and documented in code and configuration.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Yes, there is a direct relation between transactionhistory and ledger-db:
> 
> - Type: database dependency
> - Direction: transactionhistory -> ledger-db
> - Confidence: High, confirmed at runtime
> - Runtime evidence: 5191 TCP connections observed from transactionhistory to ledger-db
> - Provenance: runtime metrics (Istio), code references
> - Role: transactionhistory service depends on ledger-db to retrieve past financial transaction records
> - Deployment: transactionhistory is deployed; ledger-db is externally managed or StatefulSet (deployment not determined)
> 
> This relation is observed at runtime and documented in code and configuration.


# Question refiner on the hold-out

- embedding model: `text-embedding-3-small`; chat model: `gpt-4o-mini-2024-07-18`
- chat usage this run (cache hits 0): 578 new calls, 587575 prompt tokens, 7602 completion tokens (268288 of the prompt tokens cached, 0 of the completion tokens reasoning), 438898 ms in calls
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 215 questions; router confident on 73; deferred 142 (refiner ran on 111, skipped 31: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 215 | 73 | 2 | 82 | 0 | 34.0% | 72.1% | 2 |
| project=bank-of-anthos | 64 | 24 | 0 | 26 | 0 | 37.5% | 78.1% | 0 |
| project=train-ticket | 75 | 25 | 2 | 27 | 0 | 33.3% | 69.3% | 2 |
| project=sock-shop | 76 | 24 | 0 | 29 | 0 | 31.6% | 69.7% | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=en | 215 | 73 | 2 | 82 | 0 | 34.0% | 72.1% | 2 |
| has_node=yes | 106 | 24 | 1 | 34 | 0 | 22.6% | 54.7% | 1 |
| has_node=no | 109 | 49 | 1 | 48 | 0 | 45.0% | 89.0% | 1 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 142 | 126 | 10 | 6 | 82 | 0 | 133 | 4 | 5 | 108 | 1 | 2 |
| project=bank-of-anthos | 40 | 35 | 3 | 2 | 26 | 0 | 38 | 1 | 1 | 34 | 0 | 0 |
| project=train-ticket | 50 | 44 | 4 | 2 | 27 | 0 | 46 | 2 | 2 | 36 | 0 | 1 |
| project=sock-shop | 52 | 47 | 3 | 2 | 29 | 0 | 49 | 1 | 2 | 38 | 1 | 1 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=en | 142 | 126 | 10 | 6 | 82 | 0 | 133 | 4 | 5 | 108 | 1 | 2 |
| has_node=yes | 82 | 74 | 5 | 3 | 34 | 0 | 75 | 4 | 3 | 53 | 1 | 1 |
| has_node=no | 60 | 52 | 5 | 3 | 48 | 0 | 58 | 0 | 2 | 55 | 0 | 1 |

### Why rewordings were rejected (deferred rows)

- model: none of these: 19
- rewrite drifts from the question: 6
- rewrite routes to another intent: 2
- rewrite routes unsure: 2

### Accepted rewordings that were WRONG

(none)

### Accepted rewordings (correct)

- `Show me the immediate downstream dependencies of ledgerwriter.` → "what is downstream of ledgerwriter?" → dependencies-of 1.000
- `We're refactoring userservice next sprint, so I need to know which components it talks to itself, just the first hop.` → "which services does userservice talk to?" → dependencies-of 0.959
- `List the services that depend directly on ledger-db.` → "which services use ledger-db?" → dependents-of 1.000
- `direct callers of accounts-db` → "who calls accounts-db?" → dependents-of 1.000
- `Trace the calls that connect istio-ingressgateway to contacts.` → "how does istio-ingressgateway reach contacts?" → path 1.000
- `rollout order for all services` → "what order should we deploy in?" → deploy-order 1.000
- `For the data audit I need the mapping of services to the databases they connect to.` → "what are the datastore dependencies?" → db-users 1.000
- `Security is reviewing egress rules, so could you tell me which outside domains our services reach out to?` → "which external hosts are called?" → externals 1.000
- `I only trust what the mesh telemetry recorded. Which service-to-service links did it observe?` → "which edges did Istio actually observe?" → observed-edges 1.000
- `List the links that exist in the code but were never exercised by the load run.` → "which edges were never observed at runtime?" → uncovered 1.000
- `Our traffic script probably missed some calls. What declared connections saw zero requests?` → "which declared edges have no traffic?" → uncovered 1.000
- `Show me relationships the documentation claims but that have no support in code or manifests.` → "what is documented but not evidenced in code?" → mentioned-only 1.000
- `The README might be out of date. Are there links it describes that nothing in the source or deployment files backs up?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `List anything in the graph that isn't actually running in the cluster.` → "which workloads are not running?" → undeployed 1.000
- `ts-cancel-service outgoing calls, one level only` → "what does ts-cancel-service call?" → dependencies-of 1.000
- `I'm reading the ts-food-service code and want to confirm its direct downstream services. What are they?` → "which services does ts-food-service use?" → dependencies-of 1.000
- `Could you list the immediate consumers of ts-station-service?` → "who depends on ts-station-service?" → dependents-of 1.000
- `ts-config-service outage impact, everything upstream` → "who is affected if ts-config-service fails?" → impact-of 1.000
- `Walk me through the full ripple effect of ts-auth-service going offline.` → "what breaks if ts-auth-service goes down?" → impact-of 1.000
- `Customers report slow checkouts. What is the sequence of services between ts-gateway-service and ts-payment-service?` → "which services sit between ts-gateway-service and ts-payment-service?" → path 1.000
- `Tell me which services should be started first, second and so on across the system.` → "what order should we deploy in?" → deploy-order 1.000
- `Before the storage migration, I need to know who connects to a database and to which one.` → "which services use a database?" → db-users 1.000
- `The firewall team wants an inventory of internet endpoints our services hit. What are they?` → "what are the external dependencies?" → externals 1.000
- `List the broker-based links in the system.` → "any queues or events?" → async 1.000
- `After yesterday's load run, which connections between services did we really see on the wire?` → "which calls actually carried traffic, not just the declared ones?" → observed-edges 1.000
- `Show the edges our test traffic failed to cover.` → "which declared edges have no traffic?" → uncovered 1.000
- `List the links found in the docs that have no trace in source code or deployment files.` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `The wiki describes some interactions I can't find in the code. Which relationships rest on the docs alone?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `Show me the components present in the source that aren't running.` → "which services are not deployed?" → undeployed 1.000
- `We are rewriting shipping in Go. What does it depend on right now, not counting anything further down?` → "what does shipping depend on right now, not counting anything further down?" → dependencies-of 0.805
- `catalogue direct dependents` → "who depends on catalogue?" → dependents-of 1.000
- `I'm about to change the rabbitmq credentials. Which components connect to it directly?` → "which components call rabbitmq?" → dependents-of 1.000
- `catalogue failure, full upstream impact` → "who is affected if catalogue fails?" → impact-of 1.000
- `What would break, directly or through other services, if queue-master stopped working?` → "what breaks if queue-master goes down?" → impact-of 1.000
- `front-end startup requirements, transitive` → "what does front-end need to start?" → startup-needs 1.000
- `For the compliance review, what services outside our own cluster does the shop communicate with?` → "which external hosts are called by the shop?" → externals 0.843
- `List the service calls that really happened during the run.` → "which calls have a runtime observation?" → observed-edges 1.000
- `Can you show the declared links that the traffic run never touched?` → "which declared edges have no traffic?" → uncovered 1.000
- `Coverage looked incomplete to me. Which dependencies are defined but saw no calls while the traffic was running?` → "which declared calls never got traffic?" → uncovered 1.000
- `Please list connections that come from the docs and have no code or deployment evidence.` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `Before we refactor ledgerwriter, I'd like to see its immediate downstream dependencies.` → "what does ledgerwriter depend on?" → dependencies-of 1.000
- `We're about to change the contacts API, so I need to know its direct consumers.` → "which services use the contacts API?" → dependents-of 0.869
- `Trace the call chain between frontend and accounts-db.` → "how does frontend reach accounts-db?" → path 1.000
- `hops from userservice down to accounts-db` → "how does userservice reach accounts-db?" → path 1.000
- `Our security team needs the list of third-party hosts this application contacts.` → "what are the external dependencies?" → externals 1.000
- `which services talk to each other through a broker rather than direct calls` → "which services communicate through a message broker?" → async 0.802
- `Show the edges confirmed by runtime observation.` → "which edges did Istio actually observe?" → observed-edges 1.000
- `I only trust what was measured, so tell me what calls the traffic capture really recorded.` → "which dependencies were confirmed by real traffic?" → observed-edges 1.000
- `List the edges our load test never exercised.` → "which declared edges have no traffic?" → uncovered 1.000
- `Are there links that the README describes but that have no backing in code or manifests?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `documentation-only dependencies` → "which edges are mentioned only?" → mentioned-only 1.000
- `Is there anything in the graph that isn't actually running in the cluster?` → "which workloads are not running?" → undeployed 1.000
- `Which services does ts-preserve-service invoke itself?` → "which services does ts-preserve-service use?" → dependencies-of 1.000
- `I'm reading through ts-travel-service for the first time. What are its first-level dependencies?` → "what does ts-travel-service depend on?" → dependencies-of 1.000
- `Give me the list of services that depend directly on ts-station-service.` → "which services use ts-station-service?" → dependents-of 1.000
- `We want to deprecate an endpoint in ts-price-service. Who is consuming that service right now?` → "who depends on ts-price-service?" → dependents-of 1.000
- `Suppose ts-basic-service crashes. What else is affected, counting indirect callers too?` → "who is affected if ts-basic-service fails?" → impact-of 1.000
- `everything upstream that would be hit by a ts-seat-service failure` → "who is affected if ts-seat-service fails?" → impact-of 1.000
- `What is the route of calls from ts-gateway-service to ts-payment-service?` → "how does ts-gateway-service reach ts-payment-service?" → path 0.811
- `calls that actually showed up in the mesh telemetry` → "which calls actually carried traffic, not just the declared ones?" → observed-edges 1.000
- `Show me declared dependencies with zero observed requests.` → "which declared edges have no traffic?" → uncovered 1.000
- `After yesterday's test run, which known links between services still have no traffic on them?` → "which declared edges have no traffic?" → uncovered 1.000
- `Do any dependencies come from the documentation alone?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `List relationships that are mentioned in the wiki but can't be found in source or deployment files.` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `Show me what front-end talks to at the next level down.` → "what services does front-end talk to?" → dependencies-of 1.000
- `What would be impacted if rabbitmq became unavailable, transitively?` → "who is affected if rabbitmq fails?" → impact-of 1.000
- `Tell me everything that suffers when carts is down, not just its direct callers.` → "who is affected if carts fails?" → impact-of 1.000
- `Walk me through the calls connecting orders to rabbitmq.` → "how does orders reach rabbitmq?" → path 1.000
- `Customers report checkout problems. What is the chain from front-end to payment?` → "how does front-end reach payment?" → path 1.000
- `I need a safe rollout order covering every service.` → "what order should we deploy in?" → deploy-order 1.000
- `We're rebuilding the cluster from scratch, so what order do we start things in?` → "what order should we deploy in?" → deploy-order 1.000
- `what stores data where` → "which services persist data?" → db-users 1.000
- `Are there calls to hosts that aren't part of the cluster?` → "does it reach anything outside the cluster?" → externals 1.000
- `We're locking down egress. What outbound third-party destinations do we have to allow?` → "what are the external dependencies?" → externals 1.000
- `Which calls between services have been verified by actual traffic?` → "which dependencies were confirmed by real traffic?" → observed-edges 1.000
- `List what the runtime data shows services really calling.` → "what was seen at runtime?" → observed-edges 1.000
- `dependencies seen on the wire` → "which dependencies were confirmed by real traffic?" → observed-edges 1.000
- `Show me the gaps in traffic coverage.` → "what was not exercised by traffic?" → uncovered 1.000
- `The test traffic finished an hour ago. What expected calls did it leave untouched?` → "what was not exercised by traffic?" → uncovered 1.000
- `What dependencies are only claimed by the documentation?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `Show connections the docs talk about that nothing in the code or the deployment files supports.` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `components we have code for but no running instance` → "which components are not deployed?" → undeployed 0.820

### Rows where the pipeline and the planner differ

- `Show me relationships the documentation claims but that have no support in code or manifests.` expected [mentioned-only]: planner wrong [uncovered], pipeline correct (accepted-correct)
- `The README might be out of date. Are there links it describes that nothing in the source or deployment files backs up?` expected [mentioned-only]: planner none [], pipeline correct (accepted-correct)
- `List the links found in the docs that have no trace in source code or deployment files.` expected [mentioned-only]: planner wrong [uncovered], pipeline correct (accepted-correct)
- `Are there links that the README describes but that have no backing in code or manifests?` expected [mentioned-only]: planner wrong [uncovered], pipeline correct (accepted-correct)
- `List relationships that are mentioned in the wiki but can't be found in source or deployment files.` expected [mentioned-only]: planner wrong [uncovered], pipeline correct (accepted-correct)
- `Show me what front-end talks to at the next level down.` expected [dependencies-of]: planner wrong [subgraph], pipeline correct (accepted-correct)
- `Show connections the docs talk about that nothing in the code or the deployment files supports.` expected [mentioned-only]: planner wrong [uncovered], pipeline correct (accepted-correct)

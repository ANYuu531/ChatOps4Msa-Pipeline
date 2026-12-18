# Question refiner on the hold-out

- embedding model: `text-embedding-3-small`; chat model: `gpt-4.1-mini`
- chat usage this run (cache hits 0): 567 new calls, 575926 prompt tokens, 7181 completion tokens (210432 of the prompt tokens cached, 0 of the completion tokens reasoning), 483381 ms in calls
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 215 questions; router confident on 73; deferred 142 (refiner ran on 111, skipped 31: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 215 | 73 | 2 | 86 | 0 | 34.0% | 74.0% | 2 |
| project=bank-of-anthos | 64 | 24 | 0 | 24 | 0 | 37.5% | 75.0% | 0 |
| project=train-ticket | 75 | 25 | 2 | 27 | 0 | 33.3% | 69.3% | 2 |
| project=sock-shop | 76 | 24 | 0 | 35 | 0 | 31.6% | 77.6% | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=en | 215 | 73 | 2 | 86 | 0 | 34.0% | 74.0% | 2 |
| has_node=yes | 106 | 24 | 1 | 38 | 0 | 22.6% | 58.5% | 1 |
| has_node=no | 109 | 49 | 1 | 48 | 0 | 45.0% | 89.0% | 1 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 142 | 134 | 3 | 5 | 86 | 0 | 137 | 0 | 5 | 111 | 0 | 0 |
| project=bank-of-anthos | 40 | 38 | 1 | 1 | 24 | 0 | 39 | 0 | 1 | 34 | 0 | 0 |
| project=train-ticket | 50 | 47 | 1 | 2 | 27 | 0 | 48 | 0 | 2 | 37 | 0 | 0 |
| project=sock-shop | 52 | 49 | 1 | 2 | 35 | 0 | 50 | 0 | 2 | 40 | 0 | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=en | 142 | 134 | 3 | 5 | 86 | 0 | 137 | 0 | 5 | 111 | 0 | 0 |
| has_node=yes | 82 | 78 | 1 | 3 | 38 | 0 | 79 | 0 | 3 | 55 | 0 | 0 |
| has_node=no | 60 | 56 | 2 | 2 | 48 | 0 | 58 | 0 | 2 | 56 | 0 | 0 |

### Why rewordings were rejected (deferred rows)

- model: none of these: 17
- rewrite routes to another intent: 1
- rewrite drifts from the question: 5
- rewrite routes unsure: 2

### Accepted rewordings that were WRONG

(none)

### Accepted rewordings (correct)

- `Show me the immediate downstream dependencies of ledgerwriter.` → "what is downstream of ledgerwriter?" → dependencies-of 1.000
- `We're refactoring userservice next sprint, so I need to know which components it talks to itself, just the first hop.` → "which services does userservice use?" → dependencies-of 1.000
- `List the services that depend directly on ledger-db.` → "which services use ledger-db?" → dependents-of 1.000
- `direct callers of accounts-db` → "who calls accounts-db?" → dependents-of 1.000
- `Trace the calls that connect istio-ingressgateway to contacts.` → "how does istio-ingressgateway reach contacts?" → path 1.000
- `rollout order for all services` → "what order should we deploy in?" → deploy-order 1.000
- `For the data audit I need the mapping of services to the databases they connect to.` → "which services use a database?" → db-users 1.000
- `Security is reviewing egress rules, so could you tell me which outside domains our services reach out to?` → "which external hosts are called?" → externals 1.000
- `I only trust what the mesh telemetry recorded. Which service-to-service links did it observe?` → "which edges did Istio actually observe?" → observed-edges 1.000
- `List the links that exist in the code but were never exercised by the load run.` → "which edges were never observed at runtime?" → uncovered 1.000
- `Our traffic script probably missed some calls. What declared connections saw zero requests?` → "which declared calls never got traffic?" → uncovered 1.000
- `Show me relationships the documentation claims but that have no support in code or manifests.` → "what is documented but not evidenced in code?" → mentioned-only 1.000
- `The README might be out of date. Are there links it describes that nothing in the source or deployment files backs up?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `List anything in the graph that isn't actually running in the cluster.` → "which workloads are not running?" → undeployed 1.000
- `ts-cancel-service outgoing calls, one level only` → "what services does ts-cancel-service talk to?" → dependencies-of 1.000
- `I'm reading the ts-food-service code and want to confirm its direct downstream services. What are they?` → "which services does ts-food-service use?" → dependencies-of 1.000
- `Could you list the immediate consumers of ts-station-service?` → "who depends on ts-station-service?" → dependents-of 1.000
- `We're deprecating an endpoint in ts-user-service, so who are its direct clients?` → "which services use ts-user-service?" → dependents-of 1.000
- `ts-config-service outage impact, everything upstream` → "who is affected if ts-config-service fails?" → impact-of 1.000
- `Walk me through the full ripple effect of ts-auth-service going offline.` → "what breaks if ts-auth-service goes down?" → impact-of 1.000
- `Customers report slow checkouts. What is the sequence of services between ts-gateway-service and ts-payment-service?` → "which services sit between ts-gateway-service and ts-payment-service?" → path 1.000
- `Tell me which services should be started first, second and so on across the system.` → "what is the start-up order?" → deploy-order 1.000
- `Before the storage migration, I need to know who connects to a database and to which one.` → "which services use a database?" → db-users 1.000
- `The firewall team wants an inventory of internet endpoints our services hit. What are they?` → "which external hosts are called?" → externals 1.000
- `I thought some of the notification flow went over a message bus. What message-driven connections are there?` → "what asynchronous communication is there?" → async 1.000
- `After yesterday's load run, which connections between services did we really see on the wire?` → "which dependencies were confirmed by real traffic after yesterday's load run?" → observed-edges 0.878
- `Show the edges our test traffic failed to cover.` → "which declared edges have no traffic?" → uncovered 1.000
- `List the links found in the docs that have no trace in source code or deployment files.` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `The wiki describes some interactions I can't find in the code. Which relationships rest on the docs alone?` → "what is documented but not evidenced in code?" → mentioned-only 1.000
- `Show me the components present in the source that aren't running.` → "which workloads are not running?" → undeployed 1.000
- `We are rewriting shipping in Go. What does it depend on right now, not counting anything further down?` → "what does shipping depend on?" → dependencies-of 1.000
- `catalogue direct dependents` → "who depends on catalogue?" → dependents-of 1.000
- `I'm about to change the rabbitmq credentials. Which components connect to it directly?` → "which components call rabbitmq?" → dependents-of 1.000
- `catalogue failure, full upstream impact` → "who is affected if catalogue fails?" → impact-of 1.000
- `What would break, directly or through other services, if queue-master stopped working?` → "what breaks if queue-master goes down?" → impact-of 1.000
- `front-end startup requirements, transitive` → "what does front-end need to start?" → startup-needs 1.000
- `New cluster, nothing running yet. What goes up first, and what follows?` → "what is the start-up order?" → deploy-order 1.000
- `For the compliance review, what services outside our own cluster does the shop communicate with?` → "does shop reach anything outside the cluster?" → externals 0.794
- `Show me which components are connected through a queue.` → "any queues or events?" → async 1.000
- `List the service calls that really happened during the run.` → "which calls have a runtime observation?" → observed-edges 1.000
- `Can you show the declared links that the traffic run never touched?` → "which declared calls never got traffic?" → uncovered 1.000
- `Coverage looked incomplete to me. Which dependencies are defined but saw no calls while the traffic was running?` → "which declared calls never got traffic?" → uncovered 1.000
- `Please list connections that come from the docs and have no code or deployment evidence.` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `I don't want to rely on stale documentation. Which dependencies have nothing behind them except a mention in the docs?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `Before we refactor ledgerwriter, I'd like to see its immediate downstream dependencies.` → "what is downstream of ledgerwriter?" → dependencies-of 1.000
- `We're about to change the contacts API, so I need to know its direct consumers.` → "which services use contacts API?" → dependents-of 0.872
- `We plan to restart ledgerwriter during business hours; which parts of the system would feel it, including anything further up the chain?` → "who is affected if ledgerwriter fails?" → impact-of 1.000
- `hops from userservice down to accounts-db` → "how does userservice reach accounts-db?" → path 1.000
- `Our security team needs the list of third-party hosts this application contacts.` → "which external hosts are called?" → externals 1.000
- `Show the edges confirmed by runtime observation.` → "which edges did the mesh really see during the run?" → observed-edges 0.871
- `I only trust what was measured, so tell me what calls the traffic capture really recorded.` → "which calls actually carried traffic, not just the declared ones?" → observed-edges 1.000
- `List the edges our load test never exercised.` → "which edges were never observed at runtime?" → uncovered 1.000
- `Are there links that the README describes but that have no backing in code or manifests?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `Is there anything in the graph that isn't actually running in the cluster?` → "which workloads are not running?" → undeployed 1.000
- `Which services does ts-preserve-service invoke itself?` → "which services does ts-preserve-service use?" → dependencies-of 1.000
- `I'm reading through ts-travel-service for the first time. What are its first-level dependencies?` → "what does ts-travel-service depend on?" → dependencies-of 1.000
- `Give me the list of services that depend directly on ts-station-service.` → "which services use ts-station-service?" → dependents-of 1.000
- `We want to deprecate an endpoint in ts-price-service. Who is consuming that service right now?` → "which services use ts-price-service?" → dependents-of 1.000
- `Suppose ts-basic-service crashes. What else is affected, counting indirect callers too?` → "who is affected if ts-basic-service fails?" → impact-of 1.000
- `everything upstream that would be hit by a ts-seat-service failure` → "who is affected if ts-seat-service fails?" → impact-of 1.000
- `bring-up order for the entire stack` → "deployment sequence for the entire stack?" → deploy-order 0.839
- `calls that actually showed up in the mesh telemetry` → "which calls actually carried traffic, not just the declared ones?" → observed-edges 1.000
- `Show me declared dependencies with zero observed requests.` → "which declared calls have no traffic?" → uncovered 0.921
- `Do any dependencies come from the documentation alone?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `List relationships that are mentioned in the wiki but can't be found in source or deployment files.` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `Show me what front-end talks to at the next level down.` → "what services does front-end talk to?" → dependencies-of 1.000
- `We need to rotate the credentials for user-db. Which services connect to it directly?` → "which services use user-db?" → dependents-of 1.000
- `What would be impacted if rabbitmq became unavailable, transitively?` → "who is affected if rabbitmq fails?" → impact-of 1.000
- `Tell me everything that suffers when carts is down, not just its direct callers.` → "who is affected if carts fails?" → impact-of 1.000
- `We're upgrading catalogue-db this weekend. Which services, at any distance, should we warn about?` → "who is affected if catalogue-db fails?" → impact-of 1.000
- `Walk me through the calls connecting orders to rabbitmq.` → "how does orders reach rabbitmq?" → path 1.000
- `Customers report checkout problems. What is the chain from front-end to payment?` → "which services sit between front-end and payment?" → path 1.000
- `I need a safe rollout order covering every service.` → "what order should we deploy in?" → deploy-order 1.000
- `We're rebuilding the cluster from scratch, so what order do we start things in?` → "what order should we deploy in?" → deploy-order 1.000
- `what stores data where` → "which services persist data?" → db-users 1.000
- `Are there calls to hosts that aren't part of the cluster?` → "does it reach anything outside the cluster?" → externals 1.000
- `We're locking down egress. What outbound third-party destinations do we have to allow?` → "which external hosts are called?" → externals 1.000
- `message-based dependencies` → "what asynchronous communication is there?" → async 1.000
- `Which calls between services have been verified by actual traffic?` → "which calls actually carried traffic, not just the declared ones?" → observed-edges 1.000
- `List what the runtime data shows services really calling.` → "which calls have a runtime observation?" → observed-edges 1.000
- `dependencies seen on the wire` → "which dependencies were confirmed by real traffic?" → observed-edges 1.000
- `Show me the gaps in traffic coverage.` → "which declared edges have no traffic?" → uncovered 1.000
- `The test traffic finished an hour ago. What expected calls did it leave untouched?` → "which declared calls never got traffic?" → uncovered 1.000
- `What dependencies are only claimed by the documentation?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `Show connections the docs talk about that nothing in the code or the deployment files supports.` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `components we have code for but no running instance` → "which services are not deployed?" → undeployed 1.000

### Rows where the pipeline and the planner differ

- `Our traffic script probably missed some calls. What declared connections saw zero requests?` expected [uncovered]: planner wrong [mentioned-only], pipeline correct (accepted-correct)
- `Show me declared dependencies with zero observed requests.` expected [uncovered]: planner wrong [mentioned-only], pipeline correct (accepted-correct)
- `We need to rotate the credentials for user-db. Which services connect to it directly?` expected [dependents-of]: planner wrong [db-users], pipeline correct (accepted-correct)

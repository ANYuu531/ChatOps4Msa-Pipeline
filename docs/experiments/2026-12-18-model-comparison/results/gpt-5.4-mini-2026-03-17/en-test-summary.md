# Question refiner on the hold-out

- embedding model: `text-embedding-3-small`; chat model: `gpt-5.4-mini-2026-03-17`
- chat usage this run (cache hits 0): 564 new calls, 591081 prompt tokens, 9653 completion tokens (294272 of the prompt tokens cached, 0 of the completion tokens reasoning), 443825 ms in calls
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 215 questions; router confident on 73; deferred 142 (refiner ran on 111, skipped 31: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 215 | 73 | 2 | 39 | 0 | 34.0% | 52.1% | 2 |
| project=bank-of-anthos | 64 | 24 | 0 | 12 | 0 | 37.5% | 56.3% | 0 |
| project=train-ticket | 75 | 25 | 2 | 12 | 0 | 33.3% | 49.3% | 2 |
| project=sock-shop | 76 | 24 | 0 | 15 | 0 | 31.6% | 51.3% | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=en | 215 | 73 | 2 | 39 | 0 | 34.0% | 52.1% | 2 |
| has_node=yes | 106 | 24 | 1 | 22 | 0 | 22.6% | 43.4% | 1 |
| has_node=no | 109 | 49 | 1 | 17 | 0 | 45.0% | 60.6% | 1 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 142 | 135 | 2 | 5 | 39 | 0 | 136 | 1 | 5 | 110 | 0 | 1 |
| project=bank-of-anthos | 40 | 39 | 0 | 1 | 12 | 0 | 39 | 0 | 1 | 34 | 0 | 0 |
| project=train-ticket | 50 | 48 | 0 | 2 | 12 | 0 | 48 | 0 | 2 | 36 | 0 | 1 |
| project=sock-shop | 52 | 48 | 2 | 2 | 15 | 0 | 49 | 1 | 2 | 40 | 0 | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=en | 142 | 135 | 2 | 5 | 39 | 0 | 136 | 1 | 5 | 110 | 0 | 1 |
| has_node=yes | 82 | 77 | 2 | 3 | 22 | 0 | 78 | 1 | 3 | 55 | 0 | 0 |
| has_node=no | 60 | 58 | 0 | 2 | 17 | 0 | 58 | 0 | 2 | 55 | 0 | 1 |

### Why rewordings were rejected (deferred rows)

- rewrite routes unsure: 52
- rewrite drifts from the question: 2
- model: none of these: 18

### Accepted rewordings that were WRONG

(none)

### Accepted rewordings (correct)

- `direct callers of accounts-db` → "who calls accounts-db?" → dependents-of 1.000
- `rollout order for all services` → "what order should we deploy all services in?" → deploy-order 0.846
- `For the data audit I need the mapping of services to the databases they connect to.` → "which services use a database?" → db-users 1.000
- `Our traffic script probably missed some calls. What declared connections saw zero requests?` → "What declared connections saw zero requests?" → uncovered 0.559
- `The README might be out of date. Are there links it describes that nothing in the source or deployment files backs up?` → "Which links have no provenance beyond the README?" → mentioned-only 0.633
- `List anything in the graph that isn't actually running in the cluster.` → "Which workloads are not running in the cluster?" → undeployed 0.886
- `I'm reading the ts-food-service code and want to confirm its direct downstream services. What are they?` → "What are the direct downstream services of ts-food-service?" → dependencies-of 0.805
- `ts-config-service outage impact, everything upstream` → "What is the impact if ts-config-service fails, including everything upstream?" → impact-of 0.772
- `Walk me through the full ripple effect of ts-auth-service going offline.` → "What breaks if ts-auth-service goes down?" → impact-of 0.978
- `Customers report slow checkouts. What is the sequence of services between ts-gateway-service and ts-payment-service?` → "What is the sequence of services between ts-gateway-service and ts-payment-service?" → path 0.785
- `Before the storage migration, I need to know who connects to a database and to which one.` → "who connects to a database and to which one?" → db-users 0.612
- `The firewall team wants an inventory of internet endpoints our services hit. What are they?` → "What are the external dependencies our services hit?" → externals 0.774
- `List the broker-based links in the system.` → "What asynchronous communication is there?" → async 0.975
- `I thought some of the notification flow went over a message bus. What message-driven connections are there?` → "What asynchronous communication is there?" → async 0.975
- `catalogue direct dependents` → "who depends on catalogue?" → dependents-of 1.000
- `I'm about to change the rabbitmq credentials. Which components connect to it directly?` → "Which components connect to rabbitmq directly?" → dependents-of 0.818
- `front-end startup requirements, transitive` → "What does front-end need to start, including transitive prerequisites?" → startup-needs 0.750
- `Show me which components are connected through a queue.` → "which components are connected through a queue?" → async 0.571
- `Coverage looked incomplete to me. Which dependencies are defined but saw no calls while the traffic was running?` → "Which dependencies are defined but saw no calls while the traffic was running?" → uncovered 0.711
- `We're about to change the contacts API, so I need to know its direct consumers.` → "Which services use contacts API?" → dependents-of 0.853
- `We plan to restart ledgerwriter during business hours; which parts of the system would feel it, including anything further up the chain?` → "If ledgerwriter is unavailable, what stops working, including anything further up the chain?" → impact-of 0.875
- `Trace the call chain between frontend and accounts-db.` → "How are frontend and accounts-db connected?" → path 0.980
- `hops from userservice down to accounts-db` → "how does userservice reach accounts-db?" → path 1.000
- `Our security team needs the list of third-party hosts this application contacts.` → "which external hosts are called?" → externals 1.000
- `documentation-only dependencies` → "which edges are mentioned only?" → mentioned-only 1.000
- `Which services does ts-preserve-service invoke itself?` → "Which services does ts-preserve-service use?" → dependencies-of 0.983
- `I'm reading through ts-travel-service for the first time. What are its first-level dependencies?` → "What does ts-travel-service depend on?" → dependencies-of 0.978
- `Give me the list of services that depend directly on ts-station-service.` → "Which services depend directly on ts-station-service?" → dependents-of 0.867
- `everything upstream that would be hit by a ts-seat-service failure` → "what is affected if ts-seat-service fails?" → impact-of 0.963
- `Show me what front-end talks to at the next level down.` → "What services does front-end talk to?" → dependencies-of 0.985
- `We need to rotate the credentials for user-db. Which services connect to it directly?` → "Which services connect to user-db directly?" → dependents-of 0.816
- `Walk me through the calls connecting orders to rabbitmq.` → "How are orders and rabbitmq connected?" → path 0.980
- `Customers report checkout problems. What is the chain from front-end to payment?` → "What is the chain from front-end to payment?" → path 0.698
- `what stores data where` → "what services persist data?" → db-users 0.958
- `message-based dependencies` → "what asynchronous communication is there?" → async 1.000
- `dependencies seen on the wire` → "which dependencies were confirmed by real traffic?" → observed-edges 1.000
- `Show me the gaps in traffic coverage.` → "What was not exercised by traffic?" → uncovered 0.967
- `The test traffic finished an hour ago. What expected calls did it leave untouched?` → "The test traffic finished an hour ago. Which declared calls never got traffic?" → uncovered 0.773
- `components we have code for but no running instance` → "which services are not deployed?" → undeployed 1.000

### Rows where the pipeline and the planner differ

- `We need to rotate the credentials for user-db. Which services connect to it directly?` expected [dependents-of]: planner wrong [db-users], pipeline correct (accepted-correct)

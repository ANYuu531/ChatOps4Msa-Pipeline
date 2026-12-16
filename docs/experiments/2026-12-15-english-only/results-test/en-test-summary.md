# Question refiner on the hold-out

- embedding model: `text-embedding-3-small`; chat model: `gpt-4.1-mini`
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 93 questions; router confident on 26; deferred 67 (refiner ran on 54, skipped 13: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 93 | 26 | 0 | 44 | 0 | 28.0% | 75.3% | 0 |
| project=bank-of-anthos | 31 | 10 | 0 | 14 | 0 | 32.3% | 77.4% | 0 |
| project=train-ticket | 31 | 6 | 0 | 16 | 0 | 19.4% | 71.0% | 0 |
| project=sock-shop | 31 | 10 | 0 | 14 | 0 | 32.3% | 77.4% | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=en | 93 | 26 | 0 | 44 | 0 | 28.0% | 75.3% | 0 |
| has_node=yes | 46 | 8 | 0 | 19 | 0 | 17.4% | 58.7% | 0 |
| has_node=no | 47 | 18 | 0 | 25 | 0 | 38.3% | 91.5% | 0 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 67 | 63 | 1 | 3 | 44 | 0 | 64 | 0 | 3 | 54 | 0 | 0 |
| project=bank-of-anthos | 21 | 19 | 1 | 1 | 14 | 0 | 20 | 0 | 1 | 17 | 0 | 0 |
| project=train-ticket | 25 | 24 | 0 | 1 | 16 | 0 | 24 | 0 | 1 | 21 | 0 | 0 |
| project=sock-shop | 21 | 20 | 0 | 1 | 14 | 0 | 20 | 0 | 1 | 16 | 0 | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=en | 67 | 63 | 1 | 3 | 44 | 0 | 64 | 0 | 3 | 54 | 0 | 0 |
| has_node=yes | 38 | 36 | 0 | 2 | 19 | 0 | 36 | 0 | 2 | 26 | 0 | 0 |
| has_node=no | 29 | 27 | 1 | 1 | 25 | 0 | 28 | 0 | 1 | 28 | 0 | 0 |

### Why rewordings were rejected (deferred rows)

- model: none of these: 8
- rewrite routes to another intent: 1
- rewrite drifts from the question: 1

### Accepted rewordings that were WRONG

(none)

### Accepted rewordings (correct)

- `Show me the immediate downstream dependencies of ledgerwriter.` → "what is downstream of ledgerwriter?" → dependencies-of 1.000
- `We're refactoring userservice next sprint, so I need to know which components it talks to itself, just the first hop.` → "which services does userservice use?" → dependencies-of 1.000
- `List the services that depend directly on ledger-db.` → "which services use ledger-db?" → dependents-of 1.000
- `direct callers of accounts-db` → "which components call accounts-db?" → dependents-of 1.000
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
- `The wiki describes some interactions I can't find in the code. Which relationships rest on the docs alone?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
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

### Rows where the pipeline and the planner differ

- `Our traffic script probably missed some calls. What declared connections saw zero requests?` expected [uncovered]: planner wrong [mentioned-only], pipeline correct (accepted-correct)

# Question refiner on the hold-out

- embedding model: `text-embedding-3-small`; chat model: `gpt-6-luna`
- chat usage this run (cache hits 0): 527 new calls, 554849 prompt tokens, 34629 completion tokens (331599 of the prompt tokens cached, 23666 of the completion tokens reasoning), 843389 ms in calls; the model refused temperature=0 and ran at its default
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 215 questions; router confident on 73; deferred 142 (refiner ran on 111, skipped 31: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 215 | 73 | 2 | 63 | 0 | 34.0% | 63.3% | 2 |
| project=bank-of-anthos | 64 | 24 | 0 | 18 | 0 | 37.5% | 65.6% | 0 |
| project=train-ticket | 75 | 25 | 2 | 22 | 0 | 33.3% | 62.7% | 2 |
| project=sock-shop | 76 | 24 | 0 | 23 | 0 | 31.6% | 61.8% | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=en | 215 | 73 | 2 | 63 | 0 | 34.0% | 63.3% | 2 |
| has_node=yes | 106 | 24 | 1 | 32 | 0 | 22.6% | 52.8% | 1 |
| has_node=no | 109 | 49 | 1 | 31 | 0 | 45.0% | 73.4% | 1 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 142 | 136 | 1 | 5 | 63 | 0 | 136 | 1 | 5 | 111 | 0 | 0 |
| project=bank-of-anthos | 40 | 39 | 0 | 1 | 18 | 0 | 39 | 0 | 1 | 34 | 0 | 0 |
| project=train-ticket | 50 | 47 | 1 | 2 | 22 | 0 | 47 | 1 | 2 | 37 | 0 | 0 |
| project=sock-shop | 52 | 50 | 0 | 2 | 23 | 0 | 50 | 0 | 2 | 40 | 0 | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=en | 142 | 136 | 1 | 5 | 63 | 0 | 136 | 1 | 5 | 111 | 0 | 0 |
| has_node=yes | 82 | 78 | 1 | 3 | 32 | 0 | 78 | 1 | 3 | 55 | 0 | 0 |
| has_node=no | 60 | 58 | 0 | 2 | 31 | 0 | 58 | 0 | 2 | 56 | 0 | 0 |

### Why rewordings were rejected (deferred rows)

- rewrite drifts from the question: 2
- rewrite routes unsure: 27
- model: none of these: 17
- rewrite routes to another intent: 2

### Accepted rewordings that were WRONG

(none)

### Accepted rewordings (correct)

- `Show me the immediate downstream dependencies of ledgerwriter.` → "What is immediately downstream of ledgerwriter?" → dependencies-of 0.910
- `List the services that depend directly on ledger-db.` → "Which services directly use ledger-db?" → dependents-of 0.932
- `direct callers of accounts-db` → "Who calls accounts-db?" → dependents-of 0.980
- `Trace the calls that connect istio-ingressgateway to contacts.` → "How are istio-ingressgateway and contacts connected?" → path 0.980
- `For the data audit I need the mapping of services to the databases they connect to.` → "Which services use which databases?" → db-users 0.880
- `Security is reviewing egress rules, so could you tell me which outside domains our services reach out to?` → "Which external domains do our services call?" → externals 0.659
- `List the links that exist in the code but were never exercised by the load run.` → "Which edges exist in the code but were never observed at runtime?" → uncovered 0.902
- `Our traffic script probably missed some calls. What declared connections saw zero requests?` → "Which declared connections got no traffic?" → uncovered 0.744
- `List anything in the graph that isn't actually running in the cluster.` → "Which workloads in the graph are not running in the cluster?" → undeployed 0.822
- `I'm reading the ts-food-service code and want to confirm its direct downstream services. What are they?` → "Which services does ts-food-service directly use?" → dependencies-of 0.926
- `Could you list the immediate consumers of ts-station-service?` → "Which services use ts-station-service?" → dependents-of 0.980
- `Walk me through the full ripple effect of ts-auth-service going offline.` → "What is affected if ts-auth-service goes offline?" → impact-of 0.737
- `Customers report slow checkouts. What is the sequence of services between ts-gateway-service and ts-payment-service?` → "Which services sit between ts-gateway-service and ts-payment-service?" → path 0.987
- `Tell me which services should be started first, second and so on across the system.` → "What is the start-up order across the system?" → deploy-order 0.862
- `Before the storage migration, I need to know who connects to a database and to which one.` → "Before the storage migration, which services connect to a database, and which database does each connect to?" → db-users 0.600
- `The firewall team wants an inventory of internet endpoints our services hit. What are they?` → "Which external internet endpoints do our services call?" → externals 0.596
- `List the broker-based links in the system.` → "Which links in the system use a message broker?" → async 0.769
- `I thought some of the notification flow went over a message bus. What message-driven connections are there?` → "What asynchronous communication is there?" → async 0.975
- `After yesterday's load run, which connections between services did we really see on the wire?` → "After yesterday's load run, which service dependencies were confirmed by real traffic?" → observed-edges 0.747
- `Show the edges our test traffic failed to cover.` → "Which declared edges were not covered by our test traffic?" → uncovered 0.739
- `Show me the components present in the source that aren't running.` → "Which components present in the source are not running?" → undeployed 0.580
- `catalogue direct dependents` → "Who directly depends on catalogue?" → dependents-of 0.886
- `I'm about to change the rabbitmq credentials. Which components connect to it directly?` → "Which components connect directly to rabbitmq?" → dependents-of 0.819
- `catalogue failure, full upstream impact` → "Who is affected if catalogue fails?" → impact-of 0.978
- `What would break, directly or through other services, if queue-master stopped working?` → "What would stop working, directly or through other services, if queue-master went down?" → impact-of 0.717
- `front-end startup requirements, transitive` → "What are the transitive prerequisites for front-end to start?" → startup-needs 0.714
- `New cluster, nothing running yet. What goes up first, and what follows?` → "In a new cluster, what should be brought up first, and what should follow?" → deploy-order 0.559
- `List the service calls that really happened during the run.` → "Which service calls were observed at runtime?" → observed-edges 0.701
- `Can you show the declared links that the traffic run never touched?` → "Which declared edges had no traffic during the run?" → uncovered 0.847
- `Before we refactor ledgerwriter, I'd like to see its immediate downstream dependencies.` → "What is immediately downstream of ledgerwriter?" → dependencies-of 0.910
- `We're about to change the contacts API, so I need to know its direct consumers.` → "Which services directly use the contacts API?" → dependents-of 0.815
- `Trace the call chain between frontend and accounts-db.` → "How are frontend and accounts-db connected?" → path 0.980
- `hops from userservice down to accounts-db` → "How does userservice reach accounts-db?" → path 0.976
- `Our security team needs the list of third-party hosts this application contacts.` → "Which external hosts does this application contact?" → externals 0.757
- `which services talk to each other through a broker rather than direct calls` → "Which services communicate asynchronously through a broker rather than through direct calls?" → async 0.609
- `List the edges our load test never exercised.` → "Which edges were never exercised by the load test?" → uncovered 0.671
- `Are there links that the README describes but that have no backing in code or manifests?` → "Which links are described in the README but have no evidence in code or manifests?" → mentioned-only 0.544
- `Is there anything in the graph that isn't actually running in the cluster?` → "Which workloads in the graph are not running in the cluster?" → undeployed 0.822
- `Which services does ts-preserve-service invoke itself?` → "Which services does ts-preserve-service use?" → dependencies-of 0.983
- `I'm reading through ts-travel-service for the first time. What are its first-level dependencies?` → "Which services does ts-travel-service directly depend on?" → dependencies-of 0.820
- `Give me the list of services that depend directly on ts-station-service.` → "Which services depend directly on ts-station-service?" → dependents-of 0.867
- `We want to deprecate an endpoint in ts-price-service. Who is consuming that service right now?` → "Which services currently use ts-price-service?" → dependents-of 0.953
- `Suppose ts-basic-service crashes. What else is affected, counting indirect callers too?` → "Who is affected if ts-basic-service crashes, including indirect callers?" → impact-of 0.719
- `everything upstream that would be hit by a ts-seat-service failure` → "Who is affected if ts-seat-service fails?" → impact-of 0.978
- `What is the route of calls from ts-gateway-service to ts-payment-service?` → "How does ts-gateway-service reach ts-payment-service?" → path 0.803
- `Please give me a deploy order for the full application so nothing comes up before its dependencies.` → "What is the deployment sequence for the full application so nothing comes up before its dependencies?" → deploy-order 0.652
- `bring-up order for the entire stack` → "What is the deployment sequence for the entire stack?" → deploy-order 0.643
- `Show me declared dependencies with zero observed requests.` → "Which declared edges have no observed traffic?" → uncovered 0.927
- `Show me what front-end talks to at the next level down.` → "What services does front-end talk to?" → dependencies-of 0.985
- `We need to rotate the credentials for user-db. Which services connect to it directly?` → "Which services use user-db directly?" → dependents-of 0.918
- `Walk me through the calls connecting orders to rabbitmq.` → "How are orders and rabbitmq connected?" → path 0.980
- `Customers report checkout problems. What is the chain from front-end to payment?` → "Which services sit between front-end and payment?" → path 0.987
- `I need a safe rollout order covering every service.` → "What is a safe deployment order covering every service?" → deploy-order 0.671
- `We're rebuilding the cluster from scratch, so what order do we start things in?` → "What is the start-up order?" → deploy-order 0.968
- `what stores data where` → "Which services persist data, and where?" → db-users 0.935
- `Are there calls to hosts that aren't part of the cluster?` → "Does it call any hosts outside the cluster?" → externals 0.706
- `We're locking down egress. What outbound third-party destinations do we have to allow?` → "Which external hosts do we call?" → externals 0.933
- `message-based dependencies` → "What message-based communication is there?" → async 0.662
- `Which calls between services have been verified by actual traffic?` → "Which service calls have runtime evidence?" → observed-edges 0.878
- `List what the runtime data shows services really calling.` → "Which calls were observed at runtime?" → observed-edges 0.794
- `dependencies seen on the wire` → "Which dependencies were observed in real traffic?" → observed-edges 0.879
- `Show me the gaps in traffic coverage.` → "Which declared edges have no traffic?" → uncovered 0.976
- `The test traffic finished an hour ago. What expected calls did it leave untouched?` → "Which expected calls never got traffic?" → uncovered 0.766

### Rows where the pipeline and the planner differ

(none)

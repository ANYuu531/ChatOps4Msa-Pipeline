# Question refiner on the hold-out

- embedding model: `text-embedding-3-large`; chat model: `gpt-4.1-mini`
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 127 questions; router confident on 57; deferred 70 (refiner ran on 70, skipped 0: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 127 | 57 | 0 | 39 | 0 | 44.9% | 75.6% | 0 |
| project=bank-of-anthos | 41 | 19 | 0 | 12 | 0 | 46.3% | 75.6% | 0 |
| project=train-ticket | 43 | 18 | 0 | 15 | 0 | 41.9% | 76.7% | 0 |
| project=sock-shop | 43 | 20 | 0 | 12 | 0 | 46.5% | 74.4% | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=en | 127 | 57 | 0 | 39 | 0 | 44.9% | 75.6% | 0 |
| has_node=yes | 54 | 18 | 0 | 16 | 0 | 33.3% | 63.0% | 0 |
| has_node=no | 73 | 39 | 0 | 23 | 0 | 53.4% | 84.9% | 0 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 70 | 69 | 1 | 0 | 39 | 0 | 69 | 1 | 0 | 68 | 2 | 0 |
| project=bank-of-anthos | 22 | 22 | 0 | 0 | 12 | 0 | 22 | 0 | 0 | 22 | 0 | 0 |
| project=train-ticket | 25 | 24 | 1 | 0 | 15 | 0 | 24 | 1 | 0 | 24 | 1 | 0 |
| project=sock-shop | 23 | 23 | 0 | 0 | 12 | 0 | 23 | 0 | 0 | 22 | 1 | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=en | 70 | 69 | 1 | 0 | 39 | 0 | 69 | 1 | 0 | 68 | 2 | 0 |
| has_node=yes | 36 | 35 | 1 | 0 | 16 | 0 | 35 | 1 | 0 | 35 | 1 | 0 |
| has_node=no | 34 | 34 | 0 | 0 | 23 | 0 | 34 | 0 | 0 | 33 | 1 | 0 |

### Why rewordings were rejected (deferred rows)

- rewrite changes language: 8
- rewrite drifts from the question: 6
- model: none of these: 17

### Accepted rewordings that were WRONG

(none)

### Accepted rewordings (correct)

- `I'm reading through the frontend code. Which services does it talk to directly?` → "which services does frontend talk to?" → dependencies-of 0.963
- `Which components does transactionhistory depend on?` → "which services does transactionhistory use?" → dependencies-of 1.000
- `Before I change the API of balancereader, I want to know which services hit it directly.` → "which services use balancereader?" → dependents-of 1.000
- `We're planning a breaking change to userservice; which services would end up affected, directly or indirectly?` → "impact of changing userservice?" → impact-of 1.000
- `Is there a route from frontend to accounts-db, and through which services does it go?` → "which services sit between frontend and accounts-db?" → path 1.000
- `I'm setting up bank-of-anthos on a new cluster; what's the right sequence to start the services?` → "what is the start-up order?" → deploy-order 1.000
- `List the third-party endpoints this app reaches out to.` → "which external hosts are called?" → externals 1.000
- `Show me the asynchronous links in this system.` → "what asynchronous communication is there?" → async 1.000
- `What calls did we really see during the traffic run?` → "which calls actually carried traffic, not just the declared ones?" → observed-edges 1.000
- `Where are the coverage gaps, meaning edges we never exercised?` → "which edges were never observed at runtime?" → uncovered 1.000
- `After the load test, which links still haven't been hit at all?` → "which edges were never observed at runtime after the load test?" → uncovered 0.863
- `Is anything in the graph not running in the cluster?` → "which workloads are not running?" → undeployed 1.000
- `I'm debugging ts-travel-plan-service. What are its immediate dependencies?` → "what does ts-travel-plan-service depend on?" → dependencies-of 1.000
- `List the downstream services of ts-order-service, just one hop.` → "what is downstream of ts-order-service?" → dependencies-of 1.000
- `What directly depends on ts-auth-service?` → "who depends on ts-auth-service?" → dependents-of 1.000
- `I'd like to deprecate an endpoint in ts-price-service. Who are its callers?` → "which services use ts-price-service?" → dependents-of 1.000
- `ts-basic-service is having issues. Which services feel it, including the indirect ones?` → "who is affected if ts-basic-service fails?" → impact-of 1.000
- `What is the call path from ts-gateway-service to ts-seat-service?` → "is there a path from ts-gateway-service to ts-seat-service?" → path 1.000
- `When starting the whole thing, which services come up first and which last?` → "what is the start-up order?" → deploy-order 1.000
- `Our firewall team wants a list of outbound third-party destinations. What are they?` → "which external hosts are called?" → externals 1.000
- `Which services exchange events asynchronously?` → "what asynchronous communication is there?" → async 1.000
- `Which edges were seen in live traffic?` → "which edges did Istio actually observe?" → observed-edges 1.000
- `What dependencies were actually observed at runtime?` → "which dependencies were confirmed by real traffic?" → observed-edges 1.000
- `Of the calls in the graph, which ones did the mesh actually record?` → "which calls actually carried traffic, not just the declared ones?" → observed-edges 1.000
- `Which links exist only in the documentation?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `Show me the doc-only edges.` → "which edges are mentioned only?" → mentioned-only 1.000
- `Which parts of the graph aren't actually running?` → "which workloads are not running?" → undeployed 1.000
- `front-end calls which services directly?` → "which services does front-end use?" → dependencies-of 1.000
- `I'm touching the carts code; what does it rely on one level down?` → "what does carts depend on?" → dependencies-of 1.000
- `Which services make calls to user?` → "which services use user?" → dependents-of 1.000
- `Find the direct callers of payment.` → "who calls payment?" → dependents-of 1.000
- `Suppose carts-db is lost. Which services would be affected, directly or through other services?` → "who is affected if carts-db fails?" → impact-of 1.000
- `What's the correct order to bring up sock-shop?` → "what order should we deploy in to bring up sock-shop?" → deploy-order 0.645
- `What message-based dependencies exist?` → "what asynchronous communication is there?" → async 1.000
- `Show me only the edges confirmed at runtime.` → "list the observed edges" → observed-edges 1.000
- `Which service-to-service calls were actually captured while the system was running?` → "which calls have a runtime observation?" → observed-edges 1.000
- `Which dependencies come only from the docs?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `Does the documentation claim any calls that have no evidence in code or manifests?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `List links that the docs mention but nothing else supports.` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000

### Rows where the pipeline and the planner differ

(none)

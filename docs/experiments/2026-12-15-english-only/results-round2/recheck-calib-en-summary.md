# Question refiner on the hold-out

- embedding model: `text-embedding-3-small`; chat model: `gpt-4.1-mini`
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 127 questions; router confident on 60; deferred 67 (refiner ran on 66, skipped 1: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 127 | 60 | 0 | 42 | 1 | 47.2% | 80.3% | 1 |
| project=bank-of-anthos | 41 | 23 | 0 | 11 | 0 | 56.1% | 82.9% | 0 |
| project=train-ticket | 43 | 19 | 0 | 17 | 0 | 44.2% | 83.7% | 0 |
| project=sock-shop | 43 | 18 | 0 | 14 | 1 | 41.9% | 74.4% | 1 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=en | 127 | 60 | 0 | 42 | 1 | 47.2% | 80.3% | 1 |
| has_node=yes | 54 | 22 | 0 | 17 | 1 | 40.7% | 72.2% | 1 |
| has_node=no | 73 | 38 | 0 | 25 | 0 | 52.1% | 86.3% | 0 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 67 | 66 | 1 | 0 | 42 | 1 | 66 | 1 | 0 | 63 | 3 | 0 |
| project=bank-of-anthos | 18 | 18 | 0 | 0 | 11 | 0 | 18 | 0 | 0 | 18 | 0 | 0 |
| project=train-ticket | 24 | 23 | 1 | 0 | 17 | 0 | 24 | 0 | 0 | 23 | 1 | 0 |
| project=sock-shop | 25 | 25 | 0 | 0 | 14 | 1 | 24 | 1 | 0 | 22 | 2 | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=en | 67 | 66 | 1 | 0 | 42 | 1 | 66 | 1 | 0 | 63 | 3 | 0 |
| has_node=yes | 32 | 31 | 1 | 0 | 17 | 1 | 31 | 1 | 0 | 30 | 2 | 0 |
| has_node=no | 35 | 35 | 0 | 0 | 25 | 0 | 35 | 0 | 0 | 33 | 1 | 0 |

### Why rewordings were rejected (deferred rows)

- rewrite drifts from the question: 3
- model: none of these: 17
- rewrite routes unsure: 3
- rewrite changes language: 1

### Accepted rewordings that were WRONG

- `If I change the shipping API, what upstream services could break?` expected [impact-of] → "which services use shipping API?" → dependents-of 0.87 (next dependencies-of 0.85)

### Accepted rewordings (correct)

- `I'm reading through the frontend code. Which services does it talk to directly?` → "which services does frontend talk to?" → dependencies-of 0.959
- `Before I change the API of balancereader, I want to know which services hit it directly.` → "which services use balancereader?" → dependents-of 1.000
- `We're planning a breaking change to userservice; which services would end up affected, directly or indirectly?` → "who is affected if userservice fails?" → impact-of 1.000
- `Is there a route from frontend to accounts-db, and through which services does it go?` → "is there a path from frontend to accounts-db?" → path 1.000
- `I'm setting up bank-of-anthos on a new cluster; what's the right sequence to start the services?` → "what is the start-up order for bank-of-anthos?" → deploy-order 0.673
- `What calls did we really see during the traffic run?` → "which calls actually carried traffic, not just the declared ones?" → observed-edges 1.000
- `Where are the coverage gaps, meaning edges we never exercised?` → "which edges were never observed at runtime?" → uncovered 1.000
- `After the load test, which links still haven't been hit at all?` → "which edges were never observed at runtime after the load test?" → uncovered 0.854
- `Are there any links that appear in the README but have no backing in the code or manifests?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `Show me edges that come solely from documentation.` → "which edges are mentioned only?" → mentioned-only 1.000
- `Is anything in the graph not running in the cluster?` → "which workloads are not running?" → undeployed 1.000
- `I'm debugging ts-travel-plan-service. What are its immediate dependencies?` → "what does ts-travel-plan-service depend on?" → dependencies-of 1.000
- `List the downstream services of ts-order-service, just one hop.` → "which services does ts-order-service use?" → dependencies-of 1.000
- `I'd like to deprecate an endpoint in ts-price-service. Who are its callers?` → "who calls ts-price-service?" → dependents-of 1.000
- `ts-basic-service is having issues. Which services feel it, including the indirect ones?` → "who is affected if ts-basic-service fails?" → impact-of 1.000
- `Which services does ts-cancel-service need up, transitively, to boot successfully?` → "what does ts-cancel-service need to start?" → startup-needs 1.000
- `What is the call path from ts-gateway-service to ts-seat-service?` → "is there a path from ts-gateway-service to ts-seat-service?" → path 1.000
- `Trace the chain of calls between ts-rebook-service and ts-inside-payment-service.` → "how does ts-rebook-service reach ts-inside-payment-service?" → path 1.000
- `Do any services talk to hosts outside the cluster?` → "does it reach anything outside the cluster?" → externals 1.000
- `Our firewall team wants a list of outbound third-party destinations. What are they?` → "which external hosts are called?" → externals 1.000
- `Which services exchange events asynchronously?` → "what asynchronous communication is there?" → async 1.000
- `Which edges were seen in live traffic?` → "which edges did Istio actually observe?" → observed-edges 1.000
- `What dependencies were actually observed at runtime?` → "which dependencies were confirmed by real traffic?" → observed-edges 1.000
- `What declared calls weren't covered by our traffic script?` → "which declared calls never got traffic?" → uncovered 1.000
- `Our traffic run missed some paths. Which edges were never exercised?` → "which edges were never observed at runtime?" → uncovered 1.000
- `Which links exist only in the documentation?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `Are there dependencies the docs describe that aren't in the code or deployment config?` → "what is documented but not evidenced in code?" → mentioned-only 1.000
- `Show me the doc-only edges.` → "which edges are mentioned only?" → mentioned-only 1.000
- `front-end calls which services directly?` → "which services does front-end talk to?" → dependencies-of 0.959
- `Find the direct callers of payment.` → "who calls payment?" → dependents-of 1.000
- `Suppose carts-db is lost. Which services would be affected, directly or through other services?` → "who is affected if carts-db fails?" → impact-of 1.000
- `To start front-end, which services need to be running, including indirect ones?` → "what must be running before front-end works?" → startup-needs 1.000
- `What's the correct order to bring up sock-shop?` → "what order should we deploy sock-shop in?" → deploy-order 0.639
- `Does sock-shop make any calls to external services?` → "does sock-shop call any third-party API?" → externals 0.671
- `Which services talk through a queue?` → "any queues or events?" → async 1.000
- `What message-based dependencies exist?` → "what asynchronous communication is there?" → async 1.000
- `Show me only the edges confirmed at runtime.` → "list the observed edges" → observed-edges 1.000
- `Which service-to-service calls were actually captured while the system was running?` → "which calls actually carried traffic, not just the declared ones?" → observed-edges 1.000
- `Which dependencies come only from the docs?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `Does the documentation claim any calls that have no evidence in code or manifests?` → "what is documented but not evidenced in code?" → mentioned-only 1.000
- `List links that the docs mention but nothing else supports.` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000

### Rows where the pipeline and the planner differ

- `Are there dependencies the docs describe that aren't in the code or deployment config?` expected [mentioned-only]: planner wrong [uncovered], pipeline correct (accepted-correct)
- `If I change the shipping API, what upstream services could break?` expected [impact-of]: planner correct [impact-of], pipeline wrong (accepted-wrong)

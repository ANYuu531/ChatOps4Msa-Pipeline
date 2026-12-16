# Question refiner on the hold-out

- embedding model: `text-embedding-3-small`; chat model: `gpt-4.1-mini`
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 84 questions; router confident on 38; deferred 46 (refiner ran on 32, skipped 14: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 84 | 38 | 0 | 23 | 0 | 45.2% | 72.6% | 0 |
| project=bank-of-anthos | 26 | 12 | 0 | 7 | 0 | 46.2% | 73.1% | 0 |
| project=train-ticket | 29 | 15 | 0 | 7 | 0 | 51.7% | 75.9% | 0 |
| project=sock-shop | 29 | 11 | 0 | 9 | 0 | 37.9% | 69.0% | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=en | 84 | 38 | 0 | 23 | 0 | 45.2% | 72.6% | 0 |
| has_node=yes | 41 | 9 | 0 | 12 | 0 | 22.0% | 51.2% | 0 |
| has_node=no | 43 | 29 | 0 | 11 | 0 | 67.4% | 93.0% | 0 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 46 | 45 | 0 | 1 | 23 | 0 | 46 | 0 | 0 | 31 | 1 | 0 |
| project=bank-of-anthos | 14 | 14 | 0 | 0 | 7 | 0 | 14 | 0 | 0 | 9 | 0 | 0 |
| project=train-ticket | 14 | 14 | 0 | 0 | 7 | 0 | 14 | 0 | 0 | 10 | 0 | 0 |
| project=sock-shop | 18 | 17 | 0 | 1 | 9 | 0 | 18 | 0 | 0 | 12 | 1 | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=en | 46 | 45 | 0 | 1 | 23 | 0 | 46 | 0 | 0 | 31 | 1 | 0 |
| has_node=yes | 32 | 32 | 0 | 0 | 12 | 0 | 32 | 0 | 0 | 19 | 0 | 0 |
| has_node=no | 14 | 13 | 0 | 1 | 11 | 0 | 14 | 0 | 0 | 12 | 1 | 0 |

### Why rewordings were rejected (deferred rows)

- model: none of these: 7
- rewrite drifts from the question: 2

### Accepted rewordings that were WRONG

(none)

### Accepted rewordings (correct)

- `Can you tell me which components send requests straight to transactionhistory?` → "which components call transactionhistory?" → dependents-of 1.000
- `We plan to change the userservice API this week. Which parts of the system would be affected, directly or indirectly?` → "impact of changing userservice?" → impact-of 1.000
- `contacts startup prerequisites, all levels` → "prerequisites for contacts?" → startup-needs 1.000
- `We're rebuilding the environment from scratch tomorrow. Which components go first and which go last?` → "what order should we deploy in?" → deploy-order 1.000
- `which services talk through a broker instead of calling each other directly` → "what asynchronous communication is there?" → async 1.000
- `Which dependencies appear only in the docs?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `doc-only dependencies` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `Which services does ts-preserve-service invoke directly?` → "which services does ts-preserve-service use?" → dependencies-of 1.000
- `Tell me what ts-travel-service relies on immediately beneath it.` → "what does ts-travel-service depend on?" → dependencies-of 1.000
- `ts-price-service callers` → "who calls ts-price-service?" → dependents-of 1.000
- `Say ts-seat-service gets a breaking change. Which services would be hit, even several hops away?` → "what breaks if ts-seat-service goes down?" → impact-of 1.000
- `I want to launch ts-inside-payment-service in isolation for a demo. Which other services must already be alive, counting the ones they need too?` → "what must be running before ts-inside-payment-service works?" → startup-needs 1.000
- `runtime-observed links only` → "which calls have a runtime observation?" → observed-edges 1.000
- `dependencies with documentation as their sole evidence` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `Can you list who depends on user, one hop up only?` → "who depends on user?" → dependents-of 1.000
- `If carts-db dies, what is impacted all the way up?` → "who is affected if carts-db fails?" → impact-of 1.000
- `We're taking user down for maintenance tonight. Which services will be affected, including indirectly?` → "who is affected if user fails?" → impact-of 1.000
- `Show the chain of calls from front-end to user-db.` → "is there a path from front-end to user-db?" → path 1.000
- `Which third-party endpoints does the system depend on?` → "does it call any third-party API?" → externals 1.000
- `event-driven connections in the system` → "what asynchronous communication is there?" → async 1.000
- `Which edges were observed in runtime traffic?` → "which edges did Istio actually observe?" → observed-edges 1.000
- `What dependencies are mentioned in the documentation only?` → "which edges are mentioned only?" → mentioned-only 1.000
- `links only the README talks about` → "which edges are mentioned only?" → mentioned-only 1.000

### Rows where the pipeline and the planner differ

- `links only the README talks about` expected [mentioned-only]: planner none [], pipeline correct (accepted-correct)

# Question refiner on the hold-out

- embedding model: `text-embedding-3-large`; chat model: `gpt-4.1-mini`
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 84 questions; router confident on 42; deferred 42 (refiner ran on 26, skipped 16: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 84 | 42 | 0 | 18 | 0 | 50.0% | 71.4% | 0 |
| project=bank-of-anthos | 26 | 13 | 0 | 6 | 0 | 50.0% | 73.1% | 0 |
| project=train-ticket | 29 | 16 | 0 | 7 | 0 | 55.2% | 79.3% | 0 |
| project=sock-shop | 29 | 13 | 0 | 5 | 0 | 44.8% | 62.1% | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=en | 84 | 42 | 0 | 18 | 0 | 50.0% | 71.4% | 0 |
| has_node=yes | 41 | 13 | 0 | 7 | 0 | 31.7% | 48.8% | 0 |
| has_node=no | 43 | 29 | 0 | 11 | 0 | 67.4% | 93.0% | 0 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 42 | 39 | 2 | 1 | 18 | 0 | 39 | 2 | 1 | 26 | 0 | 0 |
| project=bank-of-anthos | 13 | 13 | 0 | 0 | 6 | 0 | 13 | 0 | 0 | 8 | 0 | 0 |
| project=train-ticket | 13 | 12 | 1 | 0 | 7 | 0 | 12 | 1 | 0 | 9 | 0 | 0 |
| project=sock-shop | 16 | 14 | 1 | 1 | 5 | 0 | 14 | 1 | 1 | 9 | 0 | 0 |
| lang=zh | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=en | 42 | 39 | 2 | 1 | 18 | 0 | 39 | 2 | 1 | 26 | 0 | 0 |
| has_node=yes | 28 | 26 | 2 | 0 | 7 | 0 | 26 | 2 | 0 | 15 | 0 | 0 |
| has_node=no | 14 | 13 | 0 | 1 | 11 | 0 | 13 | 0 | 1 | 11 | 0 | 0 |

### Why rewordings were rejected (deferred rows)

- model: none of these: 6
- rewrite changes language: 2

### Accepted rewordings that were WRONG

(none)

### Accepted rewordings (correct)

- `balancereader direct dependencies` → "what does balancereader depend on?" → dependencies-of 1.000
- `We plan to change the userservice API this week. Which parts of the system would be affected, directly or indirectly?` → "impact of changing userservice?" → impact-of 1.000
- `We're rebuilding the environment from scratch tomorrow. Which components go first and which go last?` → "what order should we deploy in?" → deploy-order 1.000
- `edges backed by real traffic` → "which dependencies were confirmed by real traffic?" → observed-edges 1.000
- `Which dependencies appear only in the docs?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `doc-only dependencies` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `Which services does ts-preserve-service invoke directly?` → "which services does ts-preserve-service use?" → dependencies-of 1.000
- `Tell me what ts-travel-service relies on immediately beneath it.` → "what does ts-travel-service depend on?" → dependencies-of 1.000
- `ts-price-service callers` → "who calls ts-price-service?" → dependents-of 1.000
- `Say ts-seat-service gets a breaking change. Which services would be hit, even several hops away?` → "what breaks if ts-seat-service goes down?" → impact-of 1.000
- `What calls showed up in the runtime traffic?` → "which calls have a runtime observation?" → observed-edges 1.000
- `Are there dependencies that only the documentation mentions?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `dependencies with documentation as their sole evidence` → "which dependencies were documented but not evidenced in code?" → mentioned-only 0.742
- `Show the chain of calls from front-end to user-db.` → "is there a path from front-end to user-db?" → path 1.000
- `event-driven connections in the system` → "what asynchronous communication is there?" → async 1.000
- `Which edges were observed in runtime traffic?` → "which edges did Istio actually observe?" → observed-edges 1.000
- `What dependencies are mentioned in the documentation only?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `What's in the code but not running?` → "which workloads are not running?" → undeployed 1.000

### Rows where the pipeline and the planner differ

(none)

## docs/experiments/2026-12-08-router-fix/results/recheck2-0914-per-question.csv

| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |
|---|---|---|---|---|---|---|---|---|---|
| all | 102 | 36 | 0 → 0 | 66 | 42 → 42 | 0 → 0 | 0 | 7 → 7 | 3 → 3 |

Changed rows:

## docs/experiments/2026-12-08-router-fix/results/recheck2-fresh-per-question.csv

| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |
|---|---|---|---|---|---|---|---|---|---|
| all | 60 | 27 | 0 → 0 | 33 | 24 → 24 | 0 → 0 | 0 | 0 → 0 | 0 → 0 |

Changed rows:

## docs/experiments/2026-12-08-hard-holdout-3/results/refine-per-question.csv

| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |
|---|---|---|---|---|---|---|---|---|---|
| all | 90 | 27 | 1 → 0 | 63 | 31 → 30 | 1 → 1 | 0 | 2 → 3 | 2 → 2 |

Changed rows:
- rewrite accepted-correct -> rejected | 要改 balancereader 的介面 想知道有哪些服務直接打它 它自己往外呼叫的那些不算 => 哪些服務會用到 balancereader？ | UNKNOWN/TRANSITIVE (negated one-hop)
- planner dependents-of -> impact-of ✗ | 要改 balancereader 的介面 想知道有哪些服務直接打它 它自己往外呼叫的那些不算 | UNKNOWN/TRANSITIVE (negated one-hop)
- router dependencies-of -> dependents-of ✓ | ts-seat-service 被哪些服務直接依賴 幫我撈一下 | UP/ONE_HOP (service is the object; one-hop)


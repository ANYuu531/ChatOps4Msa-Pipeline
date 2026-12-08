# Answers with and without the question refiner

- archive: `docs/experiments/archives/824657585331372043-1790044430313.json` (GoogleCloudPlatform/bank-of-anthos, runtime, 12 nodes) — 45 hold-out questions from `/qa/router-holdout-hard3.tsv`
- archive: `docs/experiments/archives/824657585331372043-1788873374309.json` (FudanSELab/train-ticket, greenfield, 56 nodes) — 45 hold-out questions from `/qa/router-holdout-hard3.tsv`
- model: `gpt-4.1-mini`, temperature 0; routing T/M/H 0.51/0.10/0.80; question-refiner=true
- 90 questions; 44 not touched by the refiner (same code path before and after); **46 where it had a say**, of which 22 have a gold node set and are scored
- `before` = router, else planner (until 2026-11-12); `now` = with the refiner. Same queries → one answer, equal scores by construction.

## Answer quality on the scored questions

| pipeline | n | precision | recall | F1 |
|---|---|---|---|---|
| before | 22 | 0.938 | 0.868 | 0.881 |
| now | 22 | 0.942 | 0.868 | 0.883 |

The queries differ on **4** of 46 questions. Of those with gold: F1 higher now 0, equal 2, **lower now 0**.
Where the queries differ each arm answered 3 times; the F1 shown is the mean, and "lower" / "higher" mean the two arms' ranges do not overlap (every `now` answer below every `before` answer). Within the overlap is the answer model's own drift, not the refiner's doing.

## The questions the refiner did not touch

44 questions took the same route with or without the refiner: 27 the router answered alone (confident), 17 the step does not take (no node named, or reads as an edit) and the planner answered. Of the confident ones, the route is in an expected intent on 26 and **not on 1** — the thresholds' "confident and wrong" count on this set.

| project | question | expected | route |
|---|---|---|---|
| train-ticket | ts-seat-service 被哪些服務直接依賴 幫我撈一下 | dependents-of | dependencies-of 0.80 (next dependents-of 0.68) |

## Plans (all 46 questions, scored or not)

| pipeline | plan in an expected intent | wrong intent | empty plan |
|---|---|---|---|
| before | 43 | 3 | 0 |
| now | 43 | 3 | 0 |
| planner alone, strict schema | 38 | 7 | 1 |

### The third arm: the planner alone under a strict JSON schema

No router, no refiner: one Structured-Outputs call whose schema only allows the catalogue's operators and this graph's node ids. Run on the same questions as `before` / `now`. Its queries differ from `now` on **11** of 46 questions. Scored questions 22: precision 0.930, recall 0.868, F1 0.877 (now 0.883). Cost: 1 call, mean 0.88 s (now 2.04 calls, 2.00 s).
On the 27 questions the router answered alone, the strict planner's plan is in an expected intent on 26 (router: 26 of 27).


## Cost of turning the question into queries

| pipeline | chat calls / question | mean seconds | median seconds | slowest |
|---|---|---|---|---|
| before | 1.00 | 0.81 | 0.81 | 1.11 |
| now | 2.04 | 2.00 | 1.93 | 3.34 |

The answer call itself is the same in both and is not counted. Seconds are wall-clock on this machine, one run.

## Questions whose queries changed

| project | question | expected | what the refiner did | queries before | queries now | F1 before → now |
|---|---|---|---|---|---|---|
| bank-of-anthos | 哪些相依寫在程式碼或設定檔裡 但壓測跑完從沒看到流量 真的有跑過的那些不要列 | uncovered | rewritten: "哪些邊是程式碼有宣告但流量沒跑到的？" → uncovered 1.00 (next observed-edges 0.59) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | no gold |
| bank-of-anthos | coverage check for our load run, which declared deps got zero actual traffic | uncovered | rewritten: "which declared calls have no traffic?" → uncovered 0.92 (next observed-edges 0.76) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | no gold |
| train-ticket | is there a route from ts-gateway-service to ts-consgin-service, show the hops | path | rewritten: "is there a path from ts-gateway-service to ts-consgin-service?" → path 0.64 (next dependencies-of 0.47) | [path(ts-gateway-service, ts-consign-service)] (correct) | [path(ts-route-service, ts-gateway-service)] (correct) | 0.36 [0.29–0.40] → 0.40 [0.40–0.40] |
| train-ticket | runtime coverage for the run, which declared edges never saw a single request | uncovered | rewritten: "which edges were never observed at runtime?" → uncovered 1.00 (next mentioned-only 0.67) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | 1.00 [1.00–1.00] → 1.00 [1.00–1.00] |

- chat calls in this run: 265 (801636 prompt + 13252 completion tokens)

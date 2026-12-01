# Answers with and without the question refiner

- archive: `docs/experiments/archives/824657585331372043-1790044430313.json` (GoogleCloudPlatform/bank-of-anthos, runtime, 12 nodes) — 30 hold-out questions from `/qa/router-holdout-fresh.tsv`
- archive: `docs/experiments/archives/824657585331372043-1788873374309.json` (FudanSELab/train-ticket, greenfield, 56 nodes) — 30 hold-out questions from `/qa/router-holdout-fresh.tsv`
- model: `gpt-4.1-mini`, temperature 0; routing T/M/H 0.51/0.10/0.80; question-refiner=true
- 60 questions; 31 not touched by the refiner (same code path before and after); **29 where it had a say**, of which 17 have a gold node set and are scored
- `before` = router, else planner (until 2026-11-12); `now` = with the refiner. Same queries → one answer, equal scores by construction.

## Answer quality on the scored questions

| pipeline | n | precision | recall | F1 |
|---|---|---|---|---|
| before | 17 | 1.000 | 0.999 | 0.999 |
| now | 17 | 1.000 | 0.999 | 0.999 |

The queries differ on **3** of 29 questions. Of those with gold: F1 higher now 0, equal 2, **lower now 0**.
Where the queries differ each arm answered 3 times; the F1 shown is the mean, and "lower" / "higher" mean the two arms' ranges do not overlap (every `now` answer below every `before` answer). Within the overlap is the answer model's own drift, not the refiner's doing.

## The questions the refiner did not touch

31 questions took the same route with or without the refiner: 28 the router answered alone (confident), 3 the step does not take (no node named, or reads as an edit) and the planner answered. Of the confident ones, the route is in an expected intent on 28 and **not on 0** — the thresholds' "confident and wrong" count on this set.

## Plans (all 29 questions, scored or not)

| pipeline | plan in an expected intent | wrong intent | empty plan |
|---|---|---|---|
| before | 29 | 0 | 0 |
| now | 29 | 0 | 0 |
| planner alone, strict schema | 28 | 0 | 1 |

### The third arm: the planner alone under a strict JSON schema

No router, no refiner: one Structured-Outputs call whose schema only allows the catalogue's operators and this graph's node ids. Run on the same questions as `before` / `now`. Its queries differ from `now` on **5** of 29 questions. Scored questions 17: precision 0.984, recall 0.994, F1 0.987 (now 0.999). Cost: 1 call, mean 0.93 s (now 2.03 calls, 1.82 s).
On the 28 questions the router answered alone, the strict planner's plan is in an expected intent on 26 (router: 28 of 28).


## Cost of turning the question into queries

| pipeline | chat calls / question | mean seconds | median seconds | slowest |
|---|---|---|---|---|
| before | 1.00 | 0.94 | 0.88 | 2.25 |
| now | 2.03 | 1.82 | 1.67 | 3.06 |

The answer call itself is the same in both and is not counted. Seconds are wall-clock on this machine, one run.

## Questions whose queries changed

| project | question | expected | what the refiner did | queries before | queries now | F1 before → now |
|---|---|---|---|---|---|---|
| bank-of-anthos | Which declared dependencies never got exercised by any request during the traffic run? | uncovered | rewritten: "which declared calls have no traffic?" → uncovered 0.92 (next observed-edges 0.48) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | no gold |
| train-ticket | 圖上有畫出來、但測試流量一次都沒經過的線是哪幾條 | uncovered | rewritten: "哪些邊是程式碼有宣告但流量沒跑到的？" → uncovered 1.00 (next observed-edges 0.55) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | 1.00 [1.00–1.00] → 1.00 [1.00–1.00] |
| train-ticket | Where are the coverage gaps, i.e. dependencies that are declared but saw zero traffic? | uncovered | rewritten: "which declared calls never got traffic?" → uncovered 1.00 (next observed-edges 0.48) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | 1.00 [1.00–1.00] → 1.00 [1.00–1.00] |

- chat calls in this run: 186 (610481 prompt + 9873 completion tokens)

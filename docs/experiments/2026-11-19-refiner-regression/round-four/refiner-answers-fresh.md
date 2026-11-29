# Answers with and without the question refiner

- archive: `docs/experiments/archives/824657585331372043-1790044430313.json` (GoogleCloudPlatform/bank-of-anthos, runtime, 12 nodes) — 30 hold-out questions from `/qa/router-holdout-fresh.tsv`
- archive: `docs/experiments/archives/824657585331372043-1788873374309.json` (FudanSELab/train-ticket, greenfield, 56 nodes) — 30 hold-out questions from `/qa/router-holdout-fresh.tsv`
- model: `gpt-4.1-mini`, temperature 0; routing T/M/H 0.51/0.10/0.80; question-refiner=true, band 0.06/0.02
- 60 questions; 26 not touched by the refiner (same code path before and after); **34 where it had a say**, of which 19 have a gold node set and are scored
- `before` = router, else planner (until 2026-11-12); `now` = with the refiner. Same queries → one answer, equal scores by construction.

## Answer quality on the scored questions

| pipeline | n | precision | recall | F1 |
|---|---|---|---|---|
| before | 19 | 1.000 | 0.990 | 0.995 |
| now | 19 | 1.000 | 0.990 | 0.995 |

The queries differ on **4** of 34 questions. Of those with gold: F1 higher now 0, equal 3, **lower now 0**.

## Plans (all 34 questions, scored or not)

| pipeline | plan in an expected intent | wrong intent | empty plan |
|---|---|---|---|
| before | 34 | 0 | 0 |
| now | 34 | 0 | 0 |

## Cost of turning the question into queries

| pipeline | chat calls / question | mean seconds | median seconds | slowest |
|---|---|---|---|---|
| before | 0.85 | 0.62 | 0.72 | 1.09 |
| now | 2.00 | 1.56 | 1.51 | 3.09 |

The answer call itself is the same in both and is not counted. Seconds are wall-clock on this machine, one run.

## Questions whose queries changed

| project | question | expected | what the refiner did | queries before | queries now | F1 before → now |
|---|---|---|---|---|---|---|
| bank-of-anthos | Which declared dependencies never got exercised by any request during the traffic run? | uncovered | rewritten: "which declared calls never got traffic?" → uncovered 1.00 (next observed-edges 0.48) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | no gold |
| train-ticket | List the downstream services that ts-travel-plan-service talks to first-hand, not counting anything further down the chain | dependencies-of | rewritten: "which services does ts-travel-plan-service go to?" → dependencies-of 1.00 (next dependents-of 0.84) | [dependencies-of(ts-travel-plan-service)] (correct) | [dependencies-of(ts-travel-plan-service), dependencies-of(ts-travel-service)] (correct) | 0.91 → 0.91 |
| train-ticket | 圖上有畫出來、但測試流量一次都沒經過的線是哪幾條 | uncovered | rewritten: "哪些邊是程式碼有宣告但流量沒跑到的？" → uncovered 1.00 (next observed-edges 0.55) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | 1.00 → 1.00 |
| train-ticket | Where are the coverage gaps, i.e. dependencies that are declared but saw zero traffic? | uncovered | rewritten: "which declared calls never got traffic?" → uncovered 1.00 (next observed-edges 0.48) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | 1.00 → 1.00 |

- chat calls in this run: 129 (368978 prompt + 6927 completion tokens)

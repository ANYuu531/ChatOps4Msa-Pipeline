# Answers with and without the question refiner

- archive: `docs/experiments/archives/824657585331372043-1790044430313.json` (GoogleCloudPlatform/bank-of-anthos, runtime, 12 nodes) — 34 hold-out questions from `/qa/router-holdout.tsv`
- archive: `docs/experiments/archives/824657585331372043-1788873374309.json` (FudanSELab/train-ticket, greenfield, 56 nodes) — 34 hold-out questions from `/qa/router-holdout.tsv`
- model: `gpt-4.1-mini`, temperature 0; routing T/M/H 0.51/0.10/0.80; question-refiner=true
- 68 questions; 30 not touched by the refiner (same code path before and after); **38 where it had a say**, of which 20 have a gold node set and are scored
- `before` = router, else planner (until 2026-11-12); `now` = with the refiner. Same queries → one answer, equal scores by construction.

## Answer quality on the scored questions

| pipeline | n | precision | recall | F1 |
|---|---|---|---|---|
| before | 20 | 0.938 | 0.950 | 0.943 |
| now | 20 | 0.988 | 0.993 | 0.989 |

The queries differ on **7** of 38 questions. Of those with gold: F1 higher now 1, equal 2, **lower now 0**.
Where the queries differ each arm answered 3 times; the F1 shown is the mean, and "lower" / "higher" mean the two arms' ranges do not overlap (every `now` answer below every `before` answer). Within the overlap is the answer model's own drift, not the refiner's doing.

## The questions the refiner did not touch

30 questions took the same route with or without the refiner: 24 the router answered alone (confident), 6 the step does not take (no node named, or reads as an edit) and the planner answered. Of the confident ones, the route is in an expected intent on 22 and **not on 2** — the thresholds' "confident and wrong" count on this set.

| project | question | expected | route |
|---|---|---|---|
| bank-of-anthos | 這份報告是用哪些資料來源寫出來的？ | about-report | about-report 0.66 (next mentioned-only 0.40) |
| bank-of-anthos | what caveats should I keep in mind when reading this report? | about-report | about-report 0.64 (next mentioned-only 0.32) |

## Plans (all 38 questions, scored or not)

| pipeline | plan in an expected intent | wrong intent | empty plan |
|---|---|---|---|
| before | 33 | 2 | 3 |
| now | 36 | 0 | 2 |

## Cost of turning the question into queries

| pipeline | chat calls / question | mean seconds | median seconds | slowest |
|---|---|---|---|---|
| before | 1.00 | 0.89 | 0.88 | 1.34 |
| now | 2.03 | 1.56 | 1.49 | 2.37 |

The answer call itself is the same in both and is not counted. Seconds are wall-clock on this machine, one run.

## Questions whose queries changed

| project | question | expected | what the refiner did | queries before | queries now | F1 before → now |
|---|---|---|---|---|---|---|
| bank-of-anthos | accounts-db 當機的話，前端哪些功能會受牽連？ | impact-of | rewritten: "如果 accounts-db 掛了會影響誰？" → impact-of 1.00 (next dependents-of 0.59) | [impact-of(accounts-db)] (correct) | [impact-of(accounts-db), impact-of(frontend)] (correct) | 1.00 [1.00–1.00] → 0.93 [0.89–1.00] |
| bank-of-anthos | 這次導流量後還有幾條宣告的邊是空的？ | uncovered | rewritten: "有宣告但沒有流量經過的呼叫有哪些？" → uncovered 1.00 (next externals 0.56) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | no gold |
| bank-of-anthos | which dependencies are still waiting for a request to cross them? | uncovered | rewritten: "which edges were never observed at runtime?" → uncovered 1.00 (next mentioned-only 0.67) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | no gold |
| train-ticket | 有哪些依賴關係目前還缺流量佐證？ | uncovered | rewritten: "哪些邊沒有被流量覆蓋？" → uncovered 1.00 (next observed-edges 0.74) | [mentioned-only()] (wrong) | [uncovered(), unobserved-edges()] (correct) | 0.00 [0.00–0.00] → 1.00 [1.00–1.00] |
| train-ticket | give me the edges no request has touched yet | uncovered | rewritten: "which declared edges have no traffic?" → uncovered 1.00 (next mentioned-only 0.66) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | 1.00 [1.00–1.00] → 1.00 [1.00–1.00] |
| train-ticket | 有哪些依賴是經過實測確認存在的？ | observed-edges | rewritten: "哪些邊有被觀測到？" → observed-edges 1.00 (next uncovered 0.69) | [] (none) | [observed-edges()] (correct) | no gold |
| train-ticket | are any dependencies based on docs alone rather than code? | mentioned-only | rewritten: "which edges have no provenance beyond the docs?" → mentioned-only 1.00 (next uncovered 0.62) | [unobserved-edges()] (wrong) | [mentioned-only()] (correct) | no gold |

- chat calls in this run: 162 (487517 prompt + 10147 completion tokens)

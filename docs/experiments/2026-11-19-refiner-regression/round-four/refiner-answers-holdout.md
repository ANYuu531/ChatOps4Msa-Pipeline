# Answers with and without the question refiner

- archive: `docs/experiments/archives/824657585331372043-1790044430313.json` (GoogleCloudPlatform/bank-of-anthos, runtime, 12 nodes) — 34 hold-out questions from `/qa/router-holdout.tsv`
- archive: `docs/experiments/archives/824657585331372043-1788873374309.json` (FudanSELab/train-ticket, greenfield, 56 nodes) — 34 hold-out questions from `/qa/router-holdout.tsv`
- model: `gpt-4.1-mini`, temperature 0; routing T/M/H 0.51/0.10/0.80; question-refiner=true, band 0.06/0.02
- 68 questions; 26 not touched by the refiner (same code path before and after); **42 where it had a say**, of which 22 have a gold node set and are scored
- `before` = router, else planner (until 2026-11-12); `now` = with the refiner. Same queries → one answer, equal scores by construction.

## Answer quality on the scored questions

| pipeline | n | precision | recall | F1 |
|---|---|---|---|---|
| before | 22 | 0.891 | 0.900 | 0.894 |
| now | 22 | 0.982 | 0.991 | 0.985 |

The queries differ on **7** of 42 questions. Of those with gold: F1 higher now 2, equal 1, **lower now 0**.

## Plans (all 42 questions, scored or not)

| pipeline | plan in an expected intent | wrong intent | empty plan |
|---|---|---|---|
| before | 36 | 3 | 3 |
| now | 40 | 0 | 2 |

## Cost of turning the question into queries

| pipeline | chat calls / question | mean seconds | median seconds | slowest |
|---|---|---|---|---|
| before | 0.90 | 0.64 | 0.67 | 1.02 |
| now | 2.05 | 1.63 | 1.49 | 6.45 |

The answer call itself is the same in both and is not counted. Seconds are wall-clock on this machine, one run.

## Questions whose queries changed

| project | question | expected | what the refiner did | queries before | queries now | F1 before → now |
|---|---|---|---|---|---|---|
| bank-of-anthos | accounts-db 當機的話，前端哪些功能會受牽連？ | impact-of | rewritten: "accounts-db 出問題誰會受影響？" → impact-of 1.00 (next path 0.53) | [impact-of(accounts-db)] (correct) | [impact-of(accounts-db), impact-of(frontend)] (correct) | 0.89 → 0.89 |
| bank-of-anthos | 這次導流量後還有幾條宣告的邊是空的？ | uncovered | rewritten: "有宣告但沒有流量經過的呼叫有哪些？" → uncovered 1.00 (next externals 0.56) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | no gold |
| bank-of-anthos | which dependencies are still waiting for a request to cross them? | uncovered | rewritten: "which edges were never observed at runtime?" → uncovered 1.00 (next mentioned-only 0.67) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | no gold |
| train-ticket | 有哪些依賴關係目前還缺流量佐證？ | uncovered | rewritten: "哪些邊沒有被流量覆蓋？" → uncovered 1.00 (next observed-edges 0.74) | [mentioned-only()] (wrong) | [uncovered(), unobserved-edges()] (correct) | 0.00 → 1.00 |
| train-ticket | give me the edges no request has touched yet | uncovered | rewritten: "which declared edges have no traffic?" → uncovered 1.00 (next mentioned-only 0.66) | [mentioned-only()] (wrong) | [uncovered(), unobserved-edges()] (correct) | 0.00 → 1.00 |
| train-ticket | 有哪些依賴是經過實測確認存在的？ | observed-edges | rewritten: "哪些邊有被觀測到？" → observed-edges 1.00 (next uncovered 0.69) | [] (none) | [observed-edges()] (correct) | no gold |
| train-ticket | are any dependencies based on docs alone rather than code? | mentioned-only | rewritten: "which edges have no provenance beyond the docs?" → mentioned-only 1.00 (next uncovered 0.62) | [unobserved-edges()] (wrong) | [mentioned-only()] (correct) | no gold |

- chat calls in this run: 163 (418410 prompt + 7585 completion tokens)

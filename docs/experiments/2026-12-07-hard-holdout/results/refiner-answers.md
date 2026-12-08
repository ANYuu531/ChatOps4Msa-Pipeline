# Answers with and without the question refiner

- archive: `docs/experiments/archives/824657585331372043-1790044430313.json` (GoogleCloudPlatform/bank-of-anthos, runtime, 12 nodes) — 45 hold-out questions from `/qa/router-holdout-hard.tsv`
- archive: `docs/experiments/archives/824657585331372043-1788873374309.json` (FudanSELab/train-ticket, greenfield, 56 nodes) — 45 hold-out questions from `/qa/router-holdout-hard.tsv`
- model: `gpt-4.1-mini`, temperature 0; routing T/M/H 0.51/0.10/0.80; question-refiner=true
- 90 questions; 45 not touched by the refiner (same code path before and after); **45 where it had a say**, of which 20 have a gold node set and are scored
- `before` = router, else planner (until 2026-11-12); `now` = with the refiner. Same queries → one answer, equal scores by construction.

## Answer quality on the scored questions

| pipeline | n | precision | recall | F1 |
|---|---|---|---|---|
| before | 20 | 1.000 | 0.999 | 0.999 |
| now | 20 | 1.000 | 0.999 | 0.999 |

The queries differ on **2** of 45 questions. Of those with gold: F1 higher now 0, equal 0, **lower now 0**.
Where the queries differ each arm answered 3 times; the F1 shown is the mean, and "lower" / "higher" mean the two arms' ranges do not overlap (every `now` answer below every `before` answer). Within the overlap is the answer model's own drift, not the refiner's doing.

## The questions the refiner did not touch

45 questions took the same route with or without the refiner: 38 the router answered alone (confident), 7 the step does not take (no node named, or reads as an edit) and the planner answered. Of the confident ones, the route is in an expected intent on 34 and **not on 4** — the thresholds' "confident and wrong" count on this set.

| project | question | expected | route |
|---|---|---|---|
| bank-of-anthos | 實際上 mesh 有看到哪些呼叫 不要宣告的 要真的有流量的 | observed-edges | uncovered 0.67 (next observed-edges 0.56) |
| bank-of-anthos | 這份報告幫我翻成英文丟給外國同事 | none | about-report 0.55 (next subgraph 0.35) |
| train-ticket | 實際流量裡誰真的打過誰 宣告的不算 | observed-edges | uncovered 0.61 (next observed-edges 0.48) |
| train-ticket | show me the edges istio actually saw during the run not the declared ones | observed-edges | uncovered 0.71 (next uncovered 0.59) |

## Plans (all 45 questions, scored or not)

| pipeline | plan in an expected intent | wrong intent | empty plan |
|---|---|---|---|
| before | 44 | 0 | 1 |
| now | 44 | 0 | 1 |
| planner alone, strict schema | 43 | 2 | 0 |

### The third arm: the planner alone under a strict JSON schema

No router, no refiner: one Structured-Outputs call whose schema only allows the catalogue's operators and this graph's node ids. Run on the same questions as `before` / `now`. Its queries differ from `now` on **5** of 45 questions. Scored questions 20: precision 1.000, recall 0.994, F1 0.997 (now 0.999). Cost: 1 call, mean 0.77 s (now 2.02 calls, 1.84 s).
On the 38 questions the router answered alone, the strict planner's plan is in an expected intent on 35 (router: 34 of 38).


## Cost of turning the question into queries

| pipeline | chat calls / question | mean seconds | median seconds | slowest |
|---|---|---|---|---|
| before | 1.00 | 0.74 | 0.74 | 1.03 |
| now | 2.02 | 1.84 | 1.86 | 2.69 |

The answer call itself is the same in both and is not counted. Seconds are wall-clock on this machine, one run.

## Questions whose queries changed

| project | question | expected | what the refiner did | queries before | queries now | F1 before → now |
|---|---|---|---|---|---|---|
| bank-of-anthos | 宣告了但跑流量時根本沒被打到的依賴 是哪幾條 | uncovered | rewritten: "哪些邊是程式碼有宣告但流量沒跑到的？" → uncovered 1.00 (next observed-edges 0.55) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | no gold |
| bank-of-anthos | whats the coverage looking like, any declared deps that never saw traffic | uncovered | rewritten: "which declared calls never got traffic?" → uncovered 1.00 (next observed-edges 0.48) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | no gold |

- chat calls in this run: 253 (721625 prompt + 10943 completion tokens)

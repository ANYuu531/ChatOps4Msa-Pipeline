# Answers with and without the question refiner

- archive: `docs/experiments/archives/824657585331372043-1790044430313.json` (GoogleCloudPlatform/bank-of-anthos, runtime, 12 nodes) — 45 hold-out questions from `/qa/router-holdout-hard2.tsv`
- archive: `docs/experiments/archives/824657585331372043-1788873374309.json` (FudanSELab/train-ticket, greenfield, 56 nodes) — 45 hold-out questions from `/qa/router-holdout-hard2.tsv`
- model: `gpt-4.1-mini`, temperature 0; routing T/M/H 0.51/0.10/0.80; question-refiner=true
- 90 questions; 39 not touched by the refiner (same code path before and after); **51 where it had a say**, of which 28 have a gold node set and are scored
- `before` = router, else planner (until 2026-11-12); `now` = with the refiner. Same queries → one answer, equal scores by construction.

## Answer quality on the scored questions

| pipeline | n | precision | recall | F1 |
|---|---|---|---|---|
| before | 28 | 0.896 | 0.940 | 0.895 |
| now | 28 | 0.896 | 0.948 | 0.900 |

The queries differ on **6** of 51 questions. Of those with gold: F1 higher now 1, equal 3, **lower now 0**.
Where the queries differ each arm answered 3 times; the F1 shown is the mean, and "lower" / "higher" mean the two arms' ranges do not overlap (every `now` answer below every `before` answer). Within the overlap is the answer model's own drift, not the refiner's doing.

## The questions the refiner did not touch

39 questions took the same route with or without the refiner: 29 the router answered alone (confident), 10 the step does not take (no node named, or reads as an edit) and the planner answered. Of the confident ones, the route is in an expected intent on 28 and **not on 1** — the thresholds' "confident and wrong" count on this set.

| project | question | expected | route |
|---|---|---|---|
| bank-of-anthos | show me the calls that realy happened at runtime, not the ones that are just sitting in the code | observed-edges | uncovered 0.63 (next uncovered 0.49) |

## Plans (all 51 questions, scored or not)

| pipeline | plan in an expected intent | wrong intent | empty plan |
|---|---|---|---|
| before | 44 | 6 | 1 |
| now | 46 | 5 | 0 |
| planner alone, strict schema | 42 | 6 | 3 |

### The third arm: the planner alone under a strict JSON schema

No router, no refiner: one Structured-Outputs call whose schema only allows the catalogue's operators and this graph's node ids. Run on the same questions as `before` / `now`. Its queries differ from `now` on **13** of 51 questions. Scored questions 28: precision 0.901, recall 0.917, F1 0.900 (now 0.900). Cost: 1 call, mean 0.77 s (now 2.06 calls, 1.80 s).
On the 29 questions the router answered alone, the strict planner's plan is in an expected intent on 25 (router: 28 of 29).


## Cost of turning the question into queries

| pipeline | chat calls / question | mean seconds | median seconds | slowest |
|---|---|---|---|---|
| before | 1.00 | 0.76 | 0.75 | 1.15 |
| now | 2.06 | 1.80 | 1.76 | 2.83 |

The answer call itself is the same in both and is not counted. Seconds are wall-clock on this machine, one run.

## Questions whose queries changed

| project | question | expected | what the refiner did | queries before | queries now | F1 before → now |
|---|---|---|---|---|---|---|
| bank-of-anthos | which declared deps never saw a single request during the run, want to know what our load test missed | uncovered | rewritten: "which declared calls never got traffic?" → uncovered 1.00 (next observed-edges 0.76) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | no gold |
| bank-of-anthos | balance-reader 那些 config 寫了卻沒被 traffic 打到的 dependancies 給我 執行期真的有走的跳過 | uncovered | rewritten: "balance-reader 哪些邊是程式碼有宣告但流量沒跑到的？" → uncovered 0.82 (next observed-edges 0.55) | [dependencies-of(balancereader), observed-edges()] (wrong) | [uncovered(), unobserved-edges()] (correct) | no gold |
| bank-of-anthos | 這次流量側錄到實際有在跑的呼叫有哪些 附上次數 | observed-edges | rewritten: "真的有流量的呼叫有哪些？" → observed-edges 0.88 (next uncovered 0.71) | [] (none) | [observed-edges()] (correct) | 0.88 [0.88–0.88] → 1.00 [1.00–1.00] |
| train-ticket | 設定裡宣告了但這次流量完全沒碰到的依賴列給我 有被打到的那些跳過 | uncovered | rewritten: "有宣告但沒有流量經過的呼叫有哪些？" → uncovered 1.00 (next observed-edges 0.81) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | 1.00 [1.00–1.00] → 1.00 [1.00–1.00] |
| train-ticket | which edges did our traffic run leave untouched, trying to find test coverage gaps | uncovered | rewritten: "which edges were never observed at runtime?" → uncovered 1.00 (next mentioned-only 0.67) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | 1.00 [1.00–1.00] → 1.00 [1.00–1.00] |
| train-ticket | ts-cancel-servce 宣告的依賴裡哪幾條執行期沒走過 | uncovered | rewritten: "ts-cancel-servce 宣告的依賴裡哪些邊是程式碼有宣告但流量沒跑到的？" → uncovered 0.78 (next dependents-of 0.51) | [unobserved-edges()] (correct) | [uncovered(), unobserved-edges()] (correct) | 1.00 [1.00–1.00] → 1.00 [1.00–1.00] |

- chat calls in this run: 309 (1034826 prompt + 19693 completion tokens)

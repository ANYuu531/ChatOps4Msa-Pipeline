# Follow-up questions

- 20 follow-ups (`src/test/resources/qa/follow-ups.tsv`), each the second message after a first question whose query is given
- model: `gpt-4.1-mini`; routing T/M/H 0.51/0.10/0.80; question-refiner=true, band 0.06/0.02
- right = a query that was run is the expected operator on the expected nodes; scored on the plan, not on the answer

| pipeline | right | wrong query | no query |
|---|---|---|---|
| planner, shown the previous turn | 20 | 0 | 0 |
| planner, not shown it | 6 | 13 | 1 |
| before the refiner | 20 | 0 | 0 |
| refiner applied to the follow-up (until 2026-11-29) | 19 | 1 | 0 |
| now | 20 | 0 | 0 |
| refiner applied, skipping the planner after "none of these" | 15 | 1 | 4 |

- the router alone was confident on 3 follow-ups, and not right on **0** of them (it never sees the previous turn; the planner is not asked when it is confident)
- applied to the follow-up, the refiner's rewording was accepted on 3, and not right on **1** of them
- now (the refiner is not asked once the thread holds a question), a rewording was accepted on 0, and not right on **0** of them
- the refiner said "none of these" on 4; the planner then got **4** of those right — what skipping the planner after "none of these" would lose here
- of the plans counted right for `now`, 1 ran a second query beside the expected one
- new-node: 10 follow-ups, router confident alone on 0, right now 10
- new-intent: 6 follow-ups, router confident alone on 0, right now 6
- scoped: 4 follow-ups, router confident alone on 3, right now 4

## A question that stands on its own, asked second

44 hold-out sentences the router is unsure of (the others take the same route wherever they are asked). Asked second, each follows one unrelated first question of its project. "Correct" = a query in an expected intent; for a sentence whose expected answer is "none", an empty plan.

| asked as | who plans | correct | wrong intent | empty plan |
|---|---|---|---|---|
| the first question, before the refiner | planner | 39 | 2 | 3 |
| the first question, now | refiner, else planner | 42 | 0 | 2 |
| the second question, now | planner, shown the unrelated previous turn | 40 | 2 | 2 |

Correct as the first question but not as the second:
  - bank-of-anthos: "which services open connections to accounts-db or ledger-db?" (expected db-users) — as the first question rewording rejected (rewrite routes to another intent) → planner; as the second, after "frontend 會呼叫哪些服務？", the planner ran [dependents-of(accounts-db), dependents-of(ledger-db)]
  - train-ticket: "are any dependencies based on docs alone rather than code?" (expected mentioned-only) — as the first question rewritten: "which edges have no provenance beyond the docs?" → mentioned-only 1.00 (next uncovered 0.62); as the second, after "ts-preserve-service 會呼叫哪些服務？", the planner ran [unobserved-edges()]

- chat calls: 212

## Every follow-up

A cell without a mark is right.

| project | first question | follow-up | expected | router alone | what the refiner does when applied | planner with the previous turn | planner without | before the refiner | refiner applied to the follow-up | now | refiner applied, skipping |
|---|---|---|---|---|---|---|---|---|---|---|---|
| bank-of-anthos | frontend 會呼叫哪些服務？ | 那 contacts 呢？ | dependencies-of(contacts) | dependents-of 0.67 (next dependencies-of 0.59) unsure (unsure) | rewording rejected (model: none of these) → planner | [dependencies-of(contacts)] | **wrong** [subgraph(contacts)] | [dependencies-of(contacts)] | [dependencies-of(contacts)] | [dependencies-of(contacts)] | **empty** [] |
| bank-of-anthos | Which services call ledgerwriter? | and balancereader? | dependents-of(balancereader) | dependents-of 0.75 (next dependencies-of 0.73) unsure (unsure) | rewording rejected (rewrite drifts from the question) → planner | [dependents-of(balancereader)] | **wrong** [subgraph(balancereader)] | [dependents-of(balancereader)] | [dependents-of(balancereader)] | [dependents-of(balancereader)] | [dependents-of(balancereader)] |
| bank-of-anthos | 如果 accounts-db 掛掉，哪些服務會受影響？ | 換成 ledger-db 呢？ | impact-of(ledger-db) | dependents-of 0.65 (next path 0.55) unsure (unsure) | rewording rejected (rewrite drifts from the question) → planner | [impact-of(ledger-db)] | [impact-of(ledger-db)] | [impact-of(ledger-db)] | [impact-of(ledger-db)] | [impact-of(ledger-db)] | [impact-of(ledger-db)] |
| bank-of-anthos | What has to be running before frontend can serve a request? | what about transactionhistory? | startup-needs(transactionhistory) | dependents-of 0.77 (next dependencies-of 0.75) unsure (unsure) | rewording rejected (model: none of these) → planner | [startup-needs(transactionhistory)] | **wrong** [subgraph(transactionhistory)] | [startup-needs(transactionhistory)] | [startup-needs(transactionhistory)] | [startup-needs(transactionhistory)] | **empty** [] |
| bank-of-anthos | transactionhistory 和 ledger-db 之間有沒有關係？ | 那跟 accounts-db 呢？ | path(transactionhistory, accounts-db) | dependents-of 0.71 (next path 0.65) unsure (unsure) | rewritten: "誰會呼叫 accounts-db？" → dependents-of 1.00 (next dependencies-of 0.80) | [path(transactionhistory, accounts-db)] | **wrong** [dependencies-of(accounts-db), dependents-of(accounts-db)] | [path(transactionhistory, accounts-db)] | **wrong** [dependents-of(accounts-db)] | [path(transactionhistory, accounts-db)] | **wrong** [dependents-of(accounts-db)] |
| bank-of-anthos | Which services call userservice? | same question for contacts | dependents-of(contacts) | startup-needs 0.66 (next dependencies-of 0.64) unsure (unsure) | rewording rejected (rewrite drifts from the question) → planner | [dependents-of(contacts)] | **wrong** [subgraph(contacts)] | [dependents-of(contacts)] | [dependents-of(contacts)] | [dependents-of(contacts)] | [dependents-of(contacts)] |
| bank-of-anthos | frontend 會呼叫哪些服務？ | 那誰會呼叫它？ | dependents-of(frontend) | dependencies-of 0.74 (next dependents-of 0.70) unsure (unsure) | untouched (the step does not apply) → planner | [dependents-of(frontend)] | **wrong** [dependents-of(contacts)] | [dependents-of(frontend)] | [dependents-of(frontend)] | [dependents-of(frontend)] | [dependents-of(frontend)] |
| bank-of-anthos | Which services call ledgerwriter? | and what does it call? | dependencies-of(ledgerwriter) | dependencies-of 0.55 (next externals 0.51) unsure (unsure) | untouched (the step does not apply) → planner | [dependencies-of(ledgerwriter)] | **wrong** [dependencies-of(frontend)] | [dependencies-of(ledgerwriter)] | [dependencies-of(ledgerwriter)] | [dependencies-of(ledgerwriter)] | [dependencies-of(ledgerwriter)] |
| bank-of-anthos | userservice 依賴哪些服務？ | 它掛掉的話誰會受影響？ | impact-of(userservice) | impact-of 0.71 (next async 0.41) unsure (unsure) | untouched (the step does not apply) → planner | [impact-of(userservice)] | **empty** [] | [impact-of(userservice)] | [impact-of(userservice)] | [impact-of(userservice)] | [impact-of(userservice)] |
| bank-of-anthos | What does contacts depend on? | what needs to be up before it starts? | startup-needs(contacts) | startup-needs 0.61 (next deploy-order 0.54) unsure (unsure) | untouched (the step does not apply) → planner | [startup-needs(contacts)] | **wrong** [startup-needs(frontend)] | [startup-needs(contacts)] | [startup-needs(contacts)] | [startup-needs(contacts)] | [startup-needs(contacts)] |
| bank-of-anthos | frontend 會呼叫哪些服務？ | 那有連到叢集外面的嗎？ | externals() | externals 0.69 (next about-report 0.61) unsure (unsure) | rewritten: "有沒有打到叢集外面的服務？" → externals 1.00 (next undeployed 0.72) | [externals()] | [externals()] | [externals()] | [externals()] | [externals()] | [externals()] |
| bank-of-anthos | Which services call ledgerwriter? | and which ones talk to a database? | db-users() | db-users 0.66 (next dependencies-of 0.49) | untouched (confident, outside the band) | [db-users()] | [db-users()] | [db-users()] | [db-users()] | [db-users()] | [db-users()] |
| train-ticket | ts-preserve-service 會呼叫哪些服務？ | 那 ts-travel-service 呢？ | dependencies-of(ts-travel-service) | dependents-of 0.67 (next dependencies-of 0.59) unsure (unsure) | rewording rejected (model: none of these) → planner | [dependencies-of(ts-travel-service)] | [dependencies-of(ts-travel-service)] | [dependencies-of(ts-travel-service)] | [dependencies-of(ts-travel-service)] | [dependencies-of(ts-travel-service)] | **empty** [] |
| train-ticket | Which services call ts-seat-service? | and ts-station-service? | dependents-of(ts-station-service) | dependents-of 0.75 (next dependencies-of 0.73) unsure (unsure) | rewritten: "who calls ts-station-service?" → dependents-of 1.00 (next dependencies-of 0.86) | [dependents-of(ts-station-service)] | **wrong** [dependencies-of(ts-station-service)] | [dependents-of(ts-station-service)] | [dependents-of(ts-station-service)] | [dependents-of(ts-station-service)] | [dependents-of(ts-station-service)] |
| train-ticket | ts-travel-plan-service 到 ts-basic-service 之間走哪條路？ | 那到 ts-price-service 呢？ | path(ts-travel-plan-service, ts-price-service) | dependents-of 0.66 (next dependencies-of 0.64) unsure (unsure) | rewording rejected (rewrite routes unsure) → planner | [path(ts-travel-plan-service, ts-price-service)] | **wrong** [dependencies-of(ts-price-service)] | [path(ts-travel-plan-service, ts-price-service)] | [path(ts-travel-plan-service, ts-price-service)] | [path(ts-travel-plan-service, ts-price-service)] | [path(ts-travel-plan-service, ts-price-service)] |
| train-ticket | Which services call ts-order-service? | what about ts-price-service? | dependents-of(ts-price-service) | dependents-of 0.77 (next dependencies-of 0.75) unsure (unsure) | rewording rejected (model: none of these) → planner | [dependencies-of(ts-price-service), dependents-of(ts-price-service)] | **wrong** [subgraph(ts-price-service)] | [dependencies-of(ts-price-service), dependents-of(ts-price-service)] | [dependencies-of(ts-price-service), dependents-of(ts-price-service)] | [dependencies-of(ts-price-service), dependents-of(ts-price-service)] | **empty** [] |
| train-ticket | ts-basic-service 掛掉會影響哪些服務？ | 那它自己依賴誰？ | dependencies-of(ts-basic-service) | dependencies-of 0.67 (next dependencies-of 0.67) unsure (unsure) | untouched (the step does not apply) → planner | [dependencies-of(ts-basic-service)] | **wrong** [dependencies-of(ts-common)] | [dependencies-of(ts-basic-service)] | [dependencies-of(ts-basic-service)] | [dependencies-of(ts-basic-service)] | [dependencies-of(ts-basic-service)] |
| train-ticket | What must be running before ts-preserve-service works? | and if it goes down, who is affected? | impact-of(ts-preserve-service) | impact-of 0.56 (next dependents-of 0.38) unsure (unsure) | untouched (the step does not apply) → planner | [impact-of(ts-preserve-service)] | **wrong** [impact-of(ts-notification-service)] | [impact-of(ts-preserve-service)] | [impact-of(ts-preserve-service)] | [impact-of(ts-preserve-service)] | [impact-of(ts-preserve-service)] |
| train-ticket | ts-preserve-service 會呼叫哪些服務？ | 那有用到訊息佇列的嗎？ | async() | async 0.75 (next dependencies-of 0.42) | untouched (confident, outside the band) | [async()] | [async()] | [async()] | [async()] | [async()] | [async()] |
| train-ticket | Which services call ts-seat-service? | are any of these edges only mentioned in the docs? | mentioned-only() | mentioned-only 0.79 (next uncovered 0.60) | untouched (confident, outside the band) | [mentioned-only()] | [mentioned-only()] | [mentioned-only()] | [mentioned-only()] | [mentioned-only()] | [mentioned-only()] |

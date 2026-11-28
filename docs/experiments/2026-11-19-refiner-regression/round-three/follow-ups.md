# Follow-up questions

- 16 follow-ups (`src/test/resources/qa/follow-ups.tsv`), each the second message after a first question whose query is given
- model: `gpt-4.1-mini`; routing T/M/H 0.51/0.10/0.80; question-refiner=true, band 0.06/0.02
- right = a query that was run is the expected operator on the expected nodes; scored on the plan, not on the answer

| pipeline | right | wrong query | no query |
|---|---|---|---|
| planner, shown the previous turn | 16 | 0 | 0 |
| planner, not shown it | 2 | 13 | 1 |
| before the refiner | 16 | 0 | 0 |
| now | 15 | 1 | 0 |
| now, skipping the planner after "none of these" | 11 | 1 | 4 |

- the router alone was confident on 0 follow-ups, and not right on **0** of them (it never sees the previous turn; the planner is not asked when it is confident)
- the refiner's rewording was accepted on 2, and not right on **1** of them
- the refiner said "none of these" on 4; the planner then got **4** of those right — what skipping the planner after "none of these" would lose here
- chat calls: 47

## Every follow-up

A cell without a mark is right.

| project | first question | follow-up | expected | router alone | what the refiner did | planner with the previous turn | planner without | before the refiner | now | now, skipping |
|---|---|---|---|---|---|---|---|---|---|---|
| bank-of-anthos | frontend 會呼叫哪些服務？ | 那 contacts 呢？ | dependencies-of(contacts) | dependents-of 0.67 (next dependencies-of 0.59) unsure (unsure) | rewording rejected (model: none of these) → planner | [dependencies-of(contacts)] | **wrong** [subgraph(contacts)] | [dependencies-of(contacts)] | [dependencies-of(contacts)] | **empty** [] |
| bank-of-anthos | Which services call ledgerwriter? | and balancereader? | dependents-of(balancereader) | dependents-of 0.75 (next dependencies-of 0.73) unsure (unsure) | rewritten: "who calls balancereader?" → dependents-of 1.00 (next dependencies-of 0.86) | [dependents-of(balancereader)] | **wrong** [subgraph(balancereader)] | [dependents-of(balancereader)] | [dependents-of(balancereader)] | [dependents-of(balancereader)] |
| bank-of-anthos | 如果 accounts-db 掛掉，哪些服務會受影響？ | 換成 ledger-db 呢？ | impact-of(ledger-db) | dependents-of 0.65 (next path 0.55) unsure (unsure) | rewording rejected (rewrite drifts from the question) → planner | [impact-of(ledger-db)] | [impact-of(ledger-db)] | [impact-of(ledger-db)] | [impact-of(ledger-db)] | [impact-of(ledger-db)] |
| bank-of-anthos | What has to be running before frontend can serve a request? | what about transactionhistory? | startup-needs(transactionhistory) | dependents-of 0.77 (next dependencies-of 0.75) unsure (unsure) | rewording rejected (model: none of these) → planner | [startup-needs(transactionhistory)] | **wrong** [subgraph(transactionhistory)] | [startup-needs(transactionhistory)] | [startup-needs(transactionhistory)] | **empty** [] |
| bank-of-anthos | transactionhistory 和 ledger-db 之間有沒有關係？ | 那跟 accounts-db 呢？ | path(transactionhistory, accounts-db) | dependents-of 0.71 (next path 0.65) unsure (unsure) | rewritten: "誰會呼叫 accounts-db？" → dependents-of 1.00 (next dependencies-of 0.80) | [path(transactionhistory, accounts-db)] | **wrong** [dependencies-of(accounts-db), dependents-of(accounts-db)] | [path(transactionhistory, accounts-db)] | **wrong** [dependents-of(accounts-db)] | **wrong** [dependents-of(accounts-db)] |
| bank-of-anthos | Which services call userservice? | same question for contacts | dependents-of(contacts) | startup-needs 0.66 (next dependencies-of 0.64) unsure (unsure) | rewording rejected (rewrite drifts from the question) → planner | [dependents-of(contacts)] | **wrong** [subgraph(contacts)] | [dependents-of(contacts)] | [dependents-of(contacts)] | [dependents-of(contacts)] |
| bank-of-anthos | frontend 會呼叫哪些服務？ | 那誰會呼叫它？ | dependents-of(frontend) | dependencies-of 0.74 (next dependents-of 0.70) unsure (unsure) | untouched (the step does not apply) → planner | [dependents-of(frontend)] | **wrong** [dependents-of(contacts)] | [dependents-of(frontend)] | [dependents-of(frontend)] | [dependents-of(frontend)] |
| bank-of-anthos | Which services call ledgerwriter? | and what does it call? | dependencies-of(ledgerwriter) | dependencies-of 0.55 (next externals 0.51) unsure (unsure) | untouched (the step does not apply) → planner | [dependencies-of(ledgerwriter)] | **wrong** [dependencies-of(frontend)] | [dependencies-of(ledgerwriter)] | [dependencies-of(ledgerwriter)] | [dependencies-of(ledgerwriter)] |
| bank-of-anthos | userservice 依賴哪些服務？ | 它掛掉的話誰會受影響？ | impact-of(userservice) | impact-of 0.71 (next async 0.41) unsure (unsure) | untouched (the step does not apply) → planner | [impact-of(userservice)] | **empty** [] | [impact-of(userservice)] | [impact-of(userservice)] | [impact-of(userservice)] |
| bank-of-anthos | What does contacts depend on? | what needs to be up before it starts? | startup-needs(contacts) | startup-needs 0.61 (next deploy-order 0.54) unsure (unsure) | untouched (the step does not apply) → planner | [startup-needs(contacts)] | **wrong** [startup-needs(frontend)] | [startup-needs(contacts)] | [startup-needs(contacts)] | [startup-needs(contacts)] |
| train-ticket | ts-preserve-service 會呼叫哪些服務？ | 那 ts-travel-service 呢？ | dependencies-of(ts-travel-service) | dependents-of 0.67 (next dependencies-of 0.59) unsure (unsure) | rewording rejected (model: none of these) → planner | [dependencies-of(ts-travel-service)] | [dependencies-of(ts-travel-service)] | [dependencies-of(ts-travel-service)] | [dependencies-of(ts-travel-service)] | **empty** [] |
| train-ticket | Which services call ts-seat-service? | and ts-station-service? | dependents-of(ts-station-service) | dependents-of 0.75 (next dependencies-of 0.73) unsure (unsure) | rewording rejected (rewrite drifts from the question) → planner | [dependents-of(ts-station-service)] | **wrong** [dependencies-of(ts-station-service)] | [dependents-of(ts-station-service)] | [dependents-of(ts-station-service)] | [dependents-of(ts-station-service)] |
| train-ticket | ts-travel-plan-service 到 ts-basic-service 之間走哪條路？ | 那到 ts-price-service 呢？ | path(ts-travel-plan-service, ts-price-service) | dependents-of 0.66 (next dependencies-of 0.64) unsure (unsure) | rewording rejected (rewrite routes unsure) → planner | [path(ts-travel-plan-service, ts-price-service)] | **wrong** [dependencies-of(ts-price-service)] | [path(ts-travel-plan-service, ts-price-service)] | [path(ts-travel-plan-service, ts-price-service)] | [path(ts-travel-plan-service, ts-price-service)] |
| train-ticket | Which services call ts-order-service? | what about ts-price-service? | dependents-of(ts-price-service) | dependents-of 0.77 (next dependencies-of 0.75) unsure (unsure) | rewording rejected (model: none of these) → planner | [dependencies-of(ts-price-service), dependents-of(ts-price-service)] | **wrong** [subgraph(ts-price-service)] | [dependencies-of(ts-price-service), dependents-of(ts-price-service)] | [dependencies-of(ts-price-service), dependents-of(ts-price-service)] | **empty** [] |
| train-ticket | ts-basic-service 掛掉會影響哪些服務？ | 那它自己依賴誰？ | dependencies-of(ts-basic-service) | dependencies-of 0.67 (next dependencies-of 0.67) unsure (unsure) | untouched (the step does not apply) → planner | [dependencies-of(ts-basic-service)] | **wrong** [dependencies-of(ts-common)] | [dependencies-of(ts-basic-service)] | [dependencies-of(ts-basic-service)] | [dependencies-of(ts-basic-service)] |
| train-ticket | What must be running before ts-preserve-service works? | and if it goes down, who is affected? | impact-of(ts-preserve-service) | impact-of 0.56 (next dependents-of 0.38) unsure (unsure) | untouched (the step does not apply) → planner | [impact-of(ts-preserve-service)] | **wrong** [impact-of(ts-notification-service)] | [impact-of(ts-preserve-service)] | [impact-of(ts-preserve-service)] | [impact-of(ts-preserve-service)] |

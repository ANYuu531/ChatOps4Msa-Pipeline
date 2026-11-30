# Follow-up questions

- 20 follow-ups (`src/test/resources/qa/follow-ups.tsv`), each the second message after a first question whose query is given
- model: `gpt-4.1-mini`; routing T/M/H 0.51/0.10/0.80; question-refiner=true
- right = every expected query was run (operator and nodes); scored on the plan, not on the answer. A scoped follow-up expects the whole-system list **and** the first question's query; "whole system only" = it got the list alone, which is what the router does when it is confident and the planner is not asked (counted right until 2026-11-30)

| pipeline | right | wrong query | no query | whole system only |
|---|---|---|---|---|
| planner, shown the previous turn | 16 | 0 | 0 | 4 |
| planner, not shown it | 3 | 12 | 1 | 4 |
| before the refiner | 16 | 0 | 0 | 4 |
| refiner applied to the follow-up (until 2026-11-29) | 15 | 1 | 0 | 4 |
| now | 19 | 0 | 0 | 1 |
| refiner applied, skipping the planner after "none of these" | 11 | 1 | 4 | 4 |

- the router alone was confident on 3 follow-ups, and not right on **3** of them (it never sees the previous turn; the planner is not asked when it is confident)
- applied to the follow-up, the refiner's rewording was accepted on 2, and not right on **2** of them
- now (the refiner is not asked once the thread holds a question), a rewording was accepted on 0, and not right on **0** of them
- the refiner said "none of these" on 4; the planner then got **4** of those right — what skipping the planner after "none of these" would lose here
- of the plans counted right for `now`, 0 ran a second query beside the expected one
- new-node: 10 follow-ups, router confident alone on 0, right now 10
- new-intent: 6 follow-ups, router confident alone on 0, right now 6
- scoped: 4 follow-ups, router confident alone on 3, right now 3, whole system only now 1

## A question that stands on its own, asked second

44 hold-out sentences the router is unsure of (the others take the same route wherever they are asked). Asked second, each follows one unrelated first question of its project. "Correct" = a query in an expected intent; for a sentence whose expected answer is "none", an empty plan.

| asked as | who plans | correct | wrong intent | empty plan |
|---|---|---|---|---|
| the first question, before the refiner | planner | 39 | 3 | 2 |
| the first question, now | refiner, else planner | 42 | 0 | 2 |
| the second question, now | planner, shown the unrelated previous turn | 39 | 3 | 2 |

Correct as the first question but not as the second:
  - bank-of-anthos: "which services open connections to accounts-db or ledger-db?" (expected db-users) — as the first question rewording rejected (rewrite drifts from the question) → planner; as the second, after "frontend 會呼叫哪些服務？", the planner ran [dependents-of(accounts-db), dependents-of(ledger-db)]
  - train-ticket: "有哪些依賴關係目前還缺流量佐證？" (expected uncovered) — as the first question rewritten: "哪些邊沒有被流量覆蓋？" → uncovered 1.00 (next observed-edges 0.74); as the second, after "ts-preserve-service 會呼叫哪些服務？", the planner ran [mentioned-only()]
  - train-ticket: "are any dependencies based on docs alone rather than code?" (expected mentioned-only) — as the first question rewritten: "which edges have no provenance beyond the docs?" → mentioned-only 1.00 (next uncovered 0.62); as the second, after "ts-preserve-service 會呼叫哪些服務？", the planner ran [unobserved-edges()]

- chat calls: 217

## Scoped follow-ups: the reply under `now`

A right plan runs both queries; whether the reply then answers about the first question's services, or still lists the whole system, is for a reader to judge.

### bank-of-anthos: "frontend 會呼叫哪些服務？" → "那有連到叢集外面的嗎？"

- plan now: `[externals()]` (global only)
- the first question's answer, by the engine: `5 edge(s): - frontend -> ledgerwriter [sync-http]; confidence=observed; provenance=runtime+code+doc; runtime observed: YES (6 requests); provenance ref: istio_requests_total frontend->ledgerwriter = 6 (+2 more) - frontend -> balancereader [sync-http]; confidence=observed; provenance=runtime+code+doc; runtime observed: YES (14 requests); provenance ref: istio_requests_total frontend->balancereader = 14 (+3 more) - frontend -> transactionhistory [sync-http]; confidence=observed; provenance=runtime+code+doc; runtime observed: YES (14 requests); provenance ref: istio_requests_total frontend->transactionhistory = 14 (+3 more) - frontend -> userservice [sync-http]; confidence=observed; provenance=runtime+code+doc; runtime observed: YES (4 requests); provenance ref: istio_requests_total frontend->userservice = 4 (+4 more) - frontend -> contacts [sync-http]; confidence=observed; provenance=runtime+code+doc; runtime observed: YES (14 requests); provenance ref: istio_requests_total frontend->contacts = 14 (+3 more)`

> 這個報告中沒有觀察到任何連到叢集外部的連線（external egress edges）。  
> - Istio 在 HTTP 和 TCP 查詢中都沒有發現外部呼叫的證據。  
> - 報告建議如果預期有外部呼叫，需設定 ServiceEntry 並驅動流量後重新收集證據。  
> 
> 所以目前的依賴圖只包含叢集內部的服務與資料庫連線。

### bank-of-anthos: "Which services call ledgerwriter?" → "and which ones talk to a database?"

- plan now: `[db-users(), dependents-of(ledgerwriter)]` (right)
- the first question's answer, by the engine: `1 edge(s): - frontend -> ledgerwriter [sync-http]; confidence=observed; provenance=runtime+code+doc; runtime observed: YES (6 requests); provenance ref: istio_requests_total frontend->ledgerwriter = 6 (+2 more)`

> The services that talk to a database in the bank-of-anthos namespace are:
> 
> - ledgerwriter → ledger-db (observed at runtime, TCP connections)
> - balancereader → ledger-db (observed at runtime, TCP connections)
> - transactionhistory → ledger-db (observed at runtime, TCP connections)
> - userservice → accounts-db (observed at runtime, TCP connections)
> - contacts → accounts-db (observed at runtime, TCP connections)
> 
> All these database edges were confirmed by runtime TCP connection observations.

### train-ticket: "ts-preserve-service 會呼叫哪些服務？" → "那有用到訊息佇列的嗎？"

- plan now: `[async(), dependencies-of(ts-preserve-service)]` (right)
- the first question's answer, by the engine: `6 edge(s): - ts-preserve-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:129 - ts-preserve-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:278 - ts-preserve-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:365 - ts-preserve-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:396 - ts-preserve-service -> ts-food-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:411 - ts-preserve-service -> ts-consign-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:425`

> 有的，根據報告中的依賴關係：
> 
> - ts-delivery-service 與 rabbitmq 之間有非同步（async）訊息佇列依賴，文件中有宣告但執行期未觀察到。
> - ts-notification-service 與 rabbitmq 之間也有非同步訊息佇列依賴，文件中有宣告但執行期未觀察到。
> - rabbitmq 反向也有非同步依賴到 ts-notification-service 和 ts-delivery-service。
> 
> 這些依賴都是從文件（application.yml）中宣告的，執行期沒有流量觀察到（因為是 greenfield 靜態分析）。
> 
> 總結：
> - 有兩個服務（ts-delivery-service、ts-notification-service）使用 RabbitMQ 訊息佇列，屬於非同步通訊，但目前沒有執行期流量證據。

### train-ticket: "Which services call ts-seat-service?" → "are any of these edges only mentioned in the docs?"

- plan now: `[mentioned-only(), dependents-of(ts-seat-service)]` (right)
- the first question's answer, by the engine: `6 edge(s): - ts-travel-plan-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:244 - ts-preserve-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:278 - ts-rebook-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-rebook-service/src/main/java/rebook/service/RebookServiceImpl.java:251 - ts-travel-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java:552 - ts-preserve-other-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:277 - ts-travel2-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel2-service/src/main/java/travel2/service/TravelServiceImpl.java:463`

> No, none of the edges are only mentioned in the docs. According to the graph facts, every edge has a usage signal declared in code or documentation, but none are runtime-observed. So all edges are declared in code/docs with a usage signal, not just mentioned without evidence.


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
| bank-of-anthos | frontend 會呼叫哪些服務？ | 那有連到叢集外面的嗎？ | externals() | externals 0.69 (next about-report 0.61) unsure (unsure) | rewritten: "有沒有打到叢集外面的服務？" → externals 1.00 (next undeployed 0.72) | **global only** [externals()] | **global only** [externals()] | **global only** [externals()] | **global only** [externals()] | **global only** [externals()] | **global only** [externals()] |
| bank-of-anthos | Which services call ledgerwriter? | and which ones talk to a database? | db-users() | db-users 0.66 (next dependencies-of 0.49) | untouched (confident) | **global only** [db-users()] | **global only** [db-users()] | **global only** [db-users()] | **global only** [db-users()] | [db-users(), dependents-of(ledgerwriter)] | **global only** [db-users()] |
| train-ticket | ts-preserve-service 會呼叫哪些服務？ | 那 ts-travel-service 呢？ | dependencies-of(ts-travel-service) | dependents-of 0.67 (next dependencies-of 0.59) unsure (unsure) | rewording rejected (model: none of these) → planner | [dependencies-of(ts-travel-service)] | [dependencies-of(ts-travel-service)] | [dependencies-of(ts-travel-service)] | [dependencies-of(ts-travel-service)] | [dependencies-of(ts-travel-service)] | **empty** [] |
| train-ticket | Which services call ts-seat-service? | and ts-station-service? | dependents-of(ts-station-service) | dependents-of 0.75 (next dependencies-of 0.73) unsure (unsure) | rewording rejected (rewrite drifts from the question) → planner | [dependents-of(ts-station-service)] | **wrong** [dependencies-of(ts-station-service)] | [dependents-of(ts-station-service)] | [dependents-of(ts-station-service)] | [dependents-of(ts-station-service)] | [dependents-of(ts-station-service)] |
| train-ticket | ts-travel-plan-service 到 ts-basic-service 之間走哪條路？ | 那到 ts-price-service 呢？ | path(ts-travel-plan-service, ts-price-service) | dependents-of 0.66 (next dependencies-of 0.64) unsure (unsure) | rewording rejected (rewrite routes unsure) → planner | [path(ts-travel-plan-service, ts-price-service)] | **wrong** [dependencies-of(ts-price-service)] | [path(ts-travel-plan-service, ts-price-service)] | [path(ts-travel-plan-service, ts-price-service)] | [path(ts-travel-plan-service, ts-price-service)] | [path(ts-travel-plan-service, ts-price-service)] |
| train-ticket | Which services call ts-order-service? | what about ts-price-service? | dependents-of(ts-price-service) | dependents-of 0.77 (next dependencies-of 0.75) unsure (unsure) | rewording rejected (model: none of these) → planner | [dependents-of(ts-price-service)] | [dependencies-of(ts-price-service), dependents-of(ts-price-service), impact-of(ts-price-service)] | [dependents-of(ts-price-service)] | [dependents-of(ts-price-service)] | [dependents-of(ts-price-service)] | **empty** [] |
| train-ticket | ts-basic-service 掛掉會影響哪些服務？ | 那它自己依賴誰？ | dependencies-of(ts-basic-service) | dependencies-of 0.67 (next dependencies-of 0.67) unsure (unsure) | untouched (the step does not apply) → planner | [dependencies-of(ts-basic-service)] | **wrong** [dependencies-of(ts-common)] | [dependencies-of(ts-basic-service)] | [dependencies-of(ts-basic-service)] | [dependencies-of(ts-basic-service)] | [dependencies-of(ts-basic-service)] |
| train-ticket | What must be running before ts-preserve-service works? | and if it goes down, who is affected? | impact-of(ts-preserve-service) | impact-of 0.56 (next dependents-of 0.38) unsure (unsure) | untouched (the step does not apply) → planner | [impact-of(ts-preserve-service)] | **wrong** [impact-of(ts-notification-service)] | [impact-of(ts-preserve-service)] | [impact-of(ts-preserve-service)] | [impact-of(ts-preserve-service)] | [impact-of(ts-preserve-service)] |
| train-ticket | ts-preserve-service 會呼叫哪些服務？ | 那有用到訊息佇列的嗎？ | async() | async 0.75 (next dependencies-of 0.42) | untouched (confident) | **global only** [async()] | **global only** [async()] | **global only** [async()] | **global only** [async()] | [async(), dependencies-of(ts-preserve-service)] | **global only** [async()] |
| train-ticket | Which services call ts-seat-service? | are any of these edges only mentioned in the docs? | mentioned-only() | mentioned-only 0.79 (next uncovered 0.60) | untouched (confident) | **global only** [mentioned-only()] | **global only** [mentioned-only()] | **global only** [mentioned-only()] | **global only** [mentioned-only()] | [mentioned-only(), dependents-of(ts-seat-service)] | **global only** [mentioned-only()] |

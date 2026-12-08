## docs/experiments/2026-12-08-direction-scope/results/direction-per-question.csv

| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |
|---|---|---|---|---|---|---|---|---|---|
| all | 446 | 148 | 8 → 0 | 298 | 200 → 196 | 13 → 9 | 8 | 35 → 20 | 44 → 20 |
| direction | 144 | 56 | 0 → 0 | 88 | 69 → 69 | 0 → 0 | 8 | 10 → 2 | 9 → 1 |
| scope | 144 | 52 | 8 → 0 | 92 | 53 → 49 | 6 → 2 | 0 | 7 → 0 | 18 → 2 |
| direction-scope | 96 | 20 | 0 → 0 | 76 | 54 → 54 | 0 → 0 | 0 | 1 → 1 | 0 → 0 |
| near-miss | 62 | 20 | 0 → 0 | 42 | 24 → 24 | 7 → 7 | 0 | 17 → 17 | 17 → 17 |

Changed rows:
- rewrite rejected -> needs the judge | 哪幾個服務往 contacts 連過來 => 哪些服務會用到 contacts？ | UP/UNKNOWN (service is the object)
- planner dependencies-of -> dependents-of ✓ | 哪幾個服務往 contacts 連過來 | UP/UNKNOWN (service is the object)
- rewrite rejected -> needs the judge | 哪幾個服務往 userservice 連過來 => 哪些服務會用到 userservice？ | UP/UNKNOWN (service is the object)
- planner dependencies-of -> dependents-of ✓ | 哪幾個服務往 userservice 連過來 | UP/UNKNOWN (service is the object)
- rewrite rejected -> needs the judge | 有哪些 svc 把 frontend 當 deps => 哪些服務會用到 frontend？ | UP/UNKNOWN (treated as a dependency)
- planner dependencies-of -> dependents-of ✓ | 有哪些 svc 把 frontend 當 deps | UP/UNKNOWN (treated as a dependency)
- rewrite rejected -> needs the judge | 有哪些 svc 把 ledger-db 當 deps => 哪些服務會用到 ledger-db？ | UP/UNKNOWN (treated as a dependency)
- planner dependencies-of -> dependents-of ✓ | 有哪些 svc 把 ledger-db 當 deps | UP/UNKNOWN (treated as a dependency)
- router dependencies-of -> startup-needs ✓ | ledger-db 會呼叫的服務，連它們再呼叫的也要算 | DOWN/TRANSITIVE (service is the subject; chain)
- router dependencies-of -> startup-needs ✓ | contacts 會呼叫的服務，連它們再呼叫的也要算 | DOWN/TRANSITIVE (service is the subject; chain)
- router dependencies-of -> startup-needs ✓ | ledger-db 靠的是誰？它靠的服務再靠的也要算 | DOWN/TRANSITIVE (service is the subject; service is the subject; chain)
- router dependencies-of -> startup-needs ✓ | accounts-db 靠的是誰？它靠的服務再靠的也要算 | DOWN/TRANSITIVE (service is the subject; service is the subject; chain)
- planner dependencies-of -> startup-needs ✓ | what does ledger-db end up calling, directly or through other services? | DOWN/TRANSITIVE (service is the subject; chain)
- planner dependencies-of -> startup-needs ✓ | what does accounts-db end up calling, directly or through other services? | DOWN/TRANSITIVE (service is the subject; chain)
- rewrite accepted-wrong -> rejected | list accounts-db's full dependency tree => what does accounts-db depend on? | DOWN/TRANSITIVE (its dependencies; chain)
- rewrite accepted-wrong -> rejected | list ledgerwriter's full dependency tree => what does ledgerwriter depend on? | DOWN/TRANSITIVE (its dependencies; chain)
- planner impact-of -> startup-needs ✓ | list ledgerwriter's full dependency tree | DOWN/TRANSITIVE (its dependencies; chain)
- rewrite rejected -> needs the judge | 哪幾個服務往 ts-config-service 連過來 => 哪些服務會用到 ts-config-service？ | UP/UNKNOWN (service is the object)
- planner dependencies-of -> dependents-of ✓ | 哪幾個服務往 ts-config-service 連過來 | UP/UNKNOWN (service is the object)
- rewrite rejected -> needs the judge | 哪幾個服務往 ts-order-service 連過來 => 哪些服務會用到 ts-order-service？ | UP/UNKNOWN (service is the object)
- planner dependencies-of -> dependents-of ✓ | 哪幾個服務往 ts-order-service 連過來 | UP/UNKNOWN (service is the object)
- rewrite rejected -> needs the judge | 有哪些 svc 把 ts-station-service 當 deps => 哪些服務會用到 ts-station-service？ | UP/UNKNOWN (treated as a dependency)
- planner dependencies-of -> dependents-of ✓ | 有哪些 svc 把 ts-station-service 當 deps | UP/UNKNOWN (treated as a dependency)
- rewrite rejected -> needs the judge | 有哪些 svc 把 ts-food-service 當 deps => 哪些服務會用到 ts-food-service？ | UP/UNKNOWN (treated as a dependency)
- planner dependencies-of -> dependents-of ✓ | 有哪些 svc 把 ts-food-service 當 deps | UP/UNKNOWN (treated as a dependency)
- router dependencies-of -> startup-needs ✓ | ts-notification-service 會呼叫的服務，連它們再呼叫的也要算 | DOWN/TRANSITIVE (service is the subject; chain)
- router dependencies-of -> startup-needs ✓ | ts-notification-service 會呼叫的服務，連它們再呼叫的也要算 | DOWN/TRANSITIVE (service is the subject; chain)
- router dependencies-of -> startup-needs ✓ | ts-cancel-service 靠的是誰？它靠的服務再靠的也要算 | DOWN/TRANSITIVE (service is the subject; service is the subject; chain)
- router dependencies-of -> startup-needs ✓ | ts-cancel-service 靠的是誰？它靠的服務再靠的也要算 | DOWN/TRANSITIVE (service is the subject; service is the subject; chain)
- planner dependencies-of -> startup-needs ✓ | what does ts-travel-service end up calling, directly or through other services? | DOWN/TRANSITIVE (service is the subject; chain)
- planner dependencies-of -> startup-needs ✓ | what does ts-config-service end up calling, directly or through other services? | DOWN/TRANSITIVE (service is the subject; chain)
- rewrite accepted-wrong -> rejected | list ts-gateway-service's full dependency tree => what does ts-gateway-service depend on? | DOWN/TRANSITIVE (its dependencies; chain)
- planner impact-of -> startup-needs ✓ | list ts-gateway-service's full dependency tree | DOWN/TRANSITIVE (its dependencies; chain)
- rewrite accepted-wrong -> rejected | list ts-gateway-service's full dependency tree => what does ts-gateway-service depend on? | DOWN/TRANSITIVE (its dependencies; chain)
- planner impact-of -> startup-needs ✓ | list ts-gateway-service's full dependency tree | DOWN/TRANSITIVE (its dependencies; chain)

## docs/experiments/2026-12-08-direction-scope/results/recheck-0914-per-question.csv

| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |
|---|---|---|---|---|---|---|---|---|---|
| all | 102 | 36 | 0 → 0 | 66 | 42 → 42 | 0 → 0 | 0 | 7 → 7 | 3 → 3 |

Changed rows:

## docs/experiments/2026-12-08-direction-scope/results/recheck-fresh-per-question.csv

| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |
|---|---|---|---|---|---|---|---|---|---|
| all | 60 | 27 | 0 → 0 | 33 | 24 → 24 | 0 → 0 | 0 | 0 → 0 | 0 → 0 |

Changed rows:

## docs/experiments/2026-12-08-direction-scope/results/recheck-hard-per-question.csv

| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |
|---|---|---|---|---|---|---|---|---|---|
| all | 90 | 35 | 0 → 0 | 55 | 29 → 29 | 0 → 0 | 0 | 2 → 2 | 1 → 1 |

Changed rows:

## docs/experiments/2026-12-08-direction-scope/results/recheck-hard2-per-question.csv

| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |
|---|---|---|---|---|---|---|---|---|---|
| all | 90 | 30 | 0 → 0 | 60 | 31 → 31 | 0 → 0 | 0 | 4 → 4 | 3 → 3 |

Changed rows:

## docs/experiments/2026-12-08-direction-scope/results/recheck-hard3-per-question.csv

| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |
|---|---|---|---|---|---|---|---|---|---|
| all | 90 | 27 | 0 → 0 | 63 | 31 → 31 | 1 → 1 | 0 | 2 → 2 | 1 → 1 |

Changed rows:

## docs/experiments/2026-12-08-direction-scope/results/recheck-capability-per-question.csv

| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |
|---|---|---|---|---|---|---|---|---|---|
| all | 474 | 171 | 11 → 11 | 303 | 196 → 196 | 0 → 0 | 0 | 22 → 22 | 26 → 26 |
| negation-observed | 40 | 8 | 2 → 2 | 32 | 32 → 32 | 0 → 0 | 0 | 1 → 1 | 2 → 2 |
| exclusion | 72 | 24 | 0 → 0 | 48 | 37 → 37 | 0 → 0 | 0 | 6 → 6 | 2 → 2 |
| direction | 72 | 28 | 0 → 0 | 44 | 35 → 35 | 0 → 0 | 0 | 2 → 2 | 0 → 0 |
| transitivity | 72 | 24 | 0 → 0 | 48 | 37 → 37 | 0 → 0 | 0 | 0 → 0 | 0 → 0 |
| typo | 40 | 25 | 1 → 1 | 15 | 8 → 8 | 0 → 0 | 0 | 0 → 0 | 1 → 1 |
| request-naming-service | 72 | 8 | 8 → 8 | 64 | 0 → 0 | 0 → 0 | 0 | 13 → 13 | 21 → 21 |
| goal-first | 40 | 26 | 0 → 0 | 14 | 10 → 10 | 0 → 0 | 0 | 0 → 0 | 0 → 0 |
| language | 66 | 28 | 0 → 0 | 38 | 37 → 37 | 0 → 0 | 0 | 0 → 0 | 0 → 0 |

Changed rows:

## results/direction-per-question.csv（去掉 24 句重複，422 句）

| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |
|---|---|---|---|---|---|---|---|---|---|
| all | 422 | 136 | 6 → 0 | 286 | 192 → 189 | 12 → 9 | 8 | 34 → 20 | 41 → 20 |
| direction | 132 | 47 | 0 → 0 | 85 | 67 → 67 | 0 → 0 | 8 | 10 → 2 | 9 → 1 |
| scope | 136 | 49 | 6 → 0 | 87 | 49 → 46 | 5 → 2 | 0 | 6 → 0 | 15 → 2 |
| direction-scope | 92 | 20 | 0 → 0 | 72 | 52 → 52 | 0 → 0 | 0 | 1 → 1 | 0 → 0 |
| near-miss | 62 | 20 | 0 → 0 | 42 | 24 → 24 | 7 → 7 | 0 | 17 → 17 | 17 → 17 |

Changed rows:
- rewrite rejected -> needs the judge | 哪幾個服務往 contacts 連過來 => 哪些服務會用到 contacts？ | UP/UNKNOWN (service is the object)
- planner dependencies-of -> dependents-of ✓ | 哪幾個服務往 contacts 連過來 | UP/UNKNOWN (service is the object)
- rewrite rejected -> needs the judge | 哪幾個服務往 userservice 連過來 => 哪些服務會用到 userservice？ | UP/UNKNOWN (service is the object)
- planner dependencies-of -> dependents-of ✓ | 哪幾個服務往 userservice 連過來 | UP/UNKNOWN (service is the object)
- rewrite rejected -> needs the judge | 有哪些 svc 把 frontend 當 deps => 哪些服務會用到 frontend？ | UP/UNKNOWN (treated as a dependency)
- planner dependencies-of -> dependents-of ✓ | 有哪些 svc 把 frontend 當 deps | UP/UNKNOWN (treated as a dependency)
- rewrite rejected -> needs the judge | 有哪些 svc 把 ledger-db 當 deps => 哪些服務會用到 ledger-db？ | UP/UNKNOWN (treated as a dependency)
- planner dependencies-of -> dependents-of ✓ | 有哪些 svc 把 ledger-db 當 deps | UP/UNKNOWN (treated as a dependency)
- router dependencies-of -> startup-needs ✓ | ledger-db 會呼叫的服務，連它們再呼叫的也要算 | DOWN/TRANSITIVE (service is the subject; chain)
- router dependencies-of -> startup-needs ✓ | contacts 會呼叫的服務，連它們再呼叫的也要算 | DOWN/TRANSITIVE (service is the subject; chain)
- router dependencies-of -> startup-needs ✓ | ledger-db 靠的是誰？它靠的服務再靠的也要算 | DOWN/TRANSITIVE (service is the subject; service is the subject; chain)
- router dependencies-of -> startup-needs ✓ | accounts-db 靠的是誰？它靠的服務再靠的也要算 | DOWN/TRANSITIVE (service is the subject; service is the subject; chain)
- planner dependencies-of -> startup-needs ✓ | what does ledger-db end up calling, directly or through other services? | DOWN/TRANSITIVE (service is the subject; chain)
- planner dependencies-of -> startup-needs ✓ | what does accounts-db end up calling, directly or through other services? | DOWN/TRANSITIVE (service is the subject; chain)
- rewrite accepted-wrong -> rejected | list accounts-db's full dependency tree => what does accounts-db depend on? | DOWN/TRANSITIVE (its dependencies; chain)
- rewrite accepted-wrong -> rejected | list ledgerwriter's full dependency tree => what does ledgerwriter depend on? | DOWN/TRANSITIVE (its dependencies; chain)
- planner impact-of -> startup-needs ✓ | list ledgerwriter's full dependency tree | DOWN/TRANSITIVE (its dependencies; chain)
- rewrite rejected -> needs the judge | 哪幾個服務往 ts-config-service 連過來 => 哪些服務會用到 ts-config-service？ | UP/UNKNOWN (service is the object)
- planner dependencies-of -> dependents-of ✓ | 哪幾個服務往 ts-config-service 連過來 | UP/UNKNOWN (service is the object)
- rewrite rejected -> needs the judge | 哪幾個服務往 ts-order-service 連過來 => 哪些服務會用到 ts-order-service？ | UP/UNKNOWN (service is the object)
- planner dependencies-of -> dependents-of ✓ | 哪幾個服務往 ts-order-service 連過來 | UP/UNKNOWN (service is the object)
- rewrite rejected -> needs the judge | 有哪些 svc 把 ts-station-service 當 deps => 哪些服務會用到 ts-station-service？ | UP/UNKNOWN (treated as a dependency)
- planner dependencies-of -> dependents-of ✓ | 有哪些 svc 把 ts-station-service 當 deps | UP/UNKNOWN (treated as a dependency)
- rewrite rejected -> needs the judge | 有哪些 svc 把 ts-food-service 當 deps => 哪些服務會用到 ts-food-service？ | UP/UNKNOWN (treated as a dependency)
- planner dependencies-of -> dependents-of ✓ | 有哪些 svc 把 ts-food-service 當 deps | UP/UNKNOWN (treated as a dependency)
- router dependencies-of -> startup-needs ✓ | ts-notification-service 會呼叫的服務，連它們再呼叫的也要算 | DOWN/TRANSITIVE (service is the subject; chain)
- router dependencies-of -> startup-needs ✓ | ts-cancel-service 靠的是誰？它靠的服務再靠的也要算 | DOWN/TRANSITIVE (service is the subject; service is the subject; chain)
- planner dependencies-of -> startup-needs ✓ | what does ts-travel-service end up calling, directly or through other services? | DOWN/TRANSITIVE (service is the subject; chain)
- planner dependencies-of -> startup-needs ✓ | what does ts-config-service end up calling, directly or through other services? | DOWN/TRANSITIVE (service is the subject; chain)
- rewrite accepted-wrong -> rejected | list ts-gateway-service's full dependency tree => what does ts-gateway-service depend on? | DOWN/TRANSITIVE (its dependencies; chain)
- planner impact-of -> startup-needs ✓ | list ts-gateway-service's full dependency tree | DOWN/TRANSITIVE (its dependencies; chain)


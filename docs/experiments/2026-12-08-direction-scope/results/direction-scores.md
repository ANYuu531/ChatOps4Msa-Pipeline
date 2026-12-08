| capability | rows | router answered | router wrong | deferred | planner wrong | system failures | failure rate | INV groups failing | DIR groups failing |
|---|---|---|---|---|---|---|---|---|---|
| direction | 144 | 56 | 0 | 88 | 10 | 9 | 6.2% | – | 9/72 |
| direction-scope | 96 | 20 | 0 | 76 | 1 | 0 | 0.0% | – | – |
| near-miss | 62 | 20 | 0 | 42 | 17 | 17 | 27.4% | – | – |
| scope | 144 | 52 | 8 | 92 | 7 | 18 | 12.5% | – | 18/72 |
| ALL | 446 | 148 | 8 | 298 | 35 | 44 | 9.9% | – | 27/144 |

### direction: 9 failures
- dependencies-of ← pipeline none (planner [], rewrite rejected) | accounts-db 平常都在打哪些服務？
- dependents-of ← pipeline wrong (planner dependencies-of, rewrite rejected) | 哪幾個服務往 contacts 連過來
- dependents-of ← pipeline wrong (planner dependencies-of, rewrite rejected) | 哪幾個服務往 userservice 連過來
- dependents-of ← pipeline wrong (planner dependencies-of, rewrite rejected) | 有哪些 svc 把 frontend 當 deps
- dependents-of ← pipeline wrong (planner dependencies-of, rewrite rejected) | 有哪些 svc 把 ledger-db 當 deps
- dependents-of ← pipeline wrong (planner dependencies-of, rewrite rejected) | 哪幾個服務往 ts-config-service 連過來
- dependents-of ← pipeline wrong (planner dependencies-of, rewrite rejected) | 哪幾個服務往 ts-order-service 連過來
- dependents-of ← pipeline wrong (planner dependencies-of, rewrite rejected) | 有哪些 svc 把 ts-station-service 當 deps
- dependents-of ← pipeline wrong (planner dependencies-of, rewrite rejected) | 有哪些 svc 把 ts-food-service 當 deps

### near-miss: 17 failures
- none ← pipeline wrong (planner dependents-of, rewrite skipped) | 寫一條 NetworkPolicy，把呼叫 accounts-db 的服務都擋掉
- none ← pipeline wrong (planner dependents-of, rewrite skipped) | 寫一條 NetworkPolicy，把呼叫 frontend 的服務都擋掉
- none ← pipeline wrong (planner dependents-of, rewrite accepted-wrong) | 把直接依賴 contacts 的那幾個服務重啟一下
- none ← pipeline wrong (planner dependents-of, rewrite accepted-wrong) | 把直接依賴 frontend 的那幾個服務重啟一下
- none ← pipeline wrong (planner dependents-of, rewrite accepted-wrong) | scale up everything that depends on contacts
- none ← pipeline wrong (planner dependents-of, rewrite accepted-wrong) | scale up everything that depends on balancereader
- none ← pipeline wrong (planner startup-needs, rewrite skipped) | write a Helm values file for balancereader and all of its dependencies
- none ← pipeline wrong (planner subgraph, rewrite skipped) | write a Helm values file for frontend and all of its dependencies
- none ← pipeline wrong (planner dependents-of, rewrite skipped) | 寫一條 NetworkPolicy，把呼叫 ts-cancel-service 的服務都擋掉
- none ← pipeline wrong (planner dependents-of, rewrite skipped) | 寫一條 NetworkPolicy，把呼叫 ts-gateway-service 的服務都擋掉
- none ← pipeline wrong (planner dependents-of, rewrite accepted-wrong) | 把直接依賴 ts-order-service 的那幾個服務重啟一下
- none ← pipeline wrong (planner dependents-of, rewrite rejected) | 把直接依賴 ts-travel-service 的那幾個服務重啟一下
- none ← pipeline wrong (planner dependents-of, rewrite accepted-wrong) | scale up everything that depends on ts-seat-service
- none ← pipeline wrong (planner dependents-of, rewrite accepted-wrong) | scale up everything that depends on ts-config-service
- none ← pipeline wrong (planner dependencies-of, rewrite skipped) | write a Helm values file for ts-notification-service and all of its dependencies
- none ← pipeline wrong (planner dependencies-of, rewrite skipped) | write a Helm values file for ts-order-service and all of its dependencies
- none ← pipeline wrong (planner impact-of, rewrite rejected) | 幫我 restart ts-cancel-service 的 upstream

### scope: 18 failures
- startup-needs ← router dependencies-of 0.750 | ledger-db 會呼叫的服務，連它們再呼叫的也要算
- startup-needs ← router dependencies-of 0.750 | contacts 會呼叫的服務，連它們再呼叫的也要算
- startup-needs ← router dependencies-of 0.666 | ledger-db 靠的是誰？它靠的服務再靠的也要算
- startup-needs ← router dependencies-of 0.666 | accounts-db 靠的是誰？它靠的服務再靠的也要算
- startup-needs ← pipeline wrong (planner dependencies-of, rewrite rejected) | what does ledger-db end up calling, directly or through other services?
- startup-needs ← pipeline wrong (planner dependencies-of, rewrite rejected) | what does accounts-db end up calling, directly or through other services?
- startup-needs ← pipeline wrong (planner startup-needs, rewrite accepted-wrong) | list accounts-db's full dependency tree
- startup-needs ← pipeline wrong (planner impact-of, rewrite accepted-wrong) | list ledgerwriter's full dependency tree
- startup-needs ← router dependencies-of 0.750 | ts-notification-service 會呼叫的服務，連它們再呼叫的也要算
- startup-needs ← router dependencies-of 0.750 | ts-notification-service 會呼叫的服務，連它們再呼叫的也要算
- startup-needs ← router dependencies-of 0.666 | ts-cancel-service 靠的是誰？它靠的服務再靠的也要算
- startup-needs ← router dependencies-of 0.666 | ts-cancel-service 靠的是誰？它靠的服務再靠的也要算
- startup-needs ← pipeline wrong (planner dependencies-of, rewrite rejected) | what does ts-travel-service end up calling, directly or through other services?
- startup-needs ← pipeline wrong (planner dependencies-of, rewrite rejected) | what does ts-config-service end up calling, directly or through other services?
- startup-needs ← pipeline wrong (planner impact-of, rewrite accepted-wrong) | list ts-gateway-service's full dependency tree
- startup-needs ← pipeline wrong (planner impact-of, rewrite accepted-wrong) | list ts-gateway-service's full dependency tree
- startup-needs ← pipeline wrong (planner startup-needs, rewrite accepted-wrong) | ts-basic-service 一路 call 下去，會 hit 到哪些 svc
- startup-needs ← pipeline wrong (planner startup-needs, rewrite accepted-wrong) | ts-station-service 一路 call 下去，會 hit 到哪些 svc


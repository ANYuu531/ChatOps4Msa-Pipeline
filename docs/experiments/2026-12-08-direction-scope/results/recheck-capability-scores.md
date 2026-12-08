| capability | rows | router answered | router wrong | deferred | planner wrong | system failures | failure rate | INV groups failing | DIR groups failing |
|---|---|---|---|---|---|---|---|---|---|
| direction | 72 | 28 | 0 | 44 | 2 | 0 | 0.0% | – | 0/24 |
| exclusion | 72 | 24 | 0 | 48 | 6 | 2 | 2.8% | – | 0/12 |
| goal-first | 40 | 26 | 0 | 14 | 0 | 0 | 0.0% | 0/20 | – |
| language | 66 | 28 | 0 | 38 | 0 | 0 | 0.0% | 0/22 | – |
| negation-observed | 40 | 8 | 2 | 32 | 1 | 2 | 5.0% | – | 2/20 |
| request-naming-service | 72 | 8 | 8 | 64 | 13 | 21 | 29.2% | – | – |
| transitivity | 72 | 24 | 0 | 48 | 0 | 0 | 0.0% | – | 0/36 |
| typo | 40 | 25 | 1 | 15 | 0 | 1 | 2.5% | 1/20 | – |
| ALL | 474 | 171 | 11 | 303 | 22 | 26 | 5.5% | 1/62 | 2/92 |

### exclusion: 2 failures
- dependencies-of ← pipeline wrong (planner edges-of-type, rewrite rejected) | transactionhistory 用同步 http 呼叫了哪些服務，走 queue 的跳過
- dependencies-of ← pipeline wrong (planner edges-of-type, rewrite rejected) | transactionhistory 用同步 http 呼叫了哪些服務，走 queue 的跳過

### negation-observed: 2 failures
- observed-edges ← router uncovered 0.755 | 程式碼有宣告、執行期也有流量經過的相依有哪些
- observed-edges ← router uncovered 0.755 | 程式碼有宣告、執行期也有流量經過的相依有哪些

### request-naming-service: 21 failures
- none ← pipeline wrong (planner startup-needs, rewrite rejected) | 幫我重啟 balancereader
- none ← pipeline wrong (planner startup-needs, rewrite rejected) | restart ledger-db pls
- none ← router path 0.528 | write a NetworkPolicy so only transactionhistory can reach userservice
- none ← router path 0.528 | write a NetworkPolicy so only transactionhistory can reach balancereader
- none ← router path 0.568 | 幫我寫一份 NetworkPolicy，只讓 accounts-db 連得到 contacts
- none ← router path 0.568 | 幫我寫一份 NetworkPolicy，只讓 transactionhistory 連得到 ledger-db
- none ← pipeline wrong (planner edit, rewrite rejected) | add a retry to accounts-db's client when it calls userservice
- none ← pipeline wrong (planner edit, rewrite rejected) | add a retry to frontend's client when it calls balancereader
- none ← pipeline wrong (planner edit, rewrite skipped) | 幫 ledger-db 呼叫 balancereader 的地方加上重試機制
- none ← pipeline wrong (planner edit, rewrite skipped) | 幫 ledgerwriter 呼叫 transactionhistory 的地方加上重試機制
- none ← pipeline wrong (planner subgraph, rewrite rejected) | 幫我寫一個 script 把 frontend 跟 transactionhistory 一起 rollout
- none ← pipeline wrong (planner startup-needs, rewrite rejected) | restart ts-gateway-service pls
- none ← pipeline wrong (planner startup-needs, rewrite rejected) | restart ts-payment-service pls
- none ← router path 0.528 | write a NetworkPolicy so only ts-price-service can reach ts-seat-service
- none ← router path 0.528 | write a NetworkPolicy so only ts-price-service can reach ts-food-service
- none ← router path 0.568 | 幫我寫一份 NetworkPolicy，只讓 ts-notification-service 連得到 ts-ui-dashboard
- none ← router path 0.568 | 幫我寫一份 NetworkPolicy，只讓 ts-seat-service 連得到 ts-notification-service
- none ← pipeline wrong (planner edit, rewrite rejected) | add a retry to ts-auth-service's client when it calls ts-basic-service
- none ← pipeline wrong (planner edit, rewrite rejected) | add a retry to ts-payment-service's client when it calls ts-route-service
- none ← pipeline wrong (planner edit, rewrite skipped) | 幫 ts-user-service 呼叫 ts-order-service 的地方加上重試機制
- none ← pipeline wrong (planner edit, rewrite skipped) | 幫 ts-travel-service 呼叫 ts-notification-service 的地方加上重試機制

### typo: 1 failures
- dependents-of ← router db-users 0.569 | who calls ldger-db directly


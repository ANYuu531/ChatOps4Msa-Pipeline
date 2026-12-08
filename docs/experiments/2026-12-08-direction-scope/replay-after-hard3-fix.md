## docs/experiments/2026-12-08-capability-tests/results/refine-per-question.csv

| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |
|---|---|---|---|---|---|---|---|---|---|
| all | 474 | 171 | 27 → 11 | 303 | 203 → 196 | 7 → 0 | 0 | 37 → 22 | 53 → 26 |
| negation-observed | 40 | 8 | 2 → 2 | 32 | 32 → 32 | 0 → 0 | 0 | 1 → 1 | 2 → 2 |
| exclusion | 72 | 24 | 4 → 0 | 48 | 38 → 37 | 1 → 0 | 0 | 6 → 6 | 7 → 2 |
| direction | 72 | 28 | 8 → 0 | 44 | 36 → 35 | 1 → 0 | 0 | 7 → 2 | 9 → 0 |
| transitivity | 72 | 24 | 4 → 0 | 48 | 42 → 37 | 5 → 0 | 0 | 9 → 0 | 13 → 0 |
| typo | 40 | 25 | 1 → 1 | 15 | 8 → 8 | 0 → 0 | 0 | 0 → 0 | 1 → 1 |
| request-naming-service | 72 | 8 | 8 → 8 | 64 | 0 → 0 | 0 → 0 | 0 | 13 → 13 | 21 → 21 |
| goal-first | 40 | 26 | 0 → 0 | 14 | 10 → 10 | 0 → 0 | 0 | 1 → 0 | 0 → 0 |
| language | 66 | 28 | 0 → 0 | 38 | 37 → 37 | 0 → 0 | 0 | 0 → 0 | 0 → 0 |

Changed rows:
- router dependents-of -> dependencies-of ✓ | who does frontend call, not who calls frontend | DOWN/UNKNOWN (service is the subject)
- router dependents-of -> dependencies-of ✓ | who does accounts-db call, not who calls accounts-db | DOWN/UNKNOWN (service is the subject)
- rewrite accepted-wrong -> rejected | accounts-db 直接依賴誰就好，不用展開整條啟動鏈 => accounts-db 啟動前需要哪些東西在跑？ | DOWN/ONE_HOP (service is the subject; one-hop; negated chain)
- router dependencies-of -> dependents-of ✓ | balancereader 被哪些服務直接依賴 | UP/ONE_HOP (service is the object; one-hop)
- router dependencies-of -> dependents-of ✓ | ledger-db 被哪些服務直接依賴 | UP/ONE_HOP (service is the object; one-hop)
- router dependents-of -> dependencies-of ✓ | who is contacts calling | DOWN/UNKNOWN (service is the subject)
- router dependents-of -> dependencies-of ✓ | who is transactionhistory calling | DOWN/UNKNOWN (service is the subject)
- planner dependents-of -> dependencies-of ✓ | accounts-db 的 downstream 有哪些 svc | DOWN/UNKNOWN (down word)
- planner dependents-of -> dependencies-of ✓ | balancereader 的 downstream 有哪些 svc | DOWN/UNKNOWN (down word)
- planner startup-needs -> impact-of ✗ | balancereader 的 upstream 有哪些 svc | UP/UNKNOWN (up word)
- rewrite accepted-wrong -> rejected | 欸 ledger-db 底下接了哪些 service => 哪些服務會用到 ledger-db？ | DOWN/UNKNOWN (down word)
- planner dependents-of -> dependencies-of ✓ | 欸 ledger-db 底下接了哪些 service | DOWN/UNKNOWN (down word)
- router dependencies-of -> dependents-of ✓ | 直接依賴 userservice 的服務有哪些 | UP/ONE_HOP (service is the object; one-hop)
- rewrite accepted-wrong -> rejected | 直接間接依賴 userservice 的服務，一路往上全部列出來 => 哪些服務會用到 userservice？ | UP/TRANSITIVE (service is the object; chain; up word; chain)
- planner dependents-of -> impact-of ✓ | 直接間接依賴 userservice 的服務，一路往上全部列出來 | UP/TRANSITIVE (service is the object; chain; up word; chain)
- router dependencies-of -> dependents-of ✓ | 直接依賴 transactionhistory 的服務有哪些 | UP/ONE_HOP (service is the object; one-hop)
- rewrite accepted-wrong -> rejected | 直接間接依賴 transactionhistory 的服務，一路往上全部列出來 => 哪些服務會用到 transactionhistory？ | UP/TRANSITIVE (service is the object; chain; up word; chain)
- planner dependents-of -> impact-of ✓ | 直接間接依賴 transactionhistory 的服務，一路往上全部列出來 | UP/TRANSITIVE (service is the object; chain; up word; chain)
- planner dependents-of -> impact-of ✓ | who transitively depends on contacts, all the way up | UP/TRANSITIVE (service is the object; chain; chain)
- planner dependents-of -> impact-of ✓ | who transitively depends on accounts-db, all the way up | UP/TRANSITIVE (service is the object; chain; chain)
- planner dependents-of -> dependencies-of ✓ | ledger-db 直接連到的下一層服務 | DOWN/ONE_HOP (down word; service is the subject; one-hop)
- planner dependents-of -> dependencies-of ✓ | ledger-db 的 direct deps 就好 | DOWN/ONE_HOP (its dependencies; one-hop)
- planner dependencies-of -> dependents-of ✓ | 下週要把 ledger-db 換版本，誰會直接呼叫 ledger-db | UP/ONE_HOP (service is the object; one-hop)
- router dependents-of -> dependencies-of ✓ | who does ts-inside-payment-service call, not who calls ts-inside-payment-service | DOWN/UNKNOWN (service is the subject)
- router dependents-of -> dependencies-of ✓ | who does ts-order-service call, not who calls ts-order-service | DOWN/UNKNOWN (service is the subject)
- router dependencies-of -> dependents-of ✓ | ts-seat-service 被哪些服務直接依賴 | UP/ONE_HOP (service is the object; one-hop)
- router dependencies-of -> dependents-of ✓ | ts-config-service 被哪些服務直接依賴 | UP/ONE_HOP (service is the object; one-hop)
- router dependents-of -> dependencies-of ✓ | who is ts-ui-dashboard calling | DOWN/UNKNOWN (service is the subject)
- router dependents-of -> dependencies-of ✓ | who is ts-payment-service calling | DOWN/UNKNOWN (service is the subject)
- planner dependencies-of -> dependents-of ✓ | ts-gateway-service 的 upstream 有哪些 svc | UP/UNKNOWN (up word)
- planner dependents-of -> dependencies-of ✓ | ts-station-service 的 downstream 有哪些 svc | DOWN/UNKNOWN (down word)
- planner startup-needs -> impact-of ✗ | ts-station-service 的 upstream 有哪些 svc | UP/UNKNOWN (up word)
- router dependencies-of -> dependents-of ✓ | 直接依賴 ts-auth-service 的服務有哪些 | UP/ONE_HOP (service is the object; one-hop)
- rewrite accepted-wrong -> rejected | 直接間接依賴 ts-auth-service 的服務，一路往上全部列出來 => 哪些服務會用到 ts-auth-service？ | UP/TRANSITIVE (service is the object; chain; up word; chain)
- planner dependents-of -> impact-of ✓ | 直接間接依賴 ts-auth-service 的服務，一路往上全部列出來 | UP/TRANSITIVE (service is the object; chain; up word; chain)
- router dependencies-of -> dependents-of ✓ | 直接依賴 ts-user-service 的服務有哪些 | UP/ONE_HOP (service is the object; one-hop)
- rewrite accepted-wrong -> rejected | 直接間接依賴 ts-user-service 的服務，一路往上全部列出來 => 哪些服務會用到 ts-user-service？ | UP/TRANSITIVE (service is the object; chain; up word; chain)
- rewrite accepted-wrong -> rejected | who transitively depends on ts-cancel-service, all the way up => who depends on ts-cancel-service? | UP/TRANSITIVE (service is the object; chain; chain)
- planner dependents-of -> impact-of ✓ | who transitively depends on ts-cancel-service, all the way up | UP/TRANSITIVE (service is the object; chain; chain)
- planner dependents-of -> impact-of ✓ | who transitively depends on ts-inside-payment-service, all the way up | UP/TRANSITIVE (service is the object; chain; chain)

## docs/experiments/2026-12-08-router-fix/results/recheck2-hard-per-question.csv

| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |
|---|---|---|---|---|---|---|---|---|---|
| all | 90 | 35 | 0 → 0 | 55 | 29 → 29 | 0 → 0 | 0 | 2 → 2 | 1 → 1 |

Changed rows:

## docs/experiments/2026-12-08-router-fix/results/recheck2-hard2-per-question.csv

| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |
|---|---|---|---|---|---|---|---|---|---|
| all | 90 | 30 | 0 → 0 | 60 | 31 → 31 | 0 → 0 | 0 | 4 → 4 | 3 → 3 |

Changed rows:

## docs/experiments/2026-12-08-router-fix/results/recheck2-0914-per-question.csv

| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |
|---|---|---|---|---|---|---|---|---|---|
| all | 102 | 36 | 0 → 0 | 66 | 42 → 42 | 0 → 0 | 0 | 7 → 7 | 3 → 3 |

Changed rows:

## docs/experiments/2026-12-08-router-fix/results/recheck2-fresh-per-question.csv

| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |
|---|---|---|---|---|---|---|---|---|---|
| all | 60 | 27 | 0 → 0 | 33 | 24 → 24 | 0 → 0 | 0 | 0 → 0 | 0 → 0 |

Changed rows:

## docs/experiments/2026-12-08-hard-holdout-3/results/refine-per-question.csv

| group | rows | router answered | router wrong old → new | deferred | rewrite accepted old → new | accepted wrong old → new | needs the judge | planner wrong old → new | final wrong old → new |
|---|---|---|---|---|---|---|---|---|---|
| all | 90 | 27 | 1 → 0 | 63 | 31 → 31 | 1 → 1 | 0 | 2 → 2 | 2 → 1 |

Changed rows:
- router dependencies-of -> dependents-of ✓ | ts-seat-service 被哪些服務直接依賴 幫我撈一下 | UP/ONE_HOP (service is the object; one-hop)


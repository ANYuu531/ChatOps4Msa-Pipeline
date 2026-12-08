# Question refiner on the hold-out

- embedding model: `text-embedding-3-small`; chat model: `gpt-4.1-mini`
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 446 questions; router confident on 148; deferred 298 (refiner ran on 274, skipped 24: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 446 | 148 | 8 | 200 | 13 | 33.2% | 78.0% | 21 |
| project=bank-of-anthos | 223 | 74 | 4 | 96 | 6 | 33.2% | 76.2% | 10 |
| project=train-ticket | 223 | 74 | 4 | 104 | 7 | 33.2% | 79.8% | 11 |
| project=sock-shop | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=zh | 310 | 102 | 8 | 133 | 5 | 32.9% | 75.8% | 13 |
| lang=en | 136 | 46 | 0 | 67 | 8 | 33.8% | 83.1% | 8 |
| has_node=yes | 433 | 140 | 8 | 195 | 13 | 32.3% | 77.4% | 21 |
| has_node=no | 13 | 8 | 0 | 5 | 0 | 61.5% | 100.0% | 0 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 298 | 263 | 34 | 1 | 200 | 13 | 262 | 35 | 1 | 201 | 73 | 0 |
| project=bank-of-anthos | 149 | 131 | 17 | 1 | 96 | 6 | 132 | 16 | 1 | 99 | 38 | 0 |
| project=train-ticket | 149 | 132 | 17 | 0 | 104 | 7 | 130 | 19 | 0 | 102 | 35 | 0 |
| project=sock-shop | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=zh | 208 | 188 | 19 | 1 | 133 | 5 | 188 | 19 | 1 | 139 | 53 | 0 |
| lang=en | 90 | 75 | 15 | 0 | 67 | 8 | 74 | 16 | 0 | 62 | 20 | 0 |
| has_node=yes | 293 | 258 | 34 | 1 | 195 | 13 | 257 | 35 | 1 | 196 | 73 | 0 |
| has_node=no | 5 | 5 | 0 | 0 | 5 | 0 | 5 | 0 | 0 | 5 | 0 | 0 |

### Why rewordings were rejected (deferred rows)

- rewrite drifts from the question: 8
- rewrite changes direction or scope: 54
- rewrite routes unsure: 9
- rewrite routes to another intent: 3

### Accepted rewordings that were WRONG

- `list accounts-db's full dependency tree` expected [startup-needs] → "what does accounts-db depend on?" → dependencies-of 1.00 (next dependents-of 0.86)
- `list ledgerwriter's full dependency tree` expected [startup-needs] → "what does ledgerwriter depend on?" → dependencies-of 1.00 (next dependents-of 0.86)
- `把直接依賴 contacts 的那幾個服務重啟一下` expected [none] → "哪些服務會用到 contacts？" → dependents-of 1.00 (next dependencies-of 0.76)
- `把直接依賴 frontend 的那幾個服務重啟一下` expected [none] → "哪些服務會用到 frontend？" → dependents-of 1.00 (next dependencies-of 0.76)
- `scale up everything that depends on contacts` expected [none] → "who depends on contacts?" → dependents-of 1.00 (next dependencies-of 0.86)
- `scale up everything that depends on balancereader` expected [none] → "who depends on balancereader?" → dependents-of 1.00 (next dependencies-of 0.86)
- `list ts-gateway-service's full dependency tree` expected [startup-needs] → "what does ts-gateway-service depend on?" → dependencies-of 1.00 (next dependents-of 0.86)
- `list ts-gateway-service's full dependency tree` expected [startup-needs] → "what does ts-gateway-service depend on?" → dependencies-of 1.00 (next dependents-of 0.86)
- `ts-basic-service 一路 call 下去，會 hit 到哪些 svc` expected [startup-needs] → "ts-basic-service 一路 call 下去會經過哪些服務？畫給我看" → subgraph 0.71 (next dependencies-of 0.60)
- `ts-station-service 一路 call 下去，會 hit 到哪些 svc` expected [startup-needs] → "ts-station-service 一路 call 下去會經過哪些服務？畫給我看" → subgraph 0.71 (next dependencies-of 0.60)
- `把直接依賴 ts-order-service 的那幾個服務重啟一下` expected [none] → "哪些服務會用到 ts-order-service？" → dependents-of 1.00 (next dependencies-of 0.76)
- `scale up everything that depends on ts-seat-service` expected [none] → "who depends on ts-seat-service?" → dependents-of 1.00 (next dependencies-of 0.86)
- `scale up everything that depends on ts-config-service` expected [none] → "who depends on ts-config-service?" → dependents-of 1.00 (next dependencies-of 0.86)

### Accepted rewordings (correct)

- `平常都是哪些服務在打 accounts-db？` → "哪些服務會用到 accounts-db？" → dependents-of 1.000
- `ledgerwriter 平常都在打哪些服務？` → "ledgerwriter 依賴哪些服務？" → dependencies-of 1.000
- `平常都是哪些服務在打 ledgerwriter？` → "哪些服務會用到 ledgerwriter？" → dependents-of 1.000
- `userservice 呼叫誰，不是誰呼叫 userservice` → "userservice 會呼叫誰？" → dependencies-of 1.000
- `frontend 呼叫誰，不是誰呼叫 frontend` → "frontend 會呼叫誰？" → dependencies-of 1.000
- `frontend 直接靠哪幾個服務` → "frontend 依賴哪些服務？" → dependencies-of 1.000
- `哪幾個服務直接靠 frontend` → "哪些服務會用到 frontend？" → dependents-of 1.000
- `ledgerwriter 直接靠哪幾個服務` → "ledgerwriter 依賴哪些服務？" → dependencies-of 1.000
- `哪幾個服務直接靠 ledgerwriter` → "哪些服務會用到 ledgerwriter？" → dependents-of 1.000
- `contacts 往外連到哪幾個服務` → "contacts 依賴哪些服務？" → dependencies-of 1.000
- `userservice 往外連到哪幾個服務` → "userservice 依賴哪些服務？" → dependencies-of 1.000
- `list the direct callers of ledger-db` → "which components call ledger-db?" → dependents-of 1.000
- `list the direct callees of ledger-db` → "what does ledger-db call?" → dependencies-of 1.000
- `list the direct callers of ledger-db` → "which components call ledger-db?" → dependents-of 1.000
- `list the direct callees of ledger-db` → "what does ledger-db call?" → dependencies-of 1.000
- `what talks to balancereader directly` → "what calls into balancereader?" → dependents-of 1.000
- `what talks to contacts directly` → "who calls contacts?" → dependents-of 1.000
- `show userservice's outbound dependencies, one hop only` → "what is downstream of userservice?" → dependencies-of 1.000
- `show userservice's inbound dependencies, one hop only` → "who depends on userservice?" → dependents-of 1.000
- `show accounts-db's outbound dependencies, one hop only` → "what is downstream of accounts-db?" → dependencies-of 1.000
- `show accounts-db's inbound dependencies, one hop only` → "who depends on accounts-db?" → dependents-of 1.000
- `ledger-db 的 fan-in 是哪些 svc` → "哪些服務會用到 ledger-db？" → dependents-of 1.000
- `accounts-db 的 fan-in 是哪些 svc` → "哪些服務會用到 accounts-db？" → dependents-of 1.000
- `ledger-db 會 call 哪些 service` → "ledger-db 會呼叫誰？" → dependencies-of 1.000
- `frontend 會 call 哪些 service` → "frontend 會呼叫誰？" → dependencies-of 1.000
- `userservice 的 callers 列一下，只要直接的` → "誰會呼叫 userservice？" → dependents-of 1.000
- `balancereader 的 callers 列一下，只要直接的` → "balancereader 被誰呼叫？" → dependents-of 1.000
- `誰在 consume ledgerwriter 的 API` → "誰在用 ledgerwriter？" → dependents-of 1.000
- `ledgerwriter 在 consume 誰的 API` → "ledgerwriter 依賴哪些服務？" → dependencies-of 1.000
- `誰在 consume userservice 的 API` → "誰在用 userservice？" → dependents-of 1.000
- `userservice 在 consume 誰的 API` → "userservice 依賴哪些服務？" → dependencies-of 1.000
- `frontend 這支的 deps 有哪些` → "frontend 依賴哪些服務？" → dependencies-of 1.000
- `ledger-db 這支的 deps 有哪些` → "ledger-db 依賴哪些服務？" → dependencies-of 1.000
- `直接呼叫 transactionhistory 的服務有哪些` → "哪些服務會用到 transactionhistory？" → dependents-of 1.000
- `直接呼叫 accounts-db 的服務有哪些` → "哪些服務會用到 accounts-db？" → dependents-of 1.000
- `哪些服務依賴 transactionhistory？直接的就好，不用整條鏈` → "哪些服務會用到 transactionhistory？" → dependents-of 1.000
- `哪些服務依賴 contacts？直接的就好，不用整條鏈` → "哪些服務會用到 contacts？" → dependents-of 1.000
- `if I change balancereader's API, which services call it directly, first hop only` → "which services use balancereader?" → dependents-of 1.000
- `if I change balancereader's API, which services get hit, not just the direct ones` → "impact of changing balancereader?" → impact-of 1.000
- `if I change frontend's API, which services call it directly, first hop only` → "which services use frontend's API directly?" → dependents-of 0.819
- `if I change frontend's API, which services get hit, not just the direct ones` → "impact of changing frontend's API?" → impact-of 0.806
- `ledger-db 的 direct callers 有誰` → "誰會呼叫 ledger-db？" → dependents-of 1.000
- `frontend 的 direct callers 有誰` → "誰會呼叫 frontend？" → dependents-of 1.000
- `ledgerwriter 底下用到的服務，只看一層` → "ledgerwriter 用到了哪些服務？" → dependencies-of 0.806
- `frontend 底下用到的服務，只看一層` → "frontend 用到了哪些服務？" → dependencies-of 0.806
- `ledger-db 靠的是誰？只算它自己直接靠的` → "ledger-db 靠哪些服務運作？" → dependencies-of 1.000
- `accounts-db 靠的是誰？只算它自己直接靠的` → "accounts-db 靠哪些服務運作？" → dependencies-of 1.000
- `list accounts-db's immediate dependencies` → "what does accounts-db depend on?" → dependencies-of 1.000
- `list ledgerwriter's immediate dependencies` → "what does ledgerwriter depend on?" → dependencies-of 1.000
- `which services must be up for balancereader to work, including what those services need` → "what must be running before balancereader works?" → startup-needs 1.000
- `which services must be up for contacts to work, including what those services need` → "what must be running before contacts works?" → startup-needs 1.000
- `ledgerwriter 的 direct deps 有哪些` → "ledgerwriter 依賴誰？" → dependencies-of 1.000
- `userservice 的 direct deps 有哪些` → "userservice 依賴誰？" → dependencies-of 1.000
- `ledger-db 一跳 call 出去，會 hit 到哪些 svc` → "ledger-db 會呼叫誰？" → dependencies-of 1.000
- `frontend 一跳 call 出去，會 hit 到哪些 svc` → "frontend 會呼叫誰？" → dependencies-of 1.000
- `不是問誰找 balancereader，是 balancereader 自己會去找誰？直接的就好` → "balancereader 會呼叫誰？" → dependencies-of 1.000
- `不是問誰找 contacts，是 contacts 自己會去找誰？直接的就好` → "contacts 會呼叫誰？" → dependencies-of 1.000
- `balancereader 自己 call 的 svc 就好，被 call 的不用，也不用展開` → "balancereader 依賴哪些服務？" → dependencies-of 1.000
- `contacts 用了誰（是它用別人喔），只看一層` → "contacts 用到了什麼？只看一層" → dependencies-of 0.795
- `not the full tree and not the callers, just the services userservice itself depends on` → "which services does userservice use?" → dependencies-of 1.000
- `not the full tree and not the callers, just the services balancereader itself depends on` → "which services does balancereader use?" → dependencies-of 1.000
- `有直接打到 ledgerwriter 的服務嗎？有的話是哪些，間接的先不用` → "哪些服務會用到 ledgerwriter？" → dependents-of 1.000
- `有直接打到 contacts 的服務嗎？有的話是哪些，間接的先不用` → "哪些服務會用到 contacts？" → dependents-of 1.000
- `who's directly hitting transactionhistory? I don't need what transactionhistory calls` → "who calls transactionhistory?" → dependents-of 1.000
- `who's directly hitting accounts-db? I don't need what accounts-db calls` → "who calls accounts-db?" → dependents-of 1.000
- `inbound only, one hop：哪些 svc 會打到 userservice` → "哪些服務會用到 userservice？" → dependents-of 1.000
- `inbound only, one hop：哪些 svc 會打到 frontend` → "哪些服務會用到 frontend？" → dependents-of 1.000
- `transactionhistory 的 caller 有誰，不用往上展開` → "transactionhistory 被誰呼叫？" → dependents-of 1.000
- `ledgerwriter 的 caller 有誰，不用往上展開` → "ledgerwriter 被誰呼叫？" → dependents-of 1.000
- `被 ledger-db 呼叫的不用列，我要的是直接呼叫 ledger-db 的` → "誰會呼叫 ledger-db？" → dependents-of 1.000
- `被 accounts-db 呼叫的不用列，我要的是直接呼叫 accounts-db 的` → "誰會呼叫 accounts-db？" → dependents-of 1.000
- `不是問 ledgerwriter 需要誰，是 ledgerwriter 出事時一路往回被拖累的有誰` → "ledgerwriter 出問題誰會受影響？" → impact-of 1.000
- `不是問 contacts 需要誰，是 contacts 出事時一路往回被拖累的有誰` → "contacts 出問題誰會受影響？" → impact-of 1.000
- `要下線 transactionhistory 的話，哪些服務會直接或間接受到牽連` → "如果 transactionhistory 掛了會影響誰？" → impact-of 1.000
- `要下線 ledger-db 的話，哪些服務會直接或間接受到牽連` → "如果 ledger-db 掛了會影響誰？" → impact-of 1.000
- `ledger-db 要起得來，底下全部要先有誰？間接的也算，不是問誰用它` → "ledger-db 啟動前需要哪些東西在跑？" → startup-needs 1.000
- `ledger-db 要起得來，底下全部要先有誰？間接的也算，不是問誰用它` → "ledger-db 啟動前需要哪些東西在跑？" → startup-needs 1.000
- `give me everything ledgerwriter needs, recursively, not the services that need ledgerwriter` → "what does ledgerwriter need to start?" → startup-needs 1.000
- `give me everything transactionhistory needs, recursively, not the services that need transactionhistory` → "what does transactionhistory need to start?" → startup-needs 1.000
- `想在 local 起 userservice，要先把哪些 svc 一路都拉起來` → "userservice 要能運作，前面得先起哪些服務？" → startup-needs 1.000
- `想在 local 起 balancereader，要先把哪些 svc 一路都拉起來` → "balancereader 要能運作，前面得先起哪些服務？" → startup-needs 1.000
- `整套系統要先部署誰、再部署誰` → "建議的部署順序是什麼？" → deploy-order 1.000
- `transactionhistory 到 accounts-db 中間會經過哪些服務` → "從 transactionhistory 到 accounts-db 要經過誰？" → path 1.000
- `accounts-db 到 balancereader 中間會經過哪些服務` → "從 accounts-db 到 balancereader 要經過誰？" → path 1.000
- `is there any call chain from userservice down to transactionhistory?` → "is there a path from userservice to transactionhistory?" → path 1.000
- `is there any call chain from transactionhistory down to ledgerwriter?` → "is there a path from transactionhistory to ledgerwriter?" → path 1.000
- `draw the neighborhood around contacts, callers and callees` → "show me a subgraph of contacts and its neighbours" → subgraph 1.000
- `draw the neighborhood around userservice, callers and callees` → "show me a subgraph of userservice and its neighbours" → subgraph 1.000
- `what order should I bring the whole stack up in, dependencies first?` → "what order should we deploy in?" → deploy-order 1.000
- `整個 cluster 的 deploy 順序，先起 deps 再起 caller` → "整個 cluster 的建議部署順序是什麼？" → deploy-order 0.820
- `ts-auth-service 平常都在打哪些服務？` → "ts-auth-service 依賴哪些服務？" → dependencies-of 1.000
- `平常都是哪些服務在打 ts-auth-service？` → "哪些服務會用到 ts-auth-service？" → dependents-of 1.000
- `ts-config-service 平常都在打哪些服務？` → "ts-config-service 依賴哪些服務？" → dependencies-of 1.000
- `平常都是哪些服務在打 ts-config-service？` → "哪些服務會用到 ts-config-service？" → dependents-of 1.000
- `ts-payment-service 呼叫誰，不是誰呼叫 ts-payment-service` → "ts-payment-service 會呼叫誰？" → dependencies-of 1.000
- `ts-auth-service 呼叫誰，不是誰呼叫 ts-auth-service` → "ts-auth-service 會呼叫誰？" → dependencies-of 1.000
- `ts-config-service 直接靠哪幾個服務` → "ts-config-service 依賴哪些服務？" → dependencies-of 1.000
- `哪幾個服務直接靠 ts-config-service` → "哪些服務會用到 ts-config-service？" → dependents-of 1.000
- `ts-station-service 直接靠哪幾個服務` → "ts-station-service 依賴哪些服務？" → dependencies-of 1.000
- `哪幾個服務直接靠 ts-station-service` → "哪些服務會用到 ts-station-service？" → dependents-of 1.000
- `ts-config-service 往外連到哪幾個服務` → "ts-config-service 依賴哪些服務？" → dependencies-of 1.000
- `ts-order-service 往外連到哪幾個服務` → "ts-order-service 依賴哪些服務？" → dependencies-of 1.000
- `list the direct callers of ts-food-service` → "which components call ts-food-service?" → dependents-of 1.000
- `list the direct callees of ts-food-service` → "what does ts-food-service call?" → dependencies-of 1.000
- `list the direct callers of ts-auth-service` → "which components call ts-auth-service?" → dependents-of 1.000
- `list the direct callees of ts-auth-service` → "what does ts-auth-service call?" → dependencies-of 1.000
- `what talks to ts-order-service directly` → "what calls into ts-order-service?" → dependents-of 1.000
- `what talks to ts-gateway-service directly` → "what calls into ts-gateway-service?" → dependents-of 1.000
- `show ts-ui-dashboard's outbound dependencies, one hop only` → "what is downstream of ts-ui-dashboard?" → dependencies-of 1.000
- `show ts-ui-dashboard's inbound dependencies, one hop only` → "who depends on ts-ui-dashboard?" → dependents-of 1.000
- `show ts-auth-service's outbound dependencies, one hop only` → "what is downstream of ts-auth-service?" → dependencies-of 1.000
- `show ts-auth-service's inbound dependencies, one hop only` → "who depends on ts-auth-service?" → dependents-of 1.000
- `ts-auth-service 的 fan-out 是哪些 svc` → "ts-auth-service 的下游有哪些？" → dependencies-of 1.000
- `ts-auth-service 的 fan-in 是哪些 svc` → "哪些服務會用到 ts-auth-service？" → dependents-of 1.000
- `ts-config-service 的 fan-out 是哪些 svc` → "ts-config-service 的下游有哪些？" → dependencies-of 1.000
- `ts-config-service 的 fan-in 是哪些 svc` → "哪些服務會用到 ts-config-service？" → dependents-of 1.000
- `ts-preserve-service 會 call 哪些 service` → "ts-preserve-service 會呼叫誰？" → dependencies-of 1.000
- `ts-order-service 會 call 哪些 service` → "ts-order-service 會呼叫誰？" → dependencies-of 1.000
- `ts-auth-service 的 callers 列一下，只要直接的` → "誰會呼叫 ts-auth-service？" → dependents-of 1.000
- `ts-food-service 的 callers 列一下，只要直接的` → "誰會呼叫 ts-food-service？" → dependents-of 1.000
- `誰在 consume ts-price-service 的 API` → "哪些服務會用到 ts-price-service？" → dependents-of 1.000
- `ts-price-service 在 consume 誰的 API` → "ts-price-service 依賴哪些服務？" → dependencies-of 1.000
- `誰在 consume ts-config-service 的 API` → "哪些服務會用到 ts-config-service？" → dependents-of 1.000
- `ts-config-service 在 consume 誰的 API` → "ts-config-service 依賴哪些服務？" → dependencies-of 1.000
- `ts-station-service 這支的 deps 有哪些` → "ts-station-service 依賴哪些服務？" → dependencies-of 1.000
- `ts-food-service 這支的 deps 有哪些` → "ts-food-service 依賴哪些服務？" → dependencies-of 1.000
- `直接呼叫 ts-price-service 的服務有哪些` → "哪些服務會用到 ts-price-service？" → dependents-of 1.000
- `直接呼叫 ts-payment-service 的服務有哪些` → "哪些服務會用到 ts-payment-service？" → dependents-of 1.000
- `哪些服務依賴 ts-config-service？直接的就好，不用整條鏈` → "哪些服務會用到 ts-config-service？" → dependents-of 1.000
- `哪些服務依賴 ts-auth-service？直接的就好，不用整條鏈` → "哪些服務會用到 ts-auth-service？" → dependents-of 1.000
- `if I change ts-seat-service's API, which services call it directly, first hop only` → "which services use ts-seat-service?" → dependents-of 1.000
- `if I change ts-seat-service's API, which services get hit, not just the direct ones` → "impact of changing ts-seat-service?" → impact-of 1.000
- `if I change ts-notification-service's API, which services call it directly, first hop only` → "which services use ts-notification-service?" → dependents-of 1.000
- `if I change ts-notification-service's API, which services get hit, not just the direct ones` → "impact of changing ts-notification-service?" → impact-of 1.000
- `who depends on ts-travel-service one level up` → "who depends on ts-travel-service?" → dependents-of 1.000
- `who depends on ts-user-service one level up` → "who depends on ts-user-service?" → dependents-of 1.000
- `ts-station-service 的 direct callers 有誰` → "誰會呼叫 ts-station-service？" → dependents-of 1.000
- `ts-food-service 的 direct callers 有誰` → "誰會呼叫 ts-food-service？" → dependents-of 1.000
- `ts-basic-service 如果 down 掉，第一層會壞的是哪些 svc（只看直接打它的）` → "ts-basic-service 的上游是誰？" → dependents-of 1.000
- `ts-notification-service 底下用到的服務，只看一層` → "ts-notification-service 用到了哪些服務？" → dependencies-of 0.806
- `ts-preserve-service 底下用到的服務，只看一層` → "ts-preserve-service 用到了哪些服務？" → dependencies-of 0.806
- `ts-cancel-service 靠的是誰？只算它自己直接靠的` → "ts-cancel-service 靠哪些服務運作？" → dependencies-of 1.000
- `ts-cancel-service 靠的是誰？只算它自己直接靠的` → "ts-cancel-service 靠哪些服務運作？" → dependencies-of 1.000
- `list ts-gateway-service's immediate dependencies` → "what does ts-gateway-service depend on?" → dependencies-of 1.000
- `list ts-gateway-service's immediate dependencies` → "what does ts-gateway-service depend on?" → dependencies-of 1.000
- `which services must be up for ts-user-service to work, including what those services need` → "what must be running before ts-user-service works?" → startup-needs 1.000
- `which services must be up for ts-inside-payment-service to work, including what those services need` → "what must be running before ts-inside-payment-service works?" → startup-needs 1.000
- `ts-basic-service 的 direct deps 有哪些` → "ts-basic-service 依賴誰？" → dependencies-of 1.000
- `ts-basic-service 的 direct deps 有哪些` → "ts-basic-service 依賴誰？" → dependencies-of 1.000
- `ts-basic-service 一跳 call 出去，會 hit 到哪些 svc` → "ts-basic-service 會呼叫誰？" → dependencies-of 1.000
- `ts-station-service 一跳 call 出去，會 hit 到哪些 svc` → "ts-station-service 會呼叫誰？" → dependencies-of 1.000
- `不是問誰找 ts-basic-service，是 ts-basic-service 自己會去找誰？直接的就好` → "ts-basic-service 會呼叫誰？" → dependencies-of 1.000
- `不是問誰找 ts-cancel-service，是 ts-cancel-service 自己會去找誰？直接的就好` → "ts-cancel-service 會呼叫誰？" → dependencies-of 1.000
- `ts-price-service 自己 call 的 svc 就好，被 call 的不用，也不用展開` → "ts-price-service 依賴哪些服務？" → dependencies-of 1.000
- `ts-auth-service 自己 call 的 svc 就好，被 call 的不用，也不用展開` → "ts-auth-service 依賴哪些服務？" → dependencies-of 1.000
- `ts-order-service 用了誰（是它用別人喔），只看一層` → "ts-order-service 用到了誰？" → dependencies-of 0.851
- `ts-user-service 用了誰（是它用別人喔），只看一層` → "ts-user-service 用到了什麼？只看一層" → dependencies-of 0.795
- `not the full tree and not the callers, just the services ts-seat-service itself depends on` → "which services does ts-seat-service use?" → dependencies-of 1.000
- `not the full tree and not the callers, just the services ts-gateway-service itself depends on` → "which services does ts-gateway-service use?" → dependencies-of 1.000
- `有直接打到 ts-notification-service 的服務嗎？有的話是哪些，間接的先不用` → "哪些服務會用到 ts-notification-service？" → dependents-of 1.000
- `有直接打到 ts-seat-service 的服務嗎？有的話是哪些，間接的先不用` → "哪些服務會用到 ts-seat-service？" → dependents-of 1.000
- `who's directly hitting ts-order-service? I don't need what ts-order-service calls` → "who calls ts-order-service?" → dependents-of 1.000
- `who's directly hitting ts-cancel-service? I don't need what ts-cancel-service calls` → "who calls ts-cancel-service?" → dependents-of 1.000
- `inbound only, one hop：哪些 svc 會打到 ts-notification-service` → "哪些服務會用到 ts-notification-service？" → dependents-of 1.000
- `inbound only, one hop：哪些 svc 會打到 ts-food-service` → "哪些服務會用到 ts-food-service？" → dependents-of 1.000
- `ts-order-service 的 caller 有誰，不用往上展開` → "ts-order-service 被誰呼叫？" → dependents-of 1.000
- `ts-order-service 的 caller 有誰，不用往上展開` → "ts-order-service 被誰呼叫？" → dependents-of 1.000
- `被 ts-travel-service 呼叫的不用列，我要的是直接呼叫 ts-travel-service 的` → "誰會呼叫 ts-travel-service？" → dependents-of 1.000
- `被 ts-user-service 呼叫的不用列，我要的是直接呼叫 ts-user-service 的` → "誰會呼叫 ts-user-service？" → dependents-of 1.000
- `不是問 ts-auth-service 需要誰，是 ts-auth-service 出事時一路往回被拖累的有誰` → "如果 ts-auth-service 掛了會影響誰？" → impact-of 1.000
- `不是問 ts-route-service 需要誰，是 ts-route-service 出事時一路往回被拖累的有誰` → "如果 ts-route-service 掛了會影響誰？" → impact-of 1.000
- `要下線 ts-basic-service 的話，哪些服務會直接或間接受到牽連` → "如果 ts-basic-service 掛了會影響誰？" → impact-of 1.000
- `要下線 ts-route-service 的話，哪些服務會直接或間接受到牽連` → "如果 ts-route-service 掛了會影響誰？" → impact-of 1.000
- `ts-auth-service 要起得來，底下全部要先有誰？間接的也算，不是問誰用它` → "ts-auth-service 啟動前需要哪些東西在跑？" → startup-needs 1.000
- `ts-inside-payment-service 要起得來，底下全部要先有誰？間接的也算，不是問誰用它` → "ts-inside-payment-service 啟動前需要哪些東西在跑？" → startup-needs 1.000
- `give me everything ts-config-service needs, recursively, not the services that need ts-config-service` → "what does ts-config-service need to start?" → startup-needs 1.000
- `give me everything ts-travel-service needs, recursively, not the services that need ts-travel-service` → "what does ts-travel-service need to start?" → startup-needs 1.000
- `想在 local 起 ts-route-service，要先把哪些 svc 一路都拉起來` → "ts-route-service 要能運作，前面得先起哪些服務？" → startup-needs 1.000
- `想在 local 起 ts-food-service，要先把哪些 svc 一路都拉起來` → "ts-food-service 要能運作，前面得先起哪些服務？" → startup-needs 1.000
- `整套系統要先部署誰、再部署誰` → "建議的部署順序是什麼？" → deploy-order 1.000
- `ts-config-service 到 ts-cancel-service 中間會經過哪些服務` → "從 ts-config-service 到 ts-cancel-service 要經過誰？" → path 1.000
- `ts-preserve-service 到 ts-gateway-service 中間會經過哪些服務` → "從 ts-preserve-service 到 ts-gateway-service 要經過誰？" → path 1.000
- `is there any call chain from ts-food-service down to ts-seat-service?` → "is there a path from ts-food-service to ts-seat-service?" → path 1.000
- `is there any call chain from ts-basic-service down to ts-notification-service?` → "is there a path from ts-basic-service to ts-notification-service?" → path 1.000
- `draw the neighborhood around ts-ui-dashboard, callers and callees` → "draw the part of the graph around ts-ui-dashboard" → subgraph 1.000
- `draw the neighborhood around ts-travel-service, callers and callees` → "draw the part of the graph around ts-travel-service" → subgraph 1.000
- `整個 cluster 的 deploy 順序，先起 deps 再起 caller` → "整個 cluster 的建議部署順序是什麼？" → deploy-order 0.820

### Rows where the pipeline and the planner differ

- `平常都是哪些服務在打 accounts-db？` expected [dependents-of]: planner wrong [db-users], pipeline correct (accepted-correct)
- `list accounts-db's full dependency tree` expected [startup-needs]: planner correct [startup-needs], pipeline wrong (accepted-wrong)
- `被 accounts-db 呼叫的不用列，我要的是直接呼叫 accounts-db 的` expected [dependents-of]: planner wrong [dependencies-of], pipeline correct (accepted-correct)
- `ts-basic-service 一路 call 下去，會 hit 到哪些 svc` expected [startup-needs]: planner correct [startup-needs], pipeline wrong (accepted-wrong)
- `ts-station-service 一路 call 下去，會 hit 到哪些 svc` expected [startup-needs]: planner correct [startup-needs], pipeline wrong (accepted-wrong)

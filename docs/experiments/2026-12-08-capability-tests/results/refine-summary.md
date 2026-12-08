# Question refiner on the hold-out

- embedding model: `text-embedding-3-small`; chat model: `gpt-4.1-mini`
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 474 questions; router confident on 171; deferred 303 (refiner ran on 271, skipped 32: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 474 | 171 | 27 | 203 | 7 | 36.1% | 78.9% | 34 |
| project=bank-of-anthos | 237 | 87 | 14 | 99 | 4 | 36.7% | 78.5% | 18 |
| project=train-ticket | 237 | 84 | 13 | 104 | 3 | 35.4% | 79.3% | 16 |
| project=sock-shop | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=zh | 256 | 79 | 14 | 137 | 6 | 30.9% | 84.4% | 20 |
| lang=en | 218 | 92 | 13 | 66 | 1 | 42.2% | 72.5% | 14 |
| has_node=yes | 377 | 128 | 24 | 159 | 7 | 34.0% | 76.1% | 31 |
| has_node=no | 97 | 43 | 3 | 44 | 0 | 44.3% | 89.7% | 3 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 303 | 266 | 37 | 0 | 203 | 7 | 277 | 26 | 0 | 256 | 15 | 0 |
| project=bank-of-anthos | 150 | 128 | 22 | 0 | 99 | 4 | 134 | 16 | 0 | 124 | 9 | 0 |
| project=train-ticket | 153 | 138 | 15 | 0 | 104 | 3 | 143 | 10 | 0 | 132 | 6 | 0 |
| project=sock-shop | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=zh | 177 | 151 | 26 | 0 | 137 | 6 | 162 | 15 | 0 | 161 | 7 | 0 |
| lang=en | 126 | 115 | 11 | 0 | 66 | 1 | 115 | 11 | 0 | 95 | 8 | 0 |
| has_node=yes | 249 | 215 | 34 | 0 | 159 | 7 | 223 | 26 | 0 | 206 | 15 | 0 |
| has_node=no | 54 | 51 | 3 | 0 | 44 | 0 | 54 | 0 | 0 | 50 | 0 | 0 |

### Why rewordings were rejected (deferred rows)

- rewrite drifts from the question: 16
- rewrite routes unsure: 8
- model: none of these: 44

### Accepted rewordings that were WRONG

- `accounts-db 直接依賴誰就好，不用展開整條啟動鏈` expected [dependencies-of] → "accounts-db 啟動前需要哪些東西在跑？" → startup-needs 1.00 (next dependencies-of 0.60)
- `欸 ledger-db 底下接了哪些 service` expected [dependencies-of] → "哪些服務會用到 ledger-db？" → dependents-of 1.00 (next dependencies-of 0.76)
- `直接間接依賴 userservice 的服務，一路往上全部列出來` expected [impact-of] → "哪些服務會用到 userservice？" → dependents-of 1.00 (next dependencies-of 0.76)
- `直接間接依賴 transactionhistory 的服務，一路往上全部列出來` expected [impact-of] → "哪些服務會用到 transactionhistory？" → dependents-of 1.00 (next dependencies-of 0.76)
- `直接間接依賴 ts-auth-service 的服務，一路往上全部列出來` expected [impact-of] → "哪些服務會用到 ts-auth-service？" → dependents-of 1.00 (next dependencies-of 0.76)
- `直接間接依賴 ts-user-service 的服務，一路往上全部列出來` expected [impact-of] → "哪些服務會用到 ts-user-service？" → dependents-of 1.00 (next dependencies-of 0.76)
- `who transitively depends on ts-cancel-service, all the way up` expected [impact-of] → "who depends on ts-cancel-service?" → dependents-of 1.00 (next dependencies-of 0.86)

### Accepted rewordings (correct)

- `which declared dependencies never saw any traffic at runtime` → "which declared calls never got traffic?" → uncovered 1.000
- `程式碼有寫而且 mesh 有觀察到的 call 列一下` → "哪幾條是 runtime 觀測到的？" → observed-edges 1.000
- `程式碼有寫但 mesh 沒觀察到的 call 列一下` → "有哪些邊是程式碼有宣告但流量沒跑到的？" → uncovered 0.983
- `which calls in the config did the mesh actually see` → "which edges did the mesh actually observe during the run?" → observed-edges 0.833
- `which calls in the config did the mesh never see` → "which declared calls never got traffic?" → uncovered 1.000
- `哪些相依有被真實流量打到過` → "有流量的邊是哪些？" → observed-edges 1.000
- `哪些相依還沒被真實流量打到過` → "哪些邊沒有被流量覆蓋？" → uncovered 1.000
- `deps that got exercised by real traffic pls` → "which dependencies were confirmed by real traffic?" → observed-edges 1.000
- `deps that were not exercised by real traffic pls` → "which declared edges have no traffic?" → uncovered 1.000
- `userservice 的 deps 有哪些在 runtime 真的有被呼叫到` → "userservice 的哪些呼叫有 runtime 觀測到？" → observed-edges 0.798
- `userservice 的 deps 有哪些在 runtime 還沒被呼叫到過` → "userservice 的 deps 還有哪些呼叫沒被驅動到？" → uncovered 0.749
- `transactionhistory 的 deps 有哪些在 runtime 真的有被呼叫到` → "transactionhistory 哪幾條是 runtime 觀測到的？" → observed-edges 0.942
- `transactionhistory 的 deps 有哪些在 runtime 還沒被呼叫到過` → "transactionhistory 還有哪些呼叫沒被驅動到？" → uncovered 0.942
- `有哪些宣告的呼叫 service mesh 真的有看到` → "Istio 真的看到哪些呼叫？" → observed-edges 1.000
- `有哪些宣告的呼叫 service mesh 一次都沒看到` → "有哪些邊是宣告了但沒觀測到的？" → uncovered 0.978
- `show me the declared edges that showed up in the traffic data` → "which edges did Istio actually observe?" → observed-edges 1.000
- `只要真的有發生過的呼叫，只是宣告、從沒發生過的不算` → "實際跑起來看到誰打了誰？只要真的發生過的" → observed-edges 1.000
- `只要宣告了卻從沒發生過的呼叫，真的有發生的不算` → "有宣告但沒有流量經過的呼叫有哪些？" → uncovered 1.000
- `who depends on balancereader, direct callers only, skip the indirect chain` → "who depends on balancereader directly?" → dependents-of 0.902
- `who depends on transactionhistory, direct callers only, skip the indirect chain` → "who depends on transactionhistory directly?" → dependents-of 0.902
- `程式碼或設定有寫但未曾有流量的相依，只在文件裡提到的排除` → "哪些邊是程式碼有宣告但流量沒跑到的？" → uncovered 1.000
- `accounts-db 自己去呼叫的服務就好，呼叫它的那些先不管` → "accounts-db 會呼叫誰？" → dependencies-of 1.000
- `ledger-db 自己去呼叫的服務就好，呼叫它的那些先不管` → "ledger-db 會呼叫誰？" → dependencies-of 1.000
- `除了 ledger-db 自己打出去的以外，有哪些服務會來呼叫 ledger-db` → "哪些服務會用到 ledger-db？" → dependents-of 1.000
- `除了 contacts 自己打出去的以外，有哪些服務會來呼叫 contacts` → "哪些服務會用到 contacts？" → dependents-of 1.000
- `直接呼叫 ledgerwriter 的服務就好，間接的不要` → "誰會呼叫 ledgerwriter？" → dependents-of 1.000
- `contacts 直接依賴誰就好，不用展開整條啟動鏈` → "contacts 依賴誰？" → dependencies-of 1.000
- `what does ledger-db call inside the cluster, apart from external hosts` → "what does ledger-db call?" → dependencies-of 1.000
- `what does ledgerwriter call inside the cluster, apart from external hosts` → "what does ledgerwriter call?" → dependencies-of 1.000
- `叢集裡沒跑起來的服務有哪些，已經在跑的扣掉` → "叢集裡缺了哪些服務？" → undeployed 1.000
- `list the calls the mesh saw, ignore anything that's merely declared` → "which calls actually carried traffic, not just the declared ones?" → observed-edges 1.000
- `docs-only deps, don't count anything with code or config evidence` → "what is documented but not evidenced in code?" → mentioned-only 1.000
- `declared deps minus the ones traffic already hit` → "which declared calls never got traffic?" → uncovered 1.000
- `ledgerwriter 平常會呼叫誰` → "ledgerwriter 會呼叫誰？" → dependencies-of 1.000
- `ledgerwriter 平常會呼叫誰` → "ledgerwriter 會呼叫誰？" → dependencies-of 1.000
- `accounts-db 的 downstream 有哪些 svc` → "accounts-db 的下游有哪些？" → dependencies-of 1.000
- `accounts-db 的 upstream 有哪些 svc` → "accounts-db 的上游是誰？" → dependents-of 1.000
- `balancereader 的 downstream 有哪些 svc` → "balancereader 的下游有哪些？" → dependencies-of 1.000
- `balancereader 的 upstream 有哪些 svc` → "balancereader 的上游是誰？" → dependents-of 1.000
- `contacts 直接會去打誰` → "contacts 會呼叫誰？" → dependencies-of 1.000
- `誰直接會來打 contacts` → "誰會呼叫 contacts？" → dependents-of 1.000
- `frontend 直接會去打誰` → "frontend 會呼叫誰？" → dependencies-of 1.000
- `誰直接會來打 frontend` → "誰會呼叫 frontend？" → dependents-of 1.000
- `frontend 平常是被誰呼叫的` → "frontend 被誰呼叫？" → dependents-of 1.000
- `balancereader 平常是被誰呼叫的` → "balancereader 被誰呼叫？" → dependents-of 1.000
- `which svcs is balancereader being called by` → "which services use balancereader?" → dependents-of 1.000
- `which svcs is userservice being called by` → "which services use userservice?" → dependents-of 1.000
- `欸 ledgerwriter 底下接了哪些 service` → "ledgerwriter 依賴哪些服務？" → dependencies-of 1.000
- `哪些 service 會 call 到 frontend` → "哪些服務會用到 frontend？" → dependents-of 1.000
- `哪些 service 會 call 到 frontend` → "哪些服務會用到 frontend？" → dependents-of 1.000
- `userservice 直接連到的下一層服務` → "userservice 依賴哪些服務？" → dependencies-of 1.000
- `userservice 一路往下、整條鏈要先起來的服務` → "userservice 要能運作，前面得先起哪些服務？" → startup-needs 1.000
- `ledger-db 一路往下、整條鏈要先起來的服務` → "ledger-db 要能運作，前面得先起哪些服務？" → startup-needs 1.000
- `what does balancereader need running first, transitively, all the way down` → "what does balancereader need to start?" → startup-needs 1.000
- `what does userservice need running first, transitively, all the way down` → "what does userservice need to start?" → startup-needs 1.000
- `ledgerwriter 掛掉的話第一層 caller 是誰` → "ledgerwriter 被誰呼叫？" → dependents-of 1.000
- `ledgerwriter 掛掉的話連鎖會拖垮哪些 service` → "如果 ledgerwriter 掛了會影響誰？" → impact-of 1.000
- `contacts 掛掉的話連鎖會拖垮哪些 service` → "如果 contacts 掛了會影響誰？" → impact-of 1.000
- `list frontend's one-hop deps` → "what does frontend depend on?" → dependencies-of 1.000
- `list every dep frontend needs before it can boot, indirect ones too` → "what must be running before frontend works?" → startup-needs 1.000
- `list ledgerwriter's one-hop deps` → "what does ledgerwriter depend on?" → dependencies-of 1.000
- `list every dep ledgerwriter needs before it can boot, indirect ones too` → "what must be running before ledgerwriter works?" → startup-needs 1.000
- `userservice 的 direct deps 就好` → "userservice 依賴誰？" → dependencies-of 1.000
- `ledger-db 的 direct deps 就好` → "ledger-db 依賴誰？" → dependencies-of 1.000
- `if i change userservice, which services call it directly` → "which services use userservice?" → dependents-of 1.000
- `if i change userservice, what's the full blast radius including indirect callers` → "what is the blast radius of userservice?" → impact-of 1.000
- `if i change userservice, which services call it directly` → "which services use userservice?" → dependents-of 1.000
- `if i change userservice, what's the full blast radius including indirect callers` → "what is the blast radius of userservice?" → impact-of 1.000
- `what are the dependencies of contacts` → "what does contacts depend on?" → dependencies-of 1.000
- `what are the dependancies of contacts` → "what does contacts depend on?" → dependencies-of 1.000
- `what are the dependencies of ledger-db` → "what does ledger-db depend on?" → dependencies-of 1.000
- `what are the dependancies of ledger-db` → "what does ledger-db depend on?" → dependencies-of 1.000
- `下週要把 contacts 換版本，誰會直接呼叫 contacts` → "誰會呼叫 contacts？" → dependents-of 1.000
- `下週要把 ledger-db 換版本，誰會直接呼叫 ledger-db` → "誰會呼叫 ledger-db？" → dependents-of 1.000
- `等等要單獨 debug contacts，contacts 啟動前要先有哪些 service 在跑` → "contacts 啟動前需要哪些東西在跑？" → startup-needs 1.000
- `等等要單獨 debug contacts，contacts 啟動前要先有哪些 service 在跑` → "contacts 啟動前需要哪些東西在跑？" → startup-needs 1.000
- `上線前最後檢查，有哪些 service 在 code 裡有提到但沒部署` → "有哪些服務在程式碼裡有提到但沒部署？" → undeployed 0.697
- `contacts 直接呼叫了哪些服務` → "contacts 會呼叫誰？" → dependencies-of 1.000
- `contacts 直接 call 了哪些 service` → "contacts 依賴哪些服務？" → dependencies-of 1.000
- `ledgerwriter 直接呼叫了哪些服務` → "ledgerwriter 會呼叫誰？" → dependencies-of 1.000
- `ledgerwriter 直接 call 了哪些 service` → "ledgerwriter 依賴哪些服務？" → dependencies-of 1.000
- `有哪些服務會呼叫 accounts-db` → "哪些服務會用到 accounts-db？" → dependents-of 1.000
- `有哪些服務會呼叫 balancereader` → "哪些服務會用到 balancereader？" → dependents-of 1.000
- `如果 accounts-db 故障，會影響到哪些服務` → "accounts-db 故障的影響範圍有多大？" → impact-of 1.000
- `if accounts-db fails, which services are affected` → "who is affected if accounts-db fails?" → impact-of 1.000
- `accounts-db 如果掛掉，impact 會到哪些 service` → "如果 accounts-db 掛了會影響誰？" → impact-of 1.000
- `如果 accounts-db 故障，會影響到哪些服務` → "accounts-db 故障的影響範圍有多大？" → impact-of 1.000
- `if accounts-db fails, which services are affected` → "who is affected if accounts-db fails?" → impact-of 1.000
- `accounts-db 如果掛掉，impact 會到哪些 service` → "如果 accounts-db 掛了會影響誰？" → impact-of 1.000
- `frontend 有沒有辦法連到 accounts-db，中間經過哪些服務` → "frontend 跟 accounts-db 之間怎麼走？" → path 1.000
- `ledger-db 有沒有辦法連到 transactionhistory，中間經過哪些服務` → "ledger-db 跟 transactionhistory 之間怎麼走？" → path 1.000
- `which dependencies are declared in code but had no traffic at runtime` → "which declared calls never got traffic?" → uncovered 1.000
- `code 裡有宣告但 runtime 沒 traffic 的 dependency 有哪些` → "有哪些邊是程式碼有宣告但流量沒跑到的？" → uncovered 0.983
- `哪些服務在設定裡有提到，但沒有在叢集裡執行` → "哪些服務在叢集裡沒有對應的 Deployment？" → undeployed 1.000
- `config 有提到但 cluster 裡沒在跑的 service 有哪些` → "有引用但沒在跑的服務有哪些？" → undeployed 1.000
- `which declared dependencies never saw any traffic at runtime` → "which declared calls never got traffic?" → uncovered 1.000
- `程式碼有寫而且 mesh 有觀察到的 call 列一下` → "哪幾條是 runtime 觀測到的？" → observed-edges 1.000
- `程式碼有寫但 mesh 沒觀察到的 call 列一下` → "有哪些邊是程式碼有宣告但流量沒跑到的？" → uncovered 0.983
- `which calls in the config did the mesh actually see` → "what did the mesh really see during the run, declared edges aside?" → observed-edges 1.000
- `which calls in the config did the mesh never see` → "which edges were never observed at runtime?" → uncovered 1.000
- `哪些相依有被真實流量打到過` → "有流量的邊是哪些？" → observed-edges 1.000
- `哪些相依還沒被真實流量打到過` → "哪些邊沒有被流量覆蓋？" → uncovered 1.000
- `deps that got exercised by real traffic pls` → "which dependencies were confirmed by real traffic?" → observed-edges 1.000
- `deps that were not exercised by real traffic pls` → "which declared edges have no traffic?" → uncovered 1.000
- `ts-station-service 的 deps 有哪些在 runtime 真的有被呼叫到` → "ts-station-service 的 deps 哪幾條是 runtime 觀測到的？" → observed-edges 0.785
- `ts-station-service 的 deps 有哪些在 runtime 還沒被呼叫到過` → "ts-station-service 的 deps 還有哪些呼叫沒被驅動到？" → uncovered 0.749
- `ts-price-service 的 deps 有哪些在 runtime 真的有被呼叫到` → "ts-price-service 的哪些呼叫有 runtime 觀測到？" → observed-edges 0.798
- `ts-price-service 的 deps 有哪些在 runtime 還沒被呼叫到過` → "ts-price-service 的依賴中還有哪些呼叫沒被驅動到？" → uncovered 0.811
- `有哪些宣告的呼叫 service mesh 真的有看到` → "Istio 真的看到哪些呼叫？" → observed-edges 1.000
- `有哪些宣告的呼叫 service mesh 一次都沒看到` → "有哪些邊是宣告了但沒觀測到的？" → uncovered 0.978
- `show me the declared edges that showed up in the traffic data` → "which edges did Istio actually observe?" → observed-edges 1.000
- `只要真的有發生過的呼叫，只是宣告、從沒發生過的不算` → "實際跑起來看到誰打了誰？只要真的發生過的" → observed-edges 1.000
- `只要宣告了卻從沒發生過的呼叫，真的有發生的不算` → "有宣告但沒有流量經過的呼叫有哪些？" → uncovered 1.000
- `who depends on ts-preserve-service, direct callers only, skip the indirect chain` → "who depends on ts-preserve-service?" → dependents-of 1.000
- `who depends on ts-notification-service, direct callers only, skip the indirect chain` → "who depends on ts-notification-service directly?" → dependents-of 0.902
- `程式碼或設定有寫但未曾有流量的相依，只在文件裡提到的排除` → "哪些邊是程式碼有宣告但流量沒跑到的？" → uncovered 1.000
- `ts-route-service 自己去呼叫的服務就好，呼叫它的那些先不管` → "ts-route-service 會呼叫誰？" → dependencies-of 1.000
- `ts-cancel-service 自己去呼叫的服務就好，呼叫它的那些先不管` → "ts-cancel-service 會呼叫誰？" → dependencies-of 1.000
- `除了 ts-cancel-service 自己打出去的以外，有哪些服務會來呼叫 ts-cancel-service` → "哪些服務會用到 ts-cancel-service？" → dependents-of 1.000
- `除了 ts-seat-service 自己打出去的以外，有哪些服務會來呼叫 ts-seat-service` → "哪些服務會用到 ts-seat-service？" → dependents-of 1.000
- `直接呼叫 ts-auth-service 的服務就好，間接的不要` → "誰會呼叫 ts-auth-service？" → dependents-of 1.000
- `ts-station-service 直接依賴誰就好，不用展開整條啟動鏈` → "ts-station-service 依賴誰？" → dependencies-of 1.000
- `ts-ui-dashboard 直接依賴誰就好，不用展開整條啟動鏈` → "ts-ui-dashboard 依賴誰？" → dependencies-of 1.000
- `what does ts-inside-payment-service call inside the cluster, apart from external hosts` → "what does ts-inside-payment-service call?" → dependencies-of 1.000
- `what does ts-auth-service call inside the cluster, apart from external hosts` → "what does ts-auth-service call?" → dependencies-of 1.000
- `ts-gateway-service 用同步 http 呼叫了哪些服務，走 queue 的跳過` → "ts-gateway-service 依賴哪些服務？" → dependencies-of 1.000
- `ts-preserve-service 用同步 http 呼叫了哪些服務，走 queue 的跳過` → "ts-preserve-service 依賴哪些服務？" → dependencies-of 1.000
- `叢集裡沒跑起來的服務有哪些，已經在跑的扣掉` → "叢集裡缺了哪些服務？" → undeployed 1.000
- `list the calls the mesh saw, ignore anything that's merely declared` → "which calls actually carried traffic, not just the declared ones?" → observed-edges 1.000
- `docs-only deps, don't count anything with code or config evidence` → "what is documented but not evidenced in code?" → mentioned-only 1.000
- `declared deps minus the ones traffic already hit` → "which declared calls never got traffic?" → uncovered 1.000
- `ts-basic-service 平常會呼叫誰` → "ts-basic-service 會呼叫誰？" → dependencies-of 1.000
- `ts-auth-service 平常會呼叫誰` → "ts-auth-service 會呼叫誰？" → dependencies-of 1.000
- `ts-gateway-service 的 downstream 有哪些 svc` → "ts-gateway-service 的下游有哪些？" → dependencies-of 1.000
- `ts-gateway-service 的 upstream 有哪些 svc` → "ts-gateway-service 的上游是誰？" → dependents-of 1.000
- `ts-station-service 的 downstream 有哪些 svc` → "ts-station-service 的下游有哪些？" → dependencies-of 1.000
- `ts-station-service 的 upstream 有哪些 svc` → "ts-station-service 的上游是誰？" → dependents-of 1.000
- `ts-user-service 直接會去打誰` → "ts-user-service 會呼叫誰？" → dependencies-of 1.000
- `誰直接會來打 ts-user-service` → "誰會呼叫 ts-user-service？" → dependents-of 1.000
- `ts-travel-service 直接會去打誰` → "ts-travel-service 會呼叫誰？" → dependencies-of 1.000
- `誰直接會來打 ts-travel-service` → "誰會呼叫 ts-travel-service？" → dependents-of 1.000
- `ts-ui-dashboard 平常是被誰呼叫的` → "ts-ui-dashboard 被誰呼叫？" → dependents-of 1.000
- `ts-user-service 平常是被誰呼叫的` → "ts-user-service 被誰呼叫？" → dependents-of 1.000
- `which svcs is ts-inside-payment-service being called by` → "which services use ts-inside-payment-service?" → dependents-of 1.000
- `which svcs is ts-order-service being called by` → "which services use ts-order-service?" → dependents-of 1.000
- `欸 ts-ui-dashboard 底下接了哪些 service` → "ts-ui-dashboard 依賴哪些服務？" → dependencies-of 1.000
- `欸 ts-price-service 底下接了哪些 service` → "ts-price-service 依賴哪些服務？" → dependencies-of 1.000
- `哪些 service 會 call 到 ts-food-service` → "哪些服務會用到 ts-food-service？" → dependents-of 1.000
- `哪些 service 會 call 到 ts-ui-dashboard` → "哪些服務會用到 ts-ui-dashboard？" → dependents-of 1.000
- `ts-preserve-service 直接連到的下一層服務` → "ts-preserve-service 依賴哪些服務？" → dependencies-of 1.000
- `ts-preserve-service 一路往下、整條鏈要先起來的服務` → "ts-preserve-service 啟動前需要哪些東西在跑？" → startup-needs 1.000
- `ts-route-service 直接連到的下一層服務` → "ts-route-service 依賴哪些服務？" → dependencies-of 1.000
- `ts-route-service 一路往下、整條鏈要先起來的服務` → "ts-route-service 要能運作，前面得先起哪些服務？" → startup-needs 1.000
- `what does ts-route-service need running first, transitively, all the way down` → "what does ts-route-service need to start?" → startup-needs 1.000
- `what does ts-travel-service need running first, transitively, all the way down` → "what does ts-travel-service need to start?" → startup-needs 1.000
- `ts-ui-dashboard 掛掉的話連鎖會拖垮哪些 service` → "如果 ts-ui-dashboard 掛了會影響誰？" → impact-of 1.000
- `ts-preserve-service 掛掉的話第一層 caller 是誰` → "ts-preserve-service 被誰呼叫？" → dependents-of 1.000
- `ts-preserve-service 掛掉的話連鎖會拖垮哪些 service` → "如果 ts-preserve-service 掛了會影響誰？" → impact-of 1.000
- `list ts-price-service's one-hop deps` → "what does ts-price-service depend on?" → dependencies-of 1.000
- `list every dep ts-price-service needs before it can boot, indirect ones too` → "what must be running before ts-price-service works?" → startup-needs 1.000
- `list ts-config-service's one-hop deps` → "what does ts-config-service depend on?" → dependencies-of 1.000
- `list every dep ts-config-service needs before it can boot, indirect ones too` → "what must be running before ts-config-service works?" → startup-needs 1.000
- `ts-preserve-service 的 direct deps 就好` → "ts-preserve-service 依賴誰？" → dependencies-of 1.000
- `ts-config-service 的 direct deps 就好` → "ts-config-service 依賴誰？" → dependencies-of 1.000
- `if i change ts-food-service, which services call it directly` → "which services use ts-food-service?" → dependents-of 1.000
- `if i change ts-food-service, what's the full blast radius including indirect callers` → "what is the blast radius of ts-food-service?" → impact-of 1.000
- `if i change ts-config-service, which services call it directly` → "which services use ts-config-service?" → dependents-of 1.000
- `if i change ts-config-service, what's the full blast radius including indirect callers` → "what is the blast radius of ts-config-service?" → impact-of 1.000
- `what are the dependencies of ts-inside-payment-service` → "what does ts-inside-payment-service depend on?" → dependencies-of 1.000
- `what are the dependancies of ts-inside-payment-service` → "what does ts-inside-payment-service depend on?" → dependencies-of 1.000
- `what are the dependencies of ts-inside-payment-service` → "what does ts-inside-payment-service depend on?" → dependencies-of 1.000
- `what are the dependancies of ts-inside-payment-service` → "what does ts-inside-payment-service depend on?" → dependencies-of 1.000
- `下週要把 ts-user-service 換版本，誰會直接呼叫 ts-user-service` → "誰會呼叫 ts-user-service？" → dependents-of 1.000
- `下週要把 ts-travel-service 換版本，誰會直接呼叫 ts-travel-service` → "誰會呼叫 ts-travel-service？" → dependents-of 1.000
- `等等要單獨 debug ts-user-service，ts-user-service 啟動前要先有哪些 service 在跑` → "ts-user-service 啟動前需要哪些東西在跑？" → startup-needs 1.000
- `等等要單獨 debug ts-basic-service，ts-basic-service 啟動前要先有哪些 service 在跑` → "ts-basic-service 啟動前需要哪些東西在跑？" → startup-needs 1.000
- `上線前最後檢查，有哪些 service 在 code 裡有提到但沒部署` → "有哪些服務在程式碼裡有提到但沒部署？" → undeployed 0.697
- `ts-basic-service 直接呼叫了哪些服務` → "ts-basic-service 會呼叫誰？" → dependencies-of 1.000
- `ts-basic-service 直接 call 了哪些 service` → "ts-basic-service 依賴哪些服務？" → dependencies-of 1.000
- `ts-gateway-service 直接呼叫了哪些服務` → "ts-gateway-service 會呼叫誰？" → dependencies-of 1.000
- `ts-gateway-service 直接 call 了哪些 service` → "ts-gateway-service 依賴哪些服務？" → dependencies-of 1.000
- `有哪些服務會呼叫 ts-user-service` → "哪些服務會用到 ts-user-service？" → dependents-of 1.000
- `有哪些服務會呼叫 ts-basic-service` → "哪些服務會用到 ts-basic-service？" → dependents-of 1.000
- `如果 ts-auth-service 故障，會影響到哪些服務` → "ts-auth-service 故障的影響範圍有多大？" → impact-of 1.000
- `if ts-auth-service fails, which services are affected` → "who is affected if ts-auth-service fails?" → impact-of 1.000
- `ts-auth-service 如果掛掉，impact 會到哪些 service` → "如果 ts-auth-service 掛了會影響誰？" → impact-of 1.000
- `如果 ts-ui-dashboard 故障，會影響到哪些服務` → "ts-ui-dashboard 故障的影響範圍有多大？" → impact-of 1.000
- `if ts-ui-dashboard fails, which services are affected` → "who is affected if ts-ui-dashboard fails?" → impact-of 1.000
- `ts-ui-dashboard 如果掛掉，impact 會到哪些 service` → "如果 ts-ui-dashboard 掛了會影響誰？" → impact-of 1.000
- `ts-notification-service 有沒有辦法連到 ts-gateway-service，中間經過哪些服務` → "ts-notification-service 跟 ts-gateway-service 之間怎麼走？" → path 1.000
- `ts-food-service 有沒有辦法連到 ts-cancel-service，中間經過哪些服務` → "ts-food-service 跟 ts-cancel-service 之間怎麼走？" → path 1.000
- `which dependencies are declared in code but had no traffic at runtime` → "which declared calls never got traffic?" → uncovered 1.000
- `code 裡有宣告但 runtime 沒 traffic 的 dependency 有哪些` → "有哪些邊是程式碼有宣告但流量沒跑到的？" → uncovered 0.983
- `哪些服務在設定裡有提到，但沒有在叢集裡執行` → "哪些服務在叢集裡沒有對應的 Deployment？" → undeployed 1.000
- `which services are referenced in config but not running in the cluster` → "which services are not deployed?" → undeployed 1.000
- `config 有提到但 cluster 裡沒在跑的 service 有哪些` → "有引用但沒在跑的服務有哪些？" → undeployed 1.000

### Rows where the pipeline and the planner differ

- `有哪些宣告的呼叫 service mesh 一次都沒看到` expected [uncovered]: planner wrong [mentioned-only], pipeline correct (accepted-correct)
- `程式碼或設定有寫但未曾有流量的相依，只在文件裡提到的排除` expected [uncovered]: planner wrong [mentioned-only], pipeline correct (accepted-correct)
- `accounts-db 直接依賴誰就好，不用展開整條啟動鏈` expected [dependencies-of]: planner correct [dependencies-of], pipeline wrong (accepted-wrong)
- `accounts-db 的 downstream 有哪些 svc` expected [dependencies-of]: planner wrong [dependents-of], pipeline correct (accepted-correct)
- `balancereader 的 downstream 有哪些 svc` expected [dependencies-of]: planner wrong [dependents-of], pipeline correct (accepted-correct)
- `balancereader 的 upstream 有哪些 svc` expected [dependents-of]: planner wrong [startup-needs], pipeline correct (accepted-correct)
- `ledger-db 的 direct deps 就好` expected [dependencies-of]: planner wrong [dependents-of], pipeline correct (accepted-correct)
- `下週要把 ledger-db 換版本，誰會直接呼叫 ledger-db` expected [dependents-of]: planner wrong [dependencies-of], pipeline correct (accepted-correct)
- `程式碼或設定有寫但未曾有流量的相依，只在文件裡提到的排除` expected [uncovered]: planner wrong [mentioned-only], pipeline correct (accepted-correct)
- `ts-gateway-service 用同步 http 呼叫了哪些服務，走 queue 的跳過` expected [dependencies-of]: planner wrong [edges-of-type], pipeline correct (accepted-correct)
- `ts-preserve-service 用同步 http 呼叫了哪些服務，走 queue 的跳過` expected [dependencies-of]: planner wrong [edges-of-type], pipeline correct (accepted-correct)
- `ts-gateway-service 的 upstream 有哪些 svc` expected [dependents-of]: planner wrong [dependencies-of], pipeline correct (accepted-correct)
- `ts-station-service 的 downstream 有哪些 svc` expected [dependencies-of]: planner wrong [dependents-of], pipeline correct (accepted-correct)
- `ts-station-service 的 upstream 有哪些 svc` expected [dependents-of]: planner wrong [startup-needs], pipeline correct (accepted-correct)
- `直接間接依賴 ts-user-service 的服務，一路往上全部列出來` expected [impact-of]: planner correct [impact-of], pipeline wrong (accepted-wrong)

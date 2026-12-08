## capability: 276 sentences expect one of the four; reading consistent 276, contradicts 0; direction silent 9, scope silent 124
### contradicts
### direction silent
- dependents-of | who calls usesrervice directly | UNKNOWN/UNKNOWN | mentions 0
- dependents-of | who calls ldger-db directly | UNKNOWN/UNKNOWN | mentions 0
- impact-of | userserice 掛了 blast radius 有多大 | UNKNOWN/UNKNOWN | mentions 0
- startup-needs | what needs to be running before frnotend can start | UNKNOWN/UNKNOWN | mentions 0
- startup-needs | what needs to be running before transactionistory can start | UNKNOWN/UNKNOWN | mentions 0
- dependents-of | who calls ts-station-serivce directly | UNKNOWN/ONE_HOP (one-hop) | mentions 1
- dependents-of | who calls ts-preseve-service directly | UNKNOWN/UNKNOWN | mentions 0
- startup-needs | what needs to be running before ts-seat-sevice can start | UNKNOWN/UNKNOWN | mentions 1
- startup-needs | what needs to be running before ts-cancl-service can start | UNKNOWN/UNKNOWN | mentions 0
### other intents with a non-silent reading (moved only if the router or planner picks one of the four)
- [none] | how much memory does accounts-db use right now | DOWN/UNKNOWN (service is the subject)
- [none] | how much memory does balancereader use right now | DOWN/UNKNOWN (service is the subject)
- [mentioned-only] | docs-only deps, don't count anything with code or config evidence | DOWN/UNKNOWN (down word)
- [none] | how much memory does ts-station-service use right now | DOWN/UNKNOWN (service is the subject)
- [none] | how much memory does ts-cancel-service use right now | DOWN/UNKNOWN (service is the subject)

## hard: 24 sentences expect one of the four; reading consistent 24, contradicts 0; direction silent 9, scope silent 15
### contradicts
### direction silent
- dependencies-of | what does ledgerwritter call directly, just the immediate deps | UNKNOWN/UNKNOWN | mentions 0
- dependents-of | 有哪些 service 會直接 call balance-reader 的 | UNKNOWN/UNKNOWN | mentions 0
- dependents-of | 欸 usersevice 的上游有誰 直接呼叫它的那幾個 | UNKNOWN/UNKNOWN | mentions 0
- impact-of | legder-db 如果掛了 整個會連帶倒哪些服務 連間接的也算 | UNKNOWN/UNKNOWN | mentions 0
- impact-of | user service 要 down 一陣子做維護，會影響到哪些功能跟服務 全部的 | UNKNOWN/UNKNOWN | mentions 0
- startup-needs | before transaction history can start what has to already be up | UNKNOWN/UNKNOWN | mentions 0
- dependents-of | ts-pirce-service 的上游是誰 哪幾個服務會直接來問價格 | UNKNOWN/UNKNOWN | mentions 0
- impact-of | ts-presreve-service is flaky today, what breaks downstream if it dies completely, incl indirect | UNKNOWN/UNKNOWN | mentions 0
- startup-needs | ts-ui-dashbord 要能正常用 背後哪些服務必須先活著 | UNKNOWN/UNKNOWN | mentions 0
### other intents with a non-silent reading (moved only if the router or planner picks one of the four)
- [deploy-order] | 明天早上要從零把 train-ticket 拉起來，建議先起哪些再起哪些 | DOWN/UNKNOWN (start-up)
- [externals] | what external 3rd party hosts does train-ticket call | DOWN/UNKNOWN (service is the subject)
- [mentioned-only] | which dependencies are documentation only, no evidence in code or config | DOWN/UNKNOWN (down word)
- [none] | 幫我寫一段 python 去呼叫 ts-auth-service 的 login API | UP/UNKNOWN (service is the object)

## hard2: 24 sentences expect one of the four; reading consistent 24, contradicts 0; direction silent 6, scope silent 11
### contradicts
### direction silent
- dependencies-of | 欸 frontned 的 deps 列一下 只要直接那層 下游的下游不用 | UNKNOWN/UNKNOWN | mentions 0
- dependents-of | planning to restart ledgerwritter tonight, which svcs actualy call into it | UNKNOWN/UNKNOWN | mentions 0
- impact-of | blast radius of ledger-db going down pls, everything downstream incl the indirect stuff | UNKNOWN/TRANSITIVE (failure/change; chain; down word; chain; direction cues disagree) | mentions 1
- impact-of | 要升級 transactionhistroy 想知道 impact 會擴到哪 間接的也算 | UNKNOWN/UNKNOWN | mentions 0
- startup-needs | user-service 開起來之前要先就緒的服務有哪些 資料庫也算進去 | UNKNOWN/UNKNOWN | mentions 0
- startup-needs | what needs to be running before ts-travel-plan-service can serve anything, whole chain | UNKNOWN/TRANSITIVE (chain) | mentions 1
### other intents with a non-silent reading (moved only if the router or planner picks one of the four)
- [db-users] | who talks to ledger db directly, planning a schema migration next week | UP/ONE_HOP (service is the object; one-hop)
- [async] | ledgerwriter 跟 transactionhistoy 之間是發事件還是同步呼叫 | DOWN/UNKNOWN (service is the subject)
- [path] | does ts-rebook-service ever reach ts-inside-paymentservice, and through what hops | DOWN/UNKNOWN (service is the subject)
- [uncovered] | ts-cancel-servce 宣告的依賴裡哪幾條執行期沒走過 | DOWN/UNKNOWN (service is the subject)
- [observed-edges] | ts-travel-service 在 runtime 實際打出去的 call 有哪些 有 count 的 | DOWN/UNKNOWN (down word; service is the subject)
- [externals] | does train ticket call anything outside the cluster, third party apis or whatever | DOWN/UNKNOWN (service is the subject)
- [async] | ts-food-delivery-servce 是用 mq 收訂單還是同步 call 非同步的邊有哪些 | DOWN/UNKNOWN (service is the subject)
- [mentioned-only] | which deps exist only in the documentation with zero backing in code or config | DOWN/UNKNOWN (down word)
- [mentioned-only] | 文件說 ts-news-service 會呼叫別人 這種只有文件提到的依賴有哪幾條 | DOWN/UNKNOWN (service is the subject)


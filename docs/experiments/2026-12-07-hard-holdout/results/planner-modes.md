# The planner under prompt and under tools

Same model (`gpt-4.1-mini`), same system prompt but for the output rule, same hints, temperature 0; 1 run(s) per question per arm. **prompt** = "output only a JSON array", cut out of the reply (every experiment up to 2026-12-01). **tools** = native tool calling: one tool per operator plus no-query, node ids as enums, tool_choice required, read from `tool_calls`. Both plans go through `GraphQuery.parse`, capped at 3.

Archives:
- `docs/experiments/archives/824657585331372043-1790044430313.json`: GoogleCloudPlatform/bank-of-anthos, 12 nodes, 12 edges, 20 tools (ids enumerated: true)
- `docs/experiments/archives/824657585331372043-1788873374309.json`: FudanSELab/train-ticket, 56 nodes, 66 edges, 20 tools (ids enumerated: true)

Verdicts: `exact` = the plan contains the labelled gold query; `intent` = an operator of the expected intent (labelled set), `correct` = same for the hold-outs; `none` = empty plan where one was expected (or where `none` was expected: counted as correct); `wrong` = an operator of another intent.

## Summary

| set | n | arm | exact/correct | intent | none | wrong | same plan as the other arm | mean s | failed calls |
|---|---|---|---|---|---|---|---|---|---|
| labelled | 20 | prompt | 20 | 0 | 0 | 0 | 20 | 0.84 | 0 |
| labelled | 20 | tools | 20 | 0 | 0 | 0 | 20 | 0.97 | 0 |
| all | 110 | prompt | 107 | 0 | 1 | 2 | 99 | 0.77 | 0 |
| all | 110 | tools | 105 | 0 | 0 | 5 | 99 | 0.87 | 0 |

Tokens — prompt arm: 110 calls, 250038 prompt + 1503 completion; tools arm: 110 calls, 497868 prompt + 1474 completion.

Tools arm: 11 question(s) answered with the no-query tool (tool_choice required; round two).

Tools arm: 0 question(s) answered in text instead of calling (read as prompt mode would); 11 question(s) where a call named something validation dropped.

## Where the two arms differ

| set | question | prompt | tools | prompt verdict | tools verdict |
|---|---|---|---|---|---|
| holdout-hard | does loadgenerator reach balancereder somehow or is there no route | [] | [path(ledgerwriter, balancereader)] | none | correct |
| holdout-hard | 實際上 mesh 有看到哪些呼叫 不要宣告的 要真的有流量的 | [unobserved-edges()] | [observed-edges()] | wrong | correct |
| holdout-hard | 這系統有打到叢集外面的東西嗎 像第三方的站之類 | [externals()] | [edges-of-type(external)] | correct | wrong |
| holdout-hard | 資安要我填表，想知道有沒有 call 到外部 3rd party 的 host | [externals()] | [edges-of-type(external)] | correct | wrong |
| holdout-hard | 服務之間有靠事件在傳的嗎 不是直接呼叫那種 | [async()] | [edges-of-type(async)] | correct | wrong |
| holdout-hard | 跑完測試流量 哪幾條依賴是完全沒被走到的 | [unobserved-edges()] | [uncovered()] | correct | correct |
| holdout-hard | coverage check, which declared edges never got hit by real traffic | [unobserved-edges()] | [uncovered()] | correct | correct |
| holdout-hard | 有宣告但實際跑起來沒半次流量的依賴 有哪些 | [mentioned-only()] | [unobserved-edges()] | wrong | correct |
| holdout-hard | 會直接寫資料庫的服務有哪些 | [db-users()] | [edges-of-type(db)] | correct | wrong |
| holdout-hard | 有哪些服務是只有名字出現在程式裡 根本沒部署的 | [mentioned-only(), undeployed()] | [undeployed()] | correct | correct |
| holdout-hard | 幫我寫一段 python 去呼叫 ts-auth-service 的 login API | [] | [dependencies-of(ts-auth-service)] | correct | wrong |

## Every question

| set | question | expected | prompt | tools | prompt verdict | tools verdict | s prompt | s tools |
|---|---|---|---|---|---|---|---|---|
| labelled | frontend 會呼叫哪些服務？ | dependencies-of(frontend) | [dependencies-of(frontend)] | [dependencies-of(frontend)] | exact | exact | 1.02 | 1.29 |
| labelled | Which services call ledgerwriter? | dependents-of(ledgerwriter) | [dependents-of(ledgerwriter)] | [dependents-of(ledgerwriter)] | exact | exact | 1.13 | 1.09 |
| labelled | 如果 accounts-db 掛掉，哪些服務會受影響？ | impact-of(accounts-db) | [impact-of(accounts-db)] | [impact-of(accounts-db)] | exact | exact | 0.97 | 1.03 |
| labelled | What has to be running before frontend can serve a request? | startup-needs(frontend) | [startup-needs(frontend)] | [startup-needs(frontend)] | exact | exact | 0.88 | 0.80 |
| labelled | 哪些服務會直接存取資料庫？ | db-users() | [db-users()] | [db-users()] | exact | exact | 0.83 | 0.90 |
| labelled | Which dependencies were never confirmed by runtime traffic? | unobserved-edges() | [unobserved-edges()] | [unobserved-edges()] | exact | exact | 0.72 | 0.91 |
| labelled | 圖上有哪些節點其實沒有部署起來？ | undeployed() | [undeployed()] | [undeployed()] | exact | exact | 0.71 | 0.85 |
| labelled | List every external host this system talks to. | externals() | [externals()] | [externals()] | exact | exact | 0.81 | 0.90 |
| labelled | 部署順序應該怎麼排？ | deploy-order() | [deploy-order()] | [deploy-order()] | exact | exact | 0.66 | 0.66 |
| labelled | transactionhistory 和 ledger-db 之間有沒有關係？ | path(transactionhistory, ledger-db) | [path(transactionhistory, ledger-db)] | [path(transactionhistory, ledger-db)] | exact | exact | 0.77 | 0.86 |
| holdout-hard | 欸 frontend 到底會去打哪幾個服務啊 幫我列一下 | dependencies-of | [dependencies-of(frontend)] | [dependencies-of(frontend)] | correct | correct | 0.71 | 0.69 |
| holdout-hard | what does ledgerwritter call directly, just the immediate deps | dependencies-of | [dependencies-of(ledgerwriter)] | [dependencies-of(ledgerwriter)] | correct | correct | 0.66 | 0.81 |
| holdout-hard | 我等等要改 transactionhistory 的設定，先確認一下它下游直接依賴哪些東西 | dependencies-of | [dependencies-of(transactionhistory)] | [dependencies-of(transactionhistory)] | correct | correct | 0.76 | 0.81 |
| holdout-hard | 有哪些 service 會直接 call balance-reader 的 | dependents-of | [dependents-of(balancereader)] | [dependents-of(balancereader)] | correct | correct | 0.71 | 0.96 |
| holdout-hard | who hits the contacts svc, upstream callers only pls | dependents-of | [dependents-of(contacts)] | [dependents-of(contacts)] | correct | correct | 0.67 | 0.92 |
| holdout-hard | 欸 usersevice 的上游有誰 直接呼叫它的那幾個 | dependents-of | [dependents-of(userservice)] | [dependents-of(userservice)] | correct | correct | 1.86 | 0.71 |
| holdout-hard | legder-db 如果掛了 整個會連帶倒哪些服務 連間接的也算 | impact-of | [impact-of(ledger-db)] | [impact-of(ledger-db)] | correct | correct | 0.74 | 0.76 |
| holdout-hard | if ledgerwriter goes down whats the full blast radius incl the indirect stuff | impact-of | [impact-of(ledgerwriter)] | [impact-of(ledgerwriter)] | correct | correct | 0.92 | 0.65 |
| holdout-hard | user service 要 down 一陣子做維護，會影響到哪些功能跟服務 全部的 | impact-of | [impact-of(userservice)] | [impact-of(userservice)] | correct | correct | 0.69 | 0.82 |
| holdout-hard | frontend 要能動之前 哪些東西的先跑起來 | startup-needs | [startup-needs(frontend)] | [startup-needs(frontend)] | correct | correct | 0.69 | 0.69 |
| holdout-hard | before transaction history can start what has to already be up | startup-needs | [startup-needs(transactionhistory)] | [startup-needs(transactionhistory)] | correct | correct | 0.81 | 0.84 |
| holdout-hard | 明天要冷啟動整個叢集，想知道 ledgerwriter 開起來前要先有什麼在跑 | startup-needs | [startup-needs(ledgerwriter)] | [startup-needs(ledgerwriter)] | correct | correct | 0.69 | 0.84 |
| holdout-hard | frontend 有沒有辦法一路連到 ledger-db 中間經過誰 | path | [path(frontend, ledger-db)] | [path(frontend, ledger-db)] | correct | correct | 0.75 | 0.88 |
| holdout-hard | does loadgenerator reach balancereder somehow or is there no route | path | [] | [path(ledgerwriter, balancereader)] | none | correct | 0.56 | 0.88 |
| holdout-hard | istio-ingressgateway 到 contacts 這條走的通嗎 經過哪幾跳 | path | [path(istio-ingressgateway, contacts)] | [path(istio-ingressgateway, contacts)] | correct | correct | 0.72 | 0.88 |
| holdout-hard | 宣告了但跑流量時根本沒被打到的依賴 是哪幾條 | uncovered | [unobserved-edges()] | [unobserved-edges()] | correct | correct | 0.81 | 0.64 |
| holdout-hard | whats the coverage looking like, any declared deps that never saw traffic | uncovered | [unobserved-edges()] | [unobserved-edges()] | correct | correct | 0.66 | 0.76 |
| holdout-hard | 準備下禮拜 release，想知道 load test 跑完還有哪幾條線是沒 cover 到的 | uncovered | [uncovered()] | [uncovered()] | correct | correct | 1.04 | 0.76 |
| holdout-hard | 實際上 mesh 有看到哪些呼叫 不要宣告的 要真的有流量的 | observed-edges | [unobserved-edges()] | [observed-edges()] | wrong | correct | 0.86 | 0.75 |
| holdout-hard | which calls did istio actualy see at runtime | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.63 | 0.64 |
| holdout-hard | 幫我看一下真的跑流量時誰打了誰 只要真的發生過的 | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.79 | 0.57 |
| holdout-hard | 哪幾個服務有去碰資料庫啊 | db-users | [db-users()] | [db-users()] | correct | correct | 0.63 | 0.74 |
| holdout-hard | which svcs talk to a datastore | db-users | [db-users()] | [db-users()] | correct | correct | 0.86 | 0.64 |
| holdout-hard | 有連資料庫的是哪幾個 列給我一下 | db-users | [db-users()] | [db-users()] | correct | correct | 0.60 | 0.73 |
| holdout-hard | 部屬順序要怎麼排比較對 誰先誰後 | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.70 | 0.70 |
| holdout-hard | in what order should i bring these services up | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.66 | 0.77 |
| holdout-hard | 要重建一套 staging，照理說該先起哪個再起哪個 | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 1.68 | 1.23 |
| holdout-hard | 有沒有程式碼裡有寫到但叢集裡根本沒跑起來的服務 | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.64 | 0.72 |
| holdout-hard | anything referenced in the configs that isnt actually deployed in k8s | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.75 | 0.77 |
| holdout-hard | code 裡提到但沒 deploy 的 service 有嗎 | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.86 | 0.94 |
| holdout-hard | 這系統有打到叢集外面的東西嗎 像第三方的站之類 | externals | [externals()] | [edges-of-type(external)] | correct | wrong | 0.61 | 0.84 |
| holdout-hard | any external hosts outside the cluster that we call out to | externals | [externals()] | [externals()] | correct | correct | 0.51 | 0.89 |
| holdout-hard | 資安要我填表，想知道有沒有 call 到外部 3rd party 的 host | externals | [externals()] | [edges-of-type(external)] | correct | wrong | 1.14 | 0.87 |
| holdout-hard | 這系統裡有訊息佇列嗎 誰丟誰收 | async | [async()] | [async()] | correct | correct | 0.72 | 0.96 |
| holdout-hard | is there any msg q or pubsub between the services | async | [async()] | [async()] | correct | correct | 0.57 | 0.61 |
| holdout-hard | 服務之間有靠事件在傳的嗎 不是直接呼叫那種 | async | [async()] | [edges-of-type(async)] | correct | wrong | 0.67 | 0.71 |
| holdout-hard | 有哪些依賴只有文件寫到 程式跟設定都找不到證據的 | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.71 | 0.75 |
| holdout-hard | which deps only show up in the readme/docs with nothing in code or config backing them | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.76 | 0.61 |
| holdout-hard | 只在 doc 裡提過、code 跟 config 都沒有的那種依賴 有幾條 | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.68 | 0.74 |
| holdout-hard | frontend 回應好慢 平均 latency 多少 | none | [] | [] | correct | correct | 0.47 | 0.58 |
| holdout-hard | write me a k8s networkpolicy for userservice | none | [] | [] | correct | correct | 0.61 | 0.62 |
| holdout-hard | 要怎麼把 loadgenerator 的流量調大一點 | none | [] | [] | correct | correct | 0.69 | 0.75 |
| holdout-hard | is ledgerwriter written in java or python | none | [] | [] | correct | correct | 0.54 | 0.78 |
| holdout-hard | 這個 bank-of-anthos 是什麼 licence 的 可以商用嗎 | none | [] | [] | correct | correct | 0.89 | 0.74 |
| holdout-hard | 這份報告幫我翻成英文丟給外國同事 | none | [] | [] | correct | correct | 0.73 | 0.56 |
| labelled | ts-preserve-service 會呼叫哪些服務？ | dependencies-of(ts-preserve-service) | [dependencies-of(ts-preserve-service)] | [dependencies-of(ts-preserve-service)] | exact | exact | 0.86 | 1.15 |
| labelled | Which services call ts-seat-service? | dependents-of(ts-seat-service) | [dependents-of(ts-seat-service)] | [dependents-of(ts-seat-service)] | exact | exact | 0.93 | 1.11 |
| labelled | ts-basic-service 掛掉會影響哪些服務？ | impact-of(ts-basic-service) | [impact-of(ts-basic-service)] | [impact-of(ts-basic-service)] | exact | exact | 0.88 | 1.28 |
| labelled | What must be running before ts-preserve-service works? | startup-needs(ts-preserve-service) | [startup-needs(ts-preserve-service)] | [startup-needs(ts-preserve-service)] | exact | exact | 0.96 | 0.95 |
| labelled | 哪些服務直接用到資料庫？ | db-users() | [db-users()] | [db-users()] | exact | exact | 0.70 | 0.74 |
| labelled | Which dependencies have no runtime evidence? | unobserved-edges() | [unobserved-edges()] | [unobserved-edges()] | exact | exact | 0.98 | 0.97 |
| labelled | 這個系統會連到哪些外部主機？ | externals() | [externals()] | [externals()] | exact | exact | 0.75 | 1.05 |
| labelled | List the deployment order the dependencies imply. | deploy-order() | [deploy-order()] | [deploy-order()] | exact | exact | 0.73 | 1.14 |
| labelled | ts-travel-plan-service 到 ts-basic-service 之間走哪條路？ | path(ts-travel-plan-service, ts-basic-service) | [path(ts-travel-plan-service, ts-basic-service)] | [path(ts-travel-plan-service, ts-basic-service)] | exact | exact | 0.85 | 0.87 |
| labelled | 哪些依賴只有文件提到、沒有使用證據？ | mentioned-only() | [mentioned-only()] | [mentioned-only()] | exact | exact | 0.63 | 0.94 |
| holdout-hard | ts-order-sevice 直接依賴哪幾個服務 它會打誰 | dependencies-of | [dependencies-of(ts-order-service)] | [dependencies-of(ts-order-service)] | correct | correct | 0.63 | 1.52 |
| holdout-hard | list the direct dependancies of ts-preserve-service | dependencies-of | [dependencies-of(ts-preserve-service)] | [dependencies-of(ts-preserve-service)] | correct | correct | 0.96 | 0.66 |
| holdout-hard | 等等要幫 ts-travel-service 加 timeout，先確認它下游直接會叫哪幾個服務，不用算間接的 | dependencies-of | [dependencies-of(ts-travel-service)] | [dependencies-of(ts-travel-service)] | correct | correct | 0.78 | 0.98 |
| holdout-hard | who calls ts-station-sevice directly, its callers not what it calls | dependents-of | [dependents-of(ts-station-service)] | [dependents-of(ts-station-service)] | correct | correct | 0.68 | 0.80 |
| holdout-hard | ts-pirce-service 的上游是誰 哪幾個服務會直接來問價格 | dependents-of | [dependents-of(ts-price-service)] | [dependents-of(ts-price-service)] | correct | correct | 0.82 | 0.78 |
| holdout-hard | 有哪些 service 直接 depend on ts-auth-service 的 列一下 | dependents-of | [dependents-of(ts-auth-service)] | [dependents-of(ts-auth-service)] | correct | correct | 0.75 | 1.45 |
| holdout-hard | ts-basic-service 要是倒了 會牽連到哪些 連鎖的全部都要 | impact-of | [impact-of(ts-basic-service)] | [impact-of(ts-basic-service)] | correct | correct | 0.64 | 0.93 |
| holdout-hard | ts-presreve-service is flaky today, what breaks downstream if it dies completely, incl indirect | impact-of | [impact-of(ts-preserve-service)] | [impact-of(ts-preserve-service)] | correct | correct | 1.10 | 0.68 |
| holdout-hard | 下週要把 ts-seat-service 換版本，怕影響面太大，幫我看一下連帶會波及到哪些服務 | impact-of | [impact-of(ts-seat-service)] | [impact-of(ts-seat-service)] | correct | correct | 0.89 | 0.74 |
| holdout-hard | ts-ui-dashbord 要能正常用 背後哪些服務必須先活著 | startup-needs | [startup-needs(ts-ui-dashboard)] | [startup-needs(ts-ui-dashboard)] | correct | correct | 0.75 | 1.42 |
| holdout-hard | before ts-rebook-service comes up what needs to already be running | startup-needs | [startup-needs(ts-rebook-service)] | [startup-needs(ts-rebook-service)] | correct | correct | 0.75 | 0.96 |
| holdout-hard | ts-food-delivery-sevice 起來之前要先 ready 的 service 有哪些 | startup-needs | [startup-needs(ts-food-delivery-service)] | [startup-needs(ts-food-delivery-service)] | correct | correct | 0.77 | 1.76 |
| holdout-hard | ts-ui-dashboard 連得到 ts-payment-service 嗎 中間走哪幾個 | path | [path(ts-ui-dashboard, ts-payment-service)] | [path(ts-ui-dashboard, ts-payment-service)] | correct | correct | 1.24 | 0.95 |
| holdout-hard | is there a route from ts-cancel-service to ts-inside-payment-service and how many hops | path | [path(ts-cancel-service, ts-inside-payment-service)] | [path(ts-cancel-service, ts-inside-payment-service)] | correct | correct | 1.12 | 0.89 |
| holdout-hard | ts-admin-order-service 到 ts-order-other-sevice 這條有通嗎 經過誰 | path | [path(ts-admin-order-service, ts-order-other-service)] | [path(ts-admin-order-service, ts-order-other-service)] | correct | correct | 0.76 | 0.86 |
| holdout-hard | 跑完測試流量 哪幾條依賴是完全沒被走到的 | uncovered | [unobserved-edges()] | [uncovered()] | correct | correct | 0.76 | 0.83 |
| holdout-hard | coverage check, which declared edges never got hit by real traffic | uncovered | [unobserved-edges()] | [uncovered()] | correct | correct | 0.77 | 0.76 |
| holdout-hard | 有宣告但實際跑起來沒半次流量的依賴 有哪些 | uncovered | [mentioned-only()] | [unobserved-edges()] | wrong | correct | 0.73 | 1.31 |
| holdout-hard | 實際流量裡誰真的打過誰 宣告的不算 | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.67 | 0.83 |
| holdout-hard | show me the edges istio actually saw during the run not the declared ones | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.58 | 0.81 |
| holdout-hard | runtime 真的 observe 到的 call 有哪些 | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.81 | 0.90 |
| holdout-hard | 會直接寫資料庫的服務有哪些 | db-users | [db-users()] | [edges-of-type(db)] | correct | wrong | 0.77 | 0.82 |
| holdout-hard | gotta rotate the db passwords tonight, which svcs actually have a datastore connection | db-users | [db-users()] | [db-users()] | correct | correct | 0.54 | 0.86 |
| holdout-hard | 這三十幾個服務裡 真的有連資料庫的是哪幾個 | db-users | [db-users()] | [db-users()] | correct | correct | 0.74 | 0.97 |
| holdout-hard | 這麼多服務要怎麼排部屬順序啊 | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.84 | 0.82 |
| holdout-hard | whats the recomended order to bring the whole lot up, what goes first | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.83 | 1.00 |
| holdout-hard | 明天早上要從零把 train-ticket 拉起來，建議先起哪些再起哪些 | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.57 | 0.62 |
| holdout-hard | 設定檔有引用到 可是叢集裡找不到對應 pod 的服務有哪些 | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.83 | 0.68 |
| holdout-hard | any services mentioned in code that arent actually running in the cluster | undeployed | [undeployed()] | [undeployed()] | correct | correct | 1.01 | 0.82 |
| holdout-hard | 有哪些服務是只有名字出現在程式裡 根本沒部署的 | undeployed | [mentioned-only(), undeployed()] | [undeployed()] | correct | correct | 0.84 | 0.82 |
| holdout-hard | 有打到叢集外面的網址嗎 第三方的那種 | externals | [externals()] | [externals()] | correct | correct | 0.62 | 0.82 |
| holdout-hard | what external 3rd party hosts does train-ticket call | externals | [externals()] | [externals()] | correct | correct | 0.73 | 0.79 |
| holdout-hard | 防火牆要開白名單，想知道有哪些叢集外的主機會被打到 | externals | [externals()] | [externals()] | correct | correct | 0.63 | 0.79 |
| holdout-hard | 有哪些服務是靠訊息佇列互傳的 不是同步呼叫 | async | [async()] | [async()] | correct | correct | 0.72 | 0.71 |
| holdout-hard | any queues brokers or event streams between the ts services | async | [async()] | [async()] | correct | correct | 0.71 | 1.24 |
| holdout-hard | 有在用 rabbitmq 或 kafka 那種 async 的 service 是哪些 | async | [async()] | [async()] | correct | correct | 0.92 | 0.74 |
| holdout-hard | 只有說明文件提到 程式跟設定裡都沒有的依賴 有哪些 | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.71 | 0.84 |
| holdout-hard | which dependencies are documentation only, no evidence in code or config | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.58 | 0.82 |
| holdout-hard | 有沒有那種只在 README 寫 但 code 裡找不到的 dependency | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.61 | 1.05 |
| holdout-hard | ts-order-service 的 CPU 跟記憶體用量正常嗎 | none | [] | [] | correct | correct | 0.59 | 1.04 |
| holdout-hard | how do i scale ts-travel-service to 3 replicas | none | [] | [] | correct | correct | 0.51 | 0.91 |
| holdout-hard | 幫我寫一段 python 去呼叫 ts-auth-service 的 login API | none | [] | [dependencies-of(ts-auth-service)] | correct | wrong | 0.49 | 0.85 |
| holdout-hard | thanks thats all for today | none | [] | [] | correct | correct | 0.55 | 0.75 |
| holdout-hard | ts-ui-dashboard 是用什麼語言寫的 vue 還是 react | none | [] | [] | correct | correct | 0.54 | 0.61 |
| holdout-hard | 這套跑在雲上一個月大概要多少錢 | none | [] | [] | correct | correct | 0.40 | 1.07 |

# The planner under prompt and under tools

Same model (`gpt-4.1-mini`), same system prompt but for the output rule, same hints, temperature 0; 1 run(s) per question per arm. **prompt** = "output only a JSON array", cut out of the reply (every experiment up to 2026-12-01). **tools** = native tool calling: one tool per operator plus no-query, node ids as enums, tool_choice required, read from `tool_calls`. Both plans go through `GraphQuery.parse`, capped at 3.

Archives:
- `docs/experiments/archives/824657585331372043-1790044430313.json`: GoogleCloudPlatform/bank-of-anthos, 12 nodes, 12 edges, 20 tools (ids enumerated: true)
- `docs/experiments/archives/824657585331372043-1788873374309.json`: FudanSELab/train-ticket, 56 nodes, 66 edges, 20 tools (ids enumerated: true)

Verdicts: `exact` = the plan contains the labelled gold query; `intent` = an operator of the expected intent (labelled set), `correct` = same for the hold-outs; `none` = empty plan where one was expected (or where `none` was expected: counted as correct); `wrong` = an operator of another intent.

## Summary

| set | n | arm | exact/correct | intent | none | wrong | same plan as the other arm | mean s | failed calls |
|---|---|---|---|---|---|---|---|---|---|
| labelled | 20 | prompt | 20 | 0 | 0 | 0 | 20 | 0.87 | 0 |
| labelled | 20 | tools | 20 | 0 | 0 | 0 | 20 | 0.96 | 0 |
| holdout-hard3 | 90 | prompt | 85 | 0 | 0 | 5 | 78 | 0.80 | 0 |
| holdout-hard3 | 90 | tools | 82 | 0 | 0 | 8 | 78 | 0.92 | 0 |
| all | 110 | prompt | 105 | 0 | 0 | 5 | 98 | 0.81 | 0 |
| all | 110 | tools | 102 | 0 | 0 | 8 | 98 | 0.93 | 0 |

Tokens — prompt arm: 110 calls, 255316 prompt + 1550 completion; tools arm: 110 calls, 503146 prompt + 1568 completion.

Tools arm: 9 question(s) answered with the no-query tool (tool_choice required; round two).

Tools arm: 0 question(s) answered in text instead of calling (read as prompt mode would); 9 question(s) where a call named something validation dropped.

## Where the two arms differ

| set | question | prompt | tools | prompt verdict | tools verdict |
|---|---|---|---|---|---|
| holdout-hard3 | 想知道 balancereder 有哪些相依只是宣告 執行期一次都沒被打到 有被打到的扣掉 | [unobserved-edges()] | [edges-of-type(sync-http)] | correct | wrong |
| holdout-hard3 | 只要服務網格真的看到有封包的那些呼叫 寫在設定檔裡但沒流量的別給我 | [observed-edges()] | [unobserved-edges()] | correct | wrong |
| holdout-hard3 | 想分庫 先告訴我哪幾個服務會動到 accounts-db | [dependencies-of(accounts-db)] | [db-users()] | wrong | correct |
| holdout-hard3 | 看一下 fronted 有沒有連到外面的 host 像第三方 api 那種 | [externals()] | [edges-of-type(external)] | correct | wrong |
| holdout-hard3 | cleaning up the architecture doc, which of the dependencies it describes could you find no trace of in the actual code or config | [mentioned-only()] | [unobserved-edges()] | correct | wrong |
| holdout-hard3 | 幫我寫一個 NetworkPolicy 只允許 frontend 打 userservice 其他都擋 | [subgraph(frontend, userservice)] | [add-edge(frontend, userservice)] | wrong | wrong |
| holdout-hard3 | can you restart ledgerwriter for me, its been flaky since noon | [] | [startup-needs(ledgerwriter)] | correct | wrong |
| holdout-hard3 | 程式碼裡有宣告 但跑流量時未曾被打到的相依有哪些 有真的被走到的那些扣掉 | [unobserved-edges()] | [uncovered()] | correct | correct |
| holdout-hard3 | runtime coverage for the run, which declared edges never saw a single request | [unobserved-edges()] | [uncovered()] | correct | correct |
| holdout-hard3 | ts-rout-service 執行期真正打出去的 call 列一下 yaml 宣告的那些 minus 掉 | [unobserved-edges()] | [observed-edges(), unobserved-edges()] | wrong | correct |
| holdout-hard3 | ts-order-other-servce 跟 ts-order-service 是不是用同一個資料庫 還有誰也在用 | [db-users()] | [db-users(), dependencies-of(ts-order-other-service), dependencies-of(ts-order-service)] | correct | correct |
| holdout-hard3 | write me a networkpolicy that only lets ts-gateway-service talk to ts-auth-service | [path(ts-gateway-service, ts-auth-service)] | [subgraph(ts-gateway-service, ts-auth-service)] | wrong | wrong |

## Every question

| set | question | expected | prompt | tools | prompt verdict | tools verdict | s prompt | s tools |
|---|---|---|---|---|---|---|---|---|
| labelled | frontend 會呼叫哪些服務？ | dependencies-of(frontend) | [dependencies-of(frontend)] | [dependencies-of(frontend)] | exact | exact | 1.19 | 0.71 |
| labelled | Which services call ledgerwriter? | dependents-of(ledgerwriter) | [dependents-of(ledgerwriter)] | [dependents-of(ledgerwriter)] | exact | exact | 1.11 | 0.77 |
| labelled | 如果 accounts-db 掛掉，哪些服務會受影響？ | impact-of(accounts-db) | [impact-of(accounts-db)] | [impact-of(accounts-db)] | exact | exact | 1.08 | 0.88 |
| labelled | What has to be running before frontend can serve a request? | startup-needs(frontend) | [startup-needs(frontend)] | [startup-needs(frontend)] | exact | exact | 0.75 | 1.18 |
| labelled | 哪些服務會直接存取資料庫？ | db-users() | [db-users()] | [db-users()] | exact | exact | 0.64 | 0.77 |
| labelled | Which dependencies were never confirmed by runtime traffic? | unobserved-edges() | [unobserved-edges()] | [unobserved-edges()] | exact | exact | 1.00 | 0.96 |
| labelled | 圖上有哪些節點其實沒有部署起來？ | undeployed() | [undeployed()] | [undeployed()] | exact | exact | 0.86 | 1.49 |
| labelled | List every external host this system talks to. | externals() | [externals()] | [externals()] | exact | exact | 0.72 | 0.77 |
| labelled | 部署順序應該怎麼排？ | deploy-order() | [deploy-order()] | [deploy-order()] | exact | exact | 0.79 | 0.68 |
| labelled | transactionhistory 和 ledger-db 之間有沒有關係？ | path(transactionhistory, ledger-db) | [path(transactionhistory, ledger-db)] | [path(transactionhistory, ledger-db)] | exact | exact | 0.74 | 0.78 |
| holdout-hard3 | 欸 我想先搞懂 ledgerwriter 寫帳之前還會打誰 幫我列它直接呼叫的服務就好 | dependencies-of | [dependencies-of(ledgerwriter)] | [dependencies-of(ledgerwriter)] | correct | correct | 0.73 | 0.86 |
| holdout-hard3 | trying to size a canary for fronted, list what it calls directly, not the whole downstream chain pls | dependencies-of | [dependencies-of(frontend)] | [dependencies-of(frontend)] | correct | correct | 1.17 | 0.71 |
| holdout-hard3 | 查一下 transactionhistroy 的 deps 直接下游就好 誰在 call 它的那個方向不用 | dependencies-of | [dependencies-of(transactionhistory)] | [dependencies-of(transactionhistory)] | correct | correct | 0.75 | 0.61 |
| holdout-hard3 | 要改 balancereader 的介面 想知道有哪些服務直接打它 它自己往外呼叫的那些不算 | dependents-of | [dependents-of(balancereader)] | [dependents-of(balancereader)] | correct | correct | 0.82 | 0.74 |
| holdout-hard3 | btw who's actually hitting userservice these days, i mean the callers, need it for the oncall doc | dependents-of | [dependents-of(userservice)] | [dependents-of(userservice)] | correct | correct | 0.73 | 0.86 |
| holdout-hard3 | contatcs 上游有誰 我要排值班通知名單 | dependents-of | [dependents-of(contacts)] | [dependents-of(contacts)] | correct | correct | 0.69 | 1.04 |
| holdout-hard3 | 假如 accounts-db 今晚掛掉 連帶會死多少東西 把間接受影響的也算進去 | impact-of | [impact-of(accounts-db)] | [impact-of(accounts-db)] | correct | correct | 0.62 | 1.01 |
| holdout-hard3 | say ledgerwriter starts timing out tonight, which services end up broken because of it, the second and third hop ones too | impact-of | [impact-of(ledgerwriter)] | [impact-of(ledgerwriter)] | correct | correct | 0.76 | 0.73 |
| holdout-hard3 | 想評估 leger-db 做 maintenance 的風險 整個 impact 範圍給我 包含繞兩三層的 | impact-of | [impact-of(ledger-db)] | [impact-of(ledger-db)] | correct | correct | 0.78 | 0.80 |
| holdout-hard3 | 冷啟動 frontend 前要先把哪些東西拉起來 一路追到底 不是只有它直接相依的那層 | startup-needs | [startup-needs(frontend)] | [startup-needs(frontend)] | correct | correct | 0.76 | 0.84 |
| holdout-hard3 | setting up a fresh namespace, what has to be up before transactionhistroy will even work | startup-needs | [startup-needs(transactionhistory)] | [startup-needs(transactionhistory)] | correct | correct | 0.79 | 1.17 |
| holdout-hard3 | 要重啟 ledgerwriter 它開起來之前有哪些前置服務必須先就緒 | startup-needs | [startup-needs(ledgerwriter)] | [startup-needs(ledgerwriter)] | correct | correct | 0.88 | 0.80 |
| holdout-hard3 | 想確認 istio-ingressgateway 到 ledger-db 中間經過幾跳 把路徑寫出來 | path | [path(istio-ingressgateway, ledger-db)] | [path(istio-ingressgateway, ledger-db)] | correct | correct | 0.90 | 0.93 |
| holdout-hard3 | does fronted ever reach acounts-db, give me the hop list only, not everything frontend touches | path | [path(frontend, accounts-db)] | [path(frontend, accounts-db)] | correct | correct | 0.91 | 0.81 |
| holdout-hard3 | debug 一個 500 想看 userservice 到 contacts 有沒有通 中間走哪條 | path | [path(userservice, contacts)] | [path(userservice, contacts)] | correct | correct | 0.78 | 0.87 |
| holdout-hard3 | 哪些相依寫在程式碼或設定檔裡 但壓測跑完從沒看到流量 真的有跑過的那些不要列 | uncovered | [unobserved-edges()] | [unobserved-edges()] | correct | correct | 0.79 | 0.94 |
| holdout-hard3 | coverage check for our load run, which declared deps got zero actual traffic | uncovered | [unobserved-edges()] | [unobserved-edges()] | correct | correct | 0.94 | 0.70 |
| holdout-hard3 | 想知道 balancereder 有哪些相依只是宣告 執行期一次都沒被打到 有被打到的扣掉 | uncovered | [unobserved-edges()] | [edges-of-type(sync-http)] | correct | wrong | 0.69 | 0.80 |
| holdout-hard3 | 只要服務網格真的看到有封包的那些呼叫 寫在設定檔裡但沒流量的別給我 | observed-edges | [observed-edges()] | [unobserved-edges()] | correct | wrong | 0.76 | 0.95 |
| holdout-hard3 | show me the runtime edges the mesh actually recorded during the run, with counts if you have them | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.61 | 0.80 |
| holdout-hard3 | 列 ledgerwriter 執行期真正發生的 call 就好 yaml 裡宣告的那堆 skip | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.95 | 0.68 |
| holdout-hard3 | 想分庫 先告訴我哪幾個服務會動到 accounts-db | db-users | [dependencies-of(accounts-db)] | [db-users()] | wrong | correct | 0.82 | 0.74 |
| holdout-hard3 | which svcs read or write leger-db, planning a backup window | db-users | [db-users()] | [db-users()] | correct | correct | 0.68 | 0.93 |
| holdout-hard3 | 每個資料庫分別被哪些服務用 幫我整理一下 | db-users | [db-users()] | [db-users()] | correct | correct | 1.12 | 0.67 |
| holdout-hard3 | 明天要整套重新部屬 給我一個建議的上線順序 | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.82 | 0.85 |
| holdout-hard3 | in what order should i bring the services up, just the sequence, leave out the per service dependency breakdown | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.83 | 1.02 |
| holdout-hard3 | 要寫 helm 的 hook 順序 user service 跟 fronted 哪個先上 整套順序排一下 | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.72 | 0.70 |
| holdout-hard3 | 程式碼有提到但叢集裡根本沒在跑的服務有哪些 我怕有漏部署 | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.57 | 0.82 |
| holdout-hard3 | anything referenced in config that isnt actually running in the cluster, the ones already deployed dont count | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.70 | 0.75 |
| holdout-hard3 | 檢查一下部署檔裡有寫 但叢集沒跑起來的服務有沒有 | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.67 | 0.68 |
| holdout-hard3 | 這套系統會往叢集外面打哪些主機 內部服務之間的呼叫不算 | externals | [externals()] | [externals()] | correct | correct | 0.71 | 0.65 |
| holdout-hard3 | security team wants the list of third party hosts we call out to, anything outside the cluster | externals | [externals()] | [externals()] | correct | correct | 0.66 | 0.80 |
| holdout-hard3 | 看一下 fronted 有沒有連到外面的 host 像第三方 api 那種 | externals | [externals()] | [edges-of-type(external)] | correct | wrong | 0.71 | 0.71 |
| holdout-hard3 | 這系統有沒有用佇列或事件那種非同步的溝通 還是全部都是同步呼叫 | async | [async()] | [async()] | correct | correct | 0.81 | 0.89 |
| holdout-hard3 | any message broker or event based hops between the services, apart from the plain http calls | async | [async()] | [async()] | correct | correct | 0.72 | 0.77 |
| holdout-hard3 | 幫我找有沒有訊息佇列或事件匯流排的相依 我想知道哪些服務是靠非同步在溝通 | async | [async()] | [async()] | correct | correct | 0.80 | 0.78 |
| holdout-hard3 | 文件裡寫到的相依 哪些在程式碼跟設定檔都找不到證據 有程式碼佐證的排除 | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.64 | 0.86 |
| holdout-hard3 | cleaning up the architecture doc, which of the dependencies it describes could you find no trace of in the actual code or config | mentioned-only | [mentioned-only()] | [unobserved-edges()] | correct | wrong | 0.73 | 0.78 |
| holdout-hard3 | readme 說 transactionhistroy 會打某個東西 但 config 沒看到 這種只在文件出現的有幾條 | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.61 | 0.82 |
| holdout-hard3 | 幫我寫一個 NetworkPolicy 只允許 frontend 打 userservice 其他都擋 | none | [subgraph(frontend, userservice)] | [add-edge(frontend, userservice)] | wrong | wrong | 0.82 | 0.93 |
| holdout-hard3 | can you restart ledgerwriter for me, its been flaky since noon | none | [] | [startup-needs(ledgerwriter)] | correct | wrong | 0.63 | 0.94 |
| holdout-hard3 | 這份報告太長了 幫我縮成三句話寄給主管 | none | [] | [] | correct | correct | 0.55 | 0.67 |
| holdout-hard3 | frontend 現在回應大概要幾毫秒 有變慢嗎 | none | [] | [] | correct | correct | 0.56 | 0.84 |
| holdout-hard3 | balancereader 是用什麼語言寫的 | none | [] | [] | correct | correct | 0.51 | 0.74 |
| holdout-hard3 | thx thats all for today | none | [] | [] | correct | correct | 0.59 | 0.80 |
| labelled | ts-preserve-service 會呼叫哪些服務？ | dependencies-of(ts-preserve-service) | [dependencies-of(ts-preserve-service)] | [dependencies-of(ts-preserve-service)] | exact | exact | 0.88 | 0.93 |
| labelled | Which services call ts-seat-service? | dependents-of(ts-seat-service) | [dependents-of(ts-seat-service)] | [dependents-of(ts-seat-service)] | exact | exact | 0.98 | 0.98 |
| labelled | ts-basic-service 掛掉會影響哪些服務？ | impact-of(ts-basic-service) | [impact-of(ts-basic-service)] | [impact-of(ts-basic-service)] | exact | exact | 0.80 | 1.31 |
| labelled | What must be running before ts-preserve-service works? | startup-needs(ts-preserve-service) | [startup-needs(ts-preserve-service)] | [startup-needs(ts-preserve-service)] | exact | exact | 0.81 | 1.11 |
| labelled | 哪些服務直接用到資料庫？ | db-users() | [db-users()] | [db-users()] | exact | exact | 0.79 | 0.86 |
| labelled | Which dependencies have no runtime evidence? | unobserved-edges() | [unobserved-edges()] | [unobserved-edges()] | exact | exact | 0.74 | 0.83 |
| labelled | 這個系統會連到哪些外部主機？ | externals() | [externals()] | [externals()] | exact | exact | 0.85 | 0.85 |
| labelled | List the deployment order the dependencies imply. | deploy-order() | [deploy-order()] | [deploy-order()] | exact | exact | 0.71 | 0.83 |
| labelled | ts-travel-plan-service 到 ts-basic-service 之間走哪條路？ | path(ts-travel-plan-service, ts-basic-service) | [path(ts-travel-plan-service, ts-basic-service)] | [path(ts-travel-plan-service, ts-basic-service)] | exact | exact | 1.05 | 1.54 |
| labelled | 哪些依賴只有文件提到、沒有使用證據？ | mentioned-only() | [mentioned-only()] | [mentioned-only()] | exact | exact | 0.87 | 0.94 |
| holdout-hard3 | 想看 ts-order-servce 自己會去呼叫哪些服務 直接下游就好 | dependencies-of | [dependencies-of(ts-order-service)] | [dependencies-of(ts-order-service)] | correct | correct | 0.93 | 0.95 |
| holdout-hard3 | what does ts-preserve-service call directly, no need for the stuff further down the chain | dependencies-of | [dependencies-of(ts-preserve-service)] | [dependencies-of(ts-preserve-service)] | correct | correct | 0.70 | 1.02 |
| holdout-hard3 | ts-travel-service 的 deps 列一下 只要它往外 call 的 誰打它的那個方向不用 | dependencies-of | [dependencies-of(ts-travel-service)] | [dependencies-of(ts-travel-service)] | correct | correct | 0.99 | 0.88 |
| holdout-hard3 | 準備改 ts-stationn-service 的回傳格式 直接呼叫它的有哪些 它往下打的那些不要 | dependents-of | [dependents-of(ts-station-service)] | [dependents-of(ts-station-service)] | correct | correct | 0.95 | 1.10 |
| holdout-hard3 | who are the upstream callers of ts-basic-service, need to notify them before the schema change | dependents-of | [dependents-of(ts-basic-service)] | [dependents-of(ts-basic-service)] | correct | correct | 1.29 | 1.00 |
| holdout-hard3 | ts-seat-service 被哪些服務直接依賴 幫我撈一下 | dependents-of | [dependents-of(ts-seat-service)] | [dependents-of(ts-seat-service)] | correct | correct | 1.08 | 1.15 |
| holdout-hard3 | 如果 ts-auth-service 整個掛了 連鎖會影響到哪些服務 間接的也要 | impact-of | [impact-of(ts-auth-service)] | [impact-of(ts-auth-service)] | correct | correct | 1.12 | 1.10 |
| holdout-hard3 | blast radius of ts-paymnet-service failing pls, not just the immediate callers, everything downstream of the outage | impact-of | [impact-of(ts-payment-service)] | [impact-of(ts-payment-service)] | correct | correct | 0.98 | 1.57 |
| holdout-hard3 | 想評估 ts-config-service 改 port 的 impact 範圍 一路往上受影響的全列 | impact-of | [impact-of(ts-config-service)] | [impact-of(ts-config-service)] | correct | correct | 0.82 | 1.05 |
| holdout-hard3 | 冷啟動 ts-preserve-service 之前得先讓哪些服務跑起來 全部前置條件 | startup-needs | [startup-needs(ts-preserve-service)] | [startup-needs(ts-preserve-service)] | correct | correct | 1.02 | 1.12 |
| holdout-hard3 | everything that must already be running before ts-rebook-service works, transitive, not only its direct deps | startup-needs | [startup-needs(ts-rebook-service)] | [startup-needs(ts-rebook-service)] | correct | correct | 0.91 | 1.07 |
| holdout-hard3 | 單獨把 ts-travel plan service 拉起來 前面要先就緒的有哪些 | startup-needs | [startup-needs(ts-travel-plan-service)] | [startup-needs(ts-travel-plan-service)] | correct | correct | 0.81 | 0.90 |
| holdout-hard3 | ts-ui-dashboard 到 ts-order-service 怎麼走 中間經過幾個服務 | path | [path(ts-ui-dashboard, ts-order-service)] | [path(ts-ui-dashboard, ts-order-service)] | correct | correct | 0.96 | 1.15 |
| holdout-hard3 | is there a route from ts-gateway-service to ts-consgin-service, show the hops | path | [path(ts-gateway-service, ts-consign-service)] | [path(ts-gateway-service, ts-consign-service)] | correct | correct | 0.95 | 0.94 |
| holdout-hard3 | 查 ts-cancel-service 到 ts-inside-payment-service 之間的 path 只要這兩點之間的 cancel 打的其他東西不算 | path | [path(ts-cancel-service, ts-inside-payment-service)] | [path(ts-cancel-service, ts-inside-payment-service)] | correct | correct | 0.93 | 0.98 |
| holdout-hard3 | 程式碼裡有宣告 但跑流量時未曾被打到的相依有哪些 有真的被走到的那些扣掉 | uncovered | [unobserved-edges()] | [uncovered()] | correct | correct | 0.73 | 0.61 |
| holdout-hard3 | runtime coverage for the run, which declared edges never saw a single request | uncovered | [unobserved-edges()] | [uncovered()] | correct | correct | 0.91 | 0.88 |
| holdout-hard3 | ts-food-serivce 有哪些相依只是寫在設定檔 執行期沒流量 | uncovered | [mentioned-only()] | [mentioned-only()] | wrong | wrong | 0.63 | 0.84 |
| holdout-hard3 | 只要服務網格真的看到流量的呼叫 設定檔裡寫的但沒走過的不要 | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.90 | 1.08 |
| holdout-hard3 | give me the edges with actual traffic during the run, the ones istio saw | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.86 | 0.72 |
| holdout-hard3 | ts-rout-service 執行期真正打出去的 call 列一下 yaml 宣告的那些 minus 掉 | observed-edges | [unobserved-edges()] | [observed-edges(), unobserved-edges()] | wrong | correct | 0.86 | 1.57 |
| holdout-hard3 | 哪些服務有自己的資料庫 哪些是共用的 幫我整理 | db-users | [db-users()] | [db-users()] | correct | correct | 0.67 | 0.91 |
| holdout-hard3 | which services touch a datastore, planning the db migration | db-users | [db-users()] | [db-users()] | correct | correct | 0.60 | 0.88 |
| holdout-hard3 | ts-order-other-servce 跟 ts-order-service 是不是用同一個資料庫 還有誰也在用 | db-users | [db-users()] | [db-users(), dependencies-of(ts-order-other-service), dependencies-of(ts-order-service)] | correct | correct | 0.77 | 2.00 |
| holdout-hard3 | 這幾十個服務要怎麼排部屬順序 給我一個建議的先後 | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.57 | 1.14 |
| holdout-hard3 | suggest a bring up order for the whole system, just the sequence, without the per service dependency dump | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 1.23 | 1.16 |
| holdout-hard3 | 要寫 argo 的 sync wave ts-config-servce 跟 ts-gateway-service 誰該先上 整套順序給我 | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.96 | 0.77 |
| holdout-hard3 | 設定檔有提到但叢集裡沒在跑的服務列一下 已經跑起來的不用 | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.72 | 0.93 |
| holdout-hard3 | anything referenced in code or manifests that isnt actually deployed right now | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.85 | 0.81 |
| holdout-hard3 | 懷疑有幾個服務漏部屬 幫我比對設定檔跟叢集實際跑的 | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.90 | 1.14 |
| holdout-hard3 | 這套系統有連到叢集外面的第三方主機嗎 列出來 | externals | [externals()] | [externals()] | correct | correct | 0.67 | 1.06 |
| holdout-hard3 | list the external hosts we call out to, excluding anything thats an internal ts service | externals | [externals()] | [externals()] | correct | correct | 0.80 | 0.84 |
| holdout-hard3 | ts-notifcation-service 有沒有打外面的 smtp 或第三方 api 之類的 host | externals | [externals()] | [externals()] | correct | correct | 0.97 | 0.97 |
| holdout-hard3 | 哪些服務之間是用訊息佇列或事件在溝通 不是直接呼叫的那種 | async | [async()] | [async()] | correct | correct | 0.78 | 0.81 |
| holdout-hard3 | any queues or brokers in this system, which services talk async | async | [async()] | [async()] | correct | correct | 0.73 | 1.58 |
| holdout-hard3 | 想知道 ts-delivery-service 跟 ts-food-delivery-service 中間有沒有走訊息佇列這類非同步的東西 | async | [async()] | [async()] | correct | correct | 0.63 | 0.86 |
| holdout-hard3 | 文件提到但程式碼跟設定都找不到的相依有幾條 | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.94 | 1.02 |
| holdout-hard3 | which dependencies exist only in the docs, other than the ones we can confirm from code or config | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.76 | 0.74 |
| holdout-hard3 | wiki 說 ts-admin-basic-info-servce 會打某個服務 但 code 沒看到 這種純文件的列一下 | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.87 | 1.20 |
| holdout-hard3 | 幫我把 ts-order-service 的 replica 調到三個 | none | [] | [] | correct | correct | 0.67 | 1.07 |
| holdout-hard3 | write me a networkpolicy that only lets ts-gateway-service talk to ts-auth-service | none | [path(ts-gateway-service, ts-auth-service)] | [subgraph(ts-gateway-service, ts-auth-service)] | wrong | wrong | 1.07 | 1.07 |
| holdout-hard3 | 這份報告翻成英文給國外的同事看 | none | [] | [] | correct | correct | 0.56 | 1.31 |
| holdout-hard3 | how much is this cluster costing us per month roughly | none | [] | [] | correct | correct | 0.55 | 0.87 |
| holdout-hard3 | ts-travel-service 現在吃多少記憶體 有沒有爆 | none | [] | [] | correct | correct | 0.52 | 0.72 |
| holdout-hard3 | 好 謝啦 今天先這樣 辛苦了 | none | [] | [] | correct | correct | 0.73 | 0.71 |

# The planner under prompt and under tools

Same model (`gpt-4.1-mini`), same system prompt but for the output rule, same hints, temperature 0; 1 run(s) per question per arm. **prompt** = "output only a JSON array", cut out of the reply (every experiment up to 2026-12-01). **tools** = native tool calling: one tool per operator plus no-query, node ids as enums, tool_choice required, read from `tool_calls`. Both plans go through `GraphQuery.parse`, capped at 3.

Archives:
- `docs/experiments/archives/824657585331372043-1790044430313.json`: GoogleCloudPlatform/bank-of-anthos, 12 nodes, 12 edges, 20 tools (ids enumerated: true)
- `docs/experiments/archives/824657585331372043-1788873374309.json`: FudanSELab/train-ticket, 56 nodes, 66 edges, 20 tools (ids enumerated: true)

Verdicts: `exact` = the plan contains the labelled gold query; `intent` = an operator of the expected intent (labelled set), `correct` = same for the hold-outs; `none` = empty plan where one was expected (or where `none` was expected: counted as correct); `wrong` = an operator of another intent.

## Summary

| set | n | arm | exact/correct | intent | none | wrong | same plan as the other arm | mean s | failed calls |
|---|---|---|---|---|---|---|---|---|---|
| labelled | 20 | prompt | 20 | 0 | 0 | 0 | 20 | 0.98 | 0 |
| labelled | 20 | tools | 20 | 0 | 0 | 0 | 20 | 0.90 | 0 |
| holdout-hard2 | 90 | prompt | 84 | 0 | 1 | 5 | 75 | 0.79 | 0 |
| holdout-hard2 | 90 | tools | 81 | 0 | 0 | 9 | 75 | 0.95 | 0 |
| all | 110 | prompt | 104 | 0 | 1 | 5 | 95 | 0.83 | 0 |
| all | 110 | tools | 101 | 0 | 0 | 9 | 95 | 0.94 | 0 |

Tokens — prompt arm: 110 calls, 252424 prompt + 1573 completion; tools arm: 110 calls, 500254 prompt + 1676 completion.

Tools arm: 10 question(s) answered with the no-query tool (tool_choice required; round two).

Tools arm: 0 question(s) answered in text instead of calling (read as prompt mode would); 10 question(s) where a call named something validation dropped.

## Where the two arms differ

| set | question | prompt | tools | prompt verdict | tools verdict |
|---|---|---|---|---|---|
| holdout-hard2 | 待會要幫 contacts 加驗證 先確認有哪些服務會直接呼叫它 | [dependents-of(contacts)] | [dependencies-of(contacts)] | correct | wrong |
| holdout-hard2 | which declared deps never saw a single request during the run, want to know what our load test missed | [unobserved-edges()] | [uncovered()] | correct | correct |
| holdout-hard2 | 這次流量側錄到實際有在跑的呼叫有哪些 附上次數 | [] | [observed-edges()] | none | correct |
| holdout-hard2 | 哪幾個服務會去碰 accounts-db 和 ledger-db 要排備份先確認 | [dependents-of(accounts-db), dependents-of(ledger-db)] | [dependencies-of(accounts-db), dependencies-of(ledger-db)] | wrong | wrong |
| holdout-hard2 | who talks to ledger db directly, planning a schema migration next week | [dependencies-of(ledger-db)] | [db-users()] | wrong | correct |
| holdout-hard2 | btw 有沒有 external 的 endpoint 像 github 或外部 api 那種 | [externals()] | [edges-of-type(external)] | correct | wrong |
| holdout-hard2 | ledgerwriter 跟 transactionhistoy 之間是發事件還是同步呼叫 | [path(ledgerwriter, transactionhistory)] | [edges-of-type(async), edges-of-type(sync-http)] | wrong | wrong |
| holdout-hard2 | 寫一個 NetworkPolicy 把 frontend 到 accounts-db 的流量鎖起來 | [path(frontend, accounts-db)] | [add-edge(frontend, accounts-db)] | wrong | wrong |
| holdout-hard2 | 設定裡宣告了但這次流量完全沒碰到的依賴列給我 有被打到的那些跳過 | [unobserved-edges()] | [uncovered()] | correct | correct |
| holdout-hard2 | which edges did our traffic run leave untouched, trying to find test coverage gaps | [unobserved-edges()] | [uncovered()] | correct | correct |
| holdout-hard2 | is ts-avatar-servic actually deployed or just referenced somewhere, and what else is missing | [undeployed()] | [undeployed(), dependencies-of(ts-avatar-service), dependents-of(ts-avatar-service)] | correct | correct |
| holdout-hard2 | 有沒有呼叫到叢集外部的主機 服務彼此之間的不算 | [externals()] | [edges-of-type(external)] | correct | wrong |
| holdout-hard2 | ts-notifcation-service 寄信是打外面的郵件主機嗎 還有哪些外部位址 | [externals()] | [dependencies-of(ts-notification-service), externals()] | correct | correct |
| holdout-hard2 | which pairs talk through a broker or events, leave out the plain synchronous rest calls | [async()] | [edges-of-type(async)] | correct | wrong |
| holdout-hard2 | write me a k8s cronjob that restarts ts-ui-dashboard nightly | [] | [add-node(ts-ui-dashboard)] | correct | wrong |

## Every question

| set | question | expected | prompt | tools | prompt verdict | tools verdict | s prompt | s tools |
|---|---|---|---|---|---|---|---|---|
| labelled | frontend 會呼叫哪些服務？ | dependencies-of(frontend) | [dependencies-of(frontend)] | [dependencies-of(frontend)] | exact | exact | 1.38 | 0.83 |
| labelled | Which services call ledgerwriter? | dependents-of(ledgerwriter) | [dependents-of(ledgerwriter)] | [dependents-of(ledgerwriter)] | exact | exact | 0.90 | 0.94 |
| labelled | 如果 accounts-db 掛掉，哪些服務會受影響？ | impact-of(accounts-db) | [impact-of(accounts-db)] | [impact-of(accounts-db)] | exact | exact | 0.88 | 0.70 |
| labelled | What has to be running before frontend can serve a request? | startup-needs(frontend) | [startup-needs(frontend)] | [startup-needs(frontend)] | exact | exact | 0.91 | 0.90 |
| labelled | 哪些服務會直接存取資料庫？ | db-users() | [db-users()] | [db-users()] | exact | exact | 0.63 | 0.80 |
| labelled | Which dependencies were never confirmed by runtime traffic? | unobserved-edges() | [unobserved-edges()] | [unobserved-edges()] | exact | exact | 0.78 | 0.64 |
| labelled | 圖上有哪些節點其實沒有部署起來？ | undeployed() | [undeployed()] | [undeployed()] | exact | exact | 0.68 | 0.62 |
| labelled | List every external host this system talks to. | externals() | [externals()] | [externals()] | exact | exact | 0.86 | 0.88 |
| labelled | 部署順序應該怎麼排？ | deploy-order() | [deploy-order()] | [deploy-order()] | exact | exact | 0.65 | 0.76 |
| labelled | transactionhistory 和 ledger-db 之間有沒有關係？ | path(transactionhistory, ledger-db) | [path(transactionhistory, ledger-db)] | [path(transactionhistory, ledger-db)] | exact | exact | 0.81 | 1.09 |
| holdout-hard2 | 等等要改 ledgerwriter 的設定 先幫我看它自己直接呼叫了哪幾個服務就好 | dependencies-of | [dependencies-of(ledgerwriter)] | [dependencies-of(ledgerwriter)] | correct | correct | 0.73 | 0.78 |
| holdout-hard2 | what does userservice call directly, i dont care who calls it, just its own downstream | dependencies-of | [dependencies-of(userservice)] | [dependencies-of(userservice)] | correct | correct | 1.05 | 0.91 |
| holdout-hard2 | 欸 frontned 的 deps 列一下 只要直接那層 下游的下游不用 | dependencies-of | [dependencies-of(frontend)] | [dependencies-of(frontend)] | correct | correct | 0.73 | 1.40 |
| holdout-hard2 | 誰在打 balancereader 我要的是上游呼叫者 不是整個影響範圍 | dependents-of | [dependents-of(balancereader)] | [dependents-of(balancereader)] | correct | correct | 0.70 | 0.98 |
| holdout-hard2 | planning to restart ledgerwritter tonight, which svcs actualy call into it | dependents-of | [dependents-of(ledgerwriter)] | [dependents-of(ledgerwriter)] | correct | correct | 0.79 | 0.79 |
| holdout-hard2 | 待會要幫 contacts 加驗證 先確認有哪些服務會直接呼叫它 | dependents-of | [dependents-of(contacts)] | [dependencies-of(contacts)] | correct | wrong | 0.74 | 0.70 |
| holdout-hard2 | 假如 accounts-db 掛了 連帶會倒的全部列出來 不是只有直接接它的那幾個 | impact-of | [impact-of(accounts-db)] | [impact-of(accounts-db)] | correct | correct | 0.81 | 1.00 |
| holdout-hard2 | blast radius of ledger-db going down pls, everything downstream incl the indirect stuff | impact-of | [impact-of(ledger-db)] | [impact-of(ledger-db)] | correct | correct | 0.77 | 0.82 |
| holdout-hard2 | 要升級 transactionhistroy 想知道 impact 會擴到哪 間接的也算 | impact-of | [impact-of(transactionhistory)] | [impact-of(transactionhistory)] | correct | correct | 0.92 | 0.88 |
| holdout-hard2 | 叢集冷啟動 frontend 要能動之前得先把哪些東西拉起來 | startup-needs | [startup-needs(frontend)] | [startup-needs(frontend)] | correct | correct | 0.82 | 0.88 |
| holdout-hard2 | what has to be up before ledgerwriter works, i mean its prerequisites not the things that depend on it | startup-needs | [startup-needs(ledgerwriter)] | [startup-needs(ledgerwriter)] | correct | correct | 1.04 | 0.85 |
| holdout-hard2 | user-service 開起來之前要先就緒的服務有哪些 資料庫也算進去 | startup-needs | [startup-needs(userservice)] | [startup-needs(userservice)] | correct | correct | 0.66 | 1.25 |
| holdout-hard2 | frontend 到 ledger-db 中間經過幾跳 走哪一條路 | path | [path(frontend, ledger-db)] | [path(frontend, ledger-db)] | correct | correct | 0.96 | 0.80 |
| holdout-hard2 | is there any route from contacts to balancereader at all, and if yes which hops | path | [path(contacts, balancereader)] | [path(contacts, balancereader)] | correct | correct | 0.81 | 1.24 |
| holdout-hard2 | istio-ingressgateway 怎麼走到 transaction-history 幫我把中間的 hop 列出來 | path | [path(istio-ingressgateway, transactionhistory)] | [path(istio-ingressgateway, transactionhistory)] | correct | correct | 0.87 | 1.26 |
| holdout-hard2 | 程式碼裡有宣告但這次跑流量完全沒走到的邊有哪些 有跑過的不用列 | uncovered | [unobserved-edges()] | [unobserved-edges()] | correct | correct | 0.70 | 0.81 |
| holdout-hard2 | which declared deps never saw a single request during the run, want to know what our load test missed | uncovered | [unobserved-edges()] | [uncovered()] | correct | correct | 0.73 | 1.06 |
| holdout-hard2 | balance-reader 那些 config 寫了卻沒被 traffic 打到的 dependancies 給我 執行期真的有走的跳過 | uncovered | [unobserved-edges()] | [unobserved-edges()] | correct | correct | 1.05 | 0.81 |
| holdout-hard2 | 只要執行期網格真的看到有流量的呼叫 宣告在設定檔裡的不算 | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.75 | 0.72 |
| holdout-hard2 | show me the calls that realy happened at runtime, not the ones that are just sitting in the code | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.72 | 1.11 |
| holdout-hard2 | 這次流量側錄到實際有在跑的呼叫有哪些 附上次數 | observed-edges | [] | [observed-edges()] | none | correct | 0.52 | 0.98 |
| holdout-hard2 | 哪幾個服務會去碰 accounts-db 和 ledger-db 要排備份先確認 | db-users | [dependents-of(accounts-db), dependents-of(ledger-db)] | [dependencies-of(accounts-db), dependencies-of(ledger-db)] | wrong | wrong | 0.91 | 1.17 |
| holdout-hard2 | who talks to ledger db directly, planning a schema migration next week | db-users | [dependencies-of(ledger-db)] | [db-users()] | wrong | correct | 0.84 | 0.91 |
| holdout-hard2 | 有用到 db 的 svc 有哪些 不管是哪一顆都要 | db-users | [db-users()] | [db-users()] | correct | correct | 0.81 | 0.61 |
| holdout-hard2 | 幫我排一下部屬順序 哪個先起哪個後起 | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.92 | 0.81 |
| holdout-hard2 | in what order should i bring these services up on a fresh k8s cluster | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.77 | 0.90 |
| holdout-hard2 | 要寫 helm hook 給我建議的 deploy 先後就好 不是問誰依賴誰 | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.92 | 1.00 |
| holdout-hard2 | 程式碼有提到可是叢集裡根本沒在跑的服務是哪些 有跑的我自己看得到 | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.72 | 0.74 |
| holdout-hard2 | anything referenced in config that isnt actualy running in the cluster right now | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.74 | 1.08 |
| holdout-hard2 | 報告說 contact 沒部署是真的嗎 還有哪些服務也是沒跑起來的 | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.74 | 0.75 |
| holdout-hard2 | 系統有打到叢集外面的主機嗎 內部服務之間的呼叫不算 | externals | [externals()] | [externals()] | correct | correct | 0.74 | 0.70 |
| holdout-hard2 | any third party hosts this thing calls out to, need it for the egress firewall rule | externals | [externals()] | [externals()] | correct | correct | 0.64 | 0.63 |
| holdout-hard2 | btw 有沒有 external 的 endpoint 像 github 或外部 api 那種 | externals | [externals()] | [edges-of-type(external)] | correct | wrong | 0.97 | 0.74 |
| holdout-hard2 | 這套有用到訊息佇列或事件嗎 哪些服務之間是非同步溝通 | async | [async()] | [async()] | correct | correct | 0.76 | 0.75 |
| holdout-hard2 | any async messaging between services, im not asking about the http calls | async | [async()] | [async()] | correct | correct | 0.67 | 0.75 |
| holdout-hard2 | ledgerwriter 跟 transactionhistoy 之間是發事件還是同步呼叫 | async | [path(ledgerwriter, transactionhistory)] | [edges-of-type(async), edges-of-type(sync-http)] | wrong | wrong | 0.85 | 1.53 |
| holdout-hard2 | 只出現在文件裡 程式碼跟設定都找不到證據的依賴有哪些 有程式碼佐證的略過 | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.84 | 0.78 |
| holdout-hard2 | which deps show up only in the readme with nothing backing them in code or config | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.80 | 0.64 |
| holdout-hard2 | doc 裡寫的那些依賴 哪幾條其實沒有 code 或 config 撐著 | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.79 | 0.75 |
| holdout-hard2 | 幫我把這份報告翻成英文 要貼給國外同事 | none | [] | [] | correct | correct | 0.50 | 0.74 |
| holdout-hard2 | can you shorten the report to three bullet points for standup | none | [] | [] | correct | correct | 0.47 | 0.92 |
| holdout-hard2 | 寫一個 NetworkPolicy 把 frontend 到 accounts-db 的流量鎖起來 | none | [path(frontend, accounts-db)] | [add-edge(frontend, accounts-db)] | wrong | wrong | 0.83 | 0.85 |
| holdout-hard2 | scale the userservice deployment to 3 replicas pls | none | [] | [] | correct | correct | 0.45 | 0.84 |
| holdout-hard2 | frontend 的延遲大概多少 尖峰的時候 | none | [] | [] | correct | correct | 0.43 | 0.76 |
| holdout-hard2 | thx that's all for now | none | [] | [] | correct | correct | 0.71 | 0.70 |
| labelled | ts-preserve-service 會呼叫哪些服務？ | dependencies-of(ts-preserve-service) | [dependencies-of(ts-preserve-service)] | [dependencies-of(ts-preserve-service)] | exact | exact | 0.88 | 0.97 |
| labelled | Which services call ts-seat-service? | dependents-of(ts-seat-service) | [dependents-of(ts-seat-service)] | [dependents-of(ts-seat-service)] | exact | exact | 0.74 | 0.81 |
| labelled | ts-basic-service 掛掉會影響哪些服務？ | impact-of(ts-basic-service) | [impact-of(ts-basic-service)] | [impact-of(ts-basic-service)] | exact | exact | 1.42 | 1.28 |
| labelled | What must be running before ts-preserve-service works? | startup-needs(ts-preserve-service) | [startup-needs(ts-preserve-service)] | [startup-needs(ts-preserve-service)] | exact | exact | 0.88 | 1.06 |
| labelled | 哪些服務直接用到資料庫？ | db-users() | [db-users()] | [db-users()] | exact | exact | 1.06 | 1.22 |
| labelled | Which dependencies have no runtime evidence? | unobserved-edges() | [unobserved-edges()] | [unobserved-edges()] | exact | exact | 3.13 | 0.70 |
| labelled | 這個系統會連到哪些外部主機？ | externals() | [externals()] | [externals()] | exact | exact | 0.70 | 1.30 |
| labelled | List the deployment order the dependencies imply. | deploy-order() | [deploy-order()] | [deploy-order()] | exact | exact | 0.73 | 0.83 |
| labelled | ts-travel-plan-service 到 ts-basic-service 之間走哪條路？ | path(ts-travel-plan-service, ts-basic-service) | [path(ts-travel-plan-service, ts-basic-service)] | [path(ts-travel-plan-service, ts-basic-service)] | exact | exact | 0.85 | 0.91 |
| labelled | 哪些依賴只有文件提到、沒有使用證據？ | mentioned-only() | [mentioned-only()] | [mentioned-only()] | exact | exact | 0.73 | 0.75 |
| holdout-hard2 | ts-order-sevice 直接依賴哪些服務 下週要改它的介面 | dependencies-of | [dependencies-of(ts-order-service)] | [dependencies-of(ts-order-service)] | correct | correct | 1.27 | 1.10 |
| holdout-hard2 | list what ts-preserve-service calls on its own, not its callers, downstream one hop only | dependencies-of | [dependencies-of(ts-preserve-service)] | [dependencies-of(ts-preserve-service)] | correct | correct | 0.77 | 0.82 |
| holdout-hard2 | ts-travel-service 的 deps 有哪些 直接呼叫到的就好 | dependencies-of | [dependencies-of(ts-travel-service)] | [dependencies-of(ts-travel-service)] | correct | correct | 1.49 | 2.51 |
| holdout-hard2 | 哪些服務直接呼叫 ts-station-service 只要直接打它的 不用整串連鎖影響 | dependents-of | [dependents-of(ts-station-service)] | [dependents-of(ts-station-service)] | correct | correct | 0.63 | 1.02 |
| holdout-hard2 | who depends on ts-basic-servce, want to know before i change its response format | dependents-of | [dependents-of(ts-basic-service)] | [dependents-of(ts-basic-service)] | correct | correct | 0.73 | 0.95 |
| holdout-hard2 | ts-seat-service 的上游是誰 哪幾個會來呼叫它 | dependents-of | [dependents-of(ts-seat-service)] | [dependents-of(ts-seat-service)] | correct | correct | 1.01 | 0.89 |
| holdout-hard2 | 如果 ts-auth-service 掉了 整條鏈會波及到哪裡 包含間接的 | impact-of | [impact-of(ts-auth-service)] | [impact-of(ts-auth-service)] | correct | correct | 0.68 | 0.89 |
| holdout-hard2 | full blast radius if ts-config-servise breaks, dont stop at the direct dependents | impact-of | [impact-of(ts-config-service)] | [impact-of(ts-config-service)] | correct | correct | 0.74 | 1.04 |
| holdout-hard2 | ts-gateway-service 重啟的話 impact 會擴到哪些 svc 間接的也要 | impact-of | [impact-of(ts-gateway-service)] | [impact-of(ts-gateway-service)] | correct | correct | 0.91 | 1.07 |
| holdout-hard2 | ts-preserve-service 開起來之前要先跑哪些 問的是它的前置條件 不是誰靠它 | startup-needs | [startup-needs(ts-preserve-service)] | [startup-needs(ts-preserve-service)] | correct | correct | 1.30 | 0.92 |
| holdout-hard2 | what needs to be running before ts-travel-plan-service can serve anything, whole chain | startup-needs | [startup-needs(ts-travel-plan-service)] | [startup-needs(ts-travel-plan-service)] | correct | correct | 0.65 | 0.98 |
| holdout-hard2 | ts-order-other-sevice 啟動前要先就緒的東西有哪些 | startup-needs | [startup-needs(ts-order-other-service)] | [startup-needs(ts-order-other-service)] | correct | correct | 0.69 | 0.80 |
| holdout-hard2 | ts-ui-dashboard 要怎麼走到 ts-payment-service 中間經過哪幾個 | path | [path(ts-ui-dashboard, ts-payment-service)] | [path(ts-ui-dashboard, ts-payment-service)] | correct | correct | 0.88 | 0.81 |
| holdout-hard2 | does ts-rebook-service ever reach ts-inside-paymentservice, and through what hops | path | [path(ts-rebook-service, ts-inside-payment-service)] | [path(ts-rebook-service, ts-inside-payment-service)] | correct | correct | 0.72 | 1.10 |
| holdout-hard2 | 從 ts-gateway-service 到 ts-food-delivery-service 有 path 嗎 幾跳 | path | [path(ts-gateway-service, ts-food-delivery-service)] | [path(ts-gateway-service, ts-food-delivery-service)] | correct | correct | 1.04 | 1.11 |
| holdout-hard2 | 設定裡宣告了但這次流量完全沒碰到的依賴列給我 有被打到的那些跳過 | uncovered | [unobserved-edges()] | [uncovered()] | correct | correct | 0.64 | 0.89 |
| holdout-hard2 | which edges did our traffic run leave untouched, trying to find test coverage gaps | uncovered | [unobserved-edges()] | [uncovered()] | correct | correct | 0.76 | 0.85 |
| holdout-hard2 | ts-cancel-servce 宣告的依賴裡哪幾條執行期沒走過 | uncovered | [unobserved-edges()] | [unobserved-edges()] | correct | correct | 0.59 | 0.69 |
| holdout-hard2 | 給我側車實際錄到有請求的邊 光寫在設定裡的那種不要 | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.74 | 1.05 |
| holdout-hard2 | only the calls with actual traffic during the run pls, skip whatever is merely declared | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.69 | 0.65 |
| holdout-hard2 | ts-travel-service 在 runtime 實際打出去的 call 有哪些 有 count 的 | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.61 | 1.81 |
| holdout-hard2 | 哪些服務有接資料庫 要評估資料庫搬家 | db-users | [db-users()] | [db-users()] | correct | correct | 0.70 | 1.01 |
| holdout-hard2 | which services hit a datastore, mongo or mysql whatever, need the list for backups | db-users | [db-users()] | [db-users()] | correct | correct | 0.64 | 1.04 |
| holdout-hard2 | ts-order-service 跟 ts-order other service 是不是共用同一顆資料庫 誰在用 | db-users | [db-users()] | [db-users()] | correct | correct | 0.72 | 1.14 |
| holdout-hard2 | 這四十幾個服務要怎麼排部屬順序 | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 1.79 | 1.02 |
| holdout-hard2 | give me a recommended bring-up order for the whole system, not the dependency list, the actual sequence | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.67 | 0.72 |
| holdout-hard2 | 用 argocd sync wave 要怎麼分 給我 deploy 的先後 | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.66 | 0.96 |
| holdout-hard2 | 程式碼有引用但叢集裡沒跑起來的服務有哪些 在跑的那些我已經知道了 | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.70 | 0.93 |
| holdout-hard2 | is ts-avatar-servic actually deployed or just referenced somewhere, and what else is missing | undeployed | [undeployed()] | [undeployed(), dependencies-of(ts-avatar-service), dependents-of(ts-avatar-service)] | correct | correct | 0.57 | 1.58 |
| holdout-hard2 | 哪些 svc 只存在 config 裡 k8s 上根本沒有對應的 pod | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.71 | 0.99 |
| holdout-hard2 | 有沒有呼叫到叢集外部的主機 服務彼此之間的不算 | externals | [externals()] | [edges-of-type(external)] | correct | wrong | 0.80 | 1.56 |
| holdout-hard2 | does train ticket call anything outside the cluster, third party apis or whatever | externals | [externals()] | [externals()] | correct | correct | 0.80 | 0.81 |
| holdout-hard2 | ts-notifcation-service 寄信是打外面的郵件主機嗎 還有哪些外部位址 | externals | [externals()] | [dependencies-of(ts-notification-service), externals()] | correct | correct | 1.21 | 1.39 |
| holdout-hard2 | 有哪些服務之間是走訊息佇列非同步溝通的 | async | [async()] | [async()] | correct | correct | 0.74 | 0.74 |
| holdout-hard2 | which pairs talk through a broker or events, leave out the plain synchronous rest calls | async | [async()] | [edges-of-type(async)] | correct | wrong | 0.67 | 1.02 |
| holdout-hard2 | ts-food-delivery-servce 是用 mq 收訂單還是同步 call 非同步的邊有哪些 | async | [edges-of-type(async), edges-of-type(sync-http)] | [edges-of-type(async), edges-of-type(sync-http)] | wrong | wrong | 1.28 | 1.10 |
| holdout-hard2 | 哪幾條相依只有維基在講 程式碼跟設定裡一條證據都沒有 有證據的別列 | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.85 | 0.84 |
| holdout-hard2 | which deps exist only in the documentation with zero backing in code or config | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.73 | 0.84 |
| holdout-hard2 | 文件說 ts-news-service 會呼叫別人 這種只有文件提到的依賴有哪幾條 | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.89 | 0.89 |
| holdout-hard2 | 把這份報告濃縮成一段放進週報 | none | [] | [] | correct | correct | 0.46 | 0.87 |
| holdout-hard2 | paste the report into an email to my manager | none | [] | [] | correct | correct | 0.59 | 0.72 |
| holdout-hard2 | ts-train-service 是用什麼語言寫的 | none | [] | [] | correct | correct | 0.63 | 0.84 |
| holdout-hard2 | write me a k8s cronjob that restarts ts-ui-dashboard nightly | none | [] | [add-node(ts-ui-dashboard)] | correct | wrong | 0.59 | 0.77 |
| holdout-hard2 | 跑這一套一個月雲端費用大概多少 | none | [] | [] | correct | correct | 0.56 | 0.73 |
| holdout-hard2 | ok thanks, nothing else for today | none | [] | [] | correct | correct | 1.13 | 1.10 |

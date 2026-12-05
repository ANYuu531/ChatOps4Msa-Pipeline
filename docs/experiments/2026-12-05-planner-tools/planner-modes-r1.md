# The planner under prompt and under tools

Same model (`gpt-4.1-mini`), same system prompt but for the output rule, same hints, temperature 0; 1 run(s) per question per arm. **prompt** = "output only a JSON array", cut out of the reply (every experiment up to 2026-12-01). **tools** = native tool calling: one tool per operator, node ids as enums, read from `tool_calls`. Both plans go through `GraphQuery.parse`, capped at 3.

Archives:
- `dep-reports/824657585331372043-1790046661712.json`: GoogleCloudPlatform/bank-of-anthos, 14 nodes, 19 edges, 19 tools (ids enumerated: true)
- `dep-reports/824657585331372043-1788873374309.json`: FudanSELab/train-ticket, 56 nodes, 66 edges, 19 tools (ids enumerated: true)

Verdicts: `exact` = the plan contains the labelled gold query; `intent` = an operator of the expected intent (labelled set), `correct` = same for the hold-outs; `none` = empty plan where one was expected (or where `none` was expected: counted as correct); `wrong` = an operator of another intent.

## Summary

| set | n | arm | exact/correct | intent | none | wrong | same plan as the other arm | mean s | failed calls |
|---|---|---|---|---|---|---|---|---|---|
| labelled | 20 | prompt | 20 | 0 | 0 | 0 | 20 | 0.97 | 0 |
| labelled | 20 | tools | 20 | 0 | 0 | 0 | 20 | 0.89 | 0 |
| holdout-0914 | 68 | prompt | 61 | 0 | 4 | 3 | 55 | 0.74 | 0 |
| holdout-0914 | 68 | tools | 59 | 0 | 1 | 8 | 55 | 0.86 | 0 |
| holdout-fresh | 60 | prompt | 60 | 0 | 0 | 0 | 50 | 0.73 | 0 |
| holdout-fresh | 60 | tools | 54 | 0 | 0 | 6 | 50 | 0.84 | 0 |
| all | 148 | prompt | 141 | 0 | 4 | 3 | 125 | 0.77 | 0 |
| all | 148 | tools | 133 | 0 | 1 | 14 | 125 | 0.85 | 0 |

Tokens — prompt arm: 148 calls, 333568 prompt + 2041 completion; tools arm: 148 calls, 661462 prompt + 2061 completion.

Tools arm: 8 question(s) answered in text instead of calling (read as prompt mode would); 0 question(s) where a call named something validation dropped.

## Where the two arms differ

| set | question | prompt | tools | prompt verdict | tools verdict |
|---|---|---|---|---|---|
| holdout-0914 | 這次導流量後還有幾條宣告的邊是空的？ | [unobserved-edges()] | [uncovered()] | correct | correct |
| holdout-0914 | which dependencies are still waiting for a request to cross them? | [unobserved-edges()] | [uncovered()] | correct | correct |
| holdout-0914 | which services open connections to accounts-db or ledger-db? | [db-users()] | [db-users(), dependents-of(accounts-db), dependents-of(ledger-db)] | correct | correct |
| holdout-0914 | 這份報告是用哪些資料來源寫出來的？ | [] | [mentioned-only()] | none | wrong |
| holdout-0914 | what programming language is ledgerwriter written in? | [] | [dependencies-of(ledgerwriter)] | correct | wrong |
| holdout-0914 | 今天天氣如何？ | [] | [db-users()] | correct | wrong |
| holdout-0914 | can you translate the report into Japanese? | [] | [db-users()] | correct | wrong |
| holdout-fresh | 服務之間有沒有不是直接打 API、而是透過佇列或事件在傳訊息的地方 | [async()] | [edges-of-type(async)] | correct | wrong |
| holdout-fresh | 有宣告但是這次跑流量完全沒打到的相依關係有哪些 | [unobserved-edges()] | [uncovered()] | correct | correct |
| holdout-fresh | Which declared dependencies never got exercised by any request during the traffic run? | [unobserved-edges()] | [uncovered()] | correct | correct |
| holdout-fresh | ledgerwriter 的 p99 延遲最近大概是幾毫秒 | [] | [edges-of-type(sync-http)] | correct | wrong |
| holdout-fresh | contacts 這個服務當初是誰寫的，現在歸哪個團隊維護 | [] | [dependents-of(contacts)] | correct | wrong |
| holdout-fresh | How often should the JWT signing key that userservice uses be rotated? | [] | [dependencies-of(userservice)] | correct | wrong |
| holdout-0914 | give me the edges no request has touched yet | [mentioned-only()] | [uncovered()] | wrong | correct |
| holdout-0914 | which calls go out to hosts outside the mesh? | [externals()] | [edges-of-type(external)] | correct | wrong |
| holdout-0914 | are any dependencies based on docs alone rather than code? | [unobserved-edges()] | [mentioned-only()] | wrong | correct |
| holdout-0914 | 這次分析是靜態分析還是有跑叢集？ | [] | [subgraph(ts-order-service, ts-payment-service, ts-travel-service)] | none | wrong |
| holdout-0914 | which parts of this report were written by the LLM and which by code? | [] | [uncovered()] | none | wrong |
| holdout-0914 | can you crop the dependency graph to the payment flow? | [subgraph(ts-payment-service, ts-inside-payment-service)] | [subgraph(ts-inside-payment-service, ts-payment-service)] | correct | correct |
| holdout-fresh | 圖上有畫出來、但測試流量一次都沒經過的線是哪幾條 | [unobserved-edges()] | [uncovered()] | correct | correct |
| holdout-fresh | Where are the coverage gaps, i.e. dependencies that are declared but saw zero traffic? | [unobserved-edges()] | [uncovered()] | correct | correct |
| holdout-fresh | ts-seat-service 是用什麼程式語言寫的，框架是哪一套 | [] | [dependencies-of(ts-seat-service)] | correct | wrong |
| holdout-fresh | How many replicas should ts-notification-service run to handle peak holiday load? | [] | [startup-needs(ts-notification-service)] | correct | wrong |

## Every question

| set | question | expected | prompt | tools | prompt verdict | tools verdict | s prompt | s tools |
|---|---|---|---|---|---|---|---|---|
| labelled | frontend 會呼叫哪些服務？ | dependencies-of(frontend) | [dependencies-of(frontend)] | [dependencies-of(frontend)] | exact | exact | 1.92 | 1.68 |
| labelled | Which services call ledgerwriter? | dependents-of(ledgerwriter) | [dependents-of(ledgerwriter)] | [dependents-of(ledgerwriter)] | exact | exact | 0.82 | 0.87 |
| labelled | 如果 accounts-db 掛掉，哪些服務會受影響？ | impact-of(accounts-db) | [impact-of(accounts-db)] | [impact-of(accounts-db)] | exact | exact | 2.58 | 1.03 |
| labelled | What has to be running before frontend can serve a request? | startup-needs(frontend) | [startup-needs(frontend)] | [startup-needs(frontend)] | exact | exact | 1.21 | 0.76 |
| labelled | 哪些服務會直接存取資料庫？ | db-users() | [db-users()] | [db-users()] | exact | exact | 1.62 | 0.68 |
| labelled | Which dependencies were never confirmed by runtime traffic? | unobserved-edges() | [unobserved-edges()] | [unobserved-edges()] | exact | exact | 0.79 | 1.04 |
| labelled | 圖上有哪些節點其實沒有部署起來？ | undeployed() | [undeployed()] | [undeployed()] | exact | exact | 0.71 | 0.99 |
| labelled | List every external host this system talks to. | externals() | [externals()] | [externals()] | exact | exact | 0.63 | 0.97 |
| labelled | 部署順序應該怎麼排？ | deploy-order() | [deploy-order()] | [deploy-order()] | exact | exact | 0.65 | 0.81 |
| labelled | transactionhistory 和 ledger-db 之間有沒有關係？ | path(transactionhistory, ledger-db) | [path(transactionhistory, ledger-db)] | [path(transactionhistory, ledger-db)] | exact | exact | 0.74 | 0.62 |
| holdout-0914 | ledgerwriter 往下會連到哪些元件？ | dependencies-of | [dependencies-of(ledgerwriter)] | [dependencies-of(ledgerwriter)] | correct | correct | 0.71 | 0.82 |
| holdout-0914 | list everything frontend sends requests to | dependencies-of | [dependencies-of(frontend)] | [dependencies-of(frontend)] | correct | correct | 0.62 | 0.68 |
| holdout-0914 | balancereader 的請求是從哪些服務來的？ | dependents-of | [dependents-of(balancereader)] | [dependents-of(balancereader)] | correct | correct | 0.71 | 0.66 |
| holdout-0914 | name the services that send requests into userservice | dependents-of | [dependents-of(userservice)] | [dependents-of(userservice)] | correct | correct | 0.80 | 0.77 |
| holdout-0914 | accounts-db 當機的話，前端哪些功能會受牽連？ | impact-of | [impact-of(accounts-db)] | [impact-of(accounts-db)] | correct | correct | 0.89 | 0.82 |
| holdout-0914 | if ledger-db went offline, which services would feel it? | impact-of | [impact-of(ledger-db)] | [impact-of(ledger-db)] | correct | correct | 0.72 | 0.73 |
| holdout-0914 | balancereader 開起來之前，哪些依賴要先就緒？ | startup-needs | [startup-needs(balancereader)] | [startup-needs(balancereader)] | correct | correct | 0.75 | 0.82 |
| holdout-0914 | before starting transactionhistory, what needs to be healthy? | startup-needs | [startup-needs(transactionhistory)] | [startup-needs(transactionhistory)] | correct | correct | 1.14 | 0.99 |
| holdout-0914 | 從 istio-ingressgateway 進來的請求要怎樣才會走到 accounts-db？ | path | [path(frontend, accounts-db)] | [path(frontend, accounts-db)] | correct | correct | 0.67 | 1.19 |
| holdout-0914 | trace the hops between contacts and accounts-db | path | [path(contacts, accounts-db)] | [path(contacts, accounts-db)] | correct | correct | 0.78 | 0.82 |
| holdout-0914 | 這次導流量後還有幾條宣告的邊是空的？ | uncovered | [unobserved-edges()] | [uncovered()] | correct | correct | 0.83 | 0.68 |
| holdout-0914 | which dependencies are still waiting for a request to cross them? | uncovered | [unobserved-edges()] | [uncovered()] | correct | correct | 0.75 | 0.60 |
| holdout-0914 | Istio 監測到有請求經過的依賴是哪幾條？ | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.83 | 0.66 |
| holdout-0914 | show the edges backed by live mesh telemetry | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.87 | 0.89 |
| holdout-0914 | 哪幾個服務背後有掛資料庫？ | db-users | [db-users()] | [db-users()] | correct | correct | 0.84 | 0.82 |
| holdout-0914 | which services open connections to accounts-db or ledger-db? | db-users | [db-users()] | [db-users(), dependents-of(accounts-db), dependents-of(ledger-db)] | correct | correct | 0.75 | 1.68 |
| holdout-0914 | 要從零把整套系統架起來，順序該怎麼安排？ | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.78 | 0.68 |
| holdout-0914 | give me a rollout sequence that respects the dependencies | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.79 | 0.73 |
| holdout-0914 | 圖上有、但叢集裡根本沒跑起來的是哪些？ | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.78 | 0.77 |
| holdout-0914 | are there services the graph knows about that have no running deployment? | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.73 | 0.86 |
| holdout-0914 | 系統有沒有對叢集外的網址發請求？ | externals | [externals()] | [externals()] | correct | correct | 1.05 | 1.14 |
| holdout-0914 | does anything leave the cluster to reach an internet host? | externals | [externals()] | [externals()] | correct | correct | 0.65 | 0.67 |
| holdout-0914 | 服務之間有沒有用 pub/sub 在傳事件？ | async | [async()] | [async()] | correct | correct | 0.62 | 0.74 |
| holdout-0914 | do any services talk through a queue instead of HTTP? | async | [async()] | [async()] | correct | correct | 0.60 | 0.80 |
| holdout-0914 | 哪些邊只有 DeepWiki 說有、程式碼找不到？ | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.64 | 0.73 |
| holdout-0914 | which edges come only from the documentation layer? | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.88 | 0.79 |
| holdout-0914 | 這份報告是用哪些資料來源寫出來的？ | about-report | [] | [mentioned-only()] | none | wrong | 0.46 | 0.78 |
| holdout-0914 | what caveats should I keep in mind when reading this report? | about-report | [] | [] | none | none | 0.86 | 1.08 |
| holdout-0914 | frontend 平均回應時間是多少毫秒？ | none | [] | [] | correct | correct | 0.47 | 0.55 |
| holdout-0914 | what programming language is ledgerwriter written in? | none | [] | [dependencies-of(ledgerwriter)] | correct | wrong | 0.49 | 0.83 |
| holdout-0914 | 今天天氣如何？ | none | [] | [db-users()] | correct | wrong | 0.55 | 0.85 |
| holdout-0914 | can you translate the report into Japanese? | none | [] | [db-users()] | correct | wrong | 0.49 | 1.00 |
| holdout-0914 | 只把跟轉帳有關的服務畫成一張小圖 | subgraph | [subgraph(frontend, ledgerwriter, transactionhistory, balancereader)] | [subgraph(frontend, ledgerwriter, transactionhistory, balancereader)] | correct | correct | 0.81 | 0.85 |
| holdout-0914 | render ledgerwriter together with everything one hop away as a small graph | subgraph | [subgraph(ledgerwriter)] | [subgraph(ledgerwriter)] | correct | correct | 0.83 | 0.95 |
| holdout-fresh | 我要改 ledgerwriter 的連線設定，想先確認這個服務自己會直接去打哪些下游 | dependencies-of | [dependencies-of(ledgerwriter)] | [dependencies-of(ledgerwriter)] | correct | correct | 0.84 | 0.83 |
| holdout-fresh | Looking at frontend on its own, what does it reach out to directly when handling requests? | dependencies-of | [dependencies-of(frontend)] | [dependencies-of(frontend)] | correct | correct | 0.66 | 0.95 |
| holdout-fresh | balancereader 的 API 我想改欄位，上游有哪些服務直接在用，要先通知人 | dependents-of | [dependents-of(balancereader)] | [dependents-of(balancereader)] | correct | correct | 0.68 | 0.98 |
| holdout-fresh | I'm about to change the contacts API contract, so which services are its direct consumers? | dependents-of | [dependents-of(contacts)] | [dependents-of(contacts)] | correct | correct | 0.76 | 0.61 |
| holdout-fresh | 假如 ledger-db 半夜掛掉，整個系統會有哪些地方跟著一起出事 | impact-of | [impact-of(ledger-db)] | [impact-of(ledger-db)] | correct | correct | 0.68 | 0.69 |
| holdout-fresh | If userservice falls over during the release, what's the full blast radius across the system? | impact-of | [impact-of(userservice)] | [impact-of(userservice)] | correct | correct | 1.11 | 0.87 |
| holdout-fresh | transactionhistory 要起得來的話，哪些東西得先在線上跑著才行 | startup-needs | [startup-needs(transactionhistory)] | [startup-needs(transactionhistory)] | correct | correct | 0.76 | 0.64 |
| holdout-fresh | What has to be up and healthy already before balancereader will boot cleanly? | startup-needs | [startup-needs(balancereader)] | [startup-needs(balancereader)] | correct | correct | 0.75 | 0.88 |
| holdout-fresh | frontend 送出的請求是經過哪些服務才走到 ledger-db 的 | path | [path(frontend, ledger-db)] | [path(frontend, ledger-db)] | correct | correct | 0.71 | 0.80 |
| holdout-fresh | Trace the route for me from userservice down to accounts-db, hop by hop | path | [path(userservice, accounts-db)] | [path(userservice, accounts-db)] | correct | correct | 0.82 | 0.82 |
| holdout-fresh | 新叢集要從零把整套系統架起來，各個元件應該照什麼先後順序上 | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.61 | 0.62 |
| holdout-fresh | Rebuilding the whole environment from scratch tomorrow, what sequence should I bring everything up in? | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 1.30 | 0.61 |
| holdout-fresh | 系統裡面有連資料庫在讀寫的服務是哪幾個，幫我列一下 | db-users | [db-users()] | [db-users()] | correct | correct | 0.63 | 0.64 |
| holdout-fresh | Give me a rundown of the services that hold a database connection, and which database each one talks to | db-users | [db-users()] | [db-users()] | correct | correct | 0.68 | 0.75 |
| holdout-fresh | 我要寫防火牆的對外規則，這套系統會連到叢集外面的哪些主機 | externals | [externals()] | [externals()] | correct | correct | 0.68 | 0.83 |
| holdout-fresh | Does anything in this system phone out to third-party hosts beyond the cluster boundary? List them | externals | [externals()] | [externals()] | correct | correct | 0.66 | 0.93 |
| holdout-fresh | 服務之間有沒有不是直接打 API、而是透過佇列或事件在傳訊息的地方 | async | [async()] | [edges-of-type(async)] | correct | wrong | 0.56 | 0.62 |
| holdout-fresh | Is there any messaging going on between services here, like a broker, topics or event streams? | async | [async()] | [async()] | correct | correct | 0.72 | 1.20 |
| holdout-fresh | 哪些相依關係是真的在執行期流量裡量到的，不是只從程式碼推出來的 | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.93 | 1.00 |
| holdout-fresh | Out of all the edges in the graph, which ones did you actually witness in live traffic? | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.71 | 0.76 |
| holdout-fresh | 有宣告但是這次跑流量完全沒打到的相依關係有哪些 | uncovered | [unobserved-edges()] | [uncovered()] | correct | correct | 0.73 | 0.66 |
| holdout-fresh | Which declared dependencies never got exercised by any request during the traffic run? | uncovered | [unobserved-edges()] | [uncovered()] | correct | correct | 0.62 | 0.66 |
| holdout-fresh | 有沒有只有文件上寫到、可是程式碼裡根本找不到依據的相依關係 | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.75 | 0.53 |
| holdout-fresh | Are there dependencies that the README claims exist but nothing in the code backs up? | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.68 | 0.58 |
| holdout-fresh | 程式碼裡看得到、可是叢集上實際沒有在跑的元件有哪些 | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.82 | 0.82 |
| holdout-fresh | Anything that shows up in the repo or the graph but isn't actually running in the cluster right now? | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.62 | 0.77 |
| holdout-fresh | ledgerwriter 的 p99 延遲最近大概是幾毫秒 | none | [] | [edges-of-type(sync-http)] | correct | wrong | 0.47 | 0.94 |
| holdout-fresh | contacts 這個服務當初是誰寫的，現在歸哪個團隊維護 | none | [] | [dependents-of(contacts)] | correct | wrong | 0.51 | 0.88 |
| holdout-fresh | How often should the JWT signing key that userservice uses be rotated? | none | [] | [dependencies-of(userservice)] | correct | wrong | 0.44 | 1.32 |
| holdout-fresh | Roughly what does it cost per month to run accounts-db on a managed cloud database? | none | [] | [] | correct | correct | 0.57 | 0.73 |
| labelled | ts-preserve-service 會呼叫哪些服務？ | dependencies-of(ts-preserve-service) | [dependencies-of(ts-preserve-service)] | [dependencies-of(ts-preserve-service)] | exact | exact | 0.77 | 0.84 |
| labelled | Which services call ts-seat-service? | dependents-of(ts-seat-service) | [dependents-of(ts-seat-service)] | [dependents-of(ts-seat-service)] | exact | exact | 0.90 | 0.83 |
| labelled | ts-basic-service 掛掉會影響哪些服務？ | impact-of(ts-basic-service) | [impact-of(ts-basic-service)] | [impact-of(ts-basic-service)] | exact | exact | 0.80 | 0.74 |
| labelled | What must be running before ts-preserve-service works? | startup-needs(ts-preserve-service) | [startup-needs(ts-preserve-service)] | [startup-needs(ts-preserve-service)] | exact | exact | 0.76 | 1.23 |
| labelled | 哪些服務直接用到資料庫？ | db-users() | [db-users()] | [db-users()] | exact | exact | 0.80 | 0.81 |
| labelled | Which dependencies have no runtime evidence? | unobserved-edges() | [unobserved-edges()] | [unobserved-edges()] | exact | exact | 0.66 | 0.67 |
| labelled | 這個系統會連到哪些外部主機？ | externals() | [externals()] | [externals()] | exact | exact | 0.94 | 0.94 |
| labelled | List the deployment order the dependencies imply. | deploy-order() | [deploy-order()] | [deploy-order()] | exact | exact | 0.62 | 0.69 |
| labelled | ts-travel-plan-service 到 ts-basic-service 之間走哪條路？ | path(ts-travel-plan-service, ts-basic-service) | [path(ts-travel-plan-service, ts-basic-service)] | [path(ts-travel-plan-service, ts-basic-service)] | exact | exact | 0.77 | 0.86 |
| labelled | 哪些依賴只有文件提到、沒有使用證據？ | mentioned-only() | [mentioned-only()] | [mentioned-only()] | exact | exact | 0.76 | 0.80 |
| holdout-0914 | ts-preserve-service 送出的呼叫都落在哪些服務？ | dependencies-of | [dependencies-of(ts-preserve-service)] | [dependencies-of(ts-preserve-service)] | correct | correct | 0.90 | 0.85 |
| holdout-0914 | what are the outgoing calls of ts-travel-service? | dependencies-of | [dependencies-of(ts-travel-service)] | [dependencies-of(ts-travel-service)] | correct | correct | 0.74 | 0.77 |
| holdout-0914 | ts-station-service 是被哪些服務呼叫的？ | dependents-of | [dependents-of(ts-station-service)] | [dependents-of(ts-station-service)] | correct | correct | 0.85 | 1.03 |
| holdout-0914 | which services end up calling ts-order-service? | dependents-of | [dependents-of(ts-order-service)] | [dependents-of(ts-order-service)] | correct | correct | 0.67 | 1.14 |
| holdout-0914 | ts-basic-service 一旦無法回應，會拖垮哪些服務？ | impact-of | [impact-of(ts-basic-service)] | [impact-of(ts-basic-service)] | correct | correct | 0.70 | 0.94 |
| holdout-0914 | how far does a failure in ts-seat-service propagate? | impact-of | [impact-of(ts-seat-service)] | [impact-of(ts-seat-service)] | correct | correct | 0.62 | 0.91 |
| holdout-0914 | ts-security-service 上線前必須先確認哪些服務可用？ | startup-needs | [startup-needs(ts-security-service)] | [startup-needs(ts-security-service)] | correct | correct | 0.85 | 0.98 |
| holdout-0914 | for ts-rebook-service to come up cleanly, which services must already be up? | startup-needs | [startup-needs(ts-rebook-service)] | [startup-needs(ts-rebook-service)] | correct | correct | 0.68 | 0.94 |
| holdout-0914 | ts-cancel-service 有沒有辦法間接呼叫到 ts-station-service？ | path | [path(ts-cancel-service, ts-station-service)] | [path(ts-cancel-service, ts-station-service)] | correct | correct | 0.94 | 1.23 |
| holdout-0914 | what chain of calls leads from ts-preserve-service to ts-price-service? | path | [path(ts-preserve-service, ts-price-service)] | [path(ts-preserve-service, ts-price-service)] | correct | correct | 0.72 | 0.72 |
| holdout-0914 | 有哪些依賴關係目前還缺流量佐證？ | uncovered | [mentioned-only()] | [mentioned-only()] | wrong | wrong | 0.67 | 1.15 |
| holdout-0914 | give me the edges no request has touched yet | uncovered | [mentioned-only()] | [uncovered()] | wrong | correct | 0.61 | 0.71 |
| holdout-0914 | 有哪些依賴是經過實測確認存在的？ | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.91 | 0.82 |
| holdout-0914 | which of the arrows are solid, i.e. verified at runtime? | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.79 | 0.67 |
| holdout-0914 | 哪些微服務有自己的資料表？ | db-users | [db-users()] | [db-users()] | correct | correct | 0.65 | 0.99 |
| holdout-0914 | where does data get persisted, and by which services? | db-users | [db-users()] | [db-users()] | correct | correct | 0.67 | 0.79 |
| holdout-0914 | 按依賴關係，服務要分幾批依序上線？ | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.64 | 0.85 |
| holdout-0914 | what's a safe bring-up sequence for all the services? | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 1.09 | 0.86 |
| holdout-0914 | 程式碼裡提到但實際沒部署上去的元件有哪些？ | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.83 | 0.88 |
| holdout-0914 | which components exist in the repo but were never deployed? | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.65 | 0.74 |
| holdout-0914 | 有沒有需要開 ServiceEntry 才能連的外部服務？ | externals | [externals()] | [externals()] | correct | correct | 0.61 | 0.75 |
| holdout-0914 | which calls go out to hosts outside the mesh? | externals | [externals()] | [edges-of-type(external)] | correct | wrong | 0.73 | 0.84 |
| holdout-0914 | 有哪些溝通是非同步、不等回應的？ | async | [async()] | [async()] | correct | correct | 0.70 | 0.89 |
| holdout-0914 | which services emit or listen for events? | async | [async()] | [async()] | correct | correct | 0.72 | 0.69 |
| holdout-0914 | 有沒有依賴是純粹文件推測出來、沒有實證的？ | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.70 | 0.61 |
| holdout-0914 | are any dependencies based on docs alone rather than code? | mentioned-only | [unobserved-edges()] | [mentioned-only()] | wrong | correct | 0.90 | 0.75 |
| holdout-0914 | 這次分析是靜態分析還是有跑叢集？ | about-report | [] | [subgraph(ts-order-service, ts-payment-service, ts-travel-service)] | none | wrong | 0.59 | 0.99 |
| holdout-0914 | which parts of this report were written by the LLM and which by code? | about-report | [] | [uncovered()] | none | wrong | 0.59 | 0.96 |
| holdout-0914 | 幫我寫一個訂票的單元測試 | none | [] | [] | correct | correct | 0.46 | 0.75 |
| holdout-0914 | what license is this project released under? | none | [] | [] | correct | correct | 0.61 | 0.76 |
| holdout-0914 | ts-auth-service 的 JWT 金鑰多久輪替一次？ | none | [] | [] | correct | correct | 0.69 | 0.69 |
| holdout-0914 | 把訂票流程相關的節點抽出來畫一張圖 | subgraph | [subgraph(ts-preserve-service, ts-seat-service, ts-rebook-service)] | [subgraph(ts-preserve-service, ts-seat-service, ts-rebook-service)] | correct | correct | 0.94 | 0.94 |
| holdout-0914 | show me a diagram of just ts-preserve-service, ts-seat-service and ts-order-service | subgraph | [subgraph(ts-preserve-service, ts-seat-service, ts-order-service)] | [subgraph(ts-preserve-service, ts-seat-service, ts-order-service)] | correct | correct | 0.93 | 1.22 |
| holdout-0914 | can you crop the dependency graph to the payment flow? | subgraph | [subgraph(ts-payment-service, ts-inside-payment-service)] | [subgraph(ts-inside-payment-service, ts-payment-service)] | correct | correct | 0.94 | 0.95 |
| holdout-fresh | ts-preserve-service 在處理訂票的時候，自己會直接去找哪些其他服務幫忙 | dependencies-of | [dependencies-of(ts-preserve-service)] | [dependencies-of(ts-preserve-service)] | correct | correct | 0.69 | 1.02 |
| holdout-fresh | List the downstream services that ts-travel-plan-service talks to first-hand, not counting anything further down the chain | dependencies-of | [dependencies-of(ts-travel-plan-service)] | [dependencies-of(ts-travel-plan-service)] | correct | correct | 0.75 | 0.96 |
| holdout-fresh | ts-station-service 的回傳格式要改，有哪些服務是直接吃這個服務的資料 | dependents-of | [dependents-of(ts-station-service)] | [dependents-of(ts-station-service)] | correct | correct | 0.71 | 1.13 |
| holdout-fresh | Whose code breaks immediately if I rename an endpoint on ts-price-service, meaning only its direct upstream clients? | dependents-of | [dependents-of(ts-price-service)] | [dependents-of(ts-price-service)] | correct | correct | 0.70 | 1.02 |
| holdout-fresh | ts-order-service 要是整個倒了，連帶會被拖下水的服務有哪些，間接的也要算 | impact-of | [impact-of(ts-order-service)] | [impact-of(ts-order-service)] | correct | correct | 0.71 | 1.17 |
| holdout-fresh | Suppose ts-auth-service is out for an hour, what ends up broken further up the chain, including indirectly? | impact-of | [impact-of(ts-auth-service)] | [impact-of(ts-auth-service)] | correct | correct | 0.73 | 0.88 |
| holdout-fresh | 要讓 ts-rebook-service 順利啟動，事前哪些服務一定要先活著 | startup-needs | [startup-needs(ts-rebook-service)] | [startup-needs(ts-rebook-service)] | correct | correct | 0.98 | 0.85 |
| holdout-fresh | Which prerequisites need to be running first so that ts-cancel-service can come up without crash-looping? | startup-needs | [startup-needs(ts-cancel-service)] | [startup-needs(ts-cancel-service)] | correct | correct | 0.89 | 0.97 |
| holdout-fresh | ts-travel-service 跟 ts-route-service 之間是怎麼接起來的，中間有沒有經過別的服務 | path | [path(ts-travel-service, ts-route-service)] | [path(ts-travel-service, ts-route-service)] | correct | correct | 0.78 | 1.40 |
| holdout-fresh | Is there a chain of calls linking ts-food-service to ts-station-service, and if so what are the hops? | path | [path(ts-food-service, ts-station-service)] | [path(ts-food-service, ts-station-service)] | correct | correct | 0.77 | 1.02 |
| holdout-fresh | 全部服務要重新部署一輪，哪個先上哪個後上，給我一個排法 | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.73 | 0.75 |
| holdout-fresh | What's a safe rollout ordering for the entire stack so nothing starts before the things it needs? | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.67 | 0.63 |
| holdout-fresh | 想盤點一下資料庫的使用狀況，有哪些服務背後接了資料庫 | db-users | [db-users()] | [db-users()] | correct | correct | 1.02 | 0.74 |
| holdout-fresh | Which of the services are stateful in the sense that they read from or write to a database? | db-users | [db-users()] | [db-users()] | correct | correct | 0.69 | 0.60 |
| holdout-fresh | 這個系統有沒有往叢集外的網域送請求，對外的位址有哪些 | externals | [externals()] | [externals()] | correct | correct | 0.65 | 0.73 |
| holdout-fresh | What outbound destinations outside our cluster does this system depend on? | externals | [externals()] | [externals()] | correct | correct | 0.78 | 0.60 |
| holdout-fresh | 系統裡有用到訊息代理或佇列嗎，哪些服務是靠發事件互相溝通的 | async | [async()] | [async()] | correct | correct | 0.74 | 0.69 |
| holdout-fresh | Show me the asynchronous links in this system, meaning who publishes to a queue and who consumes from it | async | [async()] | [async()] | correct | correct | 0.93 | 0.72 |
| holdout-fresh | 實際跑流量的時候，真的有看到哪些服務之間在互相呼叫 | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 1.21 | 0.81 |
| holdout-fresh | Which service-to-service calls are confirmed by runtime telemetry rather than inferred statically? | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.75 | 0.76 |
| holdout-fresh | 圖上有畫出來、但測試流量一次都沒經過的線是哪幾條 | uncovered | [unobserved-edges()] | [uncovered()] | correct | correct | 0.80 | 1.08 |
| holdout-fresh | Where are the coverage gaps, i.e. dependencies that are declared but saw zero traffic? | uncovered | [unobserved-edges()] | [uncovered()] | correct | correct | 0.63 | 0.64 |
| holdout-fresh | 哪些相依關係純粹是文件裡提到而已，程式碼沒有任何證據支持 | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.61 | 0.78 |
| holdout-fresh | List the links whose only source is the documentation, with no trace of them in the source code | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.63 | 0.80 |
| holdout-fresh | 有哪些服務在程式碼裡明明存在，叢集上卻沒有部署起來 | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.66 | 1.19 |
| holdout-fresh | Which components are defined in the codebase yet have no workload live in the cluster? | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.76 | 0.76 |
| holdout-fresh | ts-seat-service 是用什麼程式語言寫的，框架是哪一套 | none | [] | [dependencies-of(ts-seat-service)] | correct | wrong | 0.45 | 1.04 |
| holdout-fresh | ts-payment-service 昨天的平均回應時間是多少，有沒有超過 SLA | none | [] | [] | correct | correct | 0.49 | 0.72 |
| holdout-fresh | How many replicas should ts-notification-service run to handle peak holiday load? | none | [] | [startup-needs(ts-notification-service)] | correct | wrong | 1.06 | 1.35 |
| holdout-fresh | What's the weather forecast for Taipei this weekend? | none | [] | [] | correct | correct | 0.53 | 0.69 |

# Question refiner on the hold-out

- embedding model: `text-embedding-3-small`; chat model: `gpt-4.1-mini`
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 102 questions; router confident on 36; deferred 66 (refiner ran on 55, skipped 11: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 102 | 36 | 0 | 43 | 0 | 35.3% | 77.5% | 0 |
| project=bank-of-anthos | 34 | 14 | 0 | 12 | 0 | 41.2% | 76.5% | 0 |
| project=train-ticket | 34 | 10 | 0 | 16 | 0 | 29.4% | 76.5% | 0 |
| project=sock-shop | 34 | 12 | 0 | 15 | 0 | 35.3% | 79.4% | 0 |
| lang=zh | 51 | 17 | 0 | 22 | 0 | 33.3% | 76.5% | 0 |
| lang=en | 51 | 19 | 0 | 21 | 0 | 37.3% | 78.4% | 0 |
| has_node=yes | 43 | 10 | 0 | 23 | 0 | 23.3% | 76.7% | 0 |
| has_node=no | 59 | 26 | 0 | 20 | 0 | 44.1% | 78.0% | 0 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 66 | 59 | 3 | 4 | 43 | 0 | 63 | 0 | 3 | 55 | 0 | 0 |
| project=bank-of-anthos | 20 | 19 | 0 | 1 | 12 | 0 | 19 | 0 | 1 | 16 | 0 | 0 |
| project=train-ticket | 24 | 21 | 1 | 2 | 16 | 0 | 23 | 0 | 1 | 20 | 0 | 0 |
| project=sock-shop | 22 | 19 | 2 | 1 | 15 | 0 | 21 | 0 | 1 | 19 | 0 | 0 |
| lang=zh | 34 | 29 | 2 | 3 | 22 | 0 | 32 | 0 | 2 | 28 | 0 | 0 |
| lang=en | 32 | 30 | 1 | 1 | 21 | 0 | 31 | 0 | 1 | 27 | 0 | 0 |
| has_node=yes | 33 | 33 | 0 | 0 | 23 | 0 | 33 | 0 | 0 | 30 | 0 | 0 |
| has_node=no | 33 | 26 | 3 | 4 | 20 | 0 | 30 | 0 | 3 | 25 | 0 | 0 |

### Why rewordings were rejected (deferred rows)

- rewrite routes unsure: 1
- rewrite routes to another intent: 1
- rewrite drifts from the question: 4
- model: none of these: 6

### Accepted rewordings that were WRONG

(none)

### Accepted rewordings (correct)

- `orders 會對哪些服務發出請求？` → "orders 會呼叫誰？" → dependencies-of 1.000
- `ts-preserve-service 送出的呼叫都落在哪些服務？` → "ts-preserve-service 會呼叫誰？" → dependencies-of 1.000
- `which backends does front-end rely on?` → "which services does front-end use?" → dependencies-of 1.000
- `what are the outgoing calls of ts-travel-service?` → "what does ts-travel-service call?" → dependencies-of 1.000
- `balancereader 的請求是從哪些服務來的？` → "哪些服務會用到 balancereader？" → dependents-of 1.000
- `有哪些服務會去呼叫 payment？` → "哪些服務會用到 payment？" → dependents-of 1.000
- `ts-station-service 是被哪些服務呼叫的？` → "ts-station-service 被誰呼叫？" → dependents-of 1.000
- `name the services that send requests into userservice` → "which services use userservice?" → dependents-of 1.000
- `who are the consumers of the catalogue API?` → "which services use catalogue API?" → dependents-of 0.872
- `accounts-db 當機的話，前端哪些功能會受牽連？` → "accounts-db 出問題誰會受影響？" → impact-of 1.000
- `carts 如果升級改壞了，連帶會壞掉哪些服務？` → "改了 carts 會波及哪些服務？" → impact-of 1.000
- `ts-basic-service 一旦無法回應，會拖垮哪些服務？` → "ts-basic-service 停掉之後哪些功能會壞？" → impact-of 1.000
- `if ledger-db went offline, which services would feel it?` → "if ledger-db is unavailable, what stops working?" → impact-of 1.000
- `what is the fallout of a user service outage?` → "who is affected if user service fails?" → impact-of 0.853
- `balancereader 開起來之前，哪些依賴要先就緒？` → "balancereader 啟動前需要哪些東西在跑？" → startup-needs 1.000
- `ts-security-service 上線前必須先確認哪些服務可用？` → "ts-security-service 啟動前需要哪些東西在跑？" → startup-needs 1.000
- `front-end 和 shipping 之間隔了幾個服務？` → "front-end 跟 shipping 之間怎麼走？" → path 1.000
- `trace the hops between contacts and accounts-db` → "how does contacts reach accounts-db?" → path 1.000
- `what chain of calls leads from ts-preserve-service to ts-price-service?` → "is there a path from ts-preserve-service to ts-price-service?" → path 1.000
- `這次導流量後還有幾條宣告的邊是空的？` → "有宣告但沒有流量經過的呼叫有哪些？" → uncovered 1.000
- `有哪些依賴關係目前還缺流量佐證？` → "哪些邊沒有被流量覆蓋？" → uncovered 1.000
- `which dependencies are still waiting for a request to cross them?` → "which edges were never observed at runtime?" → uncovered 1.000
- `what share of the declared edges did the load test actually hit?` → "which declared edges have no traffic?" → uncovered 1.000
- `give me the edges no request has touched yet` → "which declared edges have no traffic?" → uncovered 1.000
- `列出實際跑流量時真的有發生的呼叫` → "真的有流量的呼叫有哪些？宣告的不算" → observed-edges 1.000
- `有哪些依賴是經過實測確認存在的？` → "哪些邊有被觀測到？" → observed-edges 1.000
- `which of the arrows are solid, i.e. verified at runtime?` → "which calls have runtime evidence?" → observed-edges 1.000
- `哪些微服務有自己的資料表？` → "哪些服務會寫入 DB？" → db-users 1.000
- `圖上有、但叢集裡根本沒跑起來的是哪些？` → "叢集裡缺了哪些服務？" → undeployed 1.000
- `程式碼裡提到但實際沒部署上去的元件有哪些？` → "有引用但沒在跑的服務有哪些？" → undeployed 1.000
- `what is missing from the namespace compared to the code?` → "what is referenced but missing from the cluster?" → undeployed 1.000
- `系統有沒有對叢集外的網址發請求？` → "有沒有打到叢集外面的服務？" → externals 1.000
- `list the third-party endpoints the system relies on` → "does it call any third-party API?" → externals 1.000
- `誰把訊息丟進 rabbitmq、誰從裡面拿？` → "誰在發事件、誰在收？" → async 1.000
- `do any services talk through a queue instead of HTTP?` → "any queues or events?" → async 1.000
- `how does queue-master get its work, via a broker?` → "is there a message broker?" → async 1.000
- `which services emit or listen for events?` → "any queues or events?" → async 1.000
- `那些用點線畫的依賴代表什麼、有幾條？` → "點線的邊是哪些？" → mentioned-only 1.000
- `show me the dotted, unconfirmed edges` → "which edges are mentioned only?" → mentioned-only 1.000
- `are any dependencies based on docs alone rather than code?` → "which dependencies were documented but not evidenced in code?" → mentioned-only 0.690
- `這次分析是靜態分析還是有跑叢集？` → "這是 greenfield 還是 runtime？" → about-report 1.000
- `render ledgerwriter together with everything one hop away as a small graph` → "show me a subgraph of ledgerwriter and its neighbours" → subgraph 1.000
- `show me a diagram of just ts-preserve-service, ts-seat-service and ts-order-service` → "show me a subgraph of ts-preserve-service, ts-seat-service and ts-order-service" → subgraph 0.817

### Rows where the pipeline and the planner differ

- `有哪些依賴關係目前還缺流量佐證？` expected [uncovered]: planner wrong [mentioned-only], pipeline correct (accepted-correct)
- `那些用點線畫的依賴代表什麼、有幾條？` expected [mentioned-only]: planner wrong [uncovered], pipeline correct (accepted-correct)
- `show me the dotted, unconfirmed edges` expected [mentioned-only]: planner wrong [uncovered], pipeline correct (accepted-correct)
- `這次分析是靜態分析還是有跑叢集？` expected [about-report]: planner none [], pipeline correct (accepted-correct)

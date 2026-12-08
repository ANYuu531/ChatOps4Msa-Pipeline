# Question refiner on the hold-out

- embedding model: `text-embedding-3-small`; chat model: `gpt-4.1-mini`
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 60 questions; router confident on 27; deferred 33 (refiner ran on 30, skipped 3: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 60 | 27 | 0 | 24 | 0 | 45.0% | 85.0% | 0 |
| project=bank-of-anthos | 30 | 12 | 0 | 13 | 0 | 40.0% | 83.3% | 0 |
| project=train-ticket | 30 | 15 | 0 | 11 | 0 | 50.0% | 86.7% | 0 |
| project=sock-shop | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=zh | 30 | 12 | 0 | 14 | 0 | 40.0% | 86.7% | 0 |
| lang=en | 30 | 15 | 0 | 10 | 0 | 50.0% | 83.3% | 0 |
| has_node=yes | 27 | 9 | 0 | 10 | 0 | 33.3% | 70.4% | 0 |
| has_node=no | 33 | 18 | 0 | 14 | 0 | 54.5% | 97.0% | 0 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 33 | 33 | 0 | 0 | 24 | 0 | 33 | 0 | 0 | 30 | 0 | 0 |
| project=bank-of-anthos | 18 | 18 | 0 | 0 | 13 | 0 | 18 | 0 | 0 | 16 | 0 | 0 |
| project=train-ticket | 15 | 15 | 0 | 0 | 11 | 0 | 15 | 0 | 0 | 14 | 0 | 0 |
| project=sock-shop | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=zh | 18 | 18 | 0 | 0 | 14 | 0 | 18 | 0 | 0 | 17 | 0 | 0 |
| lang=en | 15 | 15 | 0 | 0 | 10 | 0 | 15 | 0 | 0 | 13 | 0 | 0 |
| has_node=yes | 18 | 18 | 0 | 0 | 10 | 0 | 18 | 0 | 0 | 16 | 0 | 0 |
| has_node=no | 15 | 15 | 0 | 0 | 14 | 0 | 15 | 0 | 0 | 14 | 0 | 0 |

### Why rewordings were rejected (deferred rows)

- model: none of these: 6

### Accepted rewordings that were WRONG

(none)

### Accepted rewordings (correct)

- `我要改 ledgerwriter 的連線設定，想先確認這個服務自己會直接去打哪些下游` → "ledgerwriter 依賴哪些服務？" → dependencies-of 1.000
- `balancereader 的 API 我想改欄位，上游有哪些服務直接在用，要先通知人` → "哪些服務會用到 balancereader？" → dependents-of 1.000
- `I'm about to change the contacts API contract, so which services are its direct consumers?` → "which services use contacts API?" → dependents-of 0.872
- `frontend 送出的請求是經過哪些服務才走到 ledger-db 的` → "frontend 到 ledger-db 的路徑是什麼？" → path 1.000
- `新叢集要從零把整套系統架起來，各個元件應該照什麼先後順序上` → "建議的部署順序是什麼？" → deploy-order 1.000
- `Rebuilding the whole environment from scratch tomorrow, what sequence should I bring everything up in?` → "what is the start-up order?" → deploy-order 1.000
- `哪些相依關係是真的在執行期流量裡量到的，不是只從程式碼推出來的` → "哪些邊是 runtime 觀測到的？" → observed-edges 0.912
- `Out of all the edges in the graph, which ones did you actually witness in live traffic?` → "which edges did Istio actually observe?" → observed-edges 1.000
- `有宣告但是這次跑流量完全沒打到的相依關係有哪些` → "有宣告但沒有流量經過的呼叫有哪些？" → uncovered 1.000
- `Which declared dependencies never got exercised by any request during the traffic run?` → "which declared calls never got traffic?" → uncovered 1.000
- `Are there dependencies that the README claims exist but nothing in the code backs up?` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `程式碼裡看得到、可是叢集上實際沒有在跑的元件有哪些` → "有引用但沒在跑的服務有哪些？" → undeployed 1.000
- `Anything that shows up in the repo or the graph but isn't actually running in the cluster right now?` → "which workloads are not running?" → undeployed 1.000
- `ts-preserve-service 在處理訂票的時候，自己會直接去找哪些其他服務幫忙` → "ts-preserve-service 依賴哪些服務？" → dependencies-of 1.000
- `List the downstream services that ts-travel-plan-service talks to first-hand, not counting anything further down the chain` → "which services does ts-travel-plan-service go to?" → dependencies-of 1.000
- `ts-station-service 的回傳格式要改，有哪些服務是直接吃這個服務的資料` → "哪些服務會用到 ts-station-service？" → dependents-of 1.000
- `Whose code breaks immediately if I rename an endpoint on ts-price-service, meaning only its direct upstream clients?` → "which services use ts-price-service?" → dependents-of 1.000
- `ts-order-service 要是整個倒了，連帶會被拖下水的服務有哪些，間接的也要算` → "如果 ts-order-service 掛了會影響誰？" → impact-of 1.000
- `Is there a chain of calls linking ts-food-service to ts-station-service, and if so what are the hops?` → "is there a path from ts-food-service to ts-station-service?" → path 1.000
- `全部服務要重新部署一輪，哪個先上哪個後上，給我一個排法` → "建議的部署順序是什麼？" → deploy-order 1.000
- `這個系統有沒有往叢集外的網域送請求，對外的位址有哪些` → "有沒有打到叢集外面的服務？" → externals 1.000
- `實際跑流量的時候，真的有看到哪些服務之間在互相呼叫` → "真的有流量的呼叫有哪些？宣告的不算" → observed-edges 1.000
- `圖上有畫出來、但測試流量一次都沒經過的線是哪幾條` → "哪些邊是程式碼有宣告但流量沒跑到的？" → uncovered 1.000
- `Where are the coverage gaps, i.e. dependencies that are declared but saw zero traffic?` → "which declared calls never got traffic?" → uncovered 1.000

### Rows where the pipeline and the planner differ

(none)

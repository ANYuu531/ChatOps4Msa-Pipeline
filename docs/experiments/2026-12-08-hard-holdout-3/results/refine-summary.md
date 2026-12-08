# Question refiner on the hold-out

- embedding model: `text-embedding-3-small`; chat model: `gpt-4.1-mini`
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 90 questions; router confident on 27; deferred 63 (refiner ran on 46, skipped 17: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 90 | 27 | 1 | 31 | 1 | 30.0% | 64.4% | 2 |
| project=bank-of-anthos | 45 | 13 | 0 | 16 | 0 | 28.9% | 64.4% | 0 |
| project=train-ticket | 45 | 14 | 1 | 15 | 1 | 31.1% | 64.4% | 2 |
| project=sock-shop | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=zh | 60 | 19 | 1 | 20 | 1 | 31.7% | 65.0% | 2 |
| lang=en | 30 | 8 | 0 | 11 | 0 | 26.7% | 63.3% | 0 |
| has_node=yes | 39 | 8 | 1 | 15 | 1 | 20.5% | 59.0% | 2 |
| has_node=no | 51 | 19 | 0 | 16 | 0 | 37.3% | 68.6% | 0 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 63 | 61 | 2 | 0 | 31 | 1 | 62 | 1 | 0 | 45 | 1 | 0 |
| project=bank-of-anthos | 32 | 31 | 1 | 0 | 16 | 0 | 32 | 0 | 0 | 23 | 0 | 0 |
| project=train-ticket | 31 | 30 | 1 | 0 | 15 | 1 | 30 | 1 | 0 | 22 | 1 | 0 |
| project=sock-shop | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=zh | 41 | 40 | 1 | 0 | 20 | 1 | 40 | 1 | 0 | 29 | 1 | 0 |
| lang=en | 22 | 21 | 1 | 0 | 11 | 0 | 22 | 0 | 0 | 16 | 0 | 0 |
| has_node=yes | 31 | 30 | 1 | 0 | 15 | 1 | 30 | 1 | 0 | 24 | 1 | 0 |
| has_node=no | 32 | 31 | 1 | 0 | 16 | 0 | 32 | 0 | 0 | 21 | 0 | 0 |

### Why rewordings were rejected (deferred rows)

- rewrite routes unsure: 5
- rewrite routes to another intent: 1
- rewrite drifts from the question: 2
- model: none of these: 7

### Accepted rewordings that were WRONG

- `ts-food-serivce 有哪些相依只是寫在設定檔 執行期沒流量` expected [uncovered] → "ts-food-serivce 只有文件說、沒有程式證據的邊有哪些？" → mentioned-only 0.69 (next dependents-of 0.58)

### Accepted rewordings (correct)

- `欸 我想先搞懂 ledgerwriter 寫帳之前還會打誰 幫我列它直接呼叫的服務就好` → "ledgerwriter 會呼叫誰？" → dependencies-of 1.000
- `要改 balancereader 的介面 想知道有哪些服務直接打它 它自己往外呼叫的那些不算` → "哪些服務會用到 balancereader？" → dependents-of 1.000
- `btw who's actually hitting userservice these days, i mean the callers, need it for the oncall doc` → "who calls userservice?" → dependents-of 1.000
- `say ledgerwriter starts timing out tonight, which services end up broken because of it, the second and third hop ones too` → "if ledgerwriter is unavailable, what stops working including the second and third hop services?" → impact-of 0.780
- `冷啟動 frontend 前要先把哪些東西拉起來 一路追到底 不是只有它直接相依的那層` → "frontend 啟動前需要哪些東西在跑？" → startup-needs 1.000
- `debug 一個 500 想看 userservice 到 contacts 有沒有通 中間走哪條` → "userservice 到 contacts 的路徑是什麼？" → path 1.000
- `哪些相依寫在程式碼或設定檔裡 但壓測跑完從沒看到流量 真的有跑過的那些不要列` → "哪些邊是程式碼有宣告但流量沒跑到的？" → uncovered 1.000
- `coverage check for our load run, which declared deps got zero actual traffic` → "which declared calls have no traffic?" → uncovered 0.921
- `只要服務網格真的看到有封包的那些呼叫 寫在設定檔裡但沒流量的別給我` → "真的有流量的呼叫有哪些？宣告的不算" → observed-edges 1.000
- `show me the runtime edges the mesh actually recorded during the run, with counts if you have them` → "what did the mesh really see during the run, declared edges aside?" → observed-edges 1.000
- `in what order should i bring the services up, just the sequence, leave out the per service dependency breakdown` → "what order should we deploy in?" → deploy-order 1.000
- `要寫 helm 的 hook 順序 user service 跟 fronted 哪個先上 整套順序排一下` → "建議的部署順序是什麼？" → deploy-order 1.000
- `檢查一下部署檔裡有寫 但叢集沒跑起來的服務有沒有` → "哪些服務在叢集裡沒有對應的 Deployment？" → undeployed 1.000
- `這套系統會往叢集外面打哪些主機 內部服務之間的呼叫不算` → "這套系統會往叢集外面的服務打哪些主機？" → externals 0.671
- `cleaning up the architecture doc, which of the dependencies it describes could you find no trace of in the actual code or config` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `readme 說 transactionhistroy 會打某個東西 但 config 沒看到 這種只在文件出現的有幾條` → "哪些邊只被文件提到？" → mentioned-only 1.000
- `what does ts-preserve-service call directly, no need for the stuff further down the chain` → "what does ts-preserve-service call?" → dependencies-of 1.000
- `ts-travel-service 的 deps 列一下 只要它往外 call 的 誰打它的那個方向不用` → "ts-travel-service 會呼叫誰？" → dependencies-of 1.000
- `who are the upstream callers of ts-basic-service, need to notify them before the schema change` → "who calls ts-basic-service?" → dependents-of 1.000
- `如果 ts-auth-service 整個掛了 連鎖會影響到哪些服務 間接的也要` → "如果 ts-auth-service 掛了會影響誰？" → impact-of 1.000
- `單獨把 ts-travel plan service 拉起來 前面要先就緒的有哪些` → "ts-travel plan service 要能運作，前面得先起哪些服務？" → startup-needs 0.803
- `ts-ui-dashboard 到 ts-order-service 怎麼走 中間經過幾個服務` → "ts-ui-dashboard 到 ts-order-service 的路徑是什麼？" → path 1.000
- `is there a route from ts-gateway-service to ts-consgin-service, show the hops` → "is there a path from ts-gateway-service to ts-consgin-service?" → path 0.641
- `runtime coverage for the run, which declared edges never saw a single request` → "which edges were never observed at runtime?" → uncovered 1.000
- `只要服務網格真的看到流量的呼叫 設定檔裡寫的但沒走過的不要` → "真的有流量的呼叫有哪些？宣告的不算" → observed-edges 1.000
- `這幾十個服務要怎麼排部屬順序 給我一個建議的先後` → "建議的部署順序是什麼？" → deploy-order 1.000
- `設定檔有提到但叢集裡沒在跑的服務列一下 已經跑起來的不用` → "有引用但沒在跑的服務有哪些？" → undeployed 1.000
- `懷疑有幾個服務漏部屬 幫我比對設定檔跟叢集實際跑的` → "叢集裡缺了哪些服務？" → undeployed 1.000
- `文件提到但程式碼跟設定都找不到的相依有幾條` → "哪些邊只被文件提到？" → mentioned-only 1.000
- `which dependencies exist only in the docs, other than the ones we can confirm from code or config` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000

### Rows where the pipeline and the planner differ

- `cleaning up the architecture doc, which of the dependencies it describes could you find no trace of in the actual code or config` expected [mentioned-only]: planner wrong [uncovered], pipeline correct (accepted-correct)

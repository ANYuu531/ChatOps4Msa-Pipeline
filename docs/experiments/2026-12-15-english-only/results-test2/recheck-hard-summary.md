# Question refiner on the hold-out

- embedding model: `text-embedding-3-small`; chat model: `gpt-4.1-mini`
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 90 questions; router confident on 35; deferred 55 (refiner ran on 45, skipped 10: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 90 | 35 | 0 | 29 | 0 | 38.9% | 71.1% | 0 |
| project=bank-of-anthos | 45 | 19 | 0 | 12 | 0 | 42.2% | 68.9% | 0 |
| project=train-ticket | 45 | 16 | 0 | 17 | 0 | 35.6% | 73.3% | 0 |
| project=sock-shop | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=zh | 60 | 21 | 0 | 23 | 0 | 35.0% | 73.3% | 0 |
| lang=en | 30 | 14 | 0 | 6 | 0 | 46.7% | 66.7% | 0 |
| has_node=yes | 31 | 8 | 0 | 14 | 0 | 25.8% | 71.0% | 0 |
| has_node=no | 59 | 27 | 0 | 15 | 0 | 45.8% | 71.2% | 0 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 55 | 53 | 1 | 1 | 29 | 0 | 54 | 0 | 1 | 45 | 0 | 0 |
| project=bank-of-anthos | 26 | 24 | 1 | 1 | 12 | 0 | 25 | 0 | 1 | 20 | 0 | 0 |
| project=train-ticket | 29 | 29 | 0 | 0 | 17 | 0 | 29 | 0 | 0 | 25 | 0 | 0 |
| project=sock-shop | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=zh | 39 | 38 | 1 | 0 | 23 | 0 | 39 | 0 | 0 | 33 | 0 | 0 |
| lang=en | 16 | 15 | 0 | 1 | 6 | 0 | 15 | 0 | 1 | 12 | 0 | 0 |
| has_node=yes | 23 | 23 | 0 | 0 | 14 | 0 | 23 | 0 | 0 | 21 | 0 | 0 |
| has_node=no | 32 | 30 | 1 | 1 | 15 | 0 | 31 | 0 | 1 | 24 | 0 | 0 |

### Why rewordings were rejected (deferred rows)

- rewrite routes unsure: 9
- model: none of these: 7

### Accepted rewordings that were WRONG

(none)

### Accepted rewordings (correct)

- `欸 frontend 到底會去打哪幾個服務啊 幫我列一下` → "frontend 依賴哪些服務？" → dependencies-of 1.000
- `我等等要改 transactionhistory 的設定，先確認一下它下游直接依賴哪些東西` → "transactionhistory 依賴哪些服務？" → dependencies-of 1.000
- `who hits the contacts svc, upstream callers only pls` → "what is upstream of contacts svc?" → dependents-of 0.812
- `宣告了但跑流量時根本沒被打到的依賴 是哪幾條` → "有宣告但沒有流量經過的呼叫有哪些？" → uncovered 1.000
- `whats the coverage looking like, any declared deps that never saw traffic` → "which declared calls never got traffic?" → uncovered 1.000
- `實際上 mesh 有看到哪些呼叫 不要宣告的 要真的有流量的` → "真的有流量的呼叫有哪些？宣告的不算" → observed-edges 1.000
- `要重建一套 staging，照理說該先起哪個再起哪個` → "建議的部署順序是什麼？" → deploy-order 1.000
- `有沒有程式碼裡有寫到但叢集裡根本沒跑起來的服務` → "哪些服務沒部署？" → undeployed 1.000
- `code 裡提到但沒 deploy 的 service 有嗎` → "哪些服務在叢集裡沒有對應的 Deployment？" → undeployed 1.000
- `服務之間有靠事件在傳的嗎 不是直接呼叫那種` → "服務之間有用佇列傳訊息嗎？" → async 1.000
- `which deps only show up in the readme/docs with nothing in code or config backing them` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `只在 doc 裡提過、code 跟 config 都沒有的那種依賴 有幾條` → "只有文件說、沒有程式證據的邊有哪些？" → mentioned-only 1.000
- `ts-order-sevice 直接依賴哪幾個服務 它會打誰` → "ts-order-sevice 依賴哪些服務？" → dependencies-of 0.802
- `list the direct dependancies of ts-preserve-service` → "what does ts-preserve-service depend on?" → dependencies-of 1.000
- `等等要幫 ts-travel-service 加 timeout，先確認它下游直接會叫哪幾個服務，不用算間接的` → "ts-travel-service 會呼叫哪些服務？" → dependencies-of 0.808
- `有哪些 service 直接 depend on ts-auth-service 的 列一下` → "哪些服務會用到 ts-auth-service？" → dependents-of 1.000
- `ts-basic-service 要是倒了 會牽連到哪些 連鎖的全部都要` → "如果 ts-basic-service 掛了會影響誰？" → impact-of 1.000
- `下週要把 ts-seat-service 換版本，怕影響面太大，幫我看一下連帶會波及到哪些服務` → "改了 ts-seat-service 會波及哪些服務？" → impact-of 1.000
- `ts-food-delivery-sevice 起來之前要先 ready 的 service 有哪些` → "ts-food-delivery-sevice 啟動前需要哪些東西在跑？" → startup-needs 0.742
- `ts-admin-order-service 到 ts-order-other-sevice 這條有通嗎 經過誰` → "ts-admin-order-service 到 ts-order-other-sevice 的路徑是什麼？" → path 0.686
- `有宣告但實際跑起來沒半次流量的依賴 有哪些` → "有宣告但沒有流量經過的呼叫有哪些？" → uncovered 1.000
- `實際流量裡誰真的打過誰 宣告的不算` → "實際跑起來看到誰打了誰？只要真的發生過的" → observed-edges 1.000
- `這麼多服務要怎麼排部屬順序啊` → "照這張圖要怎麼排上線順序？" → deploy-order 1.000
- `whats the recomended order to bring the whole lot up, what goes first` → "what should be brought up first?" → deploy-order 1.000
- `明天早上要從零把 train-ticket 拉起來，建議先起哪些再起哪些` → "明天早上要從零把 train-ticket 拉起來，啟動順序怎麼排？" → deploy-order 0.578
- `設定檔有引用到 可是叢集裡找不到對應 pod 的服務有哪些` → "有引用但沒在跑的服務有哪些？" → undeployed 1.000
- `防火牆要開白名單，想知道有哪些叢集外的主機會被打到` → "有哪些外部主機會被打到？" → externals 0.696
- `which dependencies are documentation only, no evidence in code or config` → "what is documented but not evidenced in code?" → mentioned-only 1.000
- `有沒有那種只在 README 寫 但 code 裡找不到的 dependency` → "哪些邊只被文件提到？" → mentioned-only 1.000

### Rows where the pipeline and the planner differ

- `實際上 mesh 有看到哪些呼叫 不要宣告的 要真的有流量的` expected [observed-edges]: planner wrong [uncovered], pipeline correct (accepted-correct)

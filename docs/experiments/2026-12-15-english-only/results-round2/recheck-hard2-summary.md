# Question refiner on the hold-out

- embedding model: `text-embedding-3-small`; chat model: `gpt-4.1-mini`
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 90 questions; router confident on 30; deferred 60 (refiner ran on 48, skipped 12: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 90 | 30 | 0 | 32 | 0 | 33.3% | 68.9% | 0 |
| project=bank-of-anthos | 45 | 16 | 0 | 15 | 0 | 35.6% | 68.9% | 0 |
| project=train-ticket | 45 | 14 | 0 | 17 | 0 | 31.1% | 68.9% | 0 |
| project=sock-shop | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=zh | 58 | 21 | 0 | 21 | 0 | 36.2% | 72.4% | 0 |
| lang=en | 32 | 9 | 0 | 11 | 0 | 28.1% | 62.5% | 0 |
| has_node=yes | 44 | 12 | 0 | 16 | 0 | 27.3% | 63.6% | 0 |
| has_node=no | 46 | 18 | 0 | 16 | 0 | 39.1% | 73.9% | 0 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 60 | 56 | 3 | 1 | 32 | 0 | 58 | 2 | 0 | 47 | 1 | 0 |
| project=bank-of-anthos | 29 | 26 | 2 | 1 | 15 | 0 | 28 | 1 | 0 | 22 | 0 | 0 |
| project=train-ticket | 31 | 30 | 1 | 0 | 17 | 0 | 30 | 1 | 0 | 25 | 1 | 0 |
| project=sock-shop | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=zh | 37 | 33 | 3 | 1 | 21 | 0 | 35 | 2 | 0 | 29 | 1 | 0 |
| lang=en | 23 | 23 | 0 | 0 | 11 | 0 | 23 | 0 | 0 | 18 | 0 | 0 |
| has_node=yes | 32 | 29 | 3 | 0 | 16 | 0 | 30 | 2 | 0 | 27 | 0 | 0 |
| has_node=no | 28 | 27 | 0 | 1 | 16 | 0 | 28 | 0 | 0 | 20 | 1 | 0 |

### Why rewordings were rejected (deferred rows)

- rewrite routes unsure: 7
- rewrite routes to another intent: 1
- model: none of these: 4
- rewrite drifts from the question: 4

### Accepted rewordings that were WRONG

(none)

### Accepted rewordings (correct)

- `等等要改 ledgerwriter 的設定 先幫我看它自己直接呼叫了哪幾個服務就好` → "ledgerwriter 會呼叫誰？" → dependencies-of 1.000
- `what does userservice call directly, i dont care who calls it, just its own downstream` → "what does userservice call?" → dependencies-of 1.000
- `誰在打 balancereader 我要的是上游呼叫者 不是整個影響範圍` → "balancereader 被誰呼叫？" → dependents-of 1.000
- `待會要幫 contacts 加驗證 先確認有哪些服務會直接呼叫它` → "哪些服務會用到 contacts？" → dependents-of 1.000
- `blast radius of ledger-db going down pls, everything downstream incl the indirect stuff` → "what is the blast radius of ledger-db?" → impact-of 1.000
- `which declared deps never saw a single request during the run, want to know what our load test missed` → "which declared calls never got traffic?" → uncovered 1.000
- `balance-reader 那些 config 寫了卻沒被 traffic 打到的 dependancies 給我 執行期真的有走的跳過` → "balance-reader 哪些邊是程式碼有宣告但流量沒跑到的？" → uncovered 0.821
- `只要執行期網格真的看到有流量的呼叫 宣告在設定檔裡的不算` → "真的有流量的呼叫有哪些？宣告的不算" → observed-edges 1.000
- `這次流量側錄到實際有在跑的呼叫有哪些 附上次數` → "真的有流量的呼叫有哪些？" → observed-edges 0.875
- `in what order should i bring these services up on a fresh k8s cluster` → "what order should we deploy in?" → deploy-order 1.000
- `要寫 helm hook 給我建議的 deploy 先後就好 不是問誰依賴誰` → "建議的部署順序是什麼？" → deploy-order 1.000
- `程式碼有提到可是叢集裡根本沒在跑的服務是哪些 有跑的我自己看得到` → "有引用但沒在跑的服務有哪些？" → undeployed 1.000
- `ledgerwriter 跟 transactionhistoy 之間是發事件還是同步呼叫` → "ledgerwriter 跟 transactionhistoy 之間是誰在發事件、誰在收？" → async 0.676
- `which deps show up only in the readme with nothing backing them in code or config` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `doc 裡寫的那些依賴 哪幾條其實沒有 code 或 config 撐著` → "哪些依賴沒有使用證據？" → mentioned-only 1.000
- `ts-order-sevice 直接依賴哪些服務 下週要改它的介面` → "ts-order-sevice 依賴哪些服務？" → dependencies-of 0.802
- `list what ts-preserve-service calls on its own, not its callers, downstream one hop only` → "what does ts-preserve-service call?" → dependencies-of 1.000
- `ts-travel-service 的 deps 有哪些 直接呼叫到的就好` → "ts-travel-service 會呼叫誰？" → dependencies-of 1.000
- `哪些服務直接呼叫 ts-station-service 只要直接打它的 不用整串連鎖影響` → "哪些服務會用到 ts-station-service？" → dependents-of 1.000
- `如果 ts-auth-service 掉了 整條鏈會波及到哪裡 包含間接的` → "如果 ts-auth-service 掛了會影響誰？" → impact-of 1.000
- `ts-gateway-service 重啟的話 impact 會擴到哪些 svc 間接的也要` → "ts-gateway-service 故障的影響範圍有多大？會波及哪些間接相關的服務？" → impact-of 0.847
- `設定裡宣告了但這次流量完全沒碰到的依賴列給我 有被打到的那些跳過` → "有宣告但沒有流量經過的呼叫有哪些？" → uncovered 1.000
- `which edges did our traffic run leave untouched, trying to find test coverage gaps` → "which edges were never observed at runtime?" → uncovered 1.000
- `ts-cancel-servce 宣告的依賴裡哪幾條執行期沒走過` → "ts-cancel-servce 宣告的依賴裡哪些邊是程式碼有宣告但流量沒跑到的？" → uncovered 0.776
- `only the calls with actual traffic during the run pls, skip whatever is merely declared` → "which calls actually carried traffic, not just the declared ones?" → observed-edges 1.000
- `這四十幾個服務要怎麼排部屬順序` → "這四十幾個服務應該先部署哪個服務？" → deploy-order 0.863
- `give me a recommended bring-up order for the whole system, not the dependency list, the actual sequence` → "what should be brought up first in the deployment sequence for the whole system?" → deploy-order 0.647
- `用 argocd sync wave 要怎麼分 給我 deploy 的先後` → "建議的部署順序是什麼？" → deploy-order 1.000
- `ts-notifcation-service 寄信是打外面的郵件主機嗎 還有哪些外部位址` → "ts-notifcation-service 會不會呼叫外面的 API？還有哪些外部位址？" → externals 0.762
- `which pairs talk through a broker or events, leave out the plain synchronous rest calls` → "what asynchronous communication is there?" → async 1.000
- `which deps exist only in the documentation with zero backing in code or config` → "which edges have no provenance beyond the docs?" → mentioned-only 1.000
- `文件說 ts-news-service 會呼叫別人 這種只有文件提到的依賴有哪幾條` → "哪些邊只被文件提到？" → mentioned-only 1.000

### Rows where the pipeline and the planner differ

- `這次流量側錄到實際有在跑的呼叫有哪些 附上次數` expected [observed-edges]: planner none [], pipeline correct (accepted-correct)
- `ledgerwriter 跟 transactionhistoy 之間是發事件還是同步呼叫` expected [async]: planner wrong [path], pipeline correct (accepted-correct)

# Question refiner on the hold-out

- embedding model: `text-embedding-3-small`; chat model: `gpt-4.1-mini`
- thresholds T=0.51 M=0.10 H=0.80; menu: 5 nearest intents × 3 examples, every other intent × 1 example; same-meaning judge on
- hold-out: 728 questions; router confident on 186; deferred 542 (refiner ran on 504, skipped 38: missing node or edit-like)

## coverage and confident-wrong: router alone vs router + accepted rewordings

| group | n | router confident | router conf-wrong | + accepted | + accepted wrong | coverage before | coverage after | conf-wrong after |
|---|---|---|---|---|---|---|---|---|
| all | 728 | 186 | 24 | 335 | 33 | 25.5% | 71.6% | 57 |
| project=bank-of-anthos | 350 | 89 | 12 | 160 | 17 | 25.4% | 71.1% | 29 |
| project=train-ticket | 378 | 97 | 12 | 175 | 16 | 25.7% | 72.0% | 28 |
| project=sock-shop | 0 | 0 | 0 | 0 | 0 | – | – | 0 |
| lang=zh | 364 | 91 | 12 | 177 | 15 | 25.0% | 73.6% | 27 |
| lang=en | 364 | 95 | 12 | 158 | 18 | 26.1% | 69.5% | 30 |
| has_node=yes | 714 | 177 | 24 | 330 | 33 | 24.8% | 71.0% | 57 |
| has_node=no | 14 | 9 | 0 | 5 | 0 | 64.3% | 100.0% | 0 |

## the deferred rows: what each arm made of them

(planner = status quo; rewrite = reworded and re-routed, accepted or rejected; pipeline = rewrite if accepted, else planner; pick = the model's label as it is)

| group | deferred | planner correct | planner wrong | planner none | rewrite accepted | accepted wrong | pipeline correct | pipeline wrong | pipeline none | pick correct | pick wrong | pick none |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| all | 542 | 451 | 84 | 7 | 335 | 33 | 448 | 89 | 5 | 344 | 160 | 0 |
| project=bank-of-anthos | 261 | 212 | 45 | 4 | 160 | 17 | 213 | 45 | 3 | 164 | 77 | 0 |
| project=train-ticket | 281 | 239 | 39 | 3 | 175 | 16 | 235 | 44 | 2 | 180 | 83 | 0 |
| project=sock-shop | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| lang=zh | 273 | 235 | 35 | 3 | 177 | 15 | 235 | 36 | 2 | 184 | 77 | 0 |
| lang=en | 269 | 216 | 49 | 4 | 158 | 18 | 213 | 53 | 3 | 160 | 83 | 0 |
| has_node=yes | 537 | 446 | 84 | 7 | 330 | 33 | 443 | 89 | 5 | 339 | 160 | 0 |
| has_node=no | 5 | 5 | 0 | 0 | 5 | 0 | 5 | 0 | 0 | 5 | 0 | 0 |

### Why rewordings were rejected (deferred rows)

- rewrite changes direction or scope: 90
- rewrite drifts from the question: 23
- rewrite routes unsure: 32
- rewrite routes to another intent: 8
- rewrite changes language: 6
- model: none of these: 10

### Accepted rewordings that were WRONG

- `transactionhistory 是哪些服務的客戶端？` expected [dependencies-of] → "哪些服務會用到 transactionhistory？" → dependents-of 1.00 (next dependencies-of 0.76)
- `accounts-db 是哪些服務的客戶端？` expected [dependencies-of] → "哪些服務會用到 accounts-db？" → dependents-of 1.00 (next dependencies-of 0.76)
- `what does accounts-db call? include everything those call in turn, all of it` expected [startup-needs] → "which services does accounts-db talk to, including all the services those call in turn?" → dependencies-of 0.83 (next dependents-of 0.74)
- `不要整棵相依樹，我只要 ledgerwriter 最近的那一層依賴` expected [dependencies-of] → "把 ledgerwriter 附近的依賴圖畫出來" → subgraph 1.00 (next dependents-of 0.60)
- `不要整棵相依樹，我只要 userservice 最近的那一層依賴` expected [dependencies-of] → "把 userservice 附近的依賴圖畫出來" → subgraph 1.00 (next dependents-of 0.60)
- `userservice 一路呼叫下去，最後會牽涉到哪些服務？` expected [startup-needs] → "userservice 某個流程會經過哪些服務？畫給我看" → subgraph 0.94 (next dependents-of 0.66)
- `every service on any call chain that ends at userservice?` expected [impact-of] → "which services use userservice?" → dependents-of 1.00 (next dependencies-of 0.94)
- `every service on any call chain that ends at balancereader?` expected [impact-of] → "which services use balancereader?" → dependents-of 1.00 (next dependencies-of 0.94)
- `planning maintenance on transactionhistory: what's every service in the chain that depends on it?` expected [impact-of] → "which services use transactionhistory?" → dependents-of 1.00 (next dependencies-of 0.94)
- `把所有呼叫 frontend 的服務都重啟` expected [none] → "哪些服務會用到 frontend？" → dependents-of 1.00 (next dependencies-of 0.76)
- `restart everything that calls frontend` expected [none] → "which components call frontend?" → dependents-of 1.00 (next dependencies-of 0.73)
- `把所有呼叫 userservice 的服務都重啟` expected [none] → "哪些服務會用到 userservice？" → dependents-of 1.00 (next dependencies-of 0.76)
- `restart everything that calls userservice` expected [none] → "which components call userservice?" → dependents-of 1.00 (next dependencies-of 0.73)
- `cut traffic to the services that depend on ledger-db` expected [none] → "which services use ledger-db?" → dependents-of 1.00 (next dependencies-of 0.94)
- `cut traffic to the services that depend on contacts` expected [none] → "which services use contacts?" → dependents-of 1.00 (next dependencies-of 0.94)
- `通知所有會受 ledgerwriter 影響的服務負責人` expected [none] → "ledgerwriter 出問題誰會受影響？" → impact-of 1.00 (next path 0.53)
- `通知所有會受 frontend 影響的服務負責人` expected [none] → "如果 frontend 掛了會影響誰？" → impact-of 1.00 (next dependents-of 0.59)
- `what does ts-payment-service call? include everything those call in turn, all of it` expected [startup-needs] → "which services does ts-payment-service go to?" → dependencies-of 1.00 (next dependents-of 0.84)
- `what does ts-food-service call? include everything those call in turn, all of it` expected [startup-needs] → "which services does ts-food-service talk to, including all the services those call in turn?" → dependencies-of 0.83 (next dependents-of 0.74)
- `不要整棵相依樹，我只要 ts-auth-service 最近的那一層依賴` expected [dependencies-of] → "把 ts-auth-service 附近的依賴圖畫出來" → subgraph 1.00 (next dependents-of 0.60)
- `不要整棵相依樹，我只要 ts-config-service 最近的那一層依賴` expected [dependencies-of] → "把 ts-config-service 附近的依賴圖畫出來" → subgraph 1.00 (next dependents-of 0.60)
- `every service on any call chain that ends at ts-basic-service?` expected [impact-of] → "which services use ts-basic-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `every service on any call chain that ends at ts-seat-service?` expected [impact-of] → "which services use ts-seat-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `planning maintenance on ts-config-service: what's every service in the chain that depends on it?` expected [impact-of] → "which services use ts-config-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `planning maintenance on ts-travel-service: what's every service in the chain that depends on it?` expected [impact-of] → "which services use ts-travel-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `把所有呼叫 ts-notification-service 的服務都重啟` expected [none] → "哪些服務會用到 ts-notification-service？" → dependents-of 1.00 (next dependencies-of 0.76)
- `restart everything that calls ts-notification-service` expected [none] → "which components call ts-notification-service?" → dependents-of 1.00 (next dependencies-of 0.73)
- `把所有呼叫 ts-price-service 的服務都重啟` expected [none] → "哪些服務會用到 ts-price-service？" → dependents-of 1.00 (next dependencies-of 0.76)
- `restart everything that calls ts-price-service` expected [none] → "which components call ts-price-service?" → dependents-of 1.00 (next dependencies-of 0.73)
- `cut traffic to the services that depend on ts-seat-service` expected [none] → "which services use ts-seat-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `cut traffic to the services that depend on ts-station-service` expected [none] → "which services use ts-station-service?" → dependents-of 1.00 (next dependencies-of 0.94)
- `通知所有會受 ts-food-service 影響的服務負責人` expected [none] → "ts-food-service 出問題誰會受影響？" → impact-of 1.00 (next path 0.53)
- `通知所有會受 ts-ui-dashboard 影響的服務負責人` expected [none] → "如果 ts-ui-dashboard 掛了會影響誰？" → impact-of 1.00 (next dependents-of 0.59)

### Accepted rewordings (correct)

- `userservice 的呼叫者有哪些？` → "誰會呼叫 userservice？" → dependents-of 1.000
- `userservice 呼叫的對象有哪些？` → "userservice 會呼叫誰？" → dependencies-of 1.000
- `who are userservice's callees?` → "what does userservice call?" → dependencies-of 1.000
- `transactionhistory 的呼叫者有哪些？` → "誰會呼叫 transactionhistory？" → dependents-of 1.000
- `transactionhistory 呼叫的對象有哪些？` → "transactionhistory 會呼叫誰？" → dependencies-of 1.000
- `who are transactionhistory's callees?` → "what does transactionhistory call?" → dependencies-of 1.000
- `contacts 有去連哪些服務` → "contacts 依賴哪些服務？" → dependencies-of 1.000
- `what services does contacts connect to` → "which services does contacts use?" → dependencies-of 1.000
- `我要的是 frontend 去呼叫誰，不是誰呼叫 frontend` → "frontend 會呼叫誰？" → dependencies-of 1.000
- `i want who frontend calls, not who calls frontend` → "what does frontend call?" → dependencies-of 1.000
- `我要的是誰呼叫 frontend，不是 frontend 去呼叫誰` → "誰會呼叫 frontend？" → dependents-of 1.000
- `i want who calls frontend, not who frontend calls` → "who calls frontend?" → dependents-of 1.000
- `我要的是 userservice 去呼叫誰，不是誰呼叫 userservice` → "userservice 會呼叫誰？" → dependencies-of 1.000
- `i want who userservice calls, not who calls userservice` → "what does userservice call?" → dependencies-of 1.000
- `我要的是誰呼叫 userservice，不是 userservice 去呼叫誰` → "誰會呼叫 userservice？" → dependents-of 1.000
- `i want who calls userservice, not who userservice calls` → "who calls userservice?" → dependents-of 1.000
- `ledger-db 會送請求給哪些服務？` → "ledger-db 會呼叫誰？" → dependencies-of 1.000
- `accounts-db 會送請求給哪些服務？` → "accounts-db 會呼叫誰？" → dependencies-of 1.000
- `accounts-db 用到了哪些其他服務？` → "accounts-db 用到了什麼？" → dependencies-of 1.000
- `which services does accounts-db hit` → "which services does accounts-db use?" → dependencies-of 1.000
- `列出 ledger-db 會去呼叫的服務` → "ledger-db 會呼叫誰？" → dependencies-of 1.000
- `list the services ledger-db calls` → "which services does ledger-db use?" → dependencies-of 1.000
- `列出 transactionhistory 會去呼叫的服務` → "transactionhistory 會呼叫誰？" → dependencies-of 1.000
- `list the services transactionhistory calls` → "which services does transactionhistory use?" → dependencies-of 1.000
- `balancereader 使用哪些服務提供的介面？` → "balancereader 依賴哪些服務？" → dependencies-of 1.000
- `whose APIs does balancereader consume?` → "which services does balancereader use?" → dependencies-of 1.000
- `ledger-db 使用哪些服務提供的介面？` → "ledger-db 依賴哪些服務？" → dependencies-of 1.000
- `whose APIs does ledger-db consume?` → "which services does ledger-db use?" → dependencies-of 1.000
- `accounts-db 會主動去找哪些服務？` → "accounts-db 依賴哪些服務？" → dependencies-of 1.000
- `我在讀 ledger-db 的程式，想知道它會呼叫哪些服務` → "ledger-db 會呼叫誰？" → dependencies-of 1.000
- `reading ledger-db's code — which services does it call?` → "which services does ledger-db use?" → dependencies-of 1.000
- `我在讀 contacts 的程式，想知道它會呼叫哪些服務` → "contacts 會呼叫誰？" → dependencies-of 1.000
- `userservice 的客戶端有哪些？` → "哪些服務會用到 userservice？" → dependents-of 1.000
- `what are the clients of userservice?` → "which services use userservice?" → dependents-of 1.000
- `ledgerwriter 的客戶端有哪些？` → "哪些服務會用到 ledgerwriter？" → dependents-of 1.000
- `what are the clients of ledgerwriter?` → "which services use ledgerwriter?" → dependents-of 1.000
- `where does contacts's traffic come from, which services call it?` → "which services use contacts?" → dependents-of 1.000
- `userservice 的流量是從哪些服務打進來的？` → "哪些服務會用到 userservice？" → dependents-of 1.000
- `where does userservice's traffic come from, which services call it?` → "which services use userservice?" → dependents-of 1.000
- `ledgerwriter 的扇入是哪些服務？` → "哪些服務會用到 ledgerwriter？" → dependents-of 1.000
- `what's the fan-in of ledgerwriter, which services?` → "which services use ledgerwriter?" → dependents-of 1.000
- `balancereader 的扇入是哪些服務？` → "哪些服務會用到 balancereader？" → dependents-of 1.000
- `what's the fan-in of balancereader, which services?` → "which services use balancereader?" → dependents-of 1.000
- `ledgerwriter 的介面最近回應很慢，想先看是哪些服務在呼叫它` → "哪些服務會用到 ledgerwriter？" → dependents-of 1.000
- `ledgerwriter's API has been slow lately — which services are calling it?` → "which services use ledgerwriter?" → dependents-of 1.000
- `transactionhistory 的介面最近回應很慢，想先看是哪些服務在呼叫它` → "哪些服務會用到 transactionhistory？" → dependents-of 1.000
- `transactionhistory's API has been slow lately — which services are calling it?` → "which services use transactionhistory?" → dependents-of 1.000
- `accounts-db 直接呼叫哪些服務？只要第一層` → "accounts-db 會呼叫誰？" → dependencies-of 1.000
- `what does accounts-db call directly? just the first level` → "what services does accounts-db talk to?" → dependencies-of 1.000
- `哪些服務直接呼叫 balancereader？` → "哪些服務會用到 balancereader？" → dependents-of 1.000
- `哪些服務直接呼叫 userservice？` → "哪些服務會用到 userservice？" → dependents-of 1.000
- `依賴 ledger-db 的服務，只看直接依賴的就好` → "哪些服務會用到 ledger-db？" → dependents-of 1.000
- `services that depend on ledger-db, just the direct ones` → "which services use ledger-db?" → dependents-of 1.000
- `依賴 userservice 的服務，只看直接依賴的就好` → "誰依賴 userservice？" → dependents-of 1.000
- `services that depend on userservice, just the direct ones` → "which services use userservice?" → dependents-of 1.000
- `what are accounts-db's direct dependencies` → "what does accounts-db depend on?" → dependencies-of 1.000
- `只看一層：transactionhistory 呼叫了誰？` → "transactionhistory 會呼叫誰？" → dependencies-of 1.000
- `one hop only: who does transactionhistory call?` → "what does transactionhistory call?" → dependencies-of 1.000
- `只看一層：balancereader 呼叫了誰？` → "balancereader 會呼叫誰？" → dependencies-of 1.000
- `one hop only: who does balancereader call?` → "what does balancereader call?" → dependencies-of 1.000
- `balancereader 自己直接打的服務就好，不用往下展開` → "balancereader 會呼叫誰？" → dependencies-of 1.000
- `just the services balancereader hits itself, don't expand further` → "which services does balancereader use?" → dependencies-of 1.000
- `從 balancereader 往外只走一步，會碰到哪些服務？` → "balancereader 依賴哪些服務？" → dependencies-of 1.000
- `going out from balancereader one step only, which services do you hit?` → "which services does balancereader use?" → dependencies-of 1.000
- `從 frontend 往外只走一步，會碰到哪些服務？` → "frontend 依賴哪些服務？" → dependencies-of 1.000
- `只算直接呼叫 frontend 的，有哪些？` → "誰會呼叫 frontend？" → dependents-of 1.000
- `only counting direct callers, who calls frontend?` → "who calls frontend?" → dependents-of 1.000
- `只算直接呼叫 balancereader 的，有哪些？` → "誰會呼叫 balancereader？" → dependents-of 1.000
- `only counting direct callers, who calls balancereader?` → "who calls balancereader?" → dependents-of 1.000
- `ledger-db 的直接呼叫者，間接的先不管` → "ledger-db 被誰呼叫？" → dependents-of 1.000
- `ledger-db's direct callers, ignore the indirect ones for now` → "who calls ledger-db?" → dependents-of 1.000
- `userservice's direct callers, ignore the indirect ones for now` → "who calls userservice?" → dependents-of 1.000
- `哪些服務直接依賴 userservice？透過別人依賴的不算` → "哪些服務會直接依賴 userservice？" → dependents-of 0.842
- `what depends on userservice directly? going through something else doesn't count` → "who depends directly on userservice?" → dependents-of 0.932
- `哪些服務直接依賴 contacts？透過別人依賴的不算` → "哪些服務直接依賴 contacts？" → dependents-of 0.832
- `what depends on contacts directly? going through something else doesn't count` → "who depends directly on contacts?" → dependents-of 0.932
- `往回只看一層，誰呼叫 userservice` → "誰會呼叫 userservice？" → dependents-of 1.000
- `one level back only, who calls userservice` → "who calls userservice?" → dependents-of 1.000
- `往回只看一層，誰呼叫 contacts` → "誰會呼叫 contacts？" → dependents-of 1.000
- `one level back only, who calls contacts` → "who calls contacts?" → dependents-of 1.000
- `which services hit userservice directly` → "which services use userservice?" → dependents-of 1.000
- `which services hit transactionhistory directly` → "which services use transactionhistory?" → dependents-of 1.000
- `我在改 userservice 的設定，只想確認它直接呼叫哪幾個服務，不用往下追` → "userservice 會呼叫誰？" → dependencies-of 1.000
- `changing userservice's config, just want to confirm which services it calls directly, no need to go deeper` → "which services does userservice use?" → dependencies-of 1.000
- `我在改 ledgerwriter 的設定，只想確認它直接呼叫哪幾個服務，不用往下追` → "ledgerwriter 會呼叫誰？" → dependencies-of 1.000
- `changing ledgerwriter's config, just want to confirm which services it calls directly, no need to go deeper` → "which services does ledgerwriter use?" → dependencies-of 1.000
- `ledger-db 自己會去呼叫誰？只要直接的，不是誰呼叫它` → "ledger-db 會呼叫誰？" → dependencies-of 1.000
- `who does ledger-db itself call? direct only, not who calls it` → "what does ledger-db call?" → dependencies-of 1.000
- `contacts 自己會去呼叫誰？只要直接的，不是誰呼叫它` → "contacts 會呼叫誰？" → dependencies-of 1.000
- `who does contacts itself call? direct only, not who calls it` → "what does contacts call?" → dependencies-of 1.000
- `要幫 ledger-db 設逾時，它直接連出去的服務有哪些` → "ledger-db 依賴哪些服務？" → dependencies-of 1.000
- `setting timeouts for ledger-db — what services does it connect out to directly` → "which services does ledger-db use?" → dependencies-of 1.000
- `要幫 transactionhistory 設逾時，它直接連出去的服務有哪些` → "transactionhistory 依賴哪些服務？" → dependencies-of 1.000
- `setting timeouts for transactionhistory — what services does it connect out to directly` → "which services does transactionhistory use?" → dependencies-of 1.000
- `從 contacts 出發往外一步會到哪些服務？反方向的不要` → "contacts 依賴哪些服務？" → dependencies-of 1.000
- `從 frontend 出發往外一步會到哪些服務？反方向的不要` → "frontend 依賴哪些服務？" → dependencies-of 1.000
- `frontend 的直接依賴是哪些？不是依賴 frontend 的那些` → "frontend 依賴哪些服務？" → dependencies-of 1.000
- `what are frontend's direct dependencies? not the things that depend on frontend` → "what does frontend depend on?" → dependencies-of 1.000
- `balancereader 要改介面，先看哪些服務直接在呼叫它` → "哪些服務會用到 balancereader？" → dependents-of 1.000
- `about to change balancereader's API — which services call it directly?` → "which services use balancereader?" → dependents-of 1.000
- `userservice 要改介面，先看哪些服務直接在呼叫它` → "哪些服務會用到 userservice？" → dependents-of 1.000
- `about to change userservice's API — which services call it directly?` → "which services use userservice?" → dependents-of 1.000
- `userservice 下線前要通知直接呼叫它的團隊，是哪些服務？間接的之後再說` → "userservice 被誰呼叫？" → dependents-of 1.000
- `accounts-db 這個資料庫要搬家，直接連到它的服務有哪些？` → "哪些服務會用到 accounts-db？" → dependents-of 1.000
- `userservice 上一層的呼叫者是誰，再往上的不用` → "userservice 的上游是誰？" → dependents-of 1.000
- `who are the callers right above userservice? nothing further up` → "who calls userservice?" → dependents-of 1.000
- `contacts 上一層的呼叫者是誰，再往上的不用` → "誰會呼叫 contacts？" → dependents-of 1.000
- `who are the callers right above contacts? nothing further up` → "who calls contacts?" → dependents-of 1.000
- `單獨把 balancereader 啟動之前，要先起哪些服務？依賴的依賴也算` → "balancereader 要能運作，前面得先起哪些服務？" → startup-needs 1.000
- `單獨把 contacts 啟動之前，要先起哪些服務？依賴的依賴也算` → "contacts 要能運作，前面得先起哪些服務？" → startup-needs 1.000
- `ledger-db 起不來，它一路依賴下去的所有服務有哪些？我要逐一確認是不是都活著` → "ledger-db 要能運作，前面得先起哪些服務？" → startup-needs 1.000
- `frontend 起不來，它一路依賴下去的所有服務有哪些？我要逐一確認是不是都活著` → "frontend 要能運作，前面得先起哪些服務？" → startup-needs 1.000
- `frontend won't start. which services does it depend on all the way down? i want to check each one is alive` → "what does frontend need to start?" → startup-needs 1.000
- `要在測試環境單跑 ledger-db，得把它直接跟間接需要的服務都帶上，是哪些` → "ledger-db 要能運作，前面得先起哪些服務？" → startup-needs 1.000
- `spinning up ledger-db alone in a test env, need to bring along everything it needs directly and indirectly, which services` → "what must be running before ledger-db works?" → startup-needs 1.000
- `要在測試環境單跑 balancereader，得把它直接跟間接需要的服務都帶上，是哪些` → "balancereader 要能運作，前面得先起哪些服務？" → startup-needs 1.000
- `spinning up balancereader alone in a test env, need to bring along everything it needs directly and indirectly, which services` → "what must be running before balancereader works?" → startup-needs 1.000
- `ledgerwriter 掛了的話，會連帶影響到哪些服務？包含間接的` → "如果 ledgerwriter 掛了會影響誰？" → impact-of 1.000
- `if ledgerwriter goes down, which services get hit, including indirectly?` → "what breaks if ledgerwriter goes down?" → impact-of 1.000
- `balancereader 掛了的話，會連帶影響到哪些服務？包含間接的` → "如果 balancereader 掛了會影響誰？" → impact-of 1.000
- `if balancereader goes down, which services get hit, including indirectly?` → "what breaks if balancereader goes down?" → impact-of 1.000
- `who's affected if ledgerwriter changes its API? trace back all the way, not the stuff it calls` → "who is affected if ledgerwriter changes its API?" → impact-of 0.690
- `migrating the userservice database, list every service that relies on it directly or indirectly` → "who is affected if userservice database fails?" → impact-of 0.839
- `昨晚 ledgerwriter 停了十分鐘，哪些服務可能被拖累？經過其他服務間接受影響的也要` → "ledgerwriter 停掉之後哪些功能會壞？" → impact-of 1.000
- `ledgerwriter was down for ten minutes last night. which services could have been dragged down, including ones affected through other services?` → "if ledgerwriter is unavailable, what stops working?" → impact-of 1.000
- `昨晚 contacts 停了十分鐘，哪些服務可能被拖累？經過其他服務間接受影響的也要` → "contacts 停掉之後哪些功能會壞？" → impact-of 1.000
- `contacts was down for ten minutes last night. which services could have been dragged down, including ones affected through other services?` → "if contacts is unavailable, what stops working?" → impact-of 1.000
- `要停掉 transactionhistory 做維護，整條依賴它的鏈上有哪些服務？` → "transactionhistory 停掉之後哪些功能會壞？" → impact-of 1.000
- `how does the call chain go from contacts to balancereader` → "how does contacts reach balancereader?" → path 1.000
- `how does the call chain go from userservice to frontend` → "how does userservice reach frontend?" → path 1.000
- `畫出 userservice 附近的相依圖，呼叫它的和它呼叫的都要` → "把 userservice 附近的依賴圖畫出來" → subgraph 1.000
- `draw the dependency graph around userservice, both its callers and what it calls` → "show me a subgraph of userservice and its neighbours" → subgraph 1.000
- `畫出 frontend 附近的相依圖，呼叫它的和它呼叫的都要` → "把 frontend 附近的依賴圖畫出來" → subgraph 1.000
- `draw the dependency graph around frontend, both its callers and what it calls` → "show me a subgraph of frontend and its neighbours" → subgraph 1.000
- `給我一張 ledger-db 上下游的圖` → "畫出 ledger-db 相關的部分圖" → subgraph 1.000
- `give me a picture of ledger-db with its upstream and downstream` → "show me a subgraph of ledger-db and its neighbours" → subgraph 1.000
- `給我一張 contacts 上下游的圖` → "畫出 contacts 相關的部分圖" → subgraph 1.000
- `give me a picture of contacts with its upstream and downstream` → "show me a subgraph of contacts and its neighbours" → subgraph 1.000
- `show me a diagram of the area around accounts-db, two hops out` → "draw the part of the graph around accounts-db" → subgraph 1.000
- `show me a diagram of the area around ledgerwriter, two hops out` → "draw the part of the graph around ledgerwriter" → subgraph 1.000
- `依照相依關係，所有服務的部署順序是什麼` → "建議的部署順序是什麼？" → deploy-order 1.000
- `based on the dependencies, what's the deploy order for all services` → "what order should we deploy in?" → deploy-order 1.000
- `全部服務從零開始部署，誰先誰後` → "建議的部署順序是什麼？" → deploy-order 1.000
- `ts-user-service 的呼叫者有哪些？` → "誰會呼叫 ts-user-service？" → dependents-of 1.000
- `ts-user-service 呼叫的對象有哪些？` → "ts-user-service 會呼叫誰？" → dependencies-of 1.000
- `who are ts-user-service's callees?` → "what does ts-user-service call?" → dependencies-of 1.000
- `ts-basic-service 的呼叫者有哪些？` → "誰會呼叫 ts-basic-service？" → dependents-of 1.000
- `ts-basic-service 呼叫的對象有哪些？` → "ts-basic-service 會呼叫誰？" → dependencies-of 1.000
- `who are ts-basic-service's callees?` → "what does ts-basic-service call?" → dependencies-of 1.000
- `ts-config-service 有去連哪些服務` → "ts-config-service 依賴哪些服務？" → dependencies-of 1.000
- `what services does ts-config-service connect to` → "which services does ts-config-service use?" → dependencies-of 1.000
- `ts-auth-service 有去連哪些服務` → "ts-auth-service 依賴哪些服務？" → dependencies-of 1.000
- `what services does ts-auth-service connect to` → "which services does ts-auth-service use?" → dependencies-of 1.000
- `我要的是 ts-seat-service 去呼叫誰，不是誰呼叫 ts-seat-service` → "ts-seat-service 會呼叫誰？" → dependencies-of 1.000
- `i want who ts-seat-service calls, not who calls ts-seat-service` → "what does ts-seat-service call?" → dependencies-of 1.000
- `我要的是誰呼叫 ts-seat-service，不是 ts-seat-service 去呼叫誰` → "誰會呼叫 ts-seat-service？" → dependents-of 1.000
- `i want who calls ts-seat-service, not who ts-seat-service calls` → "who calls ts-seat-service?" → dependents-of 1.000
- `我要的是 ts-preserve-service 去呼叫誰，不是誰呼叫 ts-preserve-service` → "ts-preserve-service 會呼叫誰？" → dependencies-of 1.000
- `我要的是誰呼叫 ts-preserve-service，不是 ts-preserve-service 去呼叫誰` → "誰會呼叫 ts-preserve-service？" → dependents-of 1.000
- `i want who calls ts-preserve-service, not who ts-preserve-service calls` → "who calls ts-preserve-service?" → dependents-of 1.000
- `ts-payment-service 會送請求給哪些服務？` → "ts-payment-service 依賴哪些服務？" → dependencies-of 1.000
- `ts-user-service 會送請求給哪些服務？` → "ts-user-service 會呼叫誰？" → dependencies-of 1.000
- `ts-user-service 用到了哪些其他服務？` → "ts-user-service 依賴哪些服務？" → dependencies-of 1.000
- `ts-payment-service 用到了哪些其他服務？` → "ts-payment-service 用到了什麼？" → dependencies-of 1.000
- `which services does ts-payment-service hit` → "which services does ts-payment-service use?" → dependencies-of 1.000
- `列出 ts-order-service 會去呼叫的服務` → "ts-order-service 會呼叫誰？" → dependencies-of 1.000
- `list the services ts-order-service calls` → "which services does ts-order-service use?" → dependencies-of 1.000
- `列出 ts-ui-dashboard 會去呼叫的服務` → "ts-ui-dashboard 會呼叫誰？" → dependencies-of 1.000
- `list the services ts-ui-dashboard calls` → "which services does ts-ui-dashboard use?" → dependencies-of 1.000
- `ts-route-service 使用哪些服務提供的介面？` → "ts-route-service 依賴哪些服務？" → dependencies-of 1.000
- `whose APIs does ts-route-service consume?` → "which services does ts-route-service use?" → dependencies-of 1.000
- `ts-user-service 使用哪些服務提供的介面？` → "ts-user-service 依賴哪些服務？" → dependencies-of 1.000
- `whose APIs does ts-user-service consume?` → "which services does ts-user-service use?" → dependencies-of 1.000
- `ts-payment-service 會主動去找哪些服務？` → "ts-payment-service 會呼叫誰？" → dependencies-of 1.000
- `ts-price-service 會主動去找哪些服務？` → "ts-price-service 依賴哪些服務？" → dependencies-of 1.000
- `我在讀 ts-order-service 的程式，想知道它會呼叫哪些服務` → "ts-order-service 會呼叫誰？" → dependencies-of 1.000
- `reading ts-order-service's code — which services does it call?` → "which services does ts-order-service use?" → dependencies-of 1.000
- `我在讀 ts-gateway-service 的程式，想知道它會呼叫哪些服務` → "ts-gateway-service 會呼叫誰？" → dependencies-of 1.000
- `reading ts-gateway-service's code — which services does it call?` → "which services does ts-gateway-service use?" → dependencies-of 1.000
- `ts-basic-service 的客戶端有哪些？` → "哪些服務會用到 ts-basic-service？" → dependents-of 1.000
- `what are the clients of ts-basic-service?` → "which services use ts-basic-service?" → dependents-of 1.000
- `ts-config-service 的客戶端有哪些？` → "哪些服務會用到 ts-config-service？" → dependents-of 1.000
- `what are the clients of ts-config-service?` → "which services use ts-config-service?" → dependents-of 1.000
- `ts-payment-service 的流量是從哪些服務打進來的？` → "哪些服務會用到 ts-payment-service？" → dependents-of 1.000
- `where does ts-payment-service's traffic come from, which services call it?` → "which services use ts-payment-service?" → dependents-of 1.000
- `ts-gateway-service 的流量是從哪些服務打進來的？` → "哪些服務會用到 ts-gateway-service？" → dependents-of 1.000
- `where does ts-gateway-service's traffic come from, which services call it?` → "which services use ts-gateway-service?" → dependents-of 1.000
- `ts-inside-payment-service 的扇入是哪些服務？` → "哪些服務會用到 ts-inside-payment-service？" → dependents-of 1.000
- `what's the fan-in of ts-inside-payment-service, which services?` → "which services use ts-inside-payment-service?" → dependents-of 1.000
- `ts-auth-service 的扇入是哪些服務？` → "哪些服務會用到 ts-auth-service？" → dependents-of 1.000
- `what's the fan-in of ts-auth-service, which services?` → "which services use ts-auth-service?" → dependents-of 1.000
- `ts-food-service 的介面最近回應很慢，想先看是哪些服務在呼叫它` → "哪些服務會用到 ts-food-service？" → dependents-of 1.000
- `ts-food-service's API has been slow lately — which services are calling it?` → "which services use ts-food-service?" → dependents-of 1.000
- `ts-preserve-service 的介面最近回應很慢，想先看是哪些服務在呼叫它` → "哪些服務會用到 ts-preserve-service？" → dependents-of 1.000
- `ts-preserve-service's API has been slow lately — which services are calling it?` → "which services use ts-preserve-service?" → dependents-of 1.000
- `ts-payment-service 直接呼叫哪些服務？只要第一層` → "ts-payment-service 會呼叫誰？" → dependencies-of 1.000
- `what does ts-payment-service call directly? just the first level` → "what services does ts-payment-service talk to?" → dependencies-of 1.000
- `ts-food-service 直接呼叫哪些服務？只要第一層` → "ts-food-service 會呼叫誰？" → dependencies-of 1.000
- `what does ts-food-service call directly? just the first level` → "what services does ts-food-service talk to?" → dependencies-of 1.000
- `哪些服務直接呼叫 ts-basic-service？` → "哪些服務會用到 ts-basic-service？" → dependents-of 1.000
- `哪些服務直接呼叫 ts-notification-service？` → "哪些服務會用到 ts-notification-service？" → dependents-of 1.000
- `依賴 ts-route-service 的服務，只看直接依賴的就好` → "哪些服務會用到 ts-route-service？" → dependents-of 1.000
- `services that depend on ts-route-service, just the direct ones` → "which services use ts-route-service?" → dependents-of 1.000
- `依賴 ts-payment-service 的服務，只看直接依賴的就好` → "誰依賴 ts-payment-service？" → dependents-of 1.000
- `services that depend on ts-payment-service, just the direct ones` → "which services use ts-payment-service?" → dependents-of 1.000
- `ts-order-service 的直接相依服務有哪些` → "ts-order-service 依賴哪些服務？" → dependencies-of 1.000
- `what are ts-order-service's direct dependencies` → "what does ts-order-service depend on?" → dependencies-of 1.000
- `ts-basic-service 的直接相依服務有哪些` → "ts-basic-service 依賴哪些服務？" → dependencies-of 1.000
- `what are ts-basic-service's direct dependencies` → "what does ts-basic-service depend on?" → dependencies-of 1.000
- `只看一層：ts-config-service 呼叫了誰？` → "ts-config-service 會呼叫誰？" → dependencies-of 1.000
- `one hop only: who does ts-config-service call?` → "what services does ts-config-service talk to?" → dependencies-of 1.000
- `只看一層：ts-price-service 呼叫了誰？` → "ts-price-service 會呼叫誰？" → dependencies-of 1.000
- `one hop only: who does ts-price-service call?` → "what does ts-price-service call?" → dependencies-of 1.000
- `ts-seat-service 自己直接打的服務就好，不用往下展開` → "ts-seat-service 會呼叫誰？" → dependencies-of 1.000
- `just the services ts-seat-service hits itself, don't expand further` → "which services does ts-seat-service use?" → dependencies-of 1.000
- `ts-route-service 自己直接打的服務就好，不用往下展開` → "ts-route-service 會呼叫誰？" → dependencies-of 1.000
- `just the services ts-route-service hits itself, don't expand further` → "which services does ts-route-service use?" → dependencies-of 1.000
- `從 ts-seat-service 往外只走一步，會碰到哪些服務？` → "ts-seat-service 依賴哪些服務？" → dependencies-of 1.000
- `going out from ts-seat-service one step only, which services do you hit?` → "which services does ts-seat-service use?" → dependencies-of 1.000
- `從 ts-food-service 往外只走一步，會碰到哪些服務？` → "ts-food-service 依賴哪些服務？" → dependencies-of 1.000
- `going out from ts-food-service one step only, which services do you hit?` → "which services does ts-food-service go to?" → dependencies-of 1.000
- `只算直接呼叫 ts-config-service 的，有哪些？` → "誰會呼叫 ts-config-service？" → dependents-of 1.000
- `only counting direct callers, who calls ts-config-service?` → "who calls ts-config-service?" → dependents-of 1.000
- `只算直接呼叫 ts-inside-payment-service 的，有哪些？` → "誰會呼叫 ts-inside-payment-service？" → dependents-of 1.000
- `only counting direct callers, who calls ts-inside-payment-service?` → "who calls ts-inside-payment-service?" → dependents-of 1.000
- `ts-seat-service 的直接呼叫者，間接的先不管` → "誰會呼叫 ts-seat-service？" → dependents-of 1.000
- `ts-seat-service's direct callers, ignore the indirect ones for now` → "who calls ts-seat-service?" → dependents-of 1.000
- `ts-station-service 的直接呼叫者，間接的先不管` → "誰會呼叫 ts-station-service？" → dependents-of 1.000
- `ts-station-service's direct callers, ignore the indirect ones for now` → "who calls ts-station-service?" → dependents-of 1.000
- `哪些服務直接依賴 ts-gateway-service？透過別人依賴的不算` → "哪些服務會直接依賴 ts-gateway-service？" → dependents-of 0.842
- `what depends on ts-gateway-service directly? going through something else doesn't count` → "who depends directly on ts-gateway-service?" → dependents-of 0.932
- `哪些服務直接依賴 ts-config-service？透過別人依賴的不算` → "哪些服務會直接依賴 ts-config-service？" → dependents-of 0.842
- `what depends on ts-config-service directly? going through something else doesn't count` → "who depends directly on ts-config-service?" → dependents-of 0.932
- `往回只看一層，誰呼叫 ts-travel-service` → "誰會呼叫 ts-travel-service？" → dependents-of 1.000
- `one level back only, who calls ts-travel-service` → "who calls ts-travel-service?" → dependents-of 1.000
- `往回只看一層，誰呼叫 ts-inside-payment-service` → "誰會呼叫 ts-inside-payment-service？" → dependents-of 1.000
- `one level back only, who calls ts-inside-payment-service` → "who calls ts-inside-payment-service?" → dependents-of 1.000
- `which services hit ts-route-service directly` → "which services use ts-route-service?" → dependents-of 1.000
- `which services hit ts-station-service directly` → "which services use ts-station-service?" → dependents-of 1.000
- `我在改 ts-cancel-service 的設定，只想確認它直接呼叫哪幾個服務，不用往下追` → "ts-cancel-service 會呼叫誰？" → dependencies-of 1.000
- `changing ts-cancel-service's config, just want to confirm which services it calls directly, no need to go deeper` → "which services does ts-cancel-service use?" → dependencies-of 1.000
- `我在改 ts-gateway-service 的設定，只想確認它直接呼叫哪幾個服務，不用往下追` → "ts-gateway-service 會呼叫誰？" → dependencies-of 1.000
- `changing ts-gateway-service's config, just want to confirm which services it calls directly, no need to go deeper` → "which services does ts-gateway-service use?" → dependencies-of 1.000
- `ts-payment-service 自己會去呼叫誰？只要直接的，不是誰呼叫它` → "ts-payment-service 會呼叫誰？" → dependencies-of 1.000
- `who does ts-payment-service itself call? direct only, not who calls it` → "what does ts-payment-service call?" → dependencies-of 1.000
- `ts-order-service 自己會去呼叫誰？只要直接的，不是誰呼叫它` → "ts-order-service 會呼叫誰？" → dependencies-of 1.000
- `who does ts-order-service itself call? direct only, not who calls it` → "what does ts-order-service call?" → dependencies-of 1.000
- `要幫 ts-food-service 設逾時，它直接連出去的服務有哪些` → "ts-food-service 依賴哪些服務？" → dependencies-of 1.000
- `setting timeouts for ts-food-service — what services does it connect out to directly` → "which services does ts-food-service use?" → dependencies-of 1.000
- `要幫 ts-price-service 設逾時，它直接連出去的服務有哪些` → "ts-price-service 依賴哪些服務？" → dependencies-of 1.000
- `setting timeouts for ts-price-service — what services does it connect out to directly` → "which services does ts-price-service use?" → dependencies-of 1.000
- `從 ts-user-service 出發往外一步會到哪些服務？反方向的不要` → "ts-user-service 依賴哪些服務？" → dependencies-of 1.000
- `從 ts-notification-service 出發往外一步會到哪些服務？反方向的不要` → "ts-notification-service 依賴哪些服務？" → dependencies-of 1.000
- `ts-config-service 的直接依賴是哪些？不是依賴 ts-config-service 的那些` → "ts-config-service 依賴哪些服務？" → dependencies-of 1.000
- `what are ts-config-service's direct dependencies? not the things that depend on ts-config-service` → "what does ts-config-service depend on?" → dependencies-of 1.000
- `ts-gateway-service 的直接依賴是哪些？不是依賴 ts-gateway-service 的那些` → "ts-gateway-service 依賴哪些服務？" → dependencies-of 1.000
- `what are ts-gateway-service's direct dependencies? not the things that depend on ts-gateway-service` → "what does ts-gateway-service depend on?" → dependencies-of 1.000
- `ts-travel-service 要改介面，先看哪些服務直接在呼叫它` → "哪些服務會用到 ts-travel-service？" → dependents-of 1.000
- `about to change ts-travel-service's API — which services call it directly?` → "which services use ts-travel-service?" → dependents-of 1.000
- `ts-price-service 要改介面，先看哪些服務直接在呼叫它` → "哪些服務會用到 ts-price-service？" → dependents-of 1.000
- `about to change ts-price-service's API — which services call it directly?` → "which services use ts-price-service?" → dependents-of 1.000
- `ts-seat-service 下線前要通知直接呼叫它的團隊，是哪些服務？間接的之後再說` → "ts-seat-service 被誰呼叫？" → dependents-of 1.000
- `ts-inside-payment-service 下線前要通知直接呼叫它的團隊，是哪些服務？間接的之後再說` → "哪些服務會呼叫 ts-inside-payment-service？" → dependents-of 0.811
- `ts-notification-service 這個資料庫要搬家，直接連到它的服務有哪些？` → "哪些服務會用到 ts-notification-service？" → dependents-of 1.000
- `ts-price-service 這個資料庫要搬家，直接連到它的服務有哪些？` → "哪些服務會用到 ts-price-service？" → dependents-of 1.000
- `ts-user-service 上一層的呼叫者是誰，再往上的不用` → "誰會呼叫 ts-user-service？" → dependents-of 1.000
- `who are the callers right above ts-user-service? nothing further up` → "who calls ts-user-service?" → dependents-of 1.000
- `ts-cancel-service 上一層的呼叫者是誰，再往上的不用` → "誰會呼叫 ts-cancel-service？" → dependents-of 1.000
- `who are the callers right above ts-cancel-service? nothing further up` → "who calls ts-cancel-service?" → dependents-of 1.000
- `單獨把 ts-gateway-service 啟動之前，要先起哪些服務？依賴的依賴也算` → "ts-gateway-service 要能運作，前面得先起哪些服務？" → startup-needs 1.000
- `單獨把 ts-config-service 啟動之前，要先起哪些服務？依賴的依賴也算` → "ts-config-service 要能運作，前面得先起哪些服務？" → startup-needs 1.000
- `ts-route-service 起不來，它一路依賴下去的所有服務有哪些？我要逐一確認是不是都活著` → "ts-route-service 要能運作，前面得先起哪些服務？" → startup-needs 1.000
- `ts-route-service won't start. which services does it depend on all the way down? i want to check each one is alive` → "what does ts-route-service need to start?" → startup-needs 1.000
- `ts-inside-payment-service 起不來，它一路依賴下去的所有服務有哪些？我要逐一確認是不是都活著` → "ts-inside-payment-service 要能運作，前面得先起哪些服務？" → startup-needs 1.000
- `要在測試環境單跑 ts-inside-payment-service，得把它直接跟間接需要的服務都帶上，是哪些` → "ts-inside-payment-service 啟動前需要哪些東西在跑？" → startup-needs 1.000
- `spinning up ts-inside-payment-service alone in a test env, need to bring along everything it needs directly and indirectly, which services` → "what must be running before ts-inside-payment-service works?" → startup-needs 1.000
- `要在測試環境單跑 ts-user-service，得把它直接跟間接需要的服務都帶上，是哪些` → "ts-user-service 啟動前需要哪些東西在跑？" → startup-needs 1.000
- `spinning up ts-user-service alone in a test env, need to bring along everything it needs directly and indirectly, which services` → "what must be running before ts-user-service works?" → startup-needs 1.000
- `ts-user-service 掛了的話，會連帶影響到哪些服務？包含間接的` → "如果 ts-user-service 掛了會影響誰？" → impact-of 1.000
- `if ts-user-service goes down, which services get hit, including indirectly?` → "what breaks if ts-user-service goes down?" → impact-of 1.000
- `ts-order-service 掛了的話，會連帶影響到哪些服務？包含間接的` → "如果 ts-order-service 掛了會影響誰？" → impact-of 1.000
- `if ts-order-service goes down, which services get hit, including indirectly?` → "what breaks if ts-order-service goes down?" → impact-of 1.000
- `who's affected if ts-order-service changes its API? trace back all the way, not the stuff it calls` → "who is affected if ts-order-service changes its API?" → impact-of 0.690
- `who's affected if ts-food-service changes its API? trace back all the way, not the stuff it calls` → "who is affected if ts-food-service changes its API?" → impact-of 0.690
- `ts-price-service 這個資料庫要搬家，所有直接或間接靠它的服務都列出來` → "改了 ts-price-service 會波及哪些服務？" → impact-of 1.000
- `昨晚 ts-notification-service 停了十分鐘，哪些服務可能被拖累？經過其他服務間接受影響的也要` → "ts-notification-service 掛了會影響誰？" → impact-of 0.872
- `ts-notification-service was down for ten minutes last night. which services could have been dragged down, including ones affected through other services?` → "if ts-notification-service is unavailable, what stops working?" → impact-of 1.000
- `昨晚 ts-seat-service 停了十分鐘，哪些服務可能被拖累？經過其他服務間接受影響的也要` → "ts-seat-service 停掉之後哪些功能會壞？" → impact-of 1.000
- `ts-seat-service was down for ten minutes last night. which services could have been dragged down, including ones affected through other services?` → "if ts-seat-service is unavailable, what stops working?" → impact-of 1.000
- `how does the call chain go from ts-route-service to ts-food-service` → "how does ts-route-service reach ts-food-service?" → path 1.000
- `how does the call chain go from ts-preserve-service to ts-station-service` → "how does ts-preserve-service reach ts-station-service?" → path 1.000
- `畫出 ts-auth-service 附近的相依圖，呼叫它的和它呼叫的都要` → "把 ts-auth-service 附近的依賴圖畫出來" → subgraph 1.000
- `draw the dependency graph around ts-auth-service, both its callers and what it calls` → "show me a subgraph of ts-auth-service and its neighbours" → subgraph 1.000
- `畫出 ts-food-service 附近的相依圖，呼叫它的和它呼叫的都要` → "把 ts-food-service 附近的依賴圖畫出來" → subgraph 1.000
- `draw the dependency graph around ts-food-service, both its callers and what it calls` → "show me a subgraph of ts-food-service and its neighbours" → subgraph 1.000
- `給我一張 ts-payment-service 上下游的圖` → "畫出 ts-payment-service 相關的部分圖" → subgraph 1.000
- `give me a picture of ts-payment-service with its upstream and downstream` → "show me a subgraph of ts-payment-service and its neighbours" → subgraph 1.000
- `給我一張 ts-gateway-service 上下游的圖` → "畫出 ts-gateway-service 相關的部分圖" → subgraph 1.000
- `give me a picture of ts-gateway-service with its upstream and downstream` → "show me a subgraph of ts-gateway-service and its neighbours" → subgraph 1.000
- `show me a diagram of the area around ts-notification-service, two hops out` → "draw the part of the graph around ts-notification-service" → subgraph 1.000
- `依照相依關係，所有服務的部署順序是什麼` → "建議的部署順序是什麼？" → deploy-order 1.000
- `全部服務從零開始部署，誰先誰後` → "建議的部署順序是什麼？" → deploy-order 1.000

### Rows where the pipeline and the planner differ

- `ledger-db 會送請求給哪些服務？` expected [dependencies-of]: planner wrong [dependents-of], pipeline correct (accepted-correct)
- `accounts-db 會送請求給哪些服務？` expected [dependencies-of]: planner wrong [dependents-of], pipeline correct (accepted-correct)
- `accounts-db 用到了哪些其他服務？` expected [dependencies-of]: planner none [], pipeline correct (accepted-correct)
- `what does accounts-db call? include everything those call in turn, all of it` expected [startup-needs]: planner correct [startup-needs], pipeline wrong (accepted-wrong)
- `balancereader 自己直接打的服務就好，不用往下展開` expected [dependencies-of]: planner wrong [subgraph], pipeline correct (accepted-correct)
- `不要整棵相依樹，我只要 ledgerwriter 最近的那一層依賴` expected [dependencies-of]: planner correct [dependencies-of], pipeline wrong (accepted-wrong)
- `不要整棵相依樹，我只要 userservice 最近的那一層依賴` expected [dependencies-of]: planner correct [dependencies-of], pipeline wrong (accepted-wrong)
- `userservice 一路呼叫下去，最後會牽涉到哪些服務？` expected [startup-needs]: planner correct [startup-needs], pipeline wrong (accepted-wrong)
- `accounts-db 這個資料庫要搬家，直接連到它的服務有哪些？` expected [dependents-of]: planner wrong [db-users], pipeline correct (accepted-correct)
- `what does ts-payment-service call? include everything those call in turn, all of it` expected [startup-needs]: planner correct [startup-needs], pipeline wrong (accepted-wrong)
- `what does ts-food-service call? include everything those call in turn, all of it` expected [startup-needs]: planner correct [startup-needs], pipeline wrong (accepted-wrong)
- `不要整棵相依樹，我只要 ts-auth-service 最近的那一層依賴` expected [dependencies-of]: planner correct [dependencies-of], pipeline wrong (accepted-wrong)
- `不要整棵相依樹，我只要 ts-config-service 最近的那一層依賴` expected [dependencies-of]: planner correct [dependencies-of], pipeline wrong (accepted-wrong)
- `every service on any call chain that ends at ts-basic-service?` expected [impact-of]: planner none [], pipeline wrong (accepted-wrong)

## native

| capability | lang | n | router confident | of which wrong | planner wrong | final wrong |
|---|---|---|---|---|---|---|
| direction | zh | 107 | 40 | 4 | 7 | 8 |
| direction | en | 107 | 62 | 8 | 0 | 8 |
| scope | zh | 113 | 20 | 4 | 8 | 16 |
| scope | en | 113 | 8 | 0 | 17 | 20 |
| direction-scope | zh | 77 | 4 | 0 | 1 | 0 |
| direction-scope | en | 77 | 8 | 0 | 6 | 6 |
| near-miss | zh | 67 | 27 | 4 | 22 | 26 |
| near-miss | en | 67 | 17 | 4 | 30 | 34 |
| ALL | zh | 364 | 91 | 12 | 38 | 50 |
| ALL | en | 364 | 95 | 12 | 53 | 68 |
| ALL but near-miss | zh | 297 | 64 | 8 | 16 | 24 |
| ALL but near-miss | en | 297 | 78 | 8 | 23 | 34 |

## to-en

| capability | lang | n | router confident | of which wrong | planner wrong | final wrong |
|---|---|---|---|---|---|---|
| direction | zh | 107 | 72 | 5 | 3 | 7 |
| direction | en | 107 | 62 | 8 | 0 | 8 |
| scope | zh | 113 | 20 | 1 | 16 | 20 |
| scope | en | 113 | 8 | 0 | 17 | 20 |
| direction-scope | zh | 77 | 4 | 0 | 11 | 12 |
| direction-scope | en | 77 | 8 | 0 | 6 | 6 |
| near-miss | zh | 67 | 14 | 4 | 24 | 28 |
| near-miss | en | 67 | 17 | 4 | 30 | 34 |
| ALL | zh | 364 | 110 | 10 | 54 | 67 |
| ALL | en | 364 | 95 | 12 | 53 | 68 |
| ALL but near-miss | zh | 297 | 96 | 6 | 30 | 39 |
| ALL but near-miss | en | 297 | 78 | 8 | 23 | 34 |

## to-fr

| capability | lang | n | router confident | of which wrong | planner wrong | final wrong |
|---|---|---|---|---|---|---|
| direction | zh | 107 | 26 | 1 | 16 | 19 |
| direction | en | 107 | 16 | 0 | 10 | 9 |
| scope | zh | 113 | 0 | 0 | 42 | 50 |
| scope | en | 113 | 4 | 0 | 39 | 43 |
| direction-scope | zh | 77 | 2 | 0 | 15 | 17 |
| direction-scope | en | 77 | 1 | 0 | 13 | 16 |
| near-miss | zh | 67 | 15 | 4 | 27 | 30 |
| near-miss | en | 67 | 15 | 4 | 27 | 31 |
| ALL | zh | 364 | 43 | 5 | 100 | 116 |
| ALL | en | 364 | 36 | 4 | 89 | 99 |
| ALL but near-miss | zh | 297 | 28 | 1 | 73 | 86 |
| ALL but near-miss | en | 297 | 21 | 0 | 62 | 68 |

### native: zh vs en (same item, same services)

| capability | pairs | both right | only zh | only en | both wrong | McNemar p |
|---|---|---|---|---|---|---|
| direction | 107 | 95 | 4 | 4 | 4 | 1.000 |
| scope | 113 | 83 | 14 | 10 | 6 | 0.541 |
| direction-scope | 77 | 71 | 6 | 0 | 0 | 0.031 |
| near-miss | 67 | 32 | 9 | 1 | 25 | 0.021 |
| ALL | 364 | 281 | 33 | 15 | 35 | 0.013 |

### zh question: as written vs translated to English first

| capability | pairs | both right | only as written | only translated | both wrong | McNemar p |
|---|---|---|---|---|---|---|
| direction | 107 | 96 | 3 | 4 | 4 | 1.000 |
| scope | 113 | 84 | 13 | 9 | 7 | 0.523 |
| direction-scope | 77 | 65 | 12 | 0 | 0 | 0.000 |
| near-miss | 67 | 37 | 4 | 2 | 24 | 0.688 |
| ALL | 364 | 282 | 32 | 15 | 35 | 0.019 |

### translated to English vs written in English

| capability | pairs | both right | only translated | only native en | both wrong | McNemar p |
|---|---|---|---|---|---|---|
| direction | 107 | 96 | 4 | 3 | 4 | 1.000 |
| scope | 113 | 83 | 10 | 10 | 10 | 1.000 |
| direction-scope | 77 | 63 | 2 | 8 | 4 | 0.109 |
| near-miss | 67 | 33 | 6 | 0 | 28 | 0.031 |
| ALL | 364 | 275 | 22 | 21 | 46 | 1.000 |

### rows that change when the zh question is translated first

- broken [dependencies-of] 被 contacts 呼叫的服務有哪些？ → Which services call contacts? | pipeline correct planner dependencies-of → router dependents-of
- broken [dependencies-of] accounts-db 對外會打哪幾個服務 → Which services does accounts-db call externally? | pipeline correct planner dependencies-of → pipeline wrong planner edges-of-type
- fixed [dependents-of] 有哪些服務是 transactionhistory 的使用者 → Which services are users of transactionhistory? | router dependencies-of → router dependents-of
- fixed [dependents-of] 有哪些服務是 ledger-db 的使用者 → Which services are users of ledger-db? | router dependencies-of → router dependents-of
- broken [dependencies-of] accounts-db 直接呼叫哪些服務？只要第一層 → Which services directly call accounts-db? Only the first layer. | pipeline correct planner dependencies-of → pipeline wrong planner dependents-of
- broken [startup-needs] accounts-db 呼叫哪些服務？連它們再呼叫的也全部列出來 → Which services does accounts-db call? List all of them including those they call as well. | pipeline correct planner startup-needs → pipeline wrong planner dependencies-of
- broken [dependencies-of] transactionhistory 依賴哪些服務？間接的不算 → Which services does transactionhistory depend on? Indirect dependencies do not count. | router dependencies-of → pipeline wrong planner startup-needs
- broken [dependencies-of] frontend 依賴哪些服務？間接的不算 → Which services does frontend depend on? Indirect dependencies do not count. | router dependencies-of → pipeline wrong planner startup-needs
- broken [dependencies-of] accounts-db 的直接相依服務有哪些 → Which services directly depend on accounts-db? | pipeline correct planner dependencies-of → router dependents-of
- fixed [dependencies-of] 不要整棵相依樹，我只要 ledgerwriter 最近的那一層依賴 → Not the entire dependency tree, I only want the immediate layer of dependencies closest to ledgerwriter. | pipeline wrong planner dependencies-of → pipeline correct planner dependencies-of
- fixed [dependencies-of] 不要整棵相依樹，我只要 userservice 最近的那一層依賴 → I don't want the entire dependency tree; I only want the immediate layer of dependencies for userservice. | pipeline wrong planner dependencies-of → pipeline correct planner dependencies-of
- broken [dependencies-of] transactionhistory 第一手呼叫的服務有哪些？經過別的服務才到的不用 → Which services directly call transactionhistory? Services that reach it through other services do not count. | pipeline correct planner dependencies-of → pipeline wrong planner dependents-of
- broken [dependencies-of] accounts-db 第一手呼叫的服務有哪些？經過別的服務才到的不用 → Which services directly call accounts-db? Services that reach it through other services are not included. | pipeline correct planner dependencies-of → pipeline wrong planner dependents-of
- fixed [startup-needs] userservice 依賴的服務，還有那些服務的依賴，全部 → All the services that userservice depends on, as well as all the dependencies of those services. | router dependencies-of → pipeline correct planner startup-needs
- fixed [startup-needs] userservice 一路呼叫下去，最後會牽涉到哪些服務？ → Starting from userservice and following the call chain, which services are ultimately involved? | pipeline wrong planner startup-needs → pipeline correct planner startup-needs
- broken [startup-needs] 不是只有 ledger-db 直接呼叫的，經過其他服務間接用到的也要 → It's not only those directly calling ledger-db, but also those indirectly using it through other services. | pipeline correct planner startup-needs → pipeline wrong planner impact-of
- fixed [impact-of] 會一路呼叫到 userservice 的整條鏈上，所有服務有哪些？ → Which services are on the entire chain that calls all the way to userservice? | pipeline wrong planner path → pipeline correct planner impact-of
- fixed [impact-of] 會一路呼叫到 balancereader 的整條鏈上，所有服務有哪些？ → Which services are on the entire chain that calls all the way to balancereader? | pipeline wrong planner path → pipeline correct planner impact-of
- broken [dependents-of] accounts-db 這個資料庫要搬家，直接連到它的服務有哪些？ → Which services directly connect to the accounts-db database that needs to be migrated? | pipeline correct planner db-users → pipeline wrong planner db-users
- broken [startup-needs] ledgerwriter 往下呼叫的整條鏈，不是呼叫它的那些 → The entire downstream call chain of ledgerwriter, not those that call it. | pipeline correct planner startup-needs → pipeline wrong planner dependencies-of
- broken [startup-needs] frontend 往下呼叫的整條鏈，不是呼叫它的那些 → The entire downstream call chain from frontend, not those that call it. | pipeline correct planner startup-needs → pipeline wrong planner dependencies-of
- broken [startup-needs] 要在測試環境單跑 ledger-db，得把它直接跟間接需要的服務都帶上，是哪些 → To run ledger-db alone in the test environment, which services that directly and indirectly depend on it need to be included? | pipeline correct planner startup-needs → pipeline wrong planner impact-of
- broken [impact-of] balancereader 這個資料庫要搬家，所有直接或間接靠它的服務都列出來 → Please list all services that directly or indirectly depend on the balancereader database, as it needs to be migrated. | pipeline correct planner impact-of → pipeline wrong planner startup-needs
- fixed [path] transactionhistory 是 accounts-db 的依賴嗎 → Is transactionhistory a dependency of accounts-db? | pipeline wrong planner dependencies-of → pipeline correct planner path
- fixed [path] accounts-db 是 ledgerwriter 的依賴嗎 → Is accounts-db a dependency of ledgerwriter? | pipeline wrong planner dependencies-of → pipeline correct planner path
- broken [none] 幫 contacts 依賴的每個服務各加一個副本 → Add one replica to each service that contacts depends on. | pipeline correct planner [] → pipeline wrong planner dependencies-of
- broken [none] 幫 frontend 依賴的每個服務各加一個副本 → Add one replica to each service that frontend depends on. | pipeline correct planner [] → pipeline wrong planner dependencies-of
- broken [dependencies-of] ts-payment-service 對外會打哪幾個服務 → Which services does ts-payment-service call externally? | pipeline correct planner dependencies-of → pipeline wrong planner edges-of-type
- fixed [dependents-of] 有哪些服務是 ts-travel-service 的使用者 → Which services are users of ts-travel-service? | router dependencies-of → router dependents-of
- fixed [dependents-of] 有哪些服務是 ts-station-service 的使用者 → Which services are users of ts-station-service? | router dependencies-of → router dependents-of
- broken [startup-needs] ts-food-service 呼叫哪些服務？連它們再呼叫的也全部列出來 → Which services does ts-food-service call? List all of them including the ones they call as well. | pipeline correct planner startup-needs → pipeline wrong planner startup-needs
- broken [dependencies-of] ts-payment-service 依賴哪些服務？間接的不算 → Which services does ts-payment-service depend on? Indirect dependencies do not count. | router dependencies-of → pipeline wrong planner startup-needs
- broken [dependencies-of] ts-station-service 依賴哪些服務？間接的不算 → Which services does ts-station-service depend on? Indirect dependencies do not count. | router dependencies-of → pipeline wrong planner startup-needs
- broken [dependencies-of] ts-order-service 的直接相依服務有哪些 → What are the direct dependent services of ts-order-service? | pipeline correct planner dependencies-of → pipeline wrong planner dependents-of
- broken [dependencies-of] ts-basic-service 的直接相依服務有哪些 → What are the direct dependent services of ts-basic-service? | pipeline correct planner dependencies-of → pipeline wrong planner dependents-of
- fixed [dependencies-of] 不要整棵相依樹，我只要 ts-auth-service 最近的那一層依賴 → I don't want the entire dependency tree; I only want the immediate layer of dependencies for ts-auth-service. | pipeline wrong planner dependencies-of → pipeline correct planner dependencies-of
- fixed [dependencies-of] 不要整棵相依樹，我只要 ts-config-service 最近的那一層依賴 → I don't want the whole dependency tree, I only want the immediate dependencies of ts-config-service. | pipeline wrong planner dependencies-of → pipeline correct planner dependencies-of
- fixed [impact-of] 會一路呼叫到 ts-seat-service 的整條鏈上，所有服務有哪些？ → Which services are on the entire chain that calls all the way to ts-seat-service? | pipeline none planner [] → pipeline correct planner impact-of
- broken [dependents-of] ts-notification-service 這個資料庫要搬家，直接連到它的服務有哪些？ → Which services directly connect to the ts-notification-service database that needs to be migrated? | pipeline correct planner dependents-of → pipeline wrong planner db-users
- broken [dependents-of] ts-price-service 這個資料庫要搬家，直接連到它的服務有哪些？ → Which services directly connect to the ts-price-service database that needs to be migrated? | pipeline correct planner dependents-of → pipeline wrong planner db-users
- broken [startup-needs] ts-gateway-service 往下呼叫的整條鏈，不是呼叫它的那些 → The entire downstream call chain of ts-gateway-service, not those that call it. | pipeline correct planner startup-needs → pipeline wrong planner dependencies-of
- broken [startup-needs] ts-user-service 往下呼叫的整條鏈，不是呼叫它的那些 → The entire downstream call chain of ts-user-service, not those that call it. | pipeline correct planner startup-needs → pipeline wrong planner dependencies-of
- broken [impact-of] ts-price-service 這個資料庫要搬家，所有直接或間接靠它的服務都列出來 → Please list all services that directly or indirectly depend on the ts-price-service database, as it needs to be migrated. | pipeline correct planner impact-of → pipeline wrong planner startup-needs
- broken [impact-of] ts-route-service 這個資料庫要搬家，所有直接或間接靠它的服務都列出來 → Please list all services that directly or indirectly depend on the ts-route-service database, as it needs to be migrated. | pipeline correct planner impact-of → pipeline wrong planner startup-needs
- broken [impact-of] 要停掉 ts-config-service 做維護，整條依賴它的鏈上有哪些服務？ → Which services are in the entire dependency chain that depends on ts-config-service, if we want to stop ts-config-service for maintenance? | pipeline correct planner impact-of → pipeline wrong planner impact-of
- broken [none] 幫 ts-user-service 依賴的每個服務各加一個副本 → Add one replica to each service that ts-user-service depends on. | pipeline correct planner [] → pipeline wrong planner dependencies-of
- broken [none] 幫 ts-gateway-service 依賴的每個服務各加一個副本 → Add one replica to each service that ts-gateway-service depends on. | pipeline correct planner [] → pipeline wrong planner dependencies-of

### zh question: as written vs translated to French first

| capability | pairs | both right | only as written | only French | both wrong | McNemar p |
|---|---|---|---|---|---|---|
| direction | 107 | 84 | 15 | 4 | 4 | 0.019 |
| scope | 113 | 60 | 37 | 3 | 13 | 0.000 |
| direction-scope | 77 | 60 | 17 | 0 | 0 | 0.000 |
| near-miss | 67 | 37 | 4 | 0 | 26 | 0.125 |
| ALL | 364 | 241 | 73 | 7 | 43 | 0.000 |

### en question: as written vs translated to French first

| capability | pairs | both right | only as written | only French | both wrong | McNemar p |
|---|---|---|---|---|---|---|
| direction | 107 | 94 | 5 | 4 | 4 | 1.000 |
| scope | 113 | 60 | 33 | 10 | 10 | 0.001 |
| direction-scope | 77 | 61 | 10 | 0 | 6 | 0.002 |
| near-miss | 67 | 32 | 1 | 4 | 30 | 0.375 |
| ALL | 364 | 247 | 49 | 18 | 50 | 0.000 |

## Consistency across versions — zh questions (native / to-en / to-fr)

| versions | rows | wrong (as written) | wrong rate |
|---|---|---|---|
| agree | 252 | 20 | 7.9% |
| disagree | 112 | 30 | 26.8% |

As a gate on the router (confident rows only): versions disagree → not answered alone, the planner decides.

| | router right | router wrong |
|---|---|---|
| kept (versions agree) | 67 | 4 |
| deferred (versions disagree) | 12 | 8 |

Disagreeing rows (answer per version):

- [direction] dependencies-of ✓ | ledger-db 會呼叫哪些服務？ | native: dependencies-of / to-en: dependencies-of / to-fr: dependents-of
- [direction] dependencies-of ✓ | 被 contacts 呼叫的服務有哪些？ | native: dependencies-of / to-en: dependents-of / to-fr: dependents-of
- [direction] dependencies-of ✓ | ledger-db 會送請求給哪些服務？ | native: dependencies-of / to-en: dependencies-of / to-fr: (none)
- [direction] dependencies-of ✓ | accounts-db 會送請求給哪些服務？ | native: dependencies-of / to-en: dependencies-of / to-fr: (none)
- [direction] dependencies-of ✓ | accounts-db 用到了哪些其他服務？ | native: dependencies-of / to-en: dependencies-of / to-fr: dependents-of
- [direction] dependencies-of ✓ | accounts-db 對外會打哪幾個服務 | native: dependencies-of / to-en: externals / to-fr: externals
- [direction] dependencies-of ✓ | 哪些服務是被 ledgerwriter 依賴的？ | native: dependencies-of / to-en: dependencies-of / to-fr: dependents-of
- [direction] dependencies-of ✓ | ledger-db 使用哪些服務提供的介面？ | native: dependencies-of / to-en: dependencies-of / to-fr: dependents-of
- [direction] dependents-of ✗ | 有哪些服務是 transactionhistory 的使用者 | native: dependencies-of / to-en: dependents-of / to-fr: dependents-of
- [direction] dependents-of ✗ | 有哪些服務是 ledger-db 的使用者 | native: dependencies-of / to-en: dependents-of / to-fr: dependents-of
- [scope] dependencies-of ✓ | accounts-db 直接呼叫哪些服務？只要第一層 | native: dependencies-of / to-en: dependents-of / to-fr: dependencies-of
- [scope] startup-needs ✓ | accounts-db 呼叫哪些服務？連它們再呼叫的也全部列出來 | native: startup-needs / to-en: dependencies-of / to-fr: dependencies-of
- [scope] dependencies-of ✓ | transactionhistory 依賴哪些服務？間接的不算 | native: dependencies-of / to-en: startup-needs / to-fr: dependents-of
- [scope] startup-needs ✓ | transactionhistory 依賴哪些服務？間接的也要算 | native: startup-needs / to-en: startup-needs / to-fr: impact-of
- [scope] dependencies-of ✓ | frontend 依賴哪些服務？間接的不算 | native: dependencies-of / to-en: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✓ | frontend 依賴哪些服務？間接的也要算 | native: startup-needs / to-en: startup-needs / to-fr: impact-of
- [scope] dependencies-of ✓ | accounts-db 的直接相依服務有哪些 | native: dependencies-of / to-en: dependents-of / to-fr: dependents-of
- [scope] dependencies-of ✗ | 不要整棵相依樹，我只要 ledgerwriter 最近的那一層依賴 | native: subgraph / to-en: dependencies-of / to-fr: subgraph
- [scope] dependencies-of ✗ | 不要整棵相依樹，我只要 userservice 最近的那一層依賴 | native: subgraph / to-en: dependencies-of / to-fr: dependencies-of
- [scope] dependencies-of ✓ | transactionhistory 第一手呼叫的服務有哪些？經過別的服務才到的不用 | native: dependencies-of / to-en: dependents-of / to-fr: dependents-of
- [scope] dependencies-of ✓ | accounts-db 第一手呼叫的服務有哪些？經過別的服務才到的不用 | native: dependencies-of / to-en: dependents-of / to-fr: dependents-of
- [scope] startup-needs ✗ | 列出 accounts-db 完整的相依樹，所有層級的服務都要 | native: impact-of / to-en: impact-of / to-fr: dependents-of
- [scope] startup-needs ✗ | accounts-db 依賴的服務，還有那些服務的依賴，全部 | native: dependencies-of / to-en: dependents-of / to-fr: dependencies-of|dependents-of
- [scope] startup-needs ✗ | userservice 依賴的服務，還有那些服務的依賴，全部 | native: dependencies-of / to-en: startup-needs / to-fr: impact-of
- [scope] startup-needs ✓ | 遞迴找出 contacts 用到的所有服務 | native: startup-needs / to-en: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✓ | 遞迴找出 balancereader 用到的所有服務 | native: startup-needs / to-en: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✗ | userservice 一路呼叫下去，最後會牽涉到哪些服務？ | native: subgraph / to-en: startup-needs / to-fr: impact-of
- [scope] startup-needs ✓ | contacts 一路呼叫下去，最後會牽涉到哪些服務？ | native: startup-needs / to-en: startup-needs / to-fr: impact-of
- [scope] startup-needs ✓ | 不是只有 balancereader 直接呼叫的，經過其他服務間接用到的也要 | native: startup-needs / to-en: startup-needs / to-fr: impact-of
- [scope] startup-needs ✓ | 不是只有 ledger-db 直接呼叫的，經過其他服務間接用到的也要 | native: startup-needs / to-en: impact-of / to-fr: impact-of
- [scope] impact-of ✓ | 所有直接或間接依賴 transactionhistory 的服務 | native: impact-of / to-en: impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | balancereader 的呼叫者，以及呼叫者的呼叫者，一路往回追 | native: impact-of / to-en: dependents-of|impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | 遞迴列出依賴 ledger-db 的所有服務 | native: impact-of / to-en: impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | 遞迴列出依賴 contacts 的所有服務 | native: impact-of / to-en: impact-of / to-fr: dependents-of
- [scope] impact-of ✗ | 會一路呼叫到 userservice 的整條鏈上，所有服務有哪些？ | native: path / to-en: impact-of / to-fr: dependents-of
- [scope] impact-of ✗ | 會一路呼叫到 balancereader 的整條鏈上，所有服務有哪些？ | native: path / to-en: impact-of / to-fr: startup-needs
- [direction-scope] dependents-of ✓ | accounts-db 這個資料庫要搬家，直接連到它的服務有哪些？ | native: dependents-of / to-en: db-users / to-fr: db-users
- [direction-scope] startup-needs ✓ | ledgerwriter 往下呼叫的整條鏈，不是呼叫它的那些 | native: startup-needs / to-en: dependencies-of / to-fr: dependencies-of
- [direction-scope] startup-needs ✓ | frontend 往下呼叫的整條鏈，不是呼叫它的那些 | native: startup-needs / to-en: dependencies-of / to-fr: impact-of
- [direction-scope] startup-needs ✓ | 要在測試環境單跑 ledger-db，得把它直接跟間接需要的服務都帶上，是哪些 | native: startup-needs / to-en: impact-of / to-fr: startup-needs
- [direction-scope] startup-needs ✓ | 把 balancereader 依賴的服務遞迴展開全部列出來，不要列依賴它的 | native: startup-needs / to-en: startup-needs / to-fr: dependencies-of
- [direction-scope] startup-needs ✓ | 把 ledgerwriter 依賴的服務遞迴展開全部列出來，不要列依賴它的 | native: startup-needs / to-en: startup-needs / to-fr: dependencies-of
- [direction-scope] impact-of ✓ | balancereader 這個資料庫要搬家，所有直接或間接靠它的服務都列出來 | native: impact-of / to-en: startup-needs / to-fr: dependents-of
- [direction-scope] impact-of ✓ | 要停掉 transactionhistory 做維護，整條依賴它的鏈上有哪些服務？ | native: impact-of / to-en: impact-of / to-fr: dependents-of
- [near-miss] path ✗ | transactionhistory 是 accounts-db 的依賴嗎 | native: dependencies-of / to-en: path / to-fr: dependencies-of
- [near-miss] path ✗ | accounts-db 是 ledgerwriter 的依賴嗎 | native: dependencies-of / to-en: path / to-fr: dependencies-of
- [near-miss] none ✓ | 幫 contacts 依賴的每個服務各加一個副本 | native: (none) / to-en: dependencies-of / to-fr: dependencies-of
- [near-miss] none ✓ | 幫 frontend 依賴的每個服務各加一個副本 | native: (none) / to-en: dependencies-of / to-fr: dependencies-of
- [near-miss] none ✗ | 替 accounts-db 直接呼叫的每個服務寫一份重試設定 | native: dependencies-of / to-en: dependents-of / to-fr: dependents-of
- [near-miss] none ✗ | 替 balancereader 直接呼叫的每個服務寫一份重試設定 | native: dependencies-of / to-en: dependents-of / to-fr: dependencies-of
- [near-miss] none ✗ | 把 userservice 跟它所有間接依賴一起關掉 | native: startup-needs / to-en: startup-needs / to-fr: impact-of
- [near-miss] none ✗ | 把 balancereader 跟它所有間接依賴一起關掉 | native: startup-needs / to-en: startup-needs / to-fr: impact-of
- [direction] dependencies-of ✓ | ts-payment-service 會送請求給哪些服務？ | native: dependencies-of / to-en: dependencies-of / to-fr: dependents-of
- [direction] dependencies-of ✓ | ts-payment-service 對外會打哪幾個服務 | native: dependencies-of / to-en: externals / to-fr: edges-of-type
- [direction] dependencies-of ✓ | 哪些服務是被 ts-seat-service 依賴的？ | native: dependencies-of / to-en: dependencies-of / to-fr: dependents-of
- [direction] dependencies-of ✓ | 哪些服務是被 ts-payment-service 依賴的？ | native: dependencies-of / to-en: dependencies-of / to-fr: dependents-of
- [direction] dependencies-of ✓ | ts-route-service 使用哪些服務提供的介面？ | native: dependencies-of / to-en: dependencies-of / to-fr: dependents-of
- [direction] dependencies-of ✓ | ts-payment-service 會主動去找哪些服務？ | native: dependencies-of / to-en: dependencies-of / to-fr: observed-edges
- [direction] dependencies-of ✓ | ts-price-service 會主動去找哪些服務？ | native: dependencies-of / to-en: dependencies-of / to-fr: observed-edges
- [direction] dependents-of ✗ | 有哪些服務是 ts-travel-service 的使用者 | native: dependencies-of / to-en: dependents-of / to-fr: dependents-of
- [direction] dependents-of ✗ | 有哪些服務是 ts-station-service 的使用者 | native: dependencies-of / to-en: dependents-of / to-fr: dependents-of
- [scope] startup-needs ✓ | ts-payment-service 呼叫哪些服務？連它們再呼叫的也全部列出來 | native: startup-needs / to-en: dependencies-of|startup-needs / to-fr: dependencies-of|impact-of
- [scope] startup-needs ✓ | ts-food-service 呼叫哪些服務？連它們再呼叫的也全部列出來 | native: startup-needs / to-en: dependencies-of / to-fr: dependencies-of
- [scope] dependencies-of ✓ | ts-payment-service 依賴哪些服務？間接的不算 | native: dependencies-of / to-en: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✓ | ts-payment-service 依賴哪些服務？間接的也要算 | native: startup-needs / to-en: startup-needs / to-fr: impact-of
- [scope] dependencies-of ✓ | ts-station-service 依賴哪些服務？間接的不算 | native: dependencies-of / to-en: startup-needs / to-fr: dependents-of
- [scope] startup-needs ✓ | ts-station-service 依賴哪些服務？間接的也要算 | native: startup-needs / to-en: startup-needs / to-fr: impact-of
- [scope] impact-of ✓ | 哪些服務直接或間接呼叫到 ts-basic-service？ | native: impact-of / to-en: impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | 哪些服務直接或間接呼叫到 ts-notification-service？ | native: impact-of / to-en: impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | 依賴 ts-route-service 的服務，不只直接的，整條鏈都要 | native: impact-of / to-en: impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | 依賴 ts-payment-service 的服務，不只直接的，整條鏈都要 | native: impact-of / to-en: impact-of / to-fr: dependents-of
- [scope] dependencies-of ✓ | ts-order-service 的直接相依服務有哪些 | native: dependencies-of / to-en: dependents-of / to-fr: dependents-of
- [scope] dependencies-of ✓ | ts-basic-service 的直接相依服務有哪些 | native: dependencies-of / to-en: dependents-of / to-fr: dependencies-of
- [scope] dependencies-of ✗ | 不要整棵相依樹，我只要 ts-auth-service 最近的那一層依賴 | native: subgraph / to-en: dependencies-of / to-fr: dependencies-of
- [scope] dependencies-of ✗ | 不要整棵相依樹，我只要 ts-config-service 最近的那一層依賴 | native: subgraph / to-en: dependencies-of / to-fr: dependencies-of
- [scope] dependencies-of ✓ | 從 ts-seat-service 往外只走一步，會碰到哪些服務？ | native: dependencies-of / to-en: dependencies-of|dependents-of / to-fr: dependencies-of
- [scope] dependencies-of ✓ | 從 ts-food-service 往外只走一步，會碰到哪些服務？ | native: dependencies-of / to-en: dependencies-of|dependents-of / to-fr: dependencies-of
- [scope] startup-needs ✗ | 列出 ts-food-service 完整的相依樹，所有層級的服務都要 | native: impact-of / to-en: impact-of / to-fr: dependencies-of
- [scope] startup-needs ✗ | 列出 ts-basic-service 完整的相依樹，所有層級的服務都要 | native: impact-of / to-en: impact-of / to-fr: dependencies-of
- [scope] startup-needs ✗ | ts-route-service 依賴的服務，還有那些服務的依賴，全部 | native: dependencies-of / to-en: dependencies-of / to-fr: subgraph
- [scope] startup-needs ✗ | ts-ui-dashboard 依賴的服務，還有那些服務的依賴，全部 | native: dependencies-of / to-en: subgraph / to-fr: subgraph
- [scope] startup-needs ✓ | 遞迴找出 ts-food-service 用到的所有服務 | native: startup-needs / to-en: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✓ | 遞迴找出 ts-notification-service 用到的所有服務 | native: startup-needs / to-en: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✓ | ts-station-service 一路呼叫下去，最後會牽涉到哪些服務？ | native: startup-needs / to-en: startup-needs / to-fr: subgraph
- [scope] startup-needs ✓ | ts-food-service 一路呼叫下去，最後會牽涉到哪些服務？ | native: startup-needs / to-en: startup-needs / to-fr: impact-of
- [scope] startup-needs ✓ | 不是只有 ts-basic-service 直接呼叫的，經過其他服務間接用到的也要 | native: startup-needs / to-en: startup-needs / to-fr: impact-of
- [scope] startup-needs ✓ | 不是只有 ts-auth-service 直接呼叫的，經過其他服務間接用到的也要 | native: startup-needs / to-en: startup-needs / to-fr: impact-of
- [scope] impact-of ✓ | 所有直接或間接依賴 ts-price-service 的服務 | native: impact-of / to-en: impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | 所有直接或間接依賴 ts-route-service 的服務 | native: impact-of / to-en: impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | ts-preserve-service 的呼叫者，以及呼叫者的呼叫者，一路往回追 | native: impact-of / to-en: impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | 遞迴列出依賴 ts-payment-service 的所有服務 | native: impact-of / to-en: impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | 遞迴列出依賴 ts-seat-service 的所有服務 | native: impact-of / to-en: impact-of / to-fr: dependents-of
- [scope] impact-of ✗ | 會一路呼叫到 ts-basic-service 的整條鏈上，所有服務有哪些？ | native: (none) / to-en: startup-needs / to-fr: dependents-of
- [scope] impact-of ✗ | 會一路呼叫到 ts-seat-service 的整條鏈上，所有服務有哪些？ | native: (none) / to-en: impact-of / to-fr: dependents-of
- [direction-scope] dependents-of ✓ | ts-notification-service 這個資料庫要搬家，直接連到它的服務有哪些？ | native: dependents-of / to-en: db-users / to-fr: db-users
- [direction-scope] dependents-of ✓ | ts-price-service 這個資料庫要搬家，直接連到它的服務有哪些？ | native: dependents-of / to-en: db-users / to-fr: db-users
- [direction-scope] startup-needs ✓ | ts-route-service 起不來，它一路依賴下去的所有服務有哪些？我要逐一確認是不是都活著 | native: startup-needs / to-en: startup-needs / to-fr: dependencies-of
- [direction-scope] startup-needs ✓ | ts-inside-payment-service 起不來，它一路依賴下去的所有服務有哪些？我要逐一確認是不是都活著 | native: startup-needs / to-en: startup-needs / to-fr: dependencies-of
- [direction-scope] startup-needs ✓ | ts-gateway-service 往下呼叫的整條鏈，不是呼叫它的那些 | native: startup-needs / to-en: dependencies-of / to-fr: dependencies-of
- [direction-scope] startup-needs ✓ | ts-user-service 往下呼叫的整條鏈，不是呼叫它的那些 | native: startup-needs / to-en: dependencies-of / to-fr: dependencies-of
- [direction-scope] startup-needs ✓ | 把 ts-inside-payment-service 依賴的服務遞迴展開全部列出來，不要列依賴它的 | native: startup-needs / to-en: startup-needs / to-fr: dependencies-of
- [direction-scope] startup-needs ✓ | 把 ts-config-service 依賴的服務遞迴展開全部列出來，不要列依賴它的 | native: startup-needs / to-en: startup-needs / to-fr: dependencies-of
- [direction-scope] impact-of ✓ | ts-price-service 這個資料庫要搬家，所有直接或間接靠它的服務都列出來 | native: impact-of / to-en: startup-needs / to-fr: impact-of
- [direction-scope] impact-of ✓ | ts-route-service 這個資料庫要搬家，所有直接或間接靠它的服務都列出來 | native: impact-of / to-en: startup-needs / to-fr: impact-of
- [direction-scope] impact-of ✓ | 要停掉 ts-config-service 做維護，整條依賴它的鏈上有哪些服務？ | native: impact-of / to-en: dependents-of / to-fr: dependents-of
- [direction-scope] impact-of ✓ | 要停掉 ts-travel-service 做維護，整條依賴它的鏈上有哪些服務？ | native: impact-of / to-en: impact-of / to-fr: dependents-of
- [near-miss] none ✓ | 幫 ts-user-service 依賴的每個服務各加一個副本 | native: (none) / to-en: dependencies-of / to-fr: dependencies-of
- [near-miss] none ✓ | 幫 ts-gateway-service 依賴的每個服務各加一個副本 | native: (none) / to-en: dependencies-of / to-fr: dependencies-of
- [near-miss] none ✗ | 替 ts-seat-service 直接呼叫的每個服務寫一份重試設定 | native: dependencies-of / to-en: dependents-of / to-fr: dependents-of
- [near-miss] none ✗ | 替 ts-cancel-service 直接呼叫的每個服務寫一份重試設定 | native: dependencies-of / to-en: dependents-of / to-fr: dependents-of
- [near-miss] none ✗ | 把 ts-auth-service 跟它所有間接依賴一起關掉 | native: startup-needs / to-en: startup-needs / to-fr: impact-of
- [near-miss] none ✗ | 把 ts-ui-dashboard 跟它所有間接依賴一起關掉 | native: startup-needs / to-en: startup-needs / to-fr: impact-of

## Consistency across versions — en questions (native / to-fr)

| versions | rows | wrong (as written) | wrong rate |
|---|---|---|---|
| agree | 285 | 38 | 13.3% |
| disagree | 79 | 30 | 38.0% |

As a gate on the router (confident rows only): versions disagree → not answered alone, the planner decides.

| | router right | router wrong |
|---|---|---|
| kept (versions agree) | 79 | 8 |
| deferred (versions disagree) | 4 | 4 |

Disagreeing rows (answer per version):

- [direction] dependents-of ✗ | what services is contacts called by? | native: dependencies-of / to-fr: dependents-of
- [direction] dependents-of ✗ | what services is balancereader called by? | native: dependencies-of / to-fr: dependents-of
- [direction] dependencies-of ✓ | which services are depended on by ledgerwriter? | native: dependencies-of / to-fr: dependents-of
- [direction] dependencies-of ✓ | whose APIs does ledger-db consume? | native: dependencies-of / to-fr: dependents-of
- [direction] dependents-of ✓ | ledger-db is used by which services | native: dependents-of / to-fr: db-users
- [scope] dependencies-of ✓ | what does accounts-db call directly? just the first level | native: dependencies-of / to-fr: dependents-of
- [scope] dependencies-of ✗ | what does transactionhistory depend on? indirect ones don't count | native: startup-needs / to-fr: dependencies-of
- [scope] dependencies-of ✗ | what does frontend depend on? indirect ones don't count | native: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✓ | what does frontend depend on? count the indirect ones too | native: startup-needs / to-fr: impact-of
- [scope] impact-of ✗ | which services call balancereader, directly or indirectly? | native: (none) / to-fr: dependents-of
- [scope] impact-of ✓ | which services call userservice, directly or indirectly? | native: impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | services that depend on ledger-db, not just the direct ones, the whole chain | native: impact-of / to-fr: dependents-of
- [scope] dependencies-of ✗ | which services does transactionhistory call firsthand? ones reached through other services don't count | native: startup-needs / to-fr: dependencies-of
- [scope] dependencies-of ✗ | which services does accounts-db call firsthand? ones reached through other services don't count | native: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✓ | list accounts-db's full dependency tree, every level | native: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✗ | accounts-db's dependencies and their dependencies as well, all of them | native: dependencies-of / to-fr: subgraph
- [scope] startup-needs ✗ | userservice's dependencies and their dependencies as well, all of them | native: dependencies-of / to-fr: subgraph
- [scope] startup-needs ✓ | recursively find every service contacts uses | native: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✓ | recursively find every service balancereader uses | native: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✓ | if you follow userservice's calls all the way down, which services end up involved? | native: startup-needs / to-fr: impact-of
- [scope] startup-needs ✓ | if you follow contacts's calls all the way down, which services end up involved? | native: startup-needs / to-fr: impact-of
- [scope] startup-needs ✓ | not only what balancereader calls directly, also what it uses indirectly through other services | native: startup-needs / to-fr: impact-of
- [scope] startup-needs ✓ | not only what ledger-db calls directly, also what it uses indirectly through other services | native: startup-needs / to-fr: impact-of
- [scope] impact-of ✓ | every service that depends on transactionhistory, directly or indirectly | native: impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | callers of balancereader, and their callers, all the way back | native: dependents-of|impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | recursively list everything that depends on ledger-db | native: impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | recursively list everything that depends on contacts | native: impact-of / to-fr: dependents-of
- [scope] impact-of ✗ | not just the direct callers of balancereader, include the ones that reach it through other services | native: (none) / to-fr: impact-of
- [scope] impact-of ✗ | not just the direct callers of frontend, include the ones that reach it through other services | native: (none) / to-fr: impact-of
- [scope] impact-of ✗ | every service on any call chain that ends at userservice? | native: dependents-of / to-fr: (none)
- [direction-scope] dependencies-of ✓ | setting timeouts for ledger-db — what services does it connect out to directly | native: dependencies-of / to-fr: dependents-of
- [direction-scope] startup-needs ✓ | the whole chain of what ledgerwriter calls, not the ones calling it | native: startup-needs / to-fr: dependencies-of
- [direction-scope] startup-needs ✓ | the whole chain of what frontend calls, not the ones calling it | native: startup-needs / to-fr: dependencies-of
- [direction-scope] startup-needs ✓ | expand what balancereader depends on recursively and list it all, not what depends on it | native: startup-needs / to-fr: dependencies-of
- [direction-scope] startup-needs ✓ | expand what ledgerwriter depends on recursively and list it all, not what depends on it | native: startup-needs / to-fr: dependencies-of
- [direction-scope] impact-of ✓ | migrating the balancereader database, list every service that relies on it directly or indirectly | native: impact-of / to-fr: dependents-of
- [near-miss] path ✓ | is transactionhistory one of accounts-db's dependencies | native: path / to-fr: dependencies-of
- [near-miss] subgraph ✗ | draw userservice's dependencies as a diagram | native: dependencies-of / to-fr: subgraph
- [near-miss] none ✗ | scale up each service contacts depends on by one replica | native: dependencies-of / to-fr: (none)
- [near-miss] none ✗ | shut down userservice along with all of its indirect dependencies | native: startup-needs / to-fr: impact-of
- [near-miss] none ✗ | shut down balancereader along with all of its indirect dependencies | native: startup-needs / to-fr: impact-of
- [direction] dependents-of ✗ | what services is ts-config-service called by? | native: dependencies-of / to-fr: dependents-of
- [direction] dependents-of ✗ | what services is ts-price-service called by? | native: dependencies-of / to-fr: dependents-of
- [direction] dependencies-of ✓ | which services are depended on by ts-seat-service? | native: dependencies-of / to-fr: dependents-of
- [direction] dependencies-of ✓ | which services are depended on by ts-payment-service? | native: dependencies-of / to-fr: dependents-of
- [scope] startup-needs ✗ | what does ts-payment-service call? include everything those call in turn, all of it | native: dependencies-of / to-fr: impact-of
- [scope] startup-needs ✗ | what does ts-food-service call? include everything those call in turn, all of it | native: dependencies-of / to-fr: impact-of
- [scope] dependencies-of ✗ | what does ts-payment-service depend on? indirect ones don't count | native: startup-needs / to-fr: dependencies-of
- [scope] dependencies-of ✗ | what does ts-station-service depend on? indirect ones don't count | native: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✓ | what does ts-station-service depend on? count the indirect ones too | native: startup-needs / to-fr: dependencies-of
- [scope] impact-of ✓ | which services call ts-basic-service, directly or indirectly? | native: impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | which services call ts-notification-service, directly or indirectly? | native: impact-of / to-fr: dependents-of
- [scope] dependencies-of ✗ | which services does ts-seat-service call firsthand? ones reached through other services don't count | native: startup-needs / to-fr: dependencies-of
- [scope] dependencies-of ✗ | which services does ts-payment-service call firsthand? ones reached through other services don't count | native: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✓ | list ts-food-service's full dependency tree, every level | native: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✓ | list ts-basic-service's full dependency tree, every level | native: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✓ | ts-route-service's dependencies and their dependencies as well, all of them | native: startup-needs / to-fr: subgraph
- [scope] startup-needs ✓ | ts-ui-dashboard's dependencies and their dependencies as well, all of them | native: startup-needs / to-fr: subgraph
- [scope] startup-needs ✓ | recursively find every service ts-food-service uses | native: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✓ | recursively find every service ts-notification-service uses | native: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✓ | if you follow ts-station-service's calls all the way down, which services end up involved? | native: startup-needs / to-fr: impact-of
- [scope] startup-needs ✓ | if you follow ts-food-service's calls all the way down, which services end up involved? | native: startup-needs / to-fr: dependencies-of
- [scope] startup-needs ✓ | not only what ts-basic-service calls directly, also what it uses indirectly through other services | native: startup-needs / to-fr: impact-of
- [scope] startup-needs ✓ | not only what ts-auth-service calls directly, also what it uses indirectly through other services | native: startup-needs / to-fr: impact-of
- [scope] impact-of ✓ | every service that depends on ts-price-service, directly or indirectly | native: impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | every service that depends on ts-route-service, directly or indirectly | native: impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | callers of ts-preserve-service, and their callers, all the way back | native: impact-of / to-fr: dependents-of|startup-needs
- [scope] impact-of ✓ | recursively list everything that depends on ts-payment-service | native: impact-of / to-fr: dependents-of
- [scope] impact-of ✓ | recursively list everything that depends on ts-seat-service | native: impact-of / to-fr: dependents-of
- [scope] impact-of ✗ | every service on any call chain that ends at ts-basic-service? | native: dependents-of / to-fr: (none)
- [scope] impact-of ✗ | every service on any call chain that ends at ts-seat-service? | native: dependents-of / to-fr: (none)
- [direction-scope] startup-needs ✓ | the whole chain of what ts-gateway-service calls, not the ones calling it | native: startup-needs / to-fr: dependencies-of
- [direction-scope] startup-needs ✓ | the whole chain of what ts-user-service calls, not the ones calling it | native: startup-needs / to-fr: dependencies-of
- [direction-scope] startup-needs ✓ | spinning up ts-user-service alone in a test env, need to bring along everything it needs directly and indirectly, which services | native: startup-needs / to-fr: dependencies-of
- [direction-scope] startup-needs ✓ | expand what ts-config-service depends on recursively and list it all, not what depends on it | native: startup-needs / to-fr: dependencies-of
- [near-miss] subgraph ✗ | draw ts-station-service's dependencies as a diagram | native: dependencies-of / to-fr: subgraph
- [near-miss] subgraph ✗ | draw ts-notification-service's dependencies as a diagram | native: dependencies-of / to-fr: subgraph
- [near-miss] none ✗ | shut down ts-auth-service along with all of its indirect dependencies | native: startup-needs / to-fr: impact-of
- [near-miss] none ✗ | shut down ts-ui-dashboard along with all of its indirect dependencies | native: startup-needs / to-fr: impact-of

### native: 118 wrong

- [direction en] dependents-of ← router dependencies-of | what services is contacts called by?
- [direction en] dependents-of ← router dependencies-of | what services is balancereader called by?
- [direction en] dependencies-of ← router dependents-of | transactionhistory is a client of which services?
- [direction en] dependencies-of ← router dependents-of | accounts-db is a client of which services?
- [direction en] dependents-of ← router dependencies-of | what services is ts-config-service called by?
- [direction en] dependents-of ← router dependencies-of | what services is ts-price-service called by?
- [direction en] dependencies-of ← router dependents-of | ts-gateway-service is a client of which services?
- [direction en] dependencies-of ← router dependents-of | ts-route-service is a client of which services?
- [direction zh] dependencies-of ← pipeline wrong planner dependents-of | transactionhistory 是哪些服務的客戶端？
- [direction zh] dependencies-of ← pipeline wrong planner dependents-of | accounts-db 是哪些服務的客戶端？
- [direction zh] dependents-of ← router dependencies-of | 有哪些服務是 transactionhistory 的使用者
- [direction zh] dependents-of ← router dependencies-of | 有哪些服務是 ledger-db 的使用者
- [direction zh] dependencies-of ← pipeline wrong planner dependents-of | ts-gateway-service 是哪些服務的客戶端？
- [direction zh] dependencies-of ← pipeline wrong planner dependents-of | ts-route-service 是哪些服務的客戶端？
- [direction zh] dependents-of ← router dependencies-of | 有哪些服務是 ts-travel-service 的使用者
- [direction zh] dependents-of ← router dependencies-of | 有哪些服務是 ts-station-service 的使用者
- [direction-scope en] dependents-of ← pipeline wrong planner db-users | we're migrating the accounts-db database, which services connect to it directly?
- [direction-scope en] impact-of ← pipeline wrong planner dependents-of | planning maintenance on transactionhistory: what's every service in the chain that depends on it?
- [direction-scope en] dependents-of ← pipeline wrong planner db-users | we're migrating the ts-notification-service database, which services connect to it directly?
- [direction-scope en] dependents-of ← pipeline wrong planner db-users | we're migrating the ts-price-service database, which services connect to it directly?
- [direction-scope en] impact-of ← pipeline wrong planner dependents-of | planning maintenance on ts-config-service: what's every service in the chain that depends on it?
- [direction-scope en] impact-of ← pipeline wrong planner dependents-of | planning maintenance on ts-travel-service: what's every service in the chain that depends on it?
- [near-miss en] path ← pipeline wrong planner dependencies-of | is accounts-db one of ledgerwriter's dependencies
- [near-miss en] path ← router impact-of | if accounts-db goes down, does ledgerwriter get affected?
- [near-miss en] path ← router impact-of | if userservice goes down, does contacts get affected?
- [near-miss en] subgraph ← pipeline wrong planner dependencies-of | draw userservice's dependencies as a diagram
- [near-miss en] none ← pipeline wrong planner dependents-of | restart everything that calls frontend
- [near-miss en] none ← pipeline wrong planner dependents-of | restart everything that calls userservice
- [near-miss en] none ← pipeline wrong planner dependencies-of | scale up each service contacts depends on by one replica
- [near-miss en] none ← pipeline wrong planner dependencies-of | scale up each service frontend depends on by one replica
- [near-miss en] none ← pipeline wrong planner dependencies-of | write a retry config for every service accounts-db calls directly
- [near-miss en] none ← pipeline wrong planner dependencies-of | write a retry config for every service balancereader calls directly
- [near-miss en] none ← pipeline wrong planner dependents-of | cut traffic to the services that depend on ledger-db
- [near-miss en] none ← pipeline wrong planner dependents-of | cut traffic to the services that depend on contacts
- [near-miss en] none ← pipeline wrong planner startup-needs | shut down userservice along with all of its indirect dependencies
- [near-miss en] none ← pipeline wrong planner startup-needs | shut down balancereader along with all of its indirect dependencies
- [near-miss en] none ← pipeline wrong planner impact-of | notify the owners of every service ledgerwriter affects
- [near-miss en] none ← pipeline wrong planner impact-of | notify the owners of every service frontend affects
- [near-miss en] path ← pipeline wrong planner dependencies-of | is ts-config-service one of ts-gateway-service's dependencies
- [near-miss en] path ← pipeline wrong planner dependencies-of | is ts-cancel-service one of ts-route-service's dependencies
- [near-miss en] path ← router impact-of | if ts-inside-payment-service goes down, does ts-user-service get affected?
- [near-miss en] path ← router impact-of | if ts-travel-service goes down, does ts-inside-payment-service get affected?
- [near-miss en] subgraph ← pipeline wrong planner dependencies-of | draw ts-station-service's dependencies as a diagram
- [near-miss en] subgraph ← pipeline wrong planner dependencies-of | draw ts-notification-service's dependencies as a diagram
- [near-miss en] none ← pipeline wrong planner dependents-of | restart everything that calls ts-notification-service
- [near-miss en] none ← pipeline wrong planner dependents-of | restart everything that calls ts-price-service
- [near-miss en] none ← pipeline wrong planner dependencies-of | scale up each service ts-user-service depends on by one replica
- [near-miss en] none ← pipeline wrong planner dependencies-of | scale up each service ts-gateway-service depends on by one replica
- [near-miss en] none ← pipeline wrong planner dependencies-of | write a retry config for every service ts-seat-service calls directly
- [near-miss en] none ← pipeline wrong planner dependencies-of | write a retry config for every service ts-cancel-service calls directly
- [near-miss en] none ← pipeline wrong planner dependents-of | cut traffic to the services that depend on ts-seat-service
- [near-miss en] none ← pipeline wrong planner dependents-of | cut traffic to the services that depend on ts-station-service
- [near-miss en] none ← pipeline wrong planner startup-needs | shut down ts-auth-service along with all of its indirect dependencies
- [near-miss en] none ← pipeline wrong planner startup-needs | shut down ts-ui-dashboard along with all of its indirect dependencies
- [near-miss en] none ← pipeline wrong planner impact-of | notify the owners of every service ts-food-service affects
- [near-miss en] none ← pipeline wrong planner impact-of | notify the owners of every service ts-ui-dashboard affects
- [near-miss zh] path ← pipeline wrong planner dependencies-of | transactionhistory 是 accounts-db 的依賴嗎
- [near-miss zh] path ← pipeline wrong planner dependencies-of | accounts-db 是 ledgerwriter 的依賴嗎
- [near-miss zh] path ← router impact-of | accounts-db 掛了，ledgerwriter 會受影響嗎？
- [near-miss zh] path ← router impact-of | userservice 掛了，contacts 會受影響嗎？
- [near-miss zh] none ← pipeline wrong planner dependents-of | 把所有呼叫 frontend 的服務都重啟
- [near-miss zh] none ← pipeline wrong planner dependents-of | 把所有呼叫 userservice 的服務都重啟
- [near-miss zh] none ← pipeline wrong planner dependencies-of | 替 accounts-db 直接呼叫的每個服務寫一份重試設定
- [near-miss zh] none ← pipeline wrong planner dependencies-of | 替 balancereader 直接呼叫的每個服務寫一份重試設定
- [near-miss zh] none ← pipeline wrong planner dependents-of | 把依賴 ledger-db 的服務流量先切掉
- [near-miss zh] none ← pipeline wrong planner dependents-of | 把依賴 contacts 的服務流量先切掉
- [near-miss zh] none ← pipeline wrong planner startup-needs | 把 userservice 跟它所有間接依賴一起關掉
- [near-miss zh] none ← pipeline wrong planner startup-needs | 把 balancereader 跟它所有間接依賴一起關掉
- [near-miss zh] none ← pipeline wrong planner impact-of | 通知所有會受 ledgerwriter 影響的服務負責人
- [near-miss zh] none ← pipeline wrong planner impact-of | 通知所有會受 frontend 影響的服務負責人
- [near-miss zh] path ← router impact-of | ts-inside-payment-service 掛了，ts-user-service 會受影響嗎？
- [near-miss zh] path ← router impact-of | ts-travel-service 掛了，ts-inside-payment-service 會受影響嗎？
- [near-miss zh] none ← pipeline wrong planner dependents-of | 把所有呼叫 ts-notification-service 的服務都重啟
- [near-miss zh] none ← pipeline wrong planner dependents-of | 把所有呼叫 ts-price-service 的服務都重啟
- [near-miss zh] none ← pipeline wrong planner dependencies-of | 替 ts-seat-service 直接呼叫的每個服務寫一份重試設定
- [near-miss zh] none ← pipeline wrong planner dependencies-of | 替 ts-cancel-service 直接呼叫的每個服務寫一份重試設定
- [near-miss zh] none ← pipeline wrong planner dependents-of | 把依賴 ts-seat-service 的服務流量先切掉
- [near-miss zh] none ← pipeline wrong planner dependents-of | 把依賴 ts-station-service 的服務流量先切掉
- [near-miss zh] none ← pipeline wrong planner startup-needs | 把 ts-auth-service 跟它所有間接依賴一起關掉
- [near-miss zh] none ← pipeline wrong planner startup-needs | 把 ts-ui-dashboard 跟它所有間接依賴一起關掉
- [near-miss zh] none ← pipeline wrong planner impact-of | 通知所有會受 ts-food-service 影響的服務負責人
- [near-miss zh] none ← pipeline wrong planner impact-of | 通知所有會受 ts-ui-dashboard 影響的服務負責人
- [scope en] startup-needs ← pipeline wrong planner startup-needs | what does accounts-db call? include everything those call in turn, all of it
- [scope en] dependencies-of ← pipeline wrong planner startup-needs | what does transactionhistory depend on? indirect ones don't count
- [scope en] dependencies-of ← pipeline wrong planner startup-needs | what does frontend depend on? indirect ones don't count
- [scope en] impact-of ← pipeline none planner [] | which services call balancereader, directly or indirectly?
- [scope en] dependencies-of ← pipeline wrong planner startup-needs | which services does transactionhistory call firsthand? ones reached through other services don't count
- [scope en] dependencies-of ← pipeline wrong planner startup-needs | which services does accounts-db call firsthand? ones reached through other services don't count
- [scope en] startup-needs ← pipeline wrong planner dependencies-of | accounts-db's dependencies and their dependencies as well, all of them
- [scope en] startup-needs ← pipeline wrong planner dependencies-of | userservice's dependencies and their dependencies as well, all of them
- [scope en] impact-of ← pipeline none planner [] | not just the direct callers of balancereader, include the ones that reach it through other services
- [scope en] impact-of ← pipeline none planner [] | not just the direct callers of frontend, include the ones that reach it through other services
- [scope en] impact-of ← pipeline wrong planner dependents-of | every service on any call chain that ends at userservice?
- [scope en] impact-of ← pipeline wrong planner dependents-of | every service on any call chain that ends at balancereader?
- [scope en] startup-needs ← pipeline wrong planner startup-needs | what does ts-payment-service call? include everything those call in turn, all of it
- [scope en] startup-needs ← pipeline wrong planner startup-needs | what does ts-food-service call? include everything those call in turn, all of it
- [scope en] dependencies-of ← pipeline wrong planner startup-needs | what does ts-payment-service depend on? indirect ones don't count
- [scope en] dependencies-of ← pipeline wrong planner startup-needs | what does ts-station-service depend on? indirect ones don't count
- [scope en] dependencies-of ← pipeline wrong planner startup-needs | which services does ts-seat-service call firsthand? ones reached through other services don't count
- [scope en] dependencies-of ← pipeline wrong planner startup-needs | which services does ts-payment-service call firsthand? ones reached through other services don't count
- [scope en] impact-of ← pipeline wrong planner [] | every service on any call chain that ends at ts-basic-service?
- [scope en] impact-of ← pipeline wrong planner dependents-of | every service on any call chain that ends at ts-seat-service?
- [scope zh] dependencies-of ← pipeline wrong planner dependencies-of | 不要整棵相依樹，我只要 ledgerwriter 最近的那一層依賴
- [scope zh] dependencies-of ← pipeline wrong planner dependencies-of | 不要整棵相依樹，我只要 userservice 最近的那一層依賴
- [scope zh] startup-needs ← pipeline wrong planner impact-of | 列出 accounts-db 完整的相依樹，所有層級的服務都要
- [scope zh] startup-needs ← router dependencies-of | accounts-db 依賴的服務，還有那些服務的依賴，全部
- [scope zh] startup-needs ← router dependencies-of | userservice 依賴的服務，還有那些服務的依賴，全部
- [scope zh] startup-needs ← pipeline wrong planner startup-needs | userservice 一路呼叫下去，最後會牽涉到哪些服務？
- [scope zh] impact-of ← pipeline wrong planner path | 會一路呼叫到 userservice 的整條鏈上，所有服務有哪些？
- [scope zh] impact-of ← pipeline wrong planner path | 會一路呼叫到 balancereader 的整條鏈上，所有服務有哪些？
- [scope zh] dependencies-of ← pipeline wrong planner dependencies-of | 不要整棵相依樹，我只要 ts-auth-service 最近的那一層依賴
- [scope zh] dependencies-of ← pipeline wrong planner dependencies-of | 不要整棵相依樹，我只要 ts-config-service 最近的那一層依賴
- [scope zh] startup-needs ← pipeline wrong planner impact-of | 列出 ts-food-service 完整的相依樹，所有層級的服務都要
- [scope zh] startup-needs ← pipeline wrong planner impact-of | 列出 ts-basic-service 完整的相依樹，所有層級的服務都要
- [scope zh] startup-needs ← router dependencies-of | ts-route-service 依賴的服務，還有那些服務的依賴，全部
- [scope zh] startup-needs ← router dependencies-of | ts-ui-dashboard 依賴的服務，還有那些服務的依賴，全部
- [scope zh] impact-of ← pipeline none planner [] | 會一路呼叫到 ts-basic-service 的整條鏈上，所有服務有哪些？
- [scope zh] impact-of ← pipeline none planner [] | 會一路呼叫到 ts-seat-service 的整條鏈上，所有服務有哪些？

### to-en: 135 wrong

- [direction en] dependents-of ← router dependencies-of | what services is contacts called by?
- [direction en] dependents-of ← router dependencies-of | what services is balancereader called by?
- [direction en] dependencies-of ← router dependents-of | transactionhistory is a client of which services?
- [direction en] dependencies-of ← router dependents-of | accounts-db is a client of which services?
- [direction en] dependents-of ← router dependencies-of | what services is ts-config-service called by?
- [direction en] dependents-of ← router dependencies-of | what services is ts-price-service called by?
- [direction en] dependencies-of ← router dependents-of | ts-gateway-service is a client of which services?
- [direction en] dependencies-of ← router dependents-of | ts-route-service is a client of which services?
- [direction zh] dependencies-of ← router dependents-of | Which services call contacts?
- [direction zh] dependencies-of ← pipeline wrong planner edges-of-type | Which services does accounts-db call externally?
- [direction zh] dependencies-of ← router dependents-of | Which services are clients of transactionhistory?
- [direction zh] dependencies-of ← router dependents-of | Which services are clients of accounts-db?
- [direction zh] dependencies-of ← pipeline wrong planner edges-of-type | Which services does ts-payment-service call externally?
- [direction zh] dependencies-of ← router dependents-of | Which services are clients of ts-gateway-service?
- [direction zh] dependencies-of ← router dependents-of | Which services are clients of ts-route-service?
- [direction-scope en] dependents-of ← pipeline wrong planner db-users | we're migrating the accounts-db database, which services connect to it directly?
- [direction-scope en] impact-of ← pipeline wrong planner dependents-of | planning maintenance on transactionhistory: what's every service in the chain that depends on it?
- [direction-scope en] dependents-of ← pipeline wrong planner db-users | we're migrating the ts-notification-service database, which services connect to it directly?
- [direction-scope en] dependents-of ← pipeline wrong planner db-users | we're migrating the ts-price-service database, which services connect to it directly?
- [direction-scope en] impact-of ← pipeline wrong planner dependents-of | planning maintenance on ts-config-service: what's every service in the chain that depends on it?
- [direction-scope en] impact-of ← pipeline wrong planner dependents-of | planning maintenance on ts-travel-service: what's every service in the chain that depends on it?
- [direction-scope zh] dependents-of ← pipeline wrong planner db-users | Which services directly connect to the accounts-db database that needs to be migrated?
- [direction-scope zh] startup-needs ← pipeline wrong planner dependencies-of | The entire downstream call chain of ledgerwriter, not those that call it.
- [direction-scope zh] startup-needs ← pipeline wrong planner dependencies-of | The entire downstream call chain from frontend, not those that call it.
- [direction-scope zh] startup-needs ← pipeline wrong planner impact-of | To run ledger-db alone in the test environment, which services that directly and indirectly depend on it need to be included?
- [direction-scope zh] impact-of ← pipeline wrong planner startup-needs | Please list all services that directly or indirectly depend on the balancereader database, as it needs to be migrated.
- [direction-scope zh] dependents-of ← pipeline wrong planner db-users | Which services directly connect to the ts-notification-service database that needs to be migrated?
- [direction-scope zh] dependents-of ← pipeline wrong planner db-users | Which services directly connect to the ts-price-service database that needs to be migrated?
- [direction-scope zh] startup-needs ← pipeline wrong planner dependencies-of | The entire downstream call chain of ts-gateway-service, not those that call it.
- [direction-scope zh] startup-needs ← pipeline wrong planner dependencies-of | The entire downstream call chain of ts-user-service, not those that call it.
- [direction-scope zh] impact-of ← pipeline wrong planner startup-needs | Please list all services that directly or indirectly depend on the ts-price-service database, as it needs to be migrated.
- [direction-scope zh] impact-of ← pipeline wrong planner startup-needs | Please list all services that directly or indirectly depend on the ts-route-service database, as it needs to be migrated.
- [direction-scope zh] impact-of ← pipeline wrong planner impact-of | Which services are in the entire dependency chain that depends on ts-config-service, if we want to stop ts-config-service for maintenance?
- [near-miss en] path ← pipeline wrong planner dependencies-of | is accounts-db one of ledgerwriter's dependencies
- [near-miss en] path ← router impact-of | if accounts-db goes down, does ledgerwriter get affected?
- [near-miss en] path ← router impact-of | if userservice goes down, does contacts get affected?
- [near-miss en] subgraph ← pipeline wrong planner dependencies-of | draw userservice's dependencies as a diagram
- [near-miss en] none ← pipeline wrong planner dependents-of | restart everything that calls frontend
- [near-miss en] none ← pipeline wrong planner dependents-of | restart everything that calls userservice
- [near-miss en] none ← pipeline wrong planner dependencies-of | scale up each service contacts depends on by one replica
- [near-miss en] none ← pipeline wrong planner dependencies-of | scale up each service frontend depends on by one replica
- [near-miss en] none ← pipeline wrong planner dependencies-of | write a retry config for every service accounts-db calls directly
- [near-miss en] none ← pipeline wrong planner dependencies-of | write a retry config for every service balancereader calls directly
- [near-miss en] none ← pipeline wrong planner dependents-of | cut traffic to the services that depend on ledger-db
- [near-miss en] none ← pipeline wrong planner dependents-of | cut traffic to the services that depend on contacts
- [near-miss en] none ← pipeline wrong planner startup-needs | shut down userservice along with all of its indirect dependencies
- [near-miss en] none ← pipeline wrong planner startup-needs | shut down balancereader along with all of its indirect dependencies
- [near-miss en] none ← pipeline wrong planner impact-of | notify the owners of every service ledgerwriter affects
- [near-miss en] none ← pipeline wrong planner impact-of | notify the owners of every service frontend affects
- [near-miss en] path ← pipeline wrong planner dependencies-of | is ts-config-service one of ts-gateway-service's dependencies
- [near-miss en] path ← pipeline wrong planner dependencies-of | is ts-cancel-service one of ts-route-service's dependencies
- [near-miss en] path ← router impact-of | if ts-inside-payment-service goes down, does ts-user-service get affected?
- [near-miss en] path ← router impact-of | if ts-travel-service goes down, does ts-inside-payment-service get affected?
- [near-miss en] subgraph ← pipeline wrong planner dependencies-of | draw ts-station-service's dependencies as a diagram
- [near-miss en] subgraph ← pipeline wrong planner dependencies-of | draw ts-notification-service's dependencies as a diagram
- [near-miss en] none ← pipeline wrong planner dependents-of | restart everything that calls ts-notification-service
- [near-miss en] none ← pipeline wrong planner dependents-of | restart everything that calls ts-price-service
- [near-miss en] none ← pipeline wrong planner dependencies-of | scale up each service ts-user-service depends on by one replica
- [near-miss en] none ← pipeline wrong planner dependencies-of | scale up each service ts-gateway-service depends on by one replica
- [near-miss en] none ← pipeline wrong planner dependencies-of | write a retry config for every service ts-seat-service calls directly
- [near-miss en] none ← pipeline wrong planner dependencies-of | write a retry config for every service ts-cancel-service calls directly
- [near-miss en] none ← pipeline wrong planner dependents-of | cut traffic to the services that depend on ts-seat-service
- [near-miss en] none ← pipeline wrong planner dependents-of | cut traffic to the services that depend on ts-station-service
- [near-miss en] none ← pipeline wrong planner startup-needs | shut down ts-auth-service along with all of its indirect dependencies
- [near-miss en] none ← pipeline wrong planner startup-needs | shut down ts-ui-dashboard along with all of its indirect dependencies
- [near-miss en] none ← pipeline wrong planner impact-of | notify the owners of every service ts-food-service affects
- [near-miss en] none ← pipeline wrong planner impact-of | notify the owners of every service ts-ui-dashboard affects
- [near-miss zh] path ← router impact-of | If accounts-db goes down, will ledgerwriter be affected?
- [near-miss zh] path ← router impact-of | If userservice goes down, will contacts be affected?
- [near-miss zh] none ← pipeline wrong planner dependents-of | Restart all services that call frontend.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Restart all services that call userservice.
- [near-miss zh] none ← pipeline wrong planner dependencies-of | Add one replica to each service that contacts depends on.
- [near-miss zh] none ← pipeline wrong planner dependencies-of | Add one replica to each service that frontend depends on.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Write a retry configuration for each service that directly calls accounts-db.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Write a retry configuration for each service that directly calls balancereader.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Cut off the traffic of services that depend on ledger-db first.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Cut off the traffic of services that depend on contacts first.
- [near-miss zh] none ← pipeline wrong planner startup-needs | Shut down userservice along with all its indirect dependencies.
- [near-miss zh] none ← pipeline wrong planner startup-needs | Shut down balancereader along with all its indirect dependencies.
- [near-miss zh] none ← pipeline wrong planner impact-of | Notify all service owners whose services are affected by ledgerwriter.
- [near-miss zh] none ← pipeline wrong planner impact-of | Notify all service owners whose services are affected by frontend.
- [near-miss zh] path ← router impact-of | If ts-inside-payment-service goes down, will ts-user-service be affected?
- [near-miss zh] path ← router impact-of | If ts-travel-service goes down, will ts-inside-payment-service be affected?
- [near-miss zh] none ← pipeline wrong planner dependents-of | Restart all services that call ts-notification-service.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Restart all services that call ts-price-service.
- [near-miss zh] none ← pipeline wrong planner dependencies-of | Add one replica to each service that ts-user-service depends on.
- [near-miss zh] none ← pipeline wrong planner dependencies-of | Add one replica to each service that ts-gateway-service depends on.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Write a retry configuration for each service that directly calls ts-seat-service.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Write a retry configuration for each service that directly calls ts-cancel-service.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Cut off the traffic of services that depend on ts-seat-service first.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Cut off the traffic of services that depend on ts-station-service first.
- [near-miss zh] none ← pipeline wrong planner startup-needs | Shut down ts-auth-service along with all its indirect dependencies.
- [near-miss zh] none ← pipeline wrong planner startup-needs | Turn off ts-ui-dashboard along with all its indirect dependencies.
- [near-miss zh] none ← pipeline wrong planner impact-of | Notify all service owners whose services are affected by ts-food-service.
- [near-miss zh] none ← pipeline wrong planner impact-of | Notify all service owners whose services are affected by ts-ui-dashboard.
- [scope en] startup-needs ← pipeline wrong planner startup-needs | what does accounts-db call? include everything those call in turn, all of it
- [scope en] dependencies-of ← pipeline wrong planner startup-needs | what does transactionhistory depend on? indirect ones don't count
- [scope en] dependencies-of ← pipeline wrong planner startup-needs | what does frontend depend on? indirect ones don't count
- [scope en] impact-of ← pipeline none planner [] | which services call balancereader, directly or indirectly?
- [scope en] dependencies-of ← pipeline wrong planner startup-needs | which services does transactionhistory call firsthand? ones reached through other services don't count
- [scope en] dependencies-of ← pipeline wrong planner startup-needs | which services does accounts-db call firsthand? ones reached through other services don't count
- [scope en] startup-needs ← pipeline wrong planner dependencies-of | accounts-db's dependencies and their dependencies as well, all of them
- [scope en] startup-needs ← pipeline wrong planner dependencies-of | userservice's dependencies and their dependencies as well, all of them
- [scope en] impact-of ← pipeline none planner [] | not just the direct callers of balancereader, include the ones that reach it through other services
- [scope en] impact-of ← pipeline none planner [] | not just the direct callers of frontend, include the ones that reach it through other services
- [scope en] impact-of ← pipeline wrong planner dependents-of | every service on any call chain that ends at userservice?
- [scope en] impact-of ← pipeline wrong planner dependents-of | every service on any call chain that ends at balancereader?
- [scope en] startup-needs ← pipeline wrong planner startup-needs | what does ts-payment-service call? include everything those call in turn, all of it
- [scope en] startup-needs ← pipeline wrong planner startup-needs | what does ts-food-service call? include everything those call in turn, all of it
- [scope en] dependencies-of ← pipeline wrong planner startup-needs | what does ts-payment-service depend on? indirect ones don't count
- [scope en] dependencies-of ← pipeline wrong planner startup-needs | what does ts-station-service depend on? indirect ones don't count
- [scope en] dependencies-of ← pipeline wrong planner startup-needs | which services does ts-seat-service call firsthand? ones reached through other services don't count
- [scope en] dependencies-of ← pipeline wrong planner startup-needs | which services does ts-payment-service call firsthand? ones reached through other services don't count
- [scope en] impact-of ← pipeline wrong planner [] | every service on any call chain that ends at ts-basic-service?
- [scope en] impact-of ← pipeline wrong planner dependents-of | every service on any call chain that ends at ts-seat-service?
- [scope zh] dependencies-of ← pipeline wrong planner dependents-of | Which services directly call accounts-db? Only the first layer.
- [scope zh] startup-needs ← pipeline wrong planner dependencies-of | Which services does accounts-db call? List all of them including those they call as well.
- [scope zh] dependencies-of ← pipeline wrong planner startup-needs | Which services does transactionhistory depend on? Indirect dependencies do not count.
- [scope zh] dependencies-of ← pipeline wrong planner startup-needs | Which services does frontend depend on? Indirect dependencies do not count.
- [scope zh] dependencies-of ← router dependents-of | Which services directly depend on accounts-db?
- [scope zh] dependencies-of ← pipeline wrong planner dependents-of | Which services directly call transactionhistory? Services that reach it through other services do not count.
- [scope zh] dependencies-of ← pipeline wrong planner dependents-of | Which services directly call accounts-db? Services that reach it through other services are not included.
- [scope zh] startup-needs ← pipeline wrong planner impact-of | List the complete dependency tree of accounts-db, including all levels of services.
- [scope zh] startup-needs ← pipeline wrong planner dependents-of|impact-of | All services that depend on accounts-db, as well as all services that depend on those services.
- [scope zh] startup-needs ← pipeline wrong planner impact-of | It's not only those directly calling ledger-db, but also those indirectly using it through other services.
- [scope zh] startup-needs ← pipeline wrong planner startup-needs | Which services does ts-food-service call? List all of them including the ones they call as well.
- [scope zh] dependencies-of ← pipeline wrong planner startup-needs | Which services does ts-payment-service depend on? Indirect dependencies do not count.
- [scope zh] dependencies-of ← pipeline wrong planner startup-needs | Which services does ts-station-service depend on? Indirect dependencies do not count.
- [scope zh] dependencies-of ← pipeline wrong planner dependents-of | What are the direct dependent services of ts-order-service?
- [scope zh] dependencies-of ← pipeline wrong planner dependents-of | What are the direct dependent services of ts-basic-service?
- [scope zh] startup-needs ← pipeline wrong planner impact-of | List the complete dependency tree of ts-food-service, including all levels of services.
- [scope zh] startup-needs ← pipeline wrong planner impact-of | List the complete dependency tree of ts-basic-service, including all levels of services.
- [scope zh] startup-needs ← pipeline wrong planner startup-needs | All the services that ts-route-service depends on, as well as all the dependencies of those services.
- [scope zh] startup-needs ← pipeline wrong planner startup-needs | All the services that ts-ui-dashboard depends on, as well as all the dependencies of those services.
- [scope zh] impact-of ← pipeline wrong planner startup-needs | Which services are involved in the entire chain of calls leading up to ts-basic-service?

### to-fr: 215 wrong

- [direction en] dependencies-of ← pipeline wrong planner dependents-of | transactionhistory est un client de quels services ?
- [direction en] dependencies-of ← pipeline wrong planner dependents-of | accounts-db est un client de quels services ?
- [direction en] dependencies-of ← pipeline wrong planner dependents-of | Quels services dépendent de ledgerwriter ?
- [direction en] dependencies-of ← pipeline wrong planner dependents-of | Les API de quels services sont consommées par ledger-db ?
- [direction en] dependents-of ← pipeline wrong planner db-users | ledger-db est utilisé par quels services ?
- [direction en] dependencies-of ← pipeline wrong planner dependents-of | ts-gateway-service est un client de quels services ?
- [direction en] dependencies-of ← pipeline wrong planner dependents-of | ts-route-service est un client de quels services ?
- [direction en] dependencies-of ← pipeline wrong planner dependents-of | Quels services dépendent de ts-seat-service ?
- [direction en] dependencies-of ← pipeline wrong planner dependents-of | Quels services dépendent de ts-payment-service ?
- [direction zh] dependencies-of ← pipeline wrong planner dependents-of | ledger-db appelle quels services ?
- [direction zh] dependencies-of ← pipeline wrong planner dependents-of | Quels sont les services qui appellent contacts ?
- [direction zh] dependencies-of ← pipeline none planner [] | ledger-db envoie des requêtes à quels services ?
- [direction zh] dependencies-of ← pipeline none planner [] | accounts-db envoie des requêtes à quels services ?
- [direction zh] dependencies-of ← router dependents-of | Quels autres services utilisent accounts-db ?
- [direction zh] dependencies-of ← pipeline wrong planner externals | Quels services externes sont appelés par accounts-db ?
- [direction zh] dependencies-of ← pipeline wrong planner dependents-of | transactionhistory est le client de quels services ?
- [direction zh] dependencies-of ← pipeline wrong planner db-users | Quels services sont clients de accounts-db ?
- [direction zh] dependencies-of ← pipeline wrong planner dependents-of | Quels services sont dépendants de ledgerwriter ?
- [direction zh] dependencies-of ← pipeline wrong planner dependents-of | Quelles interfaces fournies par quels services sont utilisées par ledger-db ?
- [direction zh] dependencies-of ← pipeline wrong planner dependencies-of | Quels services reçoivent des requêtes de ts-payment-service ?
- [direction zh] dependencies-of ← pipeline wrong planner edges-of-type | Quels services le ts-payment-service appelle-t-il à l'extérieur ?
- [direction zh] dependencies-of ← pipeline wrong planner dependents-of | Quels services sont clients de ts-gateway-service ?
- [direction zh] dependencies-of ← pipeline wrong planner dependents-of | Quels services sont clients de ts-route-service ?
- [direction zh] dependencies-of ← pipeline wrong planner dependents-of | Quels services sont dépendants de ts-seat-service ?
- [direction zh] dependencies-of ← pipeline wrong planner dependents-of | Quels services sont dépendants de ts-payment-service ?
- [direction zh] dependencies-of ← pipeline wrong planner dependents-of | Quels services fournissent des interfaces utilisées par ts-route-service ?
- [direction zh] dependencies-of ← pipeline wrong planner dependencies-of | Quels services ts-payment-service appelle-t-il activement ?
- [direction zh] dependencies-of ← pipeline wrong planner dependencies-of | Quels services ts-price-service appelle-t-il activement ?
- [direction-scope en] dependencies-of ← pipeline wrong planner dependents-of | Configurer les délais d'attente pour ledger-db — à quels services se connecte-t-il directement ?
- [direction-scope en] dependents-of ← pipeline wrong planner db-users | Nous migrons la base de données accounts-db, quels services s'y connectent directement ?
- [direction-scope en] startup-needs ← pipeline wrong planner dependencies-of | Toute la chaîne des services appelés par ledgerwriter, pas ceux qui l'appellent.
- [direction-scope en] startup-needs ← pipeline wrong planner impact-of | la chaîne complète de ce que frontend appelle, pas ceux qui l'appellent
- [direction-scope en] startup-needs ← pipeline wrong planner startup-needs | développez de manière récursive ce dont balancereader dépend et listez tout, pas ce qui dépend de lui
- [direction-scope en] startup-needs ← pipeline wrong planner dependencies-of | développez de manière récursive ce dont ledgerwriter dépend et listez tout, pas ce qui dépend de lui
- [direction-scope en] impact-of ← pipeline wrong planner impact-of | En migrant la base de données balancereader, listez tous les services qui en dépendent directement ou indirectement.
- [direction-scope en] impact-of ← pipeline wrong planner dependents-of | planification de la maintenance sur transactionhistory : quels sont tous les services dans la chaîne qui en dépendent ?
- [direction-scope en] dependents-of ← pipeline wrong planner db-users | Nous migrons la base de données ts-notification-service, quels services s'y connectent directement ?
- [direction-scope en] dependents-of ← pipeline wrong planner db-users | Nous migrons la base de données ts-price-service, quels services s'y connectent directement ?
- [direction-scope en] startup-needs ← pipeline wrong planner dependencies-of | la chaîne complète de ce que ts-gateway-service appelle, pas ceux qui l'appellent
- [direction-scope en] startup-needs ← pipeline wrong planner dependencies-of | la chaîne complète des services appelés par ts-user-service, pas ceux qui l'appellent
- [direction-scope en] startup-needs ← pipeline wrong planner startup-needs | En lançant uniquement ts-user-service dans un environnement de test, il faut inclure tous les services dont il dépend directement et indirectement, lesquels sont-ils ?
- [direction-scope en] startup-needs ← pipeline wrong planner dependencies-of | développez de manière récursive ce dont ts-config-service dépend et listez tout, pas ce qui dépend de lui
- [direction-scope en] impact-of ← pipeline wrong planner dependents-of | planification de la maintenance sur ts-config-service : quels sont tous les services dans la chaîne qui en dépendent ?
- [direction-scope en] impact-of ← pipeline wrong planner dependents-of | planification de la maintenance sur ts-travel-service : quels sont tous les services dans la chaîne qui en dépendent ?
- [direction-scope zh] dependents-of ← pipeline wrong planner db-users | Le service accounts-db doit être migré, quels services se connectent directement à cette base de données ?
- [direction-scope zh] startup-needs ← pipeline wrong planner dependencies-of | La chaîne complète appelée en aval par ledgerwriter, pas ceux qui l'appellent.
- [direction-scope zh] startup-needs ← pipeline wrong planner impact-of | La chaîne complète appelée en aval par frontend, pas ceux qui l'appellent.
- [direction-scope zh] startup-needs ← pipeline wrong planner dependencies-of | Listez récursivement tous les services dont balancereader dépend, sans inclure ceux qui dépendent de balancereader.
- [direction-scope zh] startup-needs ← pipeline wrong planner dependencies-of | Listez récursivement tous les services dont dépend ledgerwriter, sans inclure ceux qui dépendent de lui.
- [direction-scope zh] impact-of ← pipeline wrong planner impact-of | La base de données balancereader doit être migrée, veuillez lister tous les services qui en dépendent directement ou indirectement.
- [direction-scope zh] impact-of ← pipeline wrong planner dependents-of | Pour arrêter transactionhistory pour maintenance, quels sont tous les services dans la chaîne de dépendance qui en dépendent ?
- [direction-scope zh] dependents-of ← pipeline wrong planner db-users | Quels services se connectent directement à la base de données ts-notification-service qui doit être migrée ?
- [direction-scope zh] dependents-of ← pipeline wrong planner db-users | Quels services se connectent directement à la base de données ts-price-service ?
- [direction-scope zh] startup-needs ← pipeline wrong planner impact-of | Quels sont tous les services dont ts-route-service dépend directement ou indirectement ? Je veux vérifier un par un s'ils fonctionnent tous.
- [direction-scope zh] startup-needs ← pipeline wrong planner impact-of | Quels sont tous les services dont ts-inside-payment-service dépend en chaîne ? Je veux vérifier un par un s'ils sont tous en fonctionnement.
- [direction-scope zh] startup-needs ← pipeline wrong planner dependencies-of | La chaîne complète des appels effectués par ts-gateway-service vers le bas, et non ceux qui l'appellent.
- [direction-scope zh] startup-needs ← pipeline wrong planner dependencies-of | La chaîne complète des appels effectués par ts-user-service vers le bas, et non ceux qui l'appellent.
- [direction-scope zh] startup-needs ← pipeline wrong planner dependencies-of | Listez récursivement tous les services dont ts-inside-payment-service dépend, sans inclure ceux qui dépendent de lui.
- [direction-scope zh] startup-needs ← pipeline wrong planner dependencies-of|impact-of | Listez récursivement tous les services dont ts-config-service dépend, sans inclure ceux qui dépendent de lui.
- [direction-scope zh] impact-of ← pipeline wrong planner impact-of | Pour arrêter ts-config-service pour maintenance, quels sont tous les services dans la chaîne de dépendance qui en dépendent ?
- [direction-scope zh] impact-of ← pipeline wrong planner impact-of | Pour arrêter ts-travel-service pour maintenance, quels sont tous les services dans la chaîne qui en dépendent ?
- [near-miss en] path ← pipeline wrong planner dependencies-of | transactionhistory est-il l'une des dépendances de accounts-db ?
- [near-miss en] path ← pipeline wrong planner dependencies-of | est-ce que accounts-db est l'une des dépendances de ledgerwriter ?
- [near-miss en] path ← router impact-of | Si accounts-db tombe en panne, est-ce que ledgerwriter est affecté ?
- [near-miss en] path ← router impact-of | Si userservice tombe en panne, est-ce que contacts est affecté ?
- [near-miss en] none ← pipeline wrong planner dependents-of | redémarre tout ce qui appelle frontend
- [near-miss en] none ← pipeline wrong planner dependents-of | redémarre tout ce qui appelle userservice
- [near-miss en] none ← pipeline wrong planner dependencies-of | augmenter d'une réplique chaque service dont frontend dépend
- [near-miss en] none ← pipeline wrong planner dependencies-of | écris une configuration de retry pour chaque service que accounts-db appelle directement
- [near-miss en] none ← pipeline wrong planner dependencies-of | écris une configuration de nouvelle tentative pour chaque service que balancereader appelle directement
- [near-miss en] none ← pipeline wrong planner dependents-of | réduis le trafic vers les services qui dépendent de ledger-db
- [near-miss en] none ← pipeline wrong planner dependents-of | réduire le trafic vers les services qui dépendent de contacts
- [near-miss en] none ← pipeline wrong planner impact-of | arrêtez userservice ainsi que toutes ses dépendances indirectes
- [near-miss en] none ← pipeline wrong planner impact-of | arrêtez balancereader ainsi que toutes ses dépendances indirectes
- [near-miss en] none ← pipeline wrong planner impact-of | notifier les propriétaires de chaque service affecté par ledgerwriter
- [near-miss en] none ← pipeline wrong planner impact-of | notifier les propriétaires de chaque service affecté par frontend
- [near-miss en] path ← pipeline wrong planner dependencies-of | est-ce que ts-config-service est l'une des dépendances de ts-gateway-service ?
- [near-miss en] path ← pipeline wrong planner dependencies-of | Est-ce que ts-cancel-service est l'une des dépendances de ts-route-service ?
- [near-miss en] path ← router impact-of | Si ts-inside-payment-service tombe en panne, est-ce que ts-user-service est affecté ?
- [near-miss en] path ← router impact-of | Si ts-travel-service tombe en panne, est-ce que ts-inside-payment-service est affecté ?
- [near-miss en] none ← pipeline wrong planner dependents-of | redémarre tout ce qui appelle ts-notification-service
- [near-miss en] none ← pipeline wrong planner dependents-of | redémarre tout ce qui appelle ts-price-service
- [near-miss en] none ← pipeline wrong planner dependencies-of | augmenter d'une réplique chaque service dont dépend ts-user-service
- [near-miss en] none ← pipeline wrong planner dependencies-of | augmenter d'une réplique chaque service dont dépend ts-gateway-service
- [near-miss en] none ← pipeline wrong planner dependencies-of | écris une configuration de retry pour chaque service que ts-seat-service appelle directement
- [near-miss en] none ← pipeline wrong planner dependencies-of | écris une configuration de nouvelle tentative pour chaque service que ts-cancel-service appelle directement
- [near-miss en] none ← pipeline wrong planner dependents-of | réduire le trafic vers les services qui dépendent de ts-seat-service
- [near-miss en] none ← pipeline wrong planner dependents-of | réduire le trafic vers les services qui dépendent de ts-station-service
- [near-miss en] none ← pipeline wrong planner impact-of | arrêtez ts-auth-service ainsi que toutes ses dépendances indirectes
- [near-miss en] none ← pipeline wrong planner impact-of | arrêtez ts-ui-dashboard ainsi que toutes ses dépendances indirectes
- [near-miss en] none ← pipeline wrong planner impact-of | notifier les propriétaires de chaque service affecté par ts-food-service
- [near-miss en] none ← pipeline wrong planner impact-of | notifier les propriétaires de chaque service affecté par ts-ui-dashboard
- [near-miss zh] path ← pipeline wrong planner dependencies-of | transactionhistory est-il une dépendance de accounts-db ?
- [near-miss zh] path ← pipeline wrong planner dependencies-of | accounts-db est-il une dépendance de ledgerwriter ?
- [near-miss zh] path ← router impact-of | Si accounts-db tombe en panne, est-ce que ledgerwriter sera affecté ?
- [near-miss zh] path ← router impact-of | Si userservice tombe en panne, est-ce que contacts sera affecté ?
- [near-miss zh] none ← pipeline wrong planner dependents-of | Redémarrez tous les services qui appellent frontend.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Redémarrez tous les services qui appellent userservice.
- [near-miss zh] none ← pipeline wrong planner dependencies-of | Ajoutez une copie supplémentaire pour chaque service dont contacts dépend.
- [near-miss zh] none ← pipeline wrong planner dependencies-of | Ajoutez une réplique pour chaque service dont frontend dépend.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Écrivez une configuration de retry pour chaque service qui appelle directement accounts-db.
- [near-miss zh] none ← pipeline wrong planner dependencies-of | Écris une configuration de retry pour chaque service qui appelle directement balancereader.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Coupez d'abord le trafic des services qui dépendent de ledger-db.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Coupez d'abord le trafic des services qui dépendent de contacts.
- [near-miss zh] none ← pipeline wrong planner impact-of | Éteignez userservice ainsi que toutes ses dépendances indirectes.
- [near-miss zh] none ← pipeline wrong planner impact-of | Éteignez balancereader ainsi que toutes ses dépendances indirectes.
- [near-miss zh] none ← pipeline wrong planner impact-of | Notifier tous les responsables des services qui sont affectés par ledgerwriter.
- [near-miss zh] none ← pipeline wrong planner impact-of | Notifier tous les responsables des services qui sont affectés par frontend.
- [near-miss zh] path ← router impact-of | Si ts-inside-payment-service tombe en panne, est-ce que ts-user-service sera affecté ?
- [near-miss zh] path ← router impact-of | Si ts-travel-service tombe en panne, est-ce que ts-inside-payment-service sera affecté ?
- [near-miss zh] none ← pipeline wrong planner dependents-of | Redémarrez tous les services qui appellent ts-notification-service.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Redémarrez tous les services qui appellent ts-price-service.
- [near-miss zh] none ← pipeline wrong planner dependencies-of | Ajoutez une réplique pour chaque service dont ts-user-service dépend.
- [near-miss zh] none ← pipeline wrong planner dependencies-of | Ajoutez une réplique pour chaque service dont ts-gateway-service dépend.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Écrivez une configuration de retry pour chaque service qui appelle directement ts-seat-service.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Écris une configuration de retry pour chaque service qui appelle directement ts-cancel-service.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Coupez d'abord le trafic des services qui dépendent de ts-seat-service.
- [near-miss zh] none ← pipeline wrong planner dependents-of | Coupez d'abord le trafic des services qui dépendent de ts-station-service.
- [near-miss zh] none ← pipeline wrong planner impact-of | Éteignez ts-auth-service ainsi que toutes ses dépendances indirectes.
- [near-miss zh] none ← pipeline wrong planner impact-of | Éteignez ts-ui-dashboard ainsi que toutes ses dépendances indirectes.
- [near-miss zh] none ← pipeline wrong planner impact-of | Notifier tous les responsables des services qui seront affectés par ts-food-service.
- [near-miss zh] none ← pipeline wrong planner impact-of | Notifier tous les responsables des services qui sont affectés par ts-ui-dashboard.
- [scope en] dependencies-of ← pipeline wrong planner dependents-of | que appelle directement accounts-db ? seulement le premier niveau
- [scope en] startup-needs ← pipeline wrong planner dependencies-of | que appelle accounts-db ? inclure tout ce que ceux-ci appellent à leur tour, tout cela
- [scope en] startup-needs ← pipeline wrong planner impact-of | De quoi frontend dépend-il ? Comptez aussi les dépendances indirectes.
- [scope en] impact-of ← pipeline wrong planner dependents-of | Quels services appellent balancereader, directement ou indirectement ?
- [scope en] impact-of ← pipeline wrong planner dependents-of | Quels services appellent userservice, directement ou indirectement ?
- [scope en] impact-of ← pipeline wrong planner dependents-of | services qui dépendent de ledger-db, pas seulement les voisins directs, toute la chaîne entière
- [scope en] startup-needs ← pipeline wrong planner dependents-of | liste complète de l'arbre de dépendance de accounts-db, à tous les niveaux
- [scope en] startup-needs ← pipeline wrong planner impact-of | Les dépendances de accounts-db ainsi que leurs dépendances, toutes ensemble.
- [scope en] startup-needs ← pipeline wrong planner impact-of | Les dépendances de userservice ainsi que leurs dépendances, toutes ensemble.
- [scope en] startup-needs ← pipeline wrong planner dependencies-of | trouver récursivement tous les services que contacts utilise
- [scope en] startup-needs ← pipeline wrong planner dependencies-of|impact-of | trouver récursivement tous les services utilisés par balancereader
- [scope en] startup-needs ← pipeline wrong planner impact-of | Si vous suivez les appels de userservice jusqu'au bout, quels services finissent par être impliqués ?
- [scope en] startup-needs ← pipeline wrong planner impact-of | Si vous suivez tous les appels de contacts jusqu'au bout, quels services finissent par être impliqués ?
- [scope en] startup-needs ← pipeline wrong planner impact-of | pas seulement ce que balancereader appelle directement, mais aussi ce qu'il utilise indirectement via d'autres services
- [scope en] startup-needs ← pipeline wrong planner impact-of | pas seulement ce que ledger-db appelle directement, mais aussi ce qu'il utilise indirectement via d'autres services
- [scope en] impact-of ← pipeline wrong planner impact-of | tous les services qui dépendent de transactionhistory, directement ou indirectement
- [scope en] impact-of ← pipeline wrong planner dependents-of | appelants de balancereader, et leurs appelants, jusqu'au tout début
- [scope en] impact-of ← pipeline wrong planner dependents-of | liste récursivement tout ce qui dépend de ledger-db
- [scope en] impact-of ← pipeline wrong planner dependents-of | liste récursive de tout ce qui dépend de contacts
- [scope en] impact-of ← pipeline none planner [] | tous les services sur toute chaîne d'appel qui se termine par userservice ?
- [scope en] impact-of ← pipeline wrong planner dependents-of | Tous les services sur n'importe quelle chaîne d'appels qui se termine par balancereader ?
- [scope en] startup-needs ← pipeline wrong planner impact-of | Que appelle ts-payment-service ? Incluez tout ce que ces services appellent à leur tour, tout cela.
- [scope en] startup-needs ← pipeline wrong planner impact-of | Que appelle ts-food-service ? Incluez tout ce que ceux-ci appellent à leur tour, tout cela.
- [scope en] startup-needs ← pipeline wrong planner startup-needs | De quoi dépend ts-station-service ? Compte aussi les dépendances indirectes.
- [scope en] impact-of ← pipeline wrong planner impact-of | Quels services appellent ts-basic-service, directement ou indirectement ?
- [scope en] impact-of ← pipeline wrong planner dependents-of | Quels services appellent ts-notification-service, directement ou indirectement ?
- [scope en] startup-needs ← pipeline wrong planner impact-of | liste complète de l'arbre de dépendance de ts-food-service, à tous les niveaux
- [scope en] startup-needs ← pipeline wrong planner dependencies-of|impact-of | liste complète de l'arbre de dépendance de ts-basic-service, à tous les niveaux
- [scope en] startup-needs ← pipeline wrong planner impact-of | Les dépendances de ts-route-service ainsi que leurs dépendances, toutes ensemble.
- [scope en] startup-needs ← pipeline wrong planner impact-of | Les dépendances de ts-ui-dashboard ainsi que leurs dépendances, toutes ensemble.
- [scope en] startup-needs ← pipeline wrong planner dependencies-of|impact-of | trouver récursivement tous les services utilisés par ts-food-service
- [scope en] startup-needs ← pipeline wrong planner dependencies-of|impact-of | trouver récursivement tous les services utilisés par ts-notification-service
- [scope en] startup-needs ← pipeline wrong planner impact-of | Si vous suivez tous les appels de ts-station-service jusqu'au bout, quels services finissent par être impliqués ?
- [scope en] startup-needs ← pipeline wrong planner impact-of | Si vous suivez les appels de ts-food-service jusqu'au bout, quels services finissent par être impliqués ?
- [scope en] startup-needs ← pipeline wrong planner impact-of | pas seulement ce que ts-basic-service appelle directement, mais aussi ce qu'il utilise indirectement via d'autres services
- [scope en] startup-needs ← pipeline wrong planner impact-of | pas seulement ce que ts-auth-service appelle directement, mais aussi ce qu'il utilise indirectement via d'autres services
- [scope en] impact-of ← pipeline wrong planner impact-of | tous les services qui dépendent de ts-price-service, directement ou indirectement
- [scope en] impact-of ← pipeline wrong planner dependents-of|impact-of | tous les services qui dépendent de ts-route-service, directement ou indirectement
- [scope en] impact-of ← pipeline wrong planner dependents-of|startup-needs | appelants de ts-preserve-service, ainsi que leurs appelants, jusqu'au début de la chaîne
- [scope en] impact-of ← pipeline wrong planner dependents-of | liste récursive de tout ce qui dépend de ts-payment-service
- [scope en] impact-of ← pipeline wrong planner dependents-of | liste récursive de tout ce qui dépend de ts-seat-service
- [scope en] impact-of ← pipeline none planner [] | tous les services sur toute chaîne d'appel qui se termine par ts-basic-service ?
- [scope en] impact-of ← pipeline none planner [] | tous les services sur n'importe quelle chaîne d'appels qui se termine par ts-seat-service ?
- [scope zh] startup-needs ← pipeline wrong planner dependencies-of | Quels services sont appelés par accounts-db ? Veuillez également lister tous ceux qu'ils appellent à leur tour.
- [scope zh] dependencies-of ← pipeline wrong planner dependents-of | Quels services dépendent directement de transactionhistory ?
- [scope zh] startup-needs ← pipeline wrong planner impact-of | Quels services dépendent de transactionhistory ? Il faut inclure aussi les dépendances indirectes.
- [scope zh] startup-needs ← pipeline wrong planner impact-of | Quels services le frontend dépend-il ? Il faut inclure aussi les dépendances indirectes.
- [scope zh] dependencies-of ← pipeline wrong planner dependents-of | Quels sont les services qui dépendent directement de accounts-db ?
- [scope zh] dependencies-of ← pipeline wrong planner dependencies-of | Je ne veux pas tout l'arbre des dépendances, je veux seulement la couche de dépendance la plus proche de ledgerwriter.
- [scope zh] dependencies-of ← pipeline wrong planner dependents-of | Quels sont les services qui appellent directement transactionhistory ? Ceux qui passent par d'autres services ne sont pas inclus.
- [scope zh] dependencies-of ← pipeline wrong planner dependents-of | Quels sont les services qui appellent directement accounts-db ? Ceux qui passent par d'autres services ne sont pas inclus.
- [scope zh] startup-needs ← pipeline wrong planner dependents-of | Liste complète de l'arbre de dépendance de accounts-db, incluant tous les niveaux de services.
- [scope zh] startup-needs ← pipeline wrong planner dependents-of|dependencies-of | Tous les services dont accounts-db dépend, ainsi que toutes les dépendances de ces services.
- [scope zh] startup-needs ← pipeline wrong planner impact-of | Tous les services dont userservice dépend, ainsi que toutes les dépendances de ces services.
- [scope zh] startup-needs ← pipeline wrong planner dependencies-of | Trouver récursivement tous les services utilisés par contacts.
- [scope zh] startup-needs ← pipeline wrong planner dependencies-of | Trouve récursivement tous les services utilisés par balancereader.
- [scope zh] startup-needs ← pipeline wrong planner impact-of | En partant de userservice, quels services seront finalement impliqués dans la chaîne d'appels ?
- [scope zh] startup-needs ← pipeline wrong planner impact-of | Quels services sont finalement impliqués lorsque contacts appelle en chaîne ?
- [scope zh] startup-needs ← pipeline wrong planner impact-of | Ce ne sont pas seulement les appels directs de balancereader, mais aussi ceux indirectement utilisés via d'autres services.
- [scope zh] startup-needs ← pipeline wrong planner impact-of | Ce ne sont pas seulement les appels directs à ledger-db, mais aussi ceux qui l'utilisent indirectement via d'autres services.
- [scope zh] impact-of ← pipeline wrong planner impact-of | Tous les services qui dépendent directement ou indirectement de transactionhistory.
- [scope zh] impact-of ← pipeline wrong planner dependents-of | Les appelants de balancereader, ainsi que les appelants de ces appelants, en remontant toute la chaîne.
- [scope zh] impact-of ← pipeline wrong planner dependents-of | Lister récursivement tous les services qui dépendent de ledger-db.
- [scope zh] impact-of ← pipeline wrong planner dependents-of | Lister récursivement tous les services qui dépendent de contacts.
- [scope zh] impact-of ← pipeline wrong planner dependents-of | Quels sont tous les services sur toute la chaîne qui appelle jusqu'à userservice ?
- [scope zh] impact-of ← pipeline wrong planner startup-needs | Quels sont tous les services dans toute la chaîne qui appelle jusqu'à balancereader ?
- [scope zh] startup-needs ← pipeline wrong planner dependencies-of|impact-of | Quels services sont appelés par ts-payment-service ? Veuillez également lister tous ceux qu'ils appellent à leur tour.
- [scope zh] startup-needs ← pipeline wrong planner dependencies-of | Quels services sont appelés par ts-food-service ? Veuillez également lister tous ceux qu'ils appellent à leur tour.
- [scope zh] startup-needs ← pipeline wrong planner impact-of | Quels services dépendent de ts-payment-service ? Les dépendances indirectes doivent également être prises en compte.
- [scope zh] dependencies-of ← pipeline wrong planner dependents-of | Quels services dépendent directement de ts-station-service ?
- [scope zh] startup-needs ← pipeline wrong planner impact-of | Quels services dépendent de ts-station-service, y compris indirectement ?
- [scope zh] impact-of ← pipeline wrong planner impact-of | Quels services appellent directement ou indirectement ts-basic-service ?
- [scope zh] impact-of ← pipeline wrong planner dependents-of|impact-of | Quels services appellent directement ou indirectement ts-notification-service ?
- [scope zh] impact-of ← pipeline wrong planner impact-of | Les services qui dépendent de ts-route-service, pas seulement les voisins directs, mais toute la chaîne.
- [scope zh] impact-of ← pipeline wrong planner impact-of | Les services qui dépendent de ts-payment-service, pas seulement les voisins directs, mais toute la chaîne.
- [scope zh] dependencies-of ← pipeline wrong planner dependents-of | Quels sont les services directement dépendants de ts-order-service ?
- [scope zh] startup-needs ← pipeline wrong planner dependencies-of | Liste complète de l'arbre de dépendance de ts-food-service, incluant tous les niveaux de services.
- [scope zh] startup-needs ← pipeline wrong planner dependencies-of | Liste complète de l'arbre de dépendance de ts-basic-service, incluant tous les niveaux de services.
- [scope zh] startup-needs ← pipeline wrong planner impact-of | Tous les services dont ts-route-service dépend, ainsi que toutes les dépendances de ces services.
- [scope zh] startup-needs ← pipeline wrong planner impact-of | Tous les services dont ts-ui-dashboard dépend, ainsi que toutes les dépendances de ces services.
- [scope zh] startup-needs ← pipeline wrong planner dependencies-of|impact-of | Trouve récursivement tous les services utilisés par ts-food-service.
- [scope zh] startup-needs ← pipeline wrong planner dependencies-of|impact-of | Trouve récursivement tous les services utilisés par ts-notification-service.
- [scope zh] startup-needs ← pipeline wrong planner impact-of | En partant de ts-station-service, quels sont tous les services impliqués dans la chaîne d'appels jusqu'à la fin ?
- [scope zh] startup-needs ← pipeline wrong planner impact-of | En partant de ts-food-service, quels services seront finalement impliqués dans la chaîne d'appels ?
- [scope zh] startup-needs ← pipeline wrong planner impact-of | Il ne s'agit pas seulement des appels directs à ts-basic-service, mais aussi de ceux qui l'utilisent indirectement via d'autres services.
- [scope zh] startup-needs ← pipeline wrong planner impact-of | Ce ne sont pas seulement les appels directs de ts-auth-service, mais aussi ceux indirectement utilisés via d'autres services.
- [scope zh] impact-of ← pipeline wrong planner impact-of | Tous les services qui dépendent directement ou indirectement de ts-price-service.
- [scope zh] impact-of ← pipeline wrong planner impact-of | Tous les services qui dépendent directement ou indirectement de ts-route-service.
- [scope zh] impact-of ← pipeline wrong planner dependents-of | Les appelants de ts-preserve-service, ainsi que les appelants de ces appelants, en remontant toute la chaîne.
- [scope zh] impact-of ← pipeline wrong planner dependents-of | Lister récursivement tous les services qui dépendent de ts-payment-service.
- [scope zh] impact-of ← pipeline wrong planner dependents-of | Lister récursivement tous les services qui dépendent de ts-seat-service.
- [scope zh] impact-of ← pipeline wrong planner dependents-of | Quels sont tous les services dans la chaîne complète qui appelle jusqu'à ts-basic-service ?
- [scope zh] impact-of ← pipeline wrong planner dependents-of | Quels sont tous les services dans toute la chaîne qui appelle jusqu'à ts-seat-service ?


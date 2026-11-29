# Answers over a long graph result

- model: `gpt-4.1-mini`; a result is long past 15 entries
- `before` = the reply written over the results alone; `reply` = the reply written knowing the tool attaches the complete list; `reply + file` = that reply with the attached `query-results.md`, which is what the thread receives
- archive: `docs/experiments/archives/824657585331372043-1790044430313.json` (GoogleCloudPlatform/bank-of-anthos, runtime, 12 edges) — 0 hold-out questions with a long result
- archive: `docs/experiments/archives/824657585331372043-1790046661712.json` (GoogleCloudPlatform/bank-of-anthos, greenfield, 19 edges) — 2 hold-out questions with a long result
- archive: `docs/experiments/archives/824657585331372043-1788873374309.json` (FudanSELab/train-ticket, greenfield, 66 edges) — 2 hold-out questions with a long result

## Summary (4 questions)

| | recall | F1 |
|---|---|---|
| before | 0.667 | 0.758 |
| reply alone | 0.667 | 0.750 |
| reply + file | 1.000 | 1.000 |

Lowest recall — before 0.26, reply + file 1.00. The reply says the complete list is in the attached file in 4 of 4.

`reply + file` reaches the gold set by construction wherever the gold query is the one that was run — the file is the engine's own result. What the run can show against the change: a reply that no longer says where the rest is, or one that presents its examples as the whole list.

| project | question | queries | entries | gold nodes | recall before | recall reply | recall reply + file | precision before → reply + file | chars before → reply |
|---|---|---|---|---|---|---|---|---|---|
| bank-of-anthos | 這次導流量後還有幾條宣告的邊是空的？ | [uncovered(), unobserved-edges()] | 36 | 12 | 0.50 | 1.00 | 1.00 | 1.00 → 1.00 | 299 → 781 |
| bank-of-anthos | which dependencies are still waiting for a request to cross them? | [uncovered(), unobserved-edges()] | 36 | 12 | 1.00 | 1.00 | 1.00 | 1.00 → 1.00 | 1269 → 963 |
| train-ticket | 有哪些依賴關係目前還缺流量佐證？ | [uncovered(), unobserved-edges()] | 126 | 42 | 0.26 | 0.33 | 1.00 | 1.00 → 1.00 | 436 → 575 |
| train-ticket | give me the edges no request has touched yet | [uncovered(), unobserved-edges()] | 126 | 42 | 0.90 | 0.33 | 1.00 | 1.00 → 1.00 | 3086 → 717 |

## Every reply

### 這次導流量後還有幾條宣告的邊是空的？

**before** (recall 0.50)

> 這次分析是 greenfield（靜態）模式，沒有執行期流量導入，也沒有 Istio 觀察到任何呼叫。
> 
> 因此，所有 19 條宣告的邊都是未被執行期流量覆蓋的（空的），包括：
> 
> - 7 條服務間同步 HTTP 呼叫邊（如 frontend -> ledgerwriter 等）
> - 10 條資料庫連線邊（如 userservice -> accounts-db 等）
> - 2 條 loadgenerator -> frontend 和資料庫 -> postgresql 邊
> 
> 總結：
> 
> - 宣告但未被流量觸發的邊數量：19 條（全部空的）
> 
> 這是因為沒有執行期流量導入，所有邊都是宣告中未被驗證的。

**reply** (recall 1.00; says the rest is in the file)

> 這次分析是 greenfield 模式，沒有執行期流量導入，因此所有宣告的邊都沒有被執行期觀察到，總共有 19 條宣告但未觀察到的邊（unobserved edges），詳列如下：
> 
> - ledgerwriter -> balancereader
> - frontend -> ledgerwriter
> - frontend -> userservice
> - frontend -> balancereader
> - frontend -> transactionhistory
> - frontend -> contacts
> - userservice -> accounts-db (資料庫邊)
> - contacts -> accounts-db (資料庫邊)
> - ledgerwriter -> ledger-db (資料庫邊)
> - transactionhistory -> ledger-db (資料庫邊)
> - balancereader -> ledger-db (資料庫邊)
> - userservice -> accountsdb (資料庫邊)
> - contacts -> accountsdb (資料庫邊)
> - ledgerwriter -> ledgerdb (資料庫邊)
> - balancereader -> ledgerdb (資料庫邊)
> - transactionhistory -> ledgerdb (資料庫邊)
> - loadgenerator -> frontend
> - accounts-db -> postgresql (資料庫邊)
> - ledger-db -> postgresql (資料庫邊)
> 
> 這些邊都是宣告在程式碼或文件中，但沒有被執行期流量觸發。詳細的信心、證據和來源可參考附加的 query-results.md 檔案。

### which dependencies are still waiting for a request to cross them?

**before** (recall 1.00)

> All dependencies in this report are declared in code or documentation but have not been observed at runtime because this is a greenfield (static) analysis with no traffic driven. Therefore, every dependency edge is still waiting for a request to cross it.
> 
> Specifically, these 19 edges are declared but unobserved (waiting for runtime requests):
> 
> - ledgerwriter -> balancereader (sync-http)
> - frontend -> ledgerwriter (sync-http)
> - frontend -> userservice (sync-http)
> - frontend -> balancereader (sync-http)
> - frontend -> transactionhistory (sync-http)
> - frontend -> contacts (sync-http)
> - loadgenerator -> frontend (sync-http)
> - userservice -> accounts-db (database)
> - contacts -> accounts-db (database)
> - ledgerwriter -> ledger-db (database)
> - transactionhistory -> ledger-db (database)
> - balancereader -> ledger-db (database)
> - userservice -> accountsdb (database)
> - contacts -> accountsdb (database)
> - ledgerwriter -> ledgerdb (database)
> - balancereader -> ledgerdb (database)
> - transactionhistory -> ledgerdb (database)
> - accounts-db -> postgresql (database)
> - ledger-db -> postgresql (database)
> 
> All these edges have "runtime observed: no" status, meaning no runtime request has crossed them yet. This is due to the static greenfield mode with no runtime traffic.

**reply** (recall 1.00; says the rest is in the file)

> There are 19 dependencies declared in code/docs but not yet observed at runtime (waiting for a request to cross them):
> 
> - ledgerwriter -> balancereader (sync-http)
> - frontend -> ledgerwriter (sync-http)
> - frontend -> userservice (sync-http)
> - frontend -> balancereader (sync-http)
> - frontend -> transactionhistory (sync-http)
> - frontend -> contacts (sync-http)
> - loadgenerator -> frontend (sync-http)
> - userservice -> accounts-db (db)
> - contacts -> accounts-db (db)
> - ledgerwriter -> ledger-db (db)
> - transactionhistory -> ledger-db (db)
> - balancereader -> ledger-db (db)
> - userservice -> accountsdb (db)
> - contacts -> accountsdb (db)
> - ledgerwriter -> ledgerdb (db)
> - balancereader -> ledgerdb (db)
> - transactionhistory -> ledgerdb (db)
> - accounts-db -> postgresql (db)
> - ledger-db -> postgresql (db)
> 
> All these edges are declared but have no runtime invocation evidence yet.
> 
> The attached file `query-results.md` has full details with provenance and confidence.

### 有哪些依賴關係目前還缺流量佐證？

**before** (recall 0.26)

> 本報告是在 greenfield（靜態）模式下執行，沒有執行期流量觀察，因此所有依賴關係都缺乏流量佐證。具體來說：
> 
> - 共有 66 條依賴邊是「宣告於程式碼或文件中，但未被執行期觀察到」。
> - 這些依賴包含服務間的同步 HTTP 呼叫、資料庫連線及非同步訊息佇列使用。
> - 例如：ts-gateway-service -> ts-admin-basic-info-service、ts-travel-plan-service -> ts-seat-service、ts-preserve-service -> ts-basic-service、ts-inside-payment-service -> ts-payment-service、ts-notification-service -> mysql、ts-notification-service -> rabbitmq 等。
> 
> 總結：目前所有宣告的依賴關係均缺乏執行期流量佐證，因為本次分析未包含執行期流量資料。

**reply** (recall 0.33; says the rest is in the file)

> 本報告是在 greenfield（靜態）模式下執行，沒有執行期流量觀察，因此所有 66 條服務間依賴邊都是「宣告於程式碼或文件中，但未被執行期流量觀察到」，即缺乏流量佐證。
> 
> 這些缺流量佐證的依賴關係包括（部分示例）：
> - ts-admin-basic-info-service -> ts-contacts-service
> - ts-travel-plan-service -> ts-seat-service
> - ts-travel-plan-service -> ts-route-plan-service
> - ts-preserve-service -> ts-basic-service
> - ts-inside-payment-service -> ts-payment-service
> - ts-gateway-service -> ts-admin-basic-info-service
> - ts-delivery-service -> mysql（資料庫依賴）
> - ts-notification-service -> rabbitmq（訊息佇列依賴）
> 
> 完整清單共 66 條，涵蓋同步 HTTP 呼叫、資料庫連線及非同步訊息等，詳見附加的 query-results.md 檔案。
> 
> 簡言之，目前所有宣告的依賴都缺乏執行期流量佐證。

### give me the edges no request has touched yet

**before** (recall 0.90)

> Since this is a greenfield (static) analysis with no runtime traffic observed, all edges are unobserved at runtime. Here are some examples of edges that no request has touched yet (all are declared in code/docs but not runtime-observed):
> 
> - ts-admin-basic-info-service -> ts-contacts-service
> - ts-travel-plan-service -> ts-seat-service
> - ts-travel-plan-service -> ts-route-plan-service
> - ts-travel-plan-service -> ts-travel-service
> - ts-travel-plan-service -> ts-travel2-service
> - ts-route-plan-service -> ts-travel-service
> - ts-route-plan-service -> ts-travel2-service
> - ts-preserve-service -> ts-basic-service
> - ts-preserve-service -> ts-seat-service
> - ts-preserve-service -> ts-travel-service
> - ts-preserve-service -> ts-order-service
> - ts-preserve-service -> ts-food-service
> - ts-preserve-service -> ts-consign-service
> - ts-wait-order-service -> ts-preserve-service
> - ts-rebook-service -> ts-seat-service
> - ts-rebook-service -> ts-inside-payment-service
> - ts-inside-payment-service -> ts-payment-service
> - ts-inside-payment-service -> rest-service-external
> - ts-admin-route-service -> ts-route-service
> - ts-admin-route-service -> ts-station-service
> - ts-basic-service -> ts-station-service
> - ts-basic-service -> ts-train-service
> - ts-basic-service -> ts-route-service
> - ts-basic-service -> ts-price-service
> - ts-order-other-service -> ts-station-service
> - ts-travel-service -> ts-basic-service
> - ts-travel-service -> ts-seat-service
> - ts-cancel-service -> ts-notification-service
> - ts-cancel-service -> ts-order-service
> - ts-cancel-service -> ts-order-other-service
> - ts-food-service -> ts-station-food-service
> - ts-preserve-other-service -> ts-basic-service
> - ts-preserve-other-service -> ts-seat-service
> - ts-preserve-other-service -> ts-travel2-service
> - ts-preserve-other-service -> ts-order-other-service
> - ts-preserve-other-service -> ts-food-service
> - ts-preserve-other-service -> ts-consign-service
> - ts-admin-travel-service -> ts-travel-service
> - ts-admin-travel-service -> ts-travel2-service
> - ts-admin-travel-service -> ts-station-service
> - ts-admin-order-service -> ts-order-service
> - ts-admin-order-service -> ts-order-other-service
> - ts-travel2-service -> ts-basic-service
> - ts-travel2-service -> ts-seat-service
> - ts-user-service -> ts-auth-service
> - ts-seat-service -> ts-order-service
> - ts-seat-service -> ts-order-other-service
> - ts-order-service -> ts-station-service
> - ts-voucher-service -> ts-order-service
> - ts-voucher-service -> ts-order-other-service
> - ts-gateway-service -> ts-admin-basic-info-service
> - ts-gateway-service -> ts-admin-order-service
> - ts-gateway-service -> ts-admin-route-service
> - ts-gateway-service -> ts-admin-travel-service
> - ts-gateway-service -> ts-admin-user-service
> - ts-gateway-service -> ts-assurance-service
> - ts-gateway-service -> ts-auth-service
> - ts-delivery-service -> mysql (database edge)
> - ts-food-delivery-service -> mysql (database edge)
> - ts-notification-service -> mysql (database edge)
> 
> All these edges are declared but have no runtime-observed requests yet. This is expected in greenfield mode with no traffic driven.

**reply** (recall 0.33; says the rest is in the file)

> This analysis was done in greenfield mode with no runtime traffic observed, so no edges have been exercised by requests yet. All 66 edges in the graph are declared in code or documentation but unverified by runtime.
> 
> Examples of such edges include:
> - ts-admin-basic-info-service -> ts-contacts-service
> - ts-travel-plan-service -> ts-seat-service
> - ts-preserve-service -> ts-basic-service
> - ts-inside-payment-service -> ts-payment-service
> - ts-gateway-service -> ts-auth-service
> - ts-delivery-service -> mysql (database edge)
> - ts-notification-service -> rabbitmq (async edge)
> 
> The complete list of all 66 unobserved edges is attached as `query-results.md`. Let me know if you want me to show more examples or details.


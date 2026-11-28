# Answers over a long graph result

- model: `gpt-4.1-mini`; a result is long past 15 entries
- `before` = the reply written over the results alone; `reply` = the reply written knowing the tool attaches the complete list; `reply + file` = that reply with the attached `query-results.md`, which is what the thread receives
- archive: `docs/experiments/archives/824657585331372043-1790044430313.json` (GoogleCloudPlatform/bank-of-anthos, runtime, 12 edges) — 0 hold-out questions with a long result
- archive: `docs/experiments/archives/824657585331372043-1790046661712.json` (GoogleCloudPlatform/bank-of-anthos, greenfield, 19 edges) — 2 hold-out questions with a long result
- archive: `docs/experiments/archives/824657585331372043-1788873374309.json` (FudanSELab/train-ticket, greenfield, 66 edges) — 2 hold-out questions with a long result

## Summary (4 questions)

| | recall | F1 |
|---|---|---|
| before | 0.524 | 0.644 |
| reply alone | 0.452 | 0.618 |
| reply + file | 1.000 | 1.000 |

Lowest recall — before 0.24, reply + file 1.00. The reply says the complete list is in the attached file in 4 of 4.

`reply + file` reaches the gold set by construction wherever the gold query is the one that was run — the file is the engine's own result. What the run can show against the change: a reply that no longer says where the rest is, or one that presents its examples as the whole list.

| project | question | queries | entries | gold nodes | recall before | recall reply | recall reply + file | precision before → reply + file | chars before → reply |
|---|---|---|---|---|---|---|---|---|---|
| bank-of-anthos | 這次導流量後還有幾條宣告的邊是空的？ | [uncovered(), unobserved-edges()] | 36 | 12 | 0.50 | 0.42 | 1.00 | 1.00 → 1.00 | 300 → 286 |
| bank-of-anthos | which dependencies are still waiting for a request to cross them? | [uncovered(), unobserved-edges()] | 36 | 12 | 1.00 | 0.58 | 1.00 | 1.00 → 1.00 | 1109 → 832 |
| train-ticket | 有哪些依賴關係目前還缺流量佐證？ | [uncovered(), unobserved-edges()] | 126 | 42 | 0.24 | 0.48 | 1.00 | 1.00 → 1.00 | 384 → 878 |
| train-ticket | give me the edges no request has touched yet | [uncovered(), unobserved-edges()] | 126 | 42 | 0.36 | 0.33 | 1.00 | 1.00 → 1.00 | 789 → 662 |

## Every reply

### 這次導流量後還有幾條宣告的邊是空的？

**before** (recall 0.50)

> 這次分析是 greenfield（靜態）模式，沒有執行期流量導入，也沒有 Istio 觀察到任何呼叫。
> 
> 因此，所有 19 條宣告的邊都是未被執行期觀察到的（空的），包括：
> 
> - 7 條服務間同步 HTTP 呼叫邊（如 frontend -> ledgerwriter 等）
> - 10 條資料庫連線邊（如 userservice -> accounts-db 等）
> - 2 條 loadgenerator -> frontend 和資料庫 -> postgresql 邊
> 
> 總結：
> 
> - 宣告但未被執行期流量觸發的邊數量：19 條（全部空的）
> 
> 這是因為沒有實際流量導入，所有邊都是宣告中未驗證狀態。

**reply** (recall 0.42; says the rest is in the file)

> 這次導流量後，因為是 greenfield 模式（靜態分析，無執行期流量），所以沒有任何邊被 Istio 觀察到執行期呼叫。
> 
> 具體來說：
> 
> - 宣告但未被執行期觀察到的邊有 19 條（全部宣告但未驗證）。
> - 這些邊包括服務間同步 HTTP 呼叫和資料庫連線。
> - 例如：frontend -> ledgerwriter、userservice -> accounts-db、ledgerwriter -> balancereader 等。
> 
> 總結：所有 19 條宣告的邊都是空的（未被執行期流量觸發）。
> 
> 完整清單可參考附加的 query-results.md 檔案。

### which dependencies are still waiting for a request to cross them?

**before** (recall 1.00)

> Since this is a greenfield (static) run with no runtime traffic observed, all declared dependencies are still waiting for requests to cross them. Specifically, these 19 edges are declared in code/docs but have not been observed at runtime yet:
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
> All these dependencies have usage evidence from code or documentation but no runtime invocation observed yet.

**reply** (recall 0.58; says the rest is in the file)

> This report is from a greenfield (static) run with no runtime traffic or cluster observations. Therefore:
> 
> - All 19 dependencies (edges) in the graph are declared in code or documentation but have NOT been observed at runtime.
> - These edges are "waiting for a request to cross them" in the sense that no runtime invocation has been recorded yet.
> 
> Examples of such unobserved dependencies include:
> - frontend -> ledgerwriter (sync-http)
> - frontend -> userservice (sync-http)
> - ledgerwriter -> balancereader (sync-http)
> - userservice -> accounts-db (database)
> - ledgerwriter -> ledger-db (database)
> - loadgenerator -> frontend (sync-http)
> 
> The complete list of these 19 unobserved edges is attached in the file `query-results.md`. All share the characteristic: declared in code/docs with usage evidence but no runtime observation yet.

### 有哪些依賴關係目前還缺流量佐證？

**before** (recall 0.24)

> 本報告是在 greenfield（靜態）模式下執行，沒有執行期流量觀察，因此所有依賴關係都缺乏流量佐證。具體來說：
> 
> - 共有 66 條邊（服務間同步呼叫、資料庫連線、非同步佇列等）皆為「宣告於程式碼或文件中，但未被執行期觀察到」。
> - 例如：ts-travel-plan-service -> ts-seat-service、ts-preserve-service -> ts-basic-service、ts-gateway-service -> ts-admin-basic-info-service 等。
> - 也包含資料庫連線如 ts-delivery-service -> mysql，以及非同步佇列如 ts-notification-service -> rabbitmq。
> 
> 總結：目前所有依賴關係均缺乏執行期流量佐證，因為本次分析未包含執行期流量資料。

**reply** (recall 0.48; says the rest is in the file)

> 本報告是在 greenfield（靜態）模式下執行，沒有執行期流量觀察，因此所有 66 條邊的依賴關係都是「宣告於程式碼或文件中，但未被執行期流量觀察到」，即缺乏流量佐證。
> 
> 這些缺流量佐證的依賴關係涵蓋多個服務間的同步 HTTP 呼叫與資料庫、訊息佇列等基礎設施依賴，例如：
> 
> - ts-gateway-service 對多個管理服務（如 ts-admin-basic-info-service、ts-admin-order-service、ts-admin-route-service 等）的 gateway_route 依賴
> - ts-travel-plan-service 對 ts-seat-service、ts-route-plan-service、ts-travel-service、ts-travel2-service 的同步呼叫
> - ts-preserve-service 對 ts-basic-service、ts-seat-service、ts-travel-service、ts-order-service 等的同步呼叫
> - ts-inside-payment-service 對 ts-payment-service 及外部 rest-service-external 的呼叫
> - ts-delivery-service、ts-food-delivery-service、ts-notification-service 對 mysql 資料庫的依賴
> - ts-notification-service 與 ts-delivery-service 與 rabbitmq 的非同步依賴
> 
> 以上只是部分範例，完整的 66 條缺流量佐證依賴關係清單已附於本報告的 `query-results.md` 檔案中。
> 
> 總結：
> - 缺流量佐證的依賴關係數量：66 條
> - 共同特點：均為程式碼或文件中宣告，但未被執行期流量觀察到
> - 主要類型：同步 HTTP 呼叫、資料庫連線、訊息佇列非同步依賴
> 
> 若需詳細清單或特定服務的缺流量依賴，請告知。

### give me the edges no request has touched yet

**before** (recall 0.36)

> Since this is a greenfield (static) analysis with no runtime traffic observed, all edges are unobserved by runtime requests. Specifically, there are 66 edges declared in code or documentation but not exercised by any runtime request.
> 
> Examples include (all are declared but unverified):
> - ts-admin-basic-info-service -> ts-contacts-service
> - ts-travel-plan-service -> ts-seat-service
> - ts-travel-plan-service -> ts-route-plan-service
> - ts-preserve-service -> ts-basic-service
> - ts-inside-payment-service -> ts-payment-service
> - ts-gateway-service -> ts-auth-service
> - ts-delivery-service -> mysql (database edge)
> - ts-notification-service -> rabbitmq (async edge)
> 
> All edges in this report fall into this category of "declared, unverified" with no runtime requests having touched them yet.

**reply** (recall 0.33; says the rest is in the file)

> This analysis was done in greenfield mode with no runtime traffic or cluster data, so no requests have been observed for any edges. All 66 edges in the graph are declared in code or documentation but unverified by runtime.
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
> All edges are listed in the attached file `query-results.md` for full details.


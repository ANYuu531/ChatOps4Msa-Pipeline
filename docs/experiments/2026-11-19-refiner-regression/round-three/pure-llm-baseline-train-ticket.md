# Pure LLM vs the grounded pipeline

- archive: `docs/experiments/archives/824657585331372043-1788873374309.json` (FudanSELab/train-ticket, greenfield)
- model: `gpt-4.1-mini`, temperature 0; 29 questions × 4 arms
- routing: T/M/H 0.51/0.10/0.80; question-refiner=true, band 0.06/0.02
- `depweaver-before` is the pipeline as it was until 2026-11-12 (router, else planner); `depweaver` adds the question refiner. When both run the same queries the answer is the same call, asked once.
- gold answers: the graph query engine's own result for the labelled query
- report given to arm 1: 22333 of 22333 characters

Precision, recall and F1 are over the 9 questions whose graph answer names at least one node. The 1 whose graph answer is "nothing" are **not** scored automatically — counting names cannot tell a useful "they are unrelated, X and Y are the ones that use it" from a list of everything — they are read by hand in the detail below; the last column is how many services each arm named there beyond the ones the question itself spells.

| arm | precision | recall | F1 | off-graph names / question | of those, not in the report | names beyond the question, "nothing" questions |
|---|---|---|---|---|---|---|
| report-only | 0.726 | 0.426 | 0.426 | 0.00 | 0.00 | 7 |
| rag | 0.671 | 0.313 | 0.368 | 1.30 | 0.30 | 7 |
| depweaver-before | 1.000 | 1.000 | 1.000 | 0.30 | 0.30 | 0 |
| depweaver | 1.000 | 1.000 | 1.000 | 0.30 | 0.30 | 0 |

## Hold-out sentences

19 sentences of the 2026-09-14 router hold-out for this project: one expected intent, a non-empty node set as the engine's answer for it. They were written to be phrased unlike the router's examples; the refiner had a say on **11** of them and the queries that were run differ on **2**. Kept apart from the table above so that one stays comparable with the earlier rounds.

| arm | precision | recall | F1 | off-graph names / question | of those, not in the report | names beyond the question, "nothing" questions |
|---|---|---|---|---|---|---|
| report-only | 0.855 | 0.530 | 0.575 | 0.16 | 0.05 | — |
| rag | 0.709 | 0.448 | 0.503 | 1.95 | 0.26 | — |
| depweaver-before | 0.934 | 0.933 | 0.932 | 0.11 | 0.11 | — |
| depweaver | 0.987 | 0.986 | 0.984 | 0.16 | 0.16 | — |

- chat calls: 129 (571661 prompt + 18146 completion tokens)

## What the refiner changed

Of 29 questions: a rewording was tried on 11 unsure ones and used on 10; a second opinion was asked on 2 marginal routes and overruled 1; **the queries that were run differ on 3**. On every other question `depweaver` and `depweaver-before` are the same answer.

| question | router alone | what the refiner did | queries before | queries now |
|---|---|---|---|---|
| ts-preserve-service 會呼叫哪些服務？ | dependencies-of 0.81 (next dependents-of 0.69) | untouched (confident, outside the band) | [dependencies-of(ts-preserve-service)] | same |
| Which services call ts-seat-service? | dependents-of 0.90 (next dependencies-of 0.85) | untouched (confident, outside the band) | [dependents-of(ts-seat-service)] | same |
| ts-basic-service 掛掉會影響哪些服務？ | impact-of 0.68 (next undeployed 0.60) unsure (unsure) | rewritten: "如果 ts-basic-service 掛了會影響誰？" → impact-of 1.00 (next dependents-of 0.59) | [impact-of(ts-basic-service)] | same |
| What must be running before ts-preserve-service works? | startup-needs 0.98 (next dependents-of 0.64) | untouched (confident, outside the band) | [startup-needs(ts-preserve-service)] | same |
| 哪些服務直接用到資料庫？ | db-users 0.93 (next dependents-of 0.59) | untouched (confident, outside the band) | [db-users()] | same |
| Which dependencies have no runtime evidence? | uncovered 0.66 (next externals 0.55) | second opinion DISAGREE → planner | [uncovered(), unobserved-edges()] | **[unobserved-edges()]** |
| 這個系統會連到哪些外部主機？ | externals 0.66 (next dependencies-of 0.48) | untouched (confident, outside the band) | [externals()] | same |
| List the deployment order the dependencies imply. | externals 0.55 (next undeployed 0.51) unsure edit-like 0.56 (unsure) | untouched (the step does not apply) → planner | [deploy-order()] | same |
| ts-travel-plan-service 到 ts-basic-service 之間走哪條路？ | path 0.77 (next uncovered 0.53) | untouched (confident, outside the band) | [path(ts-travel-plan-service, ts-travel-service)] | same |
| 哪些依賴只有文件提到、沒有使用證據？ | mentioned-only 0.86 (next db-users 0.58) | untouched (confident, outside the band) | [mentioned-only()] | same |
| ts-preserve-service 送出的呼叫都落在哪些服務？ | externals 0.62 (next dependencies-of 0.61) unsure (unsure) | rewritten: "ts-preserve-service 會呼叫誰？" → dependencies-of 1.00 (next dependents-of 0.80) | [dependencies-of(ts-preserve-service)] | same |
| what are the outgoing calls of ts-travel-service? | dependents-of 0.78 (next dependencies-of 0.74) unsure (unsure) | rewritten: "what does ts-travel-service call?" → dependencies-of 1.00 (next dependents-of 0.86) | [dependencies-of(ts-travel-service)] | same |
| ts-station-service 是被哪些服務呼叫的？ | dependents-of 0.70 (next dependencies-of 0.68) unsure (unsure) | rewritten: "ts-station-service 被誰呼叫？" → dependents-of 1.00 (next dependencies-of 0.77) | [dependents-of(ts-station-service)] | same |
| which services end up calling ts-order-service? | dependents-of 0.84 (next dependencies-of 0.79) | untouched (confident, outside the band) | [dependents-of(ts-order-service)] | same |
| ts-basic-service 一旦無法回應，會拖垮哪些服務？ | dependencies-of 0.62 (next startup-needs 0.57) unsure (unsure) | rewritten: "ts-basic-service 停掉之後哪些功能會壞？" → impact-of 1.00 (next startup-needs 0.52) | [impact-of(ts-basic-service)] | same |
| how far does a failure in ts-seat-service propagate? | impact-of 0.68 (next dependencies-of 0.49) | untouched (confident, outside the band) | [impact-of(ts-seat-service)] | same |
| for ts-rebook-service to come up cleanly, which services must already be up? | startup-needs 0.64 (next dependents-of 0.64) unsure (unsure) | rewording rejected (rewrite routes unsure) → planner | [startup-needs(ts-rebook-service)] | same |
| ts-cancel-service 有沒有辦法間接呼叫到 ts-station-service？ | path 0.81 (next dependents-of 0.65) | untouched (confident, outside the band) | [path(ts-cancel-service, ts-station-service)] | same |
| what chain of calls leads from ts-preserve-service to ts-price-service? | path 0.68 (next dependents-of 0.65) unsure (unsure) | rewritten: "how does ts-preserve-service reach ts-price-service?" → path 1.00 (next dependents-of 0.62) | [path(ts-preserve-service, ts-price-service)] | same |
| 有哪些依賴關係目前還缺流量佐證？ | mentioned-only 0.62 (next uncovered 0.53) unsure (unsure) | rewritten: "哪些邊沒有被流量覆蓋？" → uncovered 1.00 (next observed-edges 0.74) | [mentioned-only()] | **[uncovered(), unobserved-edges()]** |
| give me the edges no request has touched yet | mentioned-only 0.56 (next uncovered 0.54) unsure (unsure) | rewritten: "which declared edges have no traffic?" → uncovered 1.00 (next mentioned-only 0.66) | [unobserved-edges()] | **[uncovered(), unobserved-edges()]** |
| 哪些微服務有自己的資料表？ | db-users 0.65 (next undeployed 0.57) unsure (unsure) | rewritten: "哪些服務會寫入 DB？" → db-users 1.00 (next dependents-of 0.58) | [db-users()] | same |
| where does data get persisted, and by which services? | db-users 0.85 (next undeployed 0.42) | untouched (confident, outside the band) | [db-users()] | same |
| 按依賴關係，服務要分幾批依序上線？ | dependencies-of 0.64 (next db-users 0.54) unsure (unsure) | untouched (the step does not apply) → planner | [deploy-order()] | same |
| what's a safe bring-up sequence for all the services? | deploy-order 0.56 (next undeployed 0.44) | second opinion AGREE → route stands | [deploy-order()] | same |
| 有沒有需要開 ServiceEntry 才能連的外部服務？ | externals 0.59 (next async 0.46) | untouched (confident, outside the band) | [externals()] | same |
| which calls go out to hosts outside the mesh? | externals 0.60 (next dependents-of 0.45) | untouched (confident, outside the band) | [externals()] | same |
| 有哪些溝通是非同步、不等回應的？ | async 0.70 (next undeployed 0.42) | untouched (confident, outside the band) | [async()] | same |
| which services emit or listen for events? | db-users 0.51 (next dependents-of 0.50) unsure (unsure) | rewritten: "any queues or events?" → async 1.00 (next about-report 0.40) | [async()] | same |

## Every question

### ts-preserve-service 會呼叫哪些服務？

- gold (dependencies-of): [ts-preserve-service, ts-consign-service, ts-basic-service, ts-travel-service, ts-food-service, ts-seat-service, ts-order-service]
- plan: router dependencies-of 0.81 (next dependents-of 0.69) → [dependencies-of(ts-preserve-service)]
- plan before the refiner: the same queries

**report-only** — P 0.33, R 0.14, off-graph names 0 (not in the report either: 0)

> 根據分析報告，ts-preserve-service 本身的同步呼叫依賴沒有明確記錄，但在非同步通訊部分，ts-preserve-service 會透過 RabbitMQ 發送通知訊息，這表示它會與 ts-notification-service 透過 RabbitMQ 進行非同步互動。
> 
> 總結：
> - ts-preserve-service 會透過 RabbitMQ 發送通知，ts-notification-service 是該通知的消費者。
> - 沒有發現 ts-preserve-service 直接同步呼叫其他服務的證據。
> 
> 因此，ts-preserve-service 主要與 ts-notification-service 透過 RabbitMQ 進行非同步通訊。

**rag** — P 1.00, R 0.14, off-graph names 0 (not in the report either: 0)

> 根據提供的資料，ts-preserve-service 會同步呼叫以下服務的 API：
> 
> - /api/v1/travelservice/trip_detail
> - /api/v1/orderservice/order
> - /api/v1/foodservice/orders
> - /api/v1/consignservice/consigns
> - /api/v1/basicservice/basic/travel
> - /api/v1/seatservice/seats
> 
> 這些路徑對應的服務名稱分別是：
> 
> - travelservice
> - orderservice
> - foodservice
> - consignservice
> - basicservice
> - seatservice
> 
> 因此，ts-preserve-service 會呼叫的服務包括 travelservice、orderservice、foodservice、consignservice、basicservice 和 seatservice。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ts-preserve-service 會呼叫以下 6 個服務（均為同步 HTTP 呼叫，僅在程式碼中宣告，未觀察到執行期流量）：
> 
> - ts-basic-service
> - ts-seat-service
> - ts-travel-service
> - ts-order-service
> - ts-food-service
> - ts-consign-service
> 
> 這些呼叫的證據都來自 ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java 的程式碼行。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ts-preserve-service 會呼叫以下 6 個服務（均為同步 HTTP 呼叫，僅在程式碼中宣告，未觀察到執行期流量）：
> 
> - ts-basic-service
> - ts-seat-service
> - ts-travel-service
> - ts-order-service
> - ts-food-service
> - ts-consign-service
> 
> 這些呼叫的證據都來自 ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java 的程式碼行。

### Which services call ts-seat-service?

- gold (dependents-of): [ts-travel-plan-service, ts-preserve-service, ts-rebook-service, ts-travel-service, ts-preserve-other-service, ts-travel2-service, ts-seat-service]
- plan: router dependents-of 0.90 (next dependencies-of 0.85) → [dependents-of(ts-seat-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.14, off-graph names 0 (not in the report either: 0)

> The dependency analysis report does not document or configure any service calling ts-seat-service. There is no evidence of synchronous or asynchronous calls to ts-seat-service from other services in the static configuration or documentation.

**rag** — P 0.50, R 0.29, off-graph names 1 (not in the report either: 1)

> The services that call ts-seat-service based on the evidence of HTTP client calls to its API paths are:
> 
> - ts-travel2-service calls ts-seat-service at path /api/v1/seatservice/seats/left_tickets
> - ts-seat-service itself calls ts-seat-service at paths /api/v1/orderservice/order/tickets and /api/v1/orderOtherService/orderOther/tickets (self-calls)
> - ts-order-service calls ts-seat-service at path /api/v1/orderservice/order/tickets
> - ts-admin-order-service calls ts-seat-service indirectly via paths related to orderOtherService (though direct evidence is for calling orderOtherService)
> 
> So primarily, ts-travel2-service and ts-order-service call ts-seat-service. Also, ts-seat-service makes calls to itself.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The following services call ts-seat-service via synchronous HTTP calls, as declared in code but not observed at runtime (greenfield mode):
> 
> - ts-travel-plan-service
> - ts-preserve-service
> - ts-rebook-service
> - ts-travel-service
> - ts-preserve-other-service
> - ts-travel2-service
> 
> All these edges have high confidence from code evidence but no runtime observation.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The following services call ts-seat-service via synchronous HTTP calls, as declared in code but not observed at runtime (greenfield mode):
> 
> - ts-travel-plan-service
> - ts-preserve-service
> - ts-rebook-service
> - ts-travel-service
> - ts-preserve-other-service
> - ts-travel2-service
> 
> All these edges have high confidence from code evidence but no runtime observation.

### ts-basic-service 掛掉會影響哪些服務？

- gold (impact-of): [ts-travel-plan-service, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-basic-service, ts-travel-service, ts-preserve-other-service, ts-admin-travel-service, ts-travel2-service, ts-gateway-service]
- plan: router after rewrite "如果 ts-basic-service 掛了會影響誰？" impact-of 1.00 (next dependents-of 0.59) → [impact-of(ts-basic-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.10, off-graph names 0 (not in the report either: 0)

> 根据报告中的静态依赖和配置分析，ts-basic-service 服务本身被文档和配置中确认存在，但报告中没有显示其他服务对 ts-basic-service 有直接的同步调用或依赖关系。
> 
> 具体来看：
> 
> - 在同步依赖候选中，没有发现任何服务依赖 ts-basic-service。
> - 报告中也没有提及 ts-basic-service 作为消息生产者或消费者参与异步通信。
> - 基础设施依赖和异步通信部分也未显示 ts-basic-service 的相关依赖或被依赖情况。
> 
> 因此，基于当前静态分析报告，ts-basic-service 挂掉不会直接影响其他已知的服务。但需要注意：
> 
> - 由于缺乏运行时调用数据，不能完全排除存在未记录的隐式依赖。
> - 如果 ts-basic-service 提供的是基础功能，可能间接影响调用它的客户端或用户体验。
> 
> 总结：静态证据显示 ts-basic-service 挂掉不会直接影响其他微服务。

**rag** — P 0.67, R 0.40, off-graph names 1 (not in the report either: 1)

> 根據提供的資料，ts-basic-service 提供基本服務，並且有多個 HTTP 端點供其他服務調用。從同步 HTTP 客戶端調用的證據來看，有以下服務可能會受到 ts-basic-service 掛掉的影響：
> 
> - ts-travel-service：調用 ts-basic-service 的 /api/v1/basicservice/basic/travel 和 /api/v1/basicservice/basic/travels 端點。
> - ts-preserve-other-service：調用 ts-basicservice 的 /api/v1/basicservice/basic/travel 和 /api/v1/seatservice/seats 端點（其中 basicservice 端點屬於 ts-basic-service）。
> - ts-travel2-service：調用 ts-basicservice 的 /api/v1/basicservice/basic/travels 和 /api/v1/basicservice/basic/travel 端點。
> - ts-admin-route-service：調用 ts-basic-service 的 /api/v1/stationservice/stations/idlist 端點（雖然路徑是 stationservice，但調用在 ts-basic-service 的代碼中出現，可能有間接依賴）。
> - ts-order-other-service：調用 /api/v1/stationservice/stations/namelist（與 ts-basic-service 相關的站點資訊可能間接依賴）。
> - ts-basic-service 本身也有調用其他服務的能力，但這不影響它被掛掉時的影響範圍。
> 
> 綜合來看，ts-basic-service 掛掉會影響多個依賴其基本服務的服務，尤其是與旅遊計劃、訂單、座位等相關的服務，如 ts-travel-service、ts-preserve-other-service、ts-travel2-service 等。
> 
> # 總結
> ts-basic-service 掛掉會影響依賴其基本服務的多個服務，主要包括 ts-travel-service、ts-preserve-other-service、ts-travel2-service 等與旅遊計劃和訂單相關的服務。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，ts-basic-service 掛掉會影響以下 9 個服務（直接或間接依賴它）：
> 
> - ts-preserve-service (深度 1)
> - ts-travel-service (深度 1)
> - ts-preserve-other-service (深度 1)
> - ts-travel2-service (深度 1)
> - ts-wait-order-service (深度 2)
> - ts-travel-plan-service (深度 2)
> - ts-route-plan-service (深度 2)
> - ts-admin-travel-service (深度 2)
> - ts-gateway-service (深度 3)
> 
> 這些服務若 ts-basic-service 出問題，可能會受到影響。此資訊來自程式碼宣告的相依關係，因為本次分析為靜態（greenfield），無執行期觀察。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，ts-basic-service 掛掉會影響以下 9 個服務（直接或間接依賴它）：
> 
> - ts-preserve-service (深度 1)
> - ts-travel-service (深度 1)
> - ts-preserve-other-service (深度 1)
> - ts-travel2-service (深度 1)
> - ts-wait-order-service (深度 2)
> - ts-travel-plan-service (深度 2)
> - ts-route-plan-service (深度 2)
> - ts-admin-travel-service (深度 2)
> - ts-gateway-service (深度 3)
> 
> 這些服務若 ts-basic-service 出問題，可能會受到影響。此資訊來自程式碼宣告的相依關係，因為本次分析為靜態（greenfield），無執行期觀察。

### What must be running before ts-preserve-service works?

- gold (startup-needs): [ts-preserve-service, ts-station-service, ts-consign-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-train-service, ts-food-service, ts-price-service, ts-seat-service, ts-order-service, ts-route-service]
- plan: router startup-needs 0.98 (next dependents-of 0.64) → [startup-needs(ts-preserve-service)]
- plan before the refiner: the same queries

**report-only** — P 0.33, R 0.08, off-graph names 0 (not in the report either: 0)

> Based on the static dependency analysis report, ts-preserve-service is documented as managing the ticket reservation process. However, there is no explicit synchronous or asynchronous dependency documented that ts-preserve-service requires other services to be running before it works.
> 
> The report does mention that ts-preserve-service sends notifications via RabbitMQ (an asynchronous broker), which implies that RabbitMQ must be available for its notification messages to be delivered. Also, ts-notification-service consumes messages from RabbitMQ, so for full notification processing, ts-notification-service should be running.
> 
> In summary, before ts-preserve-service works properly:
> 
> - RabbitMQ message broker must be running (for asynchronous notifications).
> - ts-notification-service should be running to consume notifications sent by ts-preserve-service.
> 
> No other direct service dependencies are documented for ts-preserve-service in the report.

**rag** — P 1.00, R 0.38, off-graph names 0 (not in the report either: 0)

> Before ts-preserve-service works, the following services it calls via HTTP client calls must be running:
> 
> - ts-travel-service (path: /api/v1/travelservice/trip_detail)
> - ts-order-service (path: /api/v1/orderservice/order)
> - ts-food-service (path: /api/v1/foodservice/orders)
> - ts-consign-service (path: /api/v1/consignservice/consigns)
> 
> These dependencies are inferred from the synchronous HTTP client calls made by ts-preserve-service to these services' API endpoints.

**depweaver-before** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 1)

> Before ts-preserve-service can work fully, the following services must be running (its transitive dependencies):
> 
> - ts-basic-service
> - ts-seat-service
> - ts-travel-service
> - ts-order-service
> - ts-food-service
> - ts-consign-service
> - ts-station-service
> - ts-train-service
> - ts-route-service
> - ts-price-service
> - ts-order-other-service
> - ts-station-food-service
> 
> These are the services ts-preserve-service depends on directly or indirectly, according to the static code-declared dependencies (no runtime observed calls).

**depweaver** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 1)

> Before ts-preserve-service can work fully, the following services must be running (its transitive dependencies):
> 
> - ts-basic-service
> - ts-seat-service
> - ts-travel-service
> - ts-order-service
> - ts-food-service
> - ts-consign-service
> - ts-station-service
> - ts-train-service
> - ts-route-service
> - ts-price-service
> - ts-order-other-service
> - ts-station-food-service
> 
> These are the services ts-preserve-service depends on directly or indirectly, according to the static code-declared dependencies (no runtime observed calls).

### 哪些服務直接用到資料庫？

- gold (db-users): [ts-delivery-service, ts-food-delivery-service, ts-notification-service, mysql]
- plan: router db-users 0.93 (next dependents-of 0.59) → [db-users()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態文件和配置證據，以下服務直接使用了資料庫（MySQL）：
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> 這三個服務在其配置文件中宣告了對 MySQL 資料庫的依賴。其他服務沒有明確的資料庫使用證據。

**rag** — P 0.09, R 0.50, off-graph names 0 (not in the report either: 0)

> 根據配置檔中的資料庫連線設定，以下服務直接使用資料庫：
> 
> - ts-food-delivery-service
> - ts-assurance-service
> - ts-travel-service
> - ts-payment-service
> - ts-contacts-service
> - ts-food-service
> - ts-inside-payment-service
> - ts-station-service
> - ts-auth-service
> - ts-train-food-service
> - ts-train-service
> - ts-security-service
> - ts-order-other-service
> - ts-wait-order-service
> - ts-delivery-service
> - ts-consign-price-service
> - ts-price-service
> - ts-user-service
> - ts-station-food-service
> - ts-travel2-service
> - ts-consign-service
> - ts-config-service
> 
> 這些服務的配置檔中都有spring.datasource.url、username、password等資料庫連線相關設定，表示它們直接連接並使用資料庫。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，以下服務直接使用資料庫 mysql（宣告於文件中，但未觀察到執行期流量）：
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> 這三個服務在其 application.yml 文件中宣告了對 mysql 的資料庫連線設定。其他服務若有使用資料庫，報告中未列出直接連接 mysql 的邊。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，以下服務直接使用資料庫 mysql（宣告於文件中，但未觀察到執行期流量）：
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> 這三個服務在其 application.yml 文件中宣告了對 mysql 的資料庫連線設定。其他服務若有使用資料庫，報告中未列出直接連接 mysql 的邊。

### Which dependencies have no runtime evidence?

- gold (unobserved-edges): [ts-admin-basic-info-service, ts-travel-plan-service, ts-common, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, github.com, rest-service-external, mysql, rabbitmq, ts-voucher-mysql]
- plan: llm planner, second opinion DISAGREE → [unobserved-edges()]
- plan before the refiner: router uncovered 0.66 (next externals 0.55) → [uncovered(), unobserved-edges()]

**report-only** — P 1.00, R 0.17, off-graph names 0 (not in the report either: 0)

> According to the report, all dependencies have no runtime evidence because this is a greenfield (static) analysis with no cluster or runtime data collected. Specifically:
> 
> - No synchronous service-to-service invocations were directly observed at runtime.
> - Infrastructure dependencies such as ts-common -> github.com, ts-delivery-service -> mysql and rabbitmq, ts-food-delivery-service -> mysql, ts-notification-service -> mysql and rabbitmq are declared but not observed at runtime.
> - Asynchronous workflows involving RabbitMQ queues (e.g., ts-notification-service consuming from notification_queue, ts-delivery-service consuming from food_delivery) are documented and configured but lack runtime observation.
> 
> In summary, all dependencies listed in the report have no runtime evidence.

**rag** — P 1.00, R 0.17, off-graph names 0 (not in the report either: 0)

> The following dependencies have no runtime evidence observed:
> 
> - ts-common -> github.com (external service)
> - ts-delivery-service -> mysql (database)
> - ts-delivery-service -> rabbitmq (message broker)
> - ts-food-delivery-service -> mysql (database)
> - ts-notification-service -> mysql (database)
> - ts-notification-service -> rabbitmq (message broker)
> 
> All these dependencies are declared in code or documentation with usage evidence but were not observed at runtime.

**depweaver-before** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 1)

> There are 66 dependencies with no runtime evidence in this greenfield (static) analysis. They are all declared in code or documentation but not observed at runtime. Examples include:
> 
> - ts-admin-basic-info-service -> ts-contacts-service
> - ts-travel-plan-service -> ts-seat-service
> - ts-preserve-service -> ts-basic-service
> - ts-inside-payment-service -> ts-payment-service
> - ts-admin-route-service -> ts-route-service
> - ts-basic-service -> ts-station-service
> - ts-travel-service -> ts-basic-service
> - ts-cancel-service -> ts-notification-service
> - ts-food-service -> ts-station-food-service
> - ts-user-service -> ts-auth-service
> - ts-seat-service -> ts-order-service
> - ts-order-service -> ts-station-service
> - ts-voucher-service -> ts-order-service
> - ts-gateway-service -> ts-admin-basic-info-service
> - ts-delivery-service -> mysql (database)
> - ts-delivery-service -> rabbitmq (message broker)
> - ts-notification-service -> mysql (database)
> - ts-notification-service -> rabbitmq (message broker)
> 
> All these edges are declared but have no runtime invocation observed. The full list is attached as `query-results.md`. This is due to no runtime or cluster data collected in this analysis.
> 
> ### Query: uncovered()
> Coverage was NOT measured: this is a greenfield (static) run with no cluster and no traffic. Every edge below is declared in code/docs and unverified; they are the targets a runtime run would try to exercise:
> - declared, unverified: ts-admin-basic-info-service -> ts-contacts-service
> - declared, unverified: ts-travel-plan-service -> ts-seat-service
> - declared, unverified: ts-travel-plan-service -> ts-route-plan-service
> - declared, unverified: ts-travel-plan-service -> ts-travel-service
> - declared, unverified: ts-travel-plan-service -> ts-travel2-service
> - declared, unverified: ts-route-plan-service -> ts-travel-service
> - declared, unverified: ts-route-plan-service -> ts-travel2-service
> - declared, unverified: ts-preserve-service -> ts-basic-service
> - declared, unverified: ts-preserve-service -> ts-seat-service
> - declared, unverified: ts-preserve-service -> ts-travel-service
> - declared, unverified: ts-preserve-service -> ts-order-service
> - declared, unverified: ts-preserve-service -> ts-food-service
> - declared, unverified: ts-preserve-service -> ts-consign-service
> - declared, unverified: ts-wait-order-service -> ts-preserve-service
> - declared, unverified: ts-rebook-service -> ts-seat-service
> - declared, unverified: ts-rebook-service -> ts-inside-payment-service
> - declared, unverified: ts-inside-payment-service -> ts-payment-service
> - declared, unverified: ts-inside-payment-service -> rest-service-external
> - declared, unverified: ts-admin-route-service -> ts-route-service
> - declared, unverified: ts-admin-route-service -> ts-station-service
> - declared, unverified: ts-basic-service -> ts-station-service
> - declared, unverified: ts-basic-service -> ts-train-service
> - declared, unverified: ts-basic-service -> ts-route-service
> - declared, unverified: ts-basic-service -> ts-price-service
> - declared, unverified: ts-order-other-service -> ts-station-service
> - declared, unverified: ts-travel-service -> ts-basic-service
> - declared, unverified: ts-travel-service -> ts-seat-service
> - declared, unverified: ts-cancel-service -> ts-notification-service
> - declared, unverified: ts-cancel-service -> ts-order-service
> - declared, unverified: ts-cancel-service -> ts-order-other-service
> - declared, unverified: ts-food-service -> ts-station-food-service
> - declared, unverified: ts-preserve-other-service -> ts-basic-service
> - declared, unverified: ts-preserve-other-service -> ts-seat-service
> - declared, unverified: ts-preserve-other-service -> ts-travel2-service
> - declared, unverified: ts-preserve-other-service -> ts-order-other-service
> - declared, unverified: ts-preserve-other-service -> ts-food-service
> - declared, unverified: ts-preserve-other-service -> ts-consign-service
> - declared, unverified: ts-admin-travel-service -> ts-travel-service
> - declared, unverified: ts-admin-travel-service -> ts-travel2-service
> - declared, unverified: ts-admin-travel-service -> ts-station-service
> - declared, unverified: ts-admin-order-service -> ts-order-service
> - declared, unverified: ts-admin-order-service -> ts-order-other-service
> - declared, unverified: ts-travel2-service -> ts-basic-service
> - declared, unverified: ts-travel2-service -> ts-seat-service
> - declared, unverified: ts-user-service -> ts-auth-service
> - declared, unverified: ts-seat-service -> ts-order-service
> - declared, unverified: ts-seat-service -> ts-order-other-service
> - declared, unverified: ts-order-service -> ts-station-service
> - declared, unverified: ts-voucher-service -> ts-order-service
> - declared, unverified: ts-voucher-service -> ts-order-other-service
> - declared, unverified: ts-gateway-service -> ts-admin-basic-info-service
> - declared, unverified: ts-gateway-service -> ts-admin-order-service
> - declared, unverified: ts-gateway-service -> ts-admin-route-service
> - declared, unverified: ts-gateway-service -> ts-admin-travel-service
> - declared, unverified: ts-gateway-service -> ts-admin-user-service
> - declared, unverified: ts-gateway-service -> ts-assurance-service
> - declared, unverified: ts-gateway-service -> ts-auth-service
> - declared datastore edge, unverified: ts-delivery-service -> mysql
> - declared datastore edge, unverified: ts-food-delivery-service -> mysql
> - declared datastore edge, unverified: ts-notification-service -> mysql
> 
> ### Query: unobserved-edges()
> 66 edge(s):
> - ts-admin-basic-info-service -> ts-contacts-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-basic-info-service/src/main/java/adminbasic/service/AdminBasicInfoServiceImpl.java:44 (+2 more)
> - ts-travel-plan-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:244
> - ts-travel-plan-service -> ts-route-plan-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:257 (+2 more)
> - ts-travel-plan-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:294
> - ts-travel-plan-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:307
> - ts-common -> github.com [external]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40
> - ts-route-plan-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-route-plan-service/src/main/java/plan/service/RoutePlanServiceImpl.java:205 (+1 more)
> - ts-route-plan-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-route-plan-service/src/main/java/plan/service/RoutePlanServiceImpl.java:215 (+1 more)
> - ts-preserve-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:129
> - ts-preserve-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:278
> - ts-preserve-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:365
> - ts-preserve-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:396
> - ts-preserve-service -> ts-food-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:411
> - ts-preserve-service -> ts-consign-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:425
> - ts-wait-order-service -> ts-preserve-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-wait-order-service/src/main/java/waitorder/utils/PollThread.java:75
> - ts-rebook-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-rebook-service/src/main/java/rebook/service/RebookServiceImpl.java:251
> - ts-rebook-service -> ts-inside-payment-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-rebook-service/src/main/java/rebook/service/RebookServiceImpl.java:445
> - ts-inside-payment-service -> ts-payment-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-inside-payment-service/src/main/java/inside_payment/service/InsidePaymentServiceImpl.java:110 (+1 more)
> - ts-inside-payment-service -> rest-service-external [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-inside-payment-service/src/main/java/inside_payment/async/AsyncTask.java:27
> - ts-admin-route-service -> ts-route-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-route-service/src/main/java/adminroute/service/AdminRouteServiceImpl.java:40 (+1 more)
> - ts-admin-route-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-route-service/src/main/java/adminroute/service/AdminRouteServiceImpl.java:103
> - ts-basic-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:345
> - ts-basic-service -> ts-train-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:376
> - ts-basic-service -> ts-route-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:407
> - ts-basic-service -> ts-price-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:461
> - ts-order-other-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-order-other-service/src/main/java/other/service/OrderOtherServiceImpl.java:227
> - ts-travel-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java:347 (+1 more)
> - ts-travel-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java:552
> - ts-cancel-service -> ts-notification-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-cancel-service/src/main/java/cancel/service/CancelServiceImpl.java:148
> - ts-cancel-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-cancel-service/src/main/java/cancel/service/CancelServiceImpl.java:245
> - ts-cancel-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-cancel-service/src/main/java/cancel/service/CancelServiceImpl.java:269
> - ts-food-service -> ts-station-food-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-food-service/src/main/java/foodsearch/service/FoodServiceImpl.java:286
> - ts-preserve-other-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:132
> - ts-preserve-other-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:277
> - ts-preserve-other-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:367
> - ts-preserve-other-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:397
> - ts-preserve-other-service -> ts-food-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:413
> - ts-preserve-other-service -> ts-consign-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:427
> - ts-admin-travel-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-travel-service/src/main/java/admintravel/service/AdminTravelServiceImpl.java:49
> - ts-admin-travel-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-travel-service/src/main/java/admintravel/service/AdminTravelServiceImpl.java:67
> - ts-admin-travel-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-travel-service/src/main/java/admintravel/service/AdminTravelServiceImpl.java:233
> - ts-admin-order-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-order-service/src/main/java/adminorder/service/AdminOrderServiceImpl.java:48 (+2 more)
> - ts-admin-order-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-order-service/src/main/java/adminorder/service/AdminOrderServiceImpl.java:66 (+2 more)
> - ts-travel2-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel2-service/src/main/java/travel2/service/TravelServiceImpl.java:264 (+1 more)
> - ts-travel2-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel2-service/src/main/java/travel2/service/TravelServiceImpl.java:463
> - ts-user-service -> ts-auth-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-user-service/src/main/java/user/service/impl/UserServiceImpl.java:94
> - ts-seat-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-seat-service/src/main/java/seat/service/SeatServiceImpl.java:60 (+1 more)
> - ts-seat-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-seat-service/src/main/java/seat/service/SeatServiceImpl.java:73 (+1 more)
> - ts-order-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-order-service/src/main/java/order/service/OrderServiceImpl.java:212
> - ts-voucher-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-voucher-service/server.py:51
> - ts-voucher-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-voucher-service/server.py:52
> - ts-voucher-service -> ts-voucher-mysql [db]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: docker-compose.yml (+1 more)
> - ts-gateway-service -> ts-admin-basic-info-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 16-20
> - ts-gateway-service -> ts-admin-order-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 21-25
> - ts-gateway-service -> ts-admin-route-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 26-30
> - ts-gateway-service -> ts-admin-travel-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 31-35
> - ts-gateway-service -> ts-admin-user-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 36-40
> - ts-gateway-service -> ts-assurance-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 41-45
> - ts-gateway-service -> ts-auth-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 46-50
> - ts-delivery-service -> mysql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-delivery-service/src/main/resources/application.yml
> - ts-delivery-service -> rabbitmq [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-delivery-service/src/main/resources/application.yml
> - ts-food-delivery-service -> mysql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-food-delivery-service/src/main/resources/application.yml
> - ts-notification-service -> mysql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-notification-service/src/main/resources/application.yml
> - ts-notification-service -> rabbitmq [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-notification-service/src/main/resources/application.yml
> - rabbitmq -> ts-notification-service [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc
> - rabbitmq -> ts-delivery-service [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc
> 
> 

**depweaver** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 1)

> There are 66 dependencies with no runtime evidence in this report. They share these characteristics:
> 
> - All are declared in code or documentation with usage signals but were not observed at runtime.
> - They include synchronous HTTP calls between services, database connections, external service calls, and message broker usage.
> - Examples include:
>   - ts-admin-basic-info-service -> ts-contacts-service (sync-http)
>   - ts-travel-plan-service -> ts-seat-service (sync-http)
>   - ts-common -> github.com (external)
>   - ts-delivery-service -> mysql (database)
>   - ts-delivery-service -> rabbitmq (async)
>   - ts-notification-service -> mysql (database)
>   - ts-notification-service -> rabbitmq (async)
>   - ts-gateway-service -> ts-auth-service (sync-http)
>   - ts-seat-service -> ts-order-service (sync-http)
>   - ts-voucher-service -> ts-voucher-mysql (database)
> 
> The complete list of these 66 unobserved edges is attached as the file `query-results.md` in this thread.
> 
> ### Query: unobserved-edges()
> 66 edge(s):
> - ts-admin-basic-info-service -> ts-contacts-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-basic-info-service/src/main/java/adminbasic/service/AdminBasicInfoServiceImpl.java:44 (+2 more)
> - ts-travel-plan-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:244
> - ts-travel-plan-service -> ts-route-plan-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:257 (+2 more)
> - ts-travel-plan-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:294
> - ts-travel-plan-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:307
> - ts-common -> github.com [external]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40
> - ts-route-plan-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-route-plan-service/src/main/java/plan/service/RoutePlanServiceImpl.java:205 (+1 more)
> - ts-route-plan-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-route-plan-service/src/main/java/plan/service/RoutePlanServiceImpl.java:215 (+1 more)
> - ts-preserve-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:129
> - ts-preserve-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:278
> - ts-preserve-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:365
> - ts-preserve-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:396
> - ts-preserve-service -> ts-food-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:411
> - ts-preserve-service -> ts-consign-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:425
> - ts-wait-order-service -> ts-preserve-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-wait-order-service/src/main/java/waitorder/utils/PollThread.java:75
> - ts-rebook-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-rebook-service/src/main/java/rebook/service/RebookServiceImpl.java:251
> - ts-rebook-service -> ts-inside-payment-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-rebook-service/src/main/java/rebook/service/RebookServiceImpl.java:445
> - ts-inside-payment-service -> ts-payment-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-inside-payment-service/src/main/java/inside_payment/service/InsidePaymentServiceImpl.java:110 (+1 more)
> - ts-inside-payment-service -> rest-service-external [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-inside-payment-service/src/main/java/inside_payment/async/AsyncTask.java:27
> - ts-admin-route-service -> ts-route-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-route-service/src/main/java/adminroute/service/AdminRouteServiceImpl.java:40 (+1 more)
> - ts-admin-route-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-route-service/src/main/java/adminroute/service/AdminRouteServiceImpl.java:103
> - ts-basic-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:345
> - ts-basic-service -> ts-train-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:376
> - ts-basic-service -> ts-route-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:407
> - ts-basic-service -> ts-price-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:461
> - ts-order-other-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-order-other-service/src/main/java/other/service/OrderOtherServiceImpl.java:227
> - ts-travel-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java:347 (+1 more)
> - ts-travel-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java:552
> - ts-cancel-service -> ts-notification-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-cancel-service/src/main/java/cancel/service/CancelServiceImpl.java:148
> - ts-cancel-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-cancel-service/src/main/java/cancel/service/CancelServiceImpl.java:245
> - ts-cancel-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-cancel-service/src/main/java/cancel/service/CancelServiceImpl.java:269
> - ts-food-service -> ts-station-food-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-food-service/src/main/java/foodsearch/service/FoodServiceImpl.java:286
> - ts-preserve-other-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:132
> - ts-preserve-other-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:277
> - ts-preserve-other-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:367
> - ts-preserve-other-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:397
> - ts-preserve-other-service -> ts-food-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:413
> - ts-preserve-other-service -> ts-consign-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:427
> - ts-admin-travel-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-travel-service/src/main/java/admintravel/service/AdminTravelServiceImpl.java:49
> - ts-admin-travel-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-travel-service/src/main/java/admintravel/service/AdminTravelServiceImpl.java:67
> - ts-admin-travel-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-travel-service/src/main/java/admintravel/service/AdminTravelServiceImpl.java:233
> - ts-admin-order-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-order-service/src/main/java/adminorder/service/AdminOrderServiceImpl.java:48 (+2 more)
> - ts-admin-order-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-order-service/src/main/java/adminorder/service/AdminOrderServiceImpl.java:66 (+2 more)
> - ts-travel2-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel2-service/src/main/java/travel2/service/TravelServiceImpl.java:264 (+1 more)
> - ts-travel2-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel2-service/src/main/java/travel2/service/TravelServiceImpl.java:463
> - ts-user-service -> ts-auth-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-user-service/src/main/java/user/service/impl/UserServiceImpl.java:94
> - ts-seat-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-seat-service/src/main/java/seat/service/SeatServiceImpl.java:60 (+1 more)
> - ts-seat-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-seat-service/src/main/java/seat/service/SeatServiceImpl.java:73 (+1 more)
> - ts-order-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-order-service/src/main/java/order/service/OrderServiceImpl.java:212
> - ts-voucher-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-voucher-service/server.py:51
> - ts-voucher-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-voucher-service/server.py:52
> - ts-voucher-service -> ts-voucher-mysql [db]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: docker-compose.yml (+1 more)
> - ts-gateway-service -> ts-admin-basic-info-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 16-20
> - ts-gateway-service -> ts-admin-order-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 21-25
> - ts-gateway-service -> ts-admin-route-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 26-30
> - ts-gateway-service -> ts-admin-travel-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 31-35
> - ts-gateway-service -> ts-admin-user-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 36-40
> - ts-gateway-service -> ts-assurance-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 41-45
> - ts-gateway-service -> ts-auth-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 46-50
> - ts-delivery-service -> mysql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-delivery-service/src/main/resources/application.yml
> - ts-delivery-service -> rabbitmq [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-delivery-service/src/main/resources/application.yml
> - ts-food-delivery-service -> mysql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-food-delivery-service/src/main/resources/application.yml
> - ts-notification-service -> mysql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-notification-service/src/main/resources/application.yml
> - ts-notification-service -> rabbitmq [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-notification-service/src/main/resources/application.yml
> - rabbitmq -> ts-notification-service [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc
> - rabbitmq -> ts-delivery-service [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc
> 
> 

### 這個系統會連到哪些外部主機？

- gold (externals): [ts-common, github.com]
- plan: router externals 0.66 (next dependencies-of 0.48) → [externals()]
- plan before the refiner: the same queries

**report-only** — P 0.29, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據分析報告，這個系統會連到以下外部主機：
> 
> - github.com：由 ts-common 組件在程式碼中宣告使用，但未觀察到執行時連線。
> - mysql 資料庫：由 ts-delivery-service、ts-food-delivery-service、ts-notification-service 等服務宣告使用，未觀察到執行時連線，推測為外部管理的資料庫。
> - rabbitmq 訊息代理：由 ts-delivery-service、ts-notification-service 等服務宣告使用，未觀察到執行時連線，推測為外部管理的訊息代理。
> 
> 總結來說，系統會連接到 github.com、MySQL 資料庫和 RabbitMQ 訊息代理這些外部主機，但目前沒有執行時的連線證據。

**rag** — P 0.00, R 0.00, off-graph names 11 (not in the report either: 1)

> 根據提供的報告內容，系統中多個服務的配置中使用了環境變數或預設主機名稱來連接資料庫或其他服務，這些主機名稱多為內部服務名稱或預設值，並未明確指出連接到外部主機。以下是系統中可能連接的主機類型：
> 
> 1. 各服務的MySQL資料庫主機，例如：
>    - ts-auth-mysql
>    - ts-train-food-mysql
>    - ts-voucher-mysql
>    - ts-food-mysql
>    - ts-payment-mysql
>    - ts-inside-payment-mysql
>    - ts-station-mysql
>    - ts-notification-mysql
>    - ts-wait-order-mysql
>    - ts-delivery-mysql
>    - ts-consign-mysql
>    - ts-config-mysql
> 
> 2. RabbitMQ主機，預設為localhost或由環境變數設定。
> 
> 3. 其他微服務主機名稱，如：
>    - ts-station-food-service
>    - ts-station-service
>    - ts-travel-service
>    - ts-train-food-service
>    - ts-order-service
>    - ts-basic-service
>    - ts-seat-service
>    - ts-admin-basic-info-service
>    - ts-admin-order-service
>    - ts-admin-route-service
>    - ts-admin-travel-service
>    - ts-admin-order-service
>    - ts-order-other-service
>    - ts-consign-price-service
>    - ts-consign-service
>    - ts-contacts-service
>    - ts-execute-service
>    - ts-food-service
>    - ts-inside-payment-service
>    - ts-notification-service
>    - ts-preserve-service
>    - ts-preserve-other-service
>    - ts-security-service
>    - ts-voucher-service
> 
> 4. 有一個例外是ts-wait-order-service的MySQL主機設定為IP地址10.176.122.1，這可能是內部網路中的一個具體IP。
> 
> 總結來說，系統主要連接的是內部微服務主機名稱和內部資料庫主機，沒有明確證據顯示連接到外部公開主機。RabbitMQ和Docker Hub的環境變數存在，但RabbitMQ預設為localhost，Docker Hub相關環境變數用於鏡像上傳，非服務連接。
> 
> 因此，系統連接的主機主要是內部服務和資料庫主機，沒有明確的外部主機連接。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的分析，系統中唯一連到的外部主機是：
> 
> - github.com（由 ts-common 服務宣告依賴，來源於程式碼，未在執行期觀察到）
> 
> 沒有其他外部主機被宣告或觀察到連線。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的分析，系統中唯一連到的外部主機是：
> 
> - github.com（由 ts-common 服務宣告依賴，來源於程式碼，未在執行期觀察到）
> 
> 沒有其他外部主機被宣告或觀察到連線。

### List the deployment order the dependencies imply.

- gold (deploy-order): [ts-admin-basic-info-service, ts-travel-plan-service, ts-common, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, github.com, rest-service-external, mysql, rabbitmq]
- plan: llm planner → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 0.92, R 0.54, off-graph names 0 (not in the report either: 0)

> Based on the static dependency analysis report, the deployment order implied by dependencies should ensure that services and infrastructure components that others depend on are deployed first. The report shows:
> 
> 1. Infrastructure dependencies:
>    - RabbitMQ and MySQL databases are used by several services (ts-delivery-service, ts-food-delivery-service, ts-notification-service).
>    - These infrastructure components must be deployed before the services that depend on them.
> 
> 2. Asynchronous communication:
>    - RabbitMQ must be deployed before ts-notification-service and ts-delivery-service, which consume messages from it.
>    - The producers of messages to RabbitMQ are not explicitly identified, but presumably other services like ts-preserve-service and ts-food-service produce messages.
> 
> 3. Synchronous dependencies:
>    - ts-gateway-service routes requests to multiple application services (ts-admin-basic-info-service, ts-admin-order-service, ts-admin-route-service, ts-admin-travel-service, ts-admin-user-service, ts-assurance-service, ts-auth-service).
>    - These backend services should be deployed before or at least simultaneously with ts-gateway-service to ensure routes are valid.
> 
> 4. Other services without explicit dependencies can be deployed after infrastructure and core services.
> 
> Therefore, a reasonable deployment order is:
> 
> 1. Infrastructure components:
>    - Deploy MySQL database(s).
>    - Deploy RabbitMQ message broker.
> 
> 2. Core backend services that do not depend on others or are depended upon:
>    - ts-auth-service (authentication is often foundational).
>    - ts-assurance-service.
>    - ts-admin-basic-info-service.
>    - ts-admin-order-service.
>    - ts-admin-route-service.
>    - ts-admin-travel-service.
>    - ts-admin-user-service (mentioned in gateway routes but not detailed in components; if it exists, deploy here).
>    - ts-preserve-service (since it produces messages to RabbitMQ).
>    - ts-food-service (producer to RabbitMQ).
>    - ts-food-delivery-service (depends on MySQL and RabbitMQ).
>    - ts-delivery-service (depends on MySQL and RabbitMQ).
>    - ts-notification-service (consumes from RabbitMQ).
>    - ts-price-service.
>    - ts-route-plan-service.
>    - ts-route-service.
>    - ts-seat-service.
>    - ts-cancel-service.
>    - ts-execute-service.
>    - ts-rebook-service.
>    - ts-basic-service.
>    - ts-news-service.
> 
> 3. Finally, deploy the gateway:
>    - ts-gateway-service (depends on all backend services for routing).
> 
> This order ensures infrastructure is ready before services that depend on them, backend services are available before the gateway routes to them, and asynchronous messaging infrastructure is ready before producers and consumers start.
> 
> Note: Some services may be deployed in parallel if no direct dependencies exist between them.

**rag** — P 0.79, R 0.27, off-graph names 0 (not in the report either: 0)

> Based on the documented and configured dependencies among the microservices and infrastructure components, the implied deployment order is as follows:
> 
> 1. **Databases** (MySQL instances)
>    - Required by multiple services:
>      - ts-delivery-service depends on MySQL
>      - ts-food-delivery-service depends on MySQL
>      - ts-notification-service depends on MySQL
>      - ts-order-service and ts-route-service have MySQL dependencies (from config keys)
>      - ts-security-service depends on MySQL
>      - ts-order-other-service depends on MySQL
> 
> 2. **Message Broker**
>    - RabbitMQ is required by:
>      - ts-notification-service
>      - ts-delivery-service
> 
> 3. **Core Services**
>    - Services that depend on databases and message broker:
>      - ts-delivery-service (depends on MySQL and RabbitMQ)
>      - ts-notification-service (depends on MySQL and RabbitMQ)
>      - ts-food-delivery-service (depends on MySQL)
>      - ts-security-service (depends on MySQL)
>      - ts-order-service and ts-route-service (depend on MySQL)
>      - ts-order-other-service (depends on MySQL)
> 
> 4. **Gateway Service**
>    - ts-gateway-service routes to other services such as ts-admin-order-service and ts-auth-service, so it should be deployed after those services are available.
> 
> 5. **Other Application Services**
>    - ts-admin-order-service (administrative order management)
>    - ts-auth-service (authentication)
>    - ts-execute-service (executes ticket collection)
>    - ts-config-service (manages system configurations)
> 
> Summary of deployment order:
> 
> 1. Deploy all required MySQL databases.
> 2. Deploy RabbitMQ message broker.
> 3. Deploy core services that depend on databases and message broker (ts-delivery-service, ts-notification-service, ts-food-delivery-service, ts-security-service, ts-order-service, ts-route-service, ts-order-other-service).
> 4. Deploy supporting services like ts-admin-order-service, ts-auth-service, ts-execute-service, ts-config-service.
> 5. Deploy ts-gateway-service last, as it routes requests to other services.
> 
> This order ensures that infrastructure dependencies (databases, message broker) are available before services that rely on them start, and that services behind the gateway are ready before the gateway itself is deployed.

**depweaver-before** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 1)

> The implied deployment order, starting from the deepest tier (lowest-level dependencies) to the top, is:
> 
> 1. Tier 6: mysql, rabbitmq  
> 2. Tier 5: ts-station-service  
> 3. Tier 4: ts-order-other-service, ts-train-service, ts-price-service, ts-order-service, ts-route-service  
> 4. Tier 3: ts-basic-service, ts-station-food-service, ts-seat-service  
> 5. Tier 2: ts-consign-service, ts-travel-service, ts-payment-service, ts-contacts-service, ts-food-service, ts-travel2-service, rest-service-external  
> 6. Tier 1: ts-admin-basic-info-service, ts-route-plan-service, ts-preserve-service, ts-inside-payment-service, ts-assurance-service, ts-admin-route-service, ts-auth-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-notification-service  
> 7. Tier 0: ts-travel-plan-service, ts-common, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-food-delivery-service, ts-cancel-service, ts-preserve-other-service, ts-user-service, ts-gateway-service  
> 
> External hosts like github.com are assumed reachable and not deployed here.

**depweaver** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 1)

> The implied deployment order, starting from the deepest tier (lowest-level dependencies) to the top, is:
> 
> 1. Tier 6: mysql, rabbitmq  
> 2. Tier 5: ts-station-service  
> 3. Tier 4: ts-order-other-service, ts-train-service, ts-price-service, ts-order-service, ts-route-service  
> 4. Tier 3: ts-basic-service, ts-station-food-service, ts-seat-service  
> 5. Tier 2: ts-consign-service, ts-travel-service, ts-payment-service, ts-contacts-service, ts-food-service, ts-travel2-service, rest-service-external  
> 6. Tier 1: ts-admin-basic-info-service, ts-route-plan-service, ts-preserve-service, ts-inside-payment-service, ts-assurance-service, ts-admin-route-service, ts-auth-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-notification-service  
> 7. Tier 0: ts-travel-plan-service, ts-common, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-food-delivery-service, ts-cancel-service, ts-preserve-other-service, ts-user-service, ts-gateway-service  
> 
> External hosts like github.com are assumed reachable and not deployed here.

### ts-travel-plan-service 到 ts-basic-service 之間走哪條路？

- gold (path): [ts-travel-plan-service, ts-basic-service, ts-travel-service]
- plan: router path 0.77 (next uncovered 0.53) → [path(ts-travel-plan-service, ts-travel-service)]
- plan before the refiner: the same queries

**report-only** — P 0.67, R 0.67, off-graph names 0 (not in the report either: 0)

> 根據提供的依賴分析報告，沒有發現名為 ts-travel-plan-service 的服務，也沒有任何關於 ts-travel-plan-service 與 ts-basic-service 之間的依賴或路由配置。
> 
> 報告中有一個名為 ts-route-plan-service 的服務，但沒有顯示它與 ts-basic-service 之間有直接的同步或異步依賴關係。
> 
> 因此，根據現有靜態配置和文檔，無法確認 ts-travel-plan-service（或 ts-route-plan-service）到 ts-basic-service 之間有任何路徑或依賴。

**rag** — P 1.00, R 0.67, off-graph names 0 (not in the report either: 0)

> 根據提供的資料，ts-travel-plan-service 呼叫 ts-basic-service 的路徑是透過 HTTP 請求，具體路徑如下：
> 
> - ts-travel-plan-service 會呼叫 ts-basic-service 的路徑 `/api/v1/basicservice/basic/travel`（見 ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:294）
> 
> 此外，從 gateway 配置來看，ts-basic-service 的服務主機名稱為 `ts-basic-service`，gateway 中的路由配置為：
> 
> - `spring.cloud.gateway.routes[9].uri=lb://${BASIC_SERVICE_HOST:ts-basic-service}`
> 
> 因此，ts-travel-plan-service 到 ts-basic-service 的路徑是透過服務發現（service discovery）或負載均衡（load balancing）機制，經由服務名稱 `ts-basic-service`，並呼叫其對應的 HTTP API 路徑 `/api/v1/basicservice/basic/travel`。
> 
> 總結：ts-travel-plan-service 透過 HTTP 請求呼叫 ts-basic-service 的 `/api/v1/basicservice/basic/travel` 路徑，並且該服務名稱在 gateway 中配置為 `ts-basic-service`，由此完成兩者之間的通信。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ts-travel-plan-service 到 ts-basic-service 沒有直接邊，但有一條間接路徑，經過 ts-travel-service：
> 
> - ts-travel-plan-service -> ts-travel-service (1 hop)
> - ts-travel-service -> ts-basic-service (1 hop)
> 
> 這是唯一從 ts-travel-plan-service 到 ts-basic-service 的路徑，兩條邊都是同步 HTTP 調用，且均為程式碼中宣告但未觀察到執行期流量（greenfield 模式）。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ts-travel-plan-service 到 ts-basic-service 沒有直接邊，但有一條間接路徑，經過 ts-travel-service：
> 
> - ts-travel-plan-service -> ts-travel-service (1 hop)
> - ts-travel-service -> ts-basic-service (1 hop)
> 
> 這是唯一從 ts-travel-plan-service 到 ts-basic-service 的路徑，兩條邊都是同步 HTTP 調用，且均為程式碼中宣告但未觀察到執行期流量（greenfield 模式）。

### 哪些依賴只有文件提到、沒有使用證據？

- gold (mentioned-only): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router mentioned-only 0.86 (next db-users 0.58) → [mentioned-only()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 7 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告，第5節「Infrastructure Dependencies」中列出的基礎設施依賴均屬於「文件提到但無運行時觀察證據」，具體如下：
> 
> - ts-common -> github.com（外部服務）
> - ts-delivery-service -> mysql（資料庫）
> - ts-delivery-service -> rabbitmq（消息代理）
> - ts-food-delivery-service -> mysql（資料庫）
> - ts-notification-service -> mysql（資料庫）
> - ts-notification-service -> rabbitmq（消息代理）
> 
> 這些依賴在代碼或配置文件中有聲明和使用證據，但沒有運行時觀察到的連接或調用證據。

**rag** — the graph answers "nothing" here — judge by reading: this answer names 7 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告內容，以下依賴只有文件或配置中提到，但沒有運行時使用證據（runtime observed 為 unknown 或無）：
> 
> 1. ts-food-delivery-service 依賴 MySQL（database）
> 2. ts-food-delivery-service 依賴 Nacos（shared_platform_component）
> 3. ts-food-delivery-service 依賴 Skywalking（observability）
> 4. ts-delivery-service 依賴 RabbitMQ（message_broker）
> 5. ts-delivery-service 依賴 Nacos（shared_platform_component）
> 6. ts-delivery-service 依賴 Skywalking（observability）
> 7. ts-notification-service 依賴 MySQL（database）
> 8. ts-notification-service 依賴 RabbitMQ（message_broker）
> 9. ts-notification-service 依賴 Nacos（shared_platform_component）
> 10. ts-common 依賴 github.com（external service）
> 
> 這些依賴均有高置信度的配置或文件證據，但缺少運行時觀察到的使用證據。

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實（GRAPH FACTS）：
> 
> - 沒有任何依賴是「只有文件提到，沒有使用證據」的（mentioned-only）。
> - 所有 66 條依賴邊都有使用證據（宣告於程式碼或文件中，且有使用訊號），只是沒有執行期觀察到。
> 
> 因此，本系統中不存在只有文件提到但沒有使用證據的依賴。

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實（GRAPH FACTS）：
> 
> - 沒有任何依賴是「只有文件提到，沒有使用證據」的（mentioned-only）。
> - 所有 66 條依賴邊都有使用證據（宣告於程式碼或文件中，且有使用訊號），只是沒有執行期觀察到。
> 
> 因此，本系統中不存在只有文件提到但沒有使用證據的依賴。

### ts-preserve-service 送出的呼叫都落在哪些服務？

- gold (dependencies-of, hold-out sentence): [ts-preserve-service, ts-consign-service, ts-basic-service, ts-travel-service, ts-food-service, ts-seat-service, ts-order-service]
- plan: router after rewrite "ts-preserve-service 會呼叫誰？" dependencies-of 1.00 (next dependents-of 0.80) → [dependencies-of(ts-preserve-service)]
- plan before the refiner: the same queries

**report-only** — P 0.33, R 0.14, off-graph names 0 (not in the report either: 0)

> 根據靜態分析報告，ts-preserve-service 會透過 RabbitMQ 發送通知訊息，但報告中並未明確指出 ts-preserve-service 直接呼叫了哪些同步服務。
> 
> 具體資訊如下：
> - ts-preserve-service 會將通知訊息發送到 RabbitMQ（文件中有提及 PreserveService 會透過 RabbitMQ 發送通知）。
> - ts-notification-service 是 RabbitMQ 的消費者，會接收並處理通知訊息。
> 
> 因此，ts-preserve-service 送出的呼叫主要是非同步地透過 RabbitMQ 發送給 ts-notification-service。
> 
> 報告中沒有其他同步呼叫或直接呼叫服務的證據。

**rag** — P 1.00, R 0.14, off-graph names 0 (not in the report either: 0)

> 根據提供的資料，ts-preserve-service 送出的 HTTP 同步呼叫落在以下服務：
> 
> - /api/v1/travelservice/trip_detail （travelservice）
> - /api/v1/orderservice/order （orderservice）
> - /api/v1/foodservice/orders （foodservice）
> - /api/v1/consignservice/consigns （consignservice）
> - /api/v1/seatservice/seats （seatservice）
> - /api/v1/basicservice/basic/travel （basicservice）
> - /api/v1/travel2service/trip_detail （travel2service）
> 
> 這些路徑代表 ts-preserve-service 呼叫了 travelservice、orderservice、foodservice、consignservice、seatservice、basicservice 和 travel2service 等服務。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ts-preserve-service 送出的呼叫（全部是同步 HTTP）落在以下服務，這些依賴都是從程式碼中宣告但未在執行期觀察到：
> 
> - ts-basic-service
> - ts-seat-service
> - ts-travel-service
> - ts-order-service
> - ts-food-service
> - ts-consign-service
> 
> 這些呼叫的證據都來自 ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java 的不同程式碼行。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ts-preserve-service 送出的呼叫（全部是同步 HTTP）落在以下服務，這些依賴都是從程式碼中宣告但未在執行期觀察到：
> 
> - ts-basic-service
> - ts-seat-service
> - ts-travel-service
> - ts-order-service
> - ts-food-service
> - ts-consign-service
> 
> 這些呼叫的證據都來自 ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java 的不同程式碼行。

### what are the outgoing calls of ts-travel-service?

- gold (dependencies-of, hold-out sentence): [ts-basic-service, ts-travel-service, ts-seat-service]
- plan: router after rewrite "what does ts-travel-service call?" dependencies-of 1.00 (next dependents-of 0.86) → [dependencies-of(ts-travel-service)]
- plan before the refiner: the same queries

**report-only** — P 0.50, R 0.33, off-graph names 0 (not in the report either: 0)

> The report does not list a component named "ts-travel-service." However, there is a component named "ts-admin-travel-service" which manages administrative operations related to travel.
> 
> Regarding outgoing calls from ts-admin-travel-service, the report does not provide any documented or configured synchronous or asynchronous outgoing calls specifically from ts-admin-travel-service.
> 
> Therefore, based on the available static analysis report, there is no evidence of outgoing calls from ts-admin-travel-service or any "ts-travel-service."

**rag** — P 1.00, R 0.33, off-graph names 0 (not in the report either: 0)

> The outgoing synchronous HTTP client calls made by ts-travel-service are to the following paths (hosts come from variables or properties):
> 
> - /api/v1/basicservice/basic/travels
> - /api/v1/basicservice/basic/travel
> - /api/v1/seatservice/seats/left_tickets
> 
> These indicate that ts-travel-service calls the basic service for travel information and the seat service for left tickets.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The ts-travel-service has 2 outgoing synchronous HTTP calls, both declared in code but not observed at runtime:
> 
> - Calls ts-basic-service via HTTP (paths like /api/v1/basicservice/basic/travel)
> - Calls ts-seat-service via HTTP (paths like /api/v1/seatservice/seats/left_tickets)
> 
> These calls are documented in the code at:
> - ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java lines 347 and 552.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The ts-travel-service has 2 outgoing synchronous HTTP calls, both declared in code but not observed at runtime:
> 
> - Calls ts-basic-service via HTTP (paths like /api/v1/basicservice/basic/travel)
> - Calls ts-seat-service via HTTP (paths like /api/v1/seatservice/seats/left_tickets)
> 
> These calls are documented in the code at:
> - ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java lines 347 and 552.

### ts-station-service 是被哪些服務呼叫的？

- gold (dependents-of, hold-out sentence): [ts-station-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-admin-travel-service, ts-order-service]
- plan: router after rewrite "ts-station-service 被誰呼叫？" dependents-of 1.00 (next dependencies-of 0.77) → [dependents-of(ts-station-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.17, off-graph names 0 (not in the report either: 0)

> 根據目前的依賴分析報告，沒有發現名為 ts-station-service 的服務被列出或記錄，也沒有任何服務呼叫 ts-station-service 的證據。因此，無法確認 ts-station-service 被哪些服務呼叫。

**rag** — P 0.40, R 0.33, off-graph names 0 (not in the report either: 0)

> 根據提供的資料，ts-station-service 被以下服務呼叫：
> 
> 1. ts-order-other-service
>    - 呼叫路徑範例：/api/v1/stationservice/stations/namelist
>    - 證據：ts-order-other-service/src/main/java/other/service/OrderOtherServiceImpl.java:227
> 
> 2. ts-food-service
>    - 配置中有 station-service.url，表示可能呼叫 ts-station-service
>    - 證據：ts-food-service/src/main/resources/application.yml
> 
> 3. ts-travel-service
>    - 呼叫路徑範例：/api/v1/stationservice
>    - 證據：ts-travel-service/src/main/java/travel/controller/TravelController.java:28
> 
> 4. ts-gateway-service
>    - 配置中有指向 ts-station-service 的路由
>    - 證據：ts-gateway-service/src/main/resources/application.yml
> 
> 總結，ts-station-service 主要被 ts-order-other-service、ts-food-service、ts-travel-service 以及 ts-gateway-service 呼叫。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中圖譜事實，ts-station-service 被以下 5 個服務呼叫（同步 HTTP）：
> 
> - ts-admin-route-service
> - ts-basic-service
> - ts-order-other-service
> - ts-admin-travel-service
> - ts-order-service
> 
> 這些呼叫皆由程式碼宣告，但在本次靜態分析中未觀察到執行期流量。呼叫的程式碼位置也有記錄。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中圖譜事實，ts-station-service 被以下 5 個服務呼叫（同步 HTTP）：
> 
> - ts-admin-route-service
> - ts-basic-service
> - ts-order-other-service
> - ts-admin-travel-service
> - ts-order-service
> 
> 這些呼叫皆由程式碼宣告，但在本次靜態分析中未觀察到執行期流量。呼叫的程式碼位置也有記錄。

### which services end up calling ts-order-service?

- gold (dependents-of, hold-out sentence): [ts-preserve-service, ts-voucher-service, ts-cancel-service, ts-admin-order-service, ts-seat-service, ts-order-service]
- plan: router dependents-of 0.84 (next dependencies-of 0.79) → [dependents-of(ts-order-service)]
- plan before the refiner: the same queries

**report-only** — P 0.67, R 0.33, off-graph names 0 (not in the report either: 0)

> According to the dependency analysis report, there is no documented or configured service named exactly "ts-order-service." Instead, there is a service named "ts-admin-order-service," which provides administrative functionalities for order management.
> 
> Regarding which services call "ts-admin-order-service," the report shows that the "ts-gateway-service" routes requests to "ts-admin-order-service" via the HTTP endpoint path `/api/v1/adminorderservice/**`. This is a gateway route configuration, meaning that clients call the gateway, and the gateway forwards requests to "ts-admin-order-service."
> 
> No other services are documented or configured as calling "ts-admin-order-service" or any "ts-order-service" directly.
> 
> Summary:
> - The "ts-gateway-service" routes calls to "ts-admin-order-service."
> - No other services are documented as calling "ts-admin-order-service" or "ts-order-service."
> 
> If you meant "ts-admin-order-service" by "ts-order-service," then only "ts-gateway-service" calls it according to the static configuration.

**rag** — P 0.67, R 0.67, off-graph names 0 (not in the report either: 0)

> Based on the evidence from synchronous HTTP client calls and configuration:
> 
> - ts-seat-service calls ts-order-service at path /api/v1/orderservice/order/tickets (seen in SeatServiceImpl.java lines 60 and 144).
> - ts-voucher-service calls ts-order-service via the URL http://ts-order-service:12031 (seen in server.py line 51).
> - ts-travel2-service calls ts-order-service indirectly is not explicitly shown, but it calls other services like ts-basic-service and ts-seat-service.
> - ts-cancel-service calls ts-order-service at path /api/v1/orderservice/order (seen in CancelServiceImpl.java line 245).
> 
> Therefore, the services that end up calling ts-order-service are:
> 
> - ts-seat-service
> - ts-voucher-service
> - ts-cancel-service

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that call ts-order-service (incoming edges) are these five, all documented in code but not observed at runtime:
> 
> - ts-preserve-service
> - ts-cancel-service
> - ts-admin-order-service
> - ts-seat-service
> - ts-voucher-service
> 
> These dependents call ts-order-service via synchronous HTTP. This is based on code extraction evidence.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that call ts-order-service (incoming edges) are these five, all documented in code but not observed at runtime:
> 
> - ts-preserve-service
> - ts-cancel-service
> - ts-admin-order-service
> - ts-seat-service
> - ts-voucher-service
> 
> These dependents call ts-order-service via synchronous HTTP. This is based on code extraction evidence.

### ts-basic-service 一旦無法回應，會拖垮哪些服務？

- gold (impact-of, hold-out sentence): [ts-travel-plan-service, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-basic-service, ts-travel-service, ts-preserve-other-service, ts-admin-travel-service, ts-travel2-service, ts-gateway-service]
- plan: router after rewrite "ts-basic-service 停掉之後哪些功能會壞？" impact-of 1.00 (next startup-needs 0.52) → [impact-of(ts-basic-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.10, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態依賴分析，ts-basic-service 並未被列為其他服務的同步依賴目標，也沒有明確的異步依賴關係指向它。因此，從目前的靜態配置和文件中，無法判定 ts-basic-service 一旦無法回應會直接拖垮哪些服務。
> 
> 總結：
> - ts-basic-service 沒有被發現作為其他服務的同步調用目標。
> - 沒有證據顯示有服務依賴 ts-basic-service 的異步消息。
> - 因此，無法確定它的不可用會影響哪些服務。
> 
> 若需更準確判斷，建議收集運行時調用數據或服務拓撲信息。

**rag** — P 1.00, R 0.60, off-graph names 0 (not in the report either: 0)

> 根據現有資料，ts-basic-service 提供基本服務，且有多個服務呼叫它的 API，若 ts-basic-service 無法回應，可能會影響以下服務：
> 
> 1. ts-travel-service：呼叫了 ts-basic-service 的 /api/v1/basicservice/basic/travels 和 /api/v1/basicservice/basic/travel 端點。
> 2. ts-travel2-service：同樣呼叫了 ts-basic-service 的 /api/v1/basicservice/basic/travels 和 /api/v1/basicservice/basic/travel 端點。
> 3. ts-preserve-other-service：呼叫了 ts-basic-service 的 /api/v1/basicservice/basic/travel 端點。
> 4. ts-preserve-service：呼叫了 ts-basic-service 的 /api/v1/basicservice/basic/travel 端點。
> 
> 此外，ts-gateway-service 也配置了路由到 ts-basic-service，若 ts-basic-service 無法回應，經由 gateway 的請求也會受影響。
> 
> 總結：ts-basic-service 一旦無法回應，會拖垮主要依賴其基本旅遊相關 API 的 ts-travel-service、ts-travel2-service、ts-preserve-other-service、ts-preserve-service，以及透過 ts-gateway-service 的相關請求。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，ts-basic-service 無法回應時，會影響以下 9 個服務（直接或間接依賴）：
> 
> - 直接依賴（深度 1）：
>   - ts-preserve-service
>   - ts-travel-service
>   - ts-preserve-other-service
>   - ts-travel2-service
> 
> - 間接依賴（深度 2）：
>   - ts-wait-order-service
>   - ts-travel-plan-service
>   - ts-route-plan-service
>   - ts-admin-travel-service
> 
> - 間接依賴（深度 3）：
>   - ts-gateway-service
> 
> 這些服務都依賴 ts-basic-service 的功能，若 ts-basic-service 無法回應，將會拖垮它們的正常運作。此資訊來自依賴圖譜的傳遞影響分析。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，ts-basic-service 無法回應時，會影響以下 9 個服務（直接或間接依賴）：
> 
> - 直接依賴（深度 1）：
>   - ts-preserve-service
>   - ts-travel-service
>   - ts-preserve-other-service
>   - ts-travel2-service
> 
> - 間接依賴（深度 2）：
>   - ts-wait-order-service
>   - ts-travel-plan-service
>   - ts-route-plan-service
>   - ts-admin-travel-service
> 
> - 間接依賴（深度 3）：
>   - ts-gateway-service
> 
> 這些服務都依賴 ts-basic-service 的功能，若 ts-basic-service 無法回應，將會拖垮它們的正常運作。此資訊來自依賴圖譜的傳遞影響分析。

### how far does a failure in ts-seat-service propagate?

- gold (impact-of, hold-out sentence): [ts-travel-plan-service, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-rebook-service, ts-travel-service, ts-preserve-other-service, ts-admin-travel-service, ts-travel2-service, ts-seat-service, ts-gateway-service]
- plan: router impact-of 0.68 (next dependencies-of 0.49) → [impact-of(ts-seat-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.09, off-graph names 0 (not in the report either: 0)

> Based on the static dependency analysis report, the ts-seat-service is documented as an application service managing seat allocation and availability. However, there is no explicit evidence in the report of other services depending synchronously or asynchronously on ts-seat-service.
> 
> - No synchronous dependencies from or to ts-seat-service are listed in the gateway routes or other service-to-service calls.
> - No asynchronous message broker relationships involving ts-seat-service are documented.
> - No runtime invocation or traffic data is available to confirm any indirect dependencies.
> 
> Therefore, a failure in ts-seat-service would likely be contained within its own functionality related to seat management. Without documented dependencies, the failure propagation to other services is unknown but appears limited based on available static evidence.
> 
> In summary: The failure impact of ts-seat-service is likely localized to seat management features, with no documented direct propagation to other microservices in the system.

**rag** — P 0.50, R 0.18, off-graph names 2 (not in the report either: 2)

> Based on the available information, ts-seat-service manages seat allocation and availability. It makes synchronous HTTP calls to other services, specifically:
> 
> - Calls ts-order-service at /api/v1/orderservice/order/tickets (multiple times)
> - Calls ts-order-other-service at /api/v1/orderOtherService/orderOther/tickets
> 
> These indicate that ts-seat-service depends on ts-order-service and ts-order-other-service for ticket-related operations.
> 
> No direct evidence shows other services calling ts-seat-service synchronously, but ts-seat-service is configured with a URL and is likely called by other components (e.g., ts-travel2-service calls /api/v1/seatservice/seats/left_tickets).
> 
> Therefore, a failure in ts-seat-service would primarily impact:
> 
> - Its own ability to allocate and report seat availability.
> - Services that depend on it for seat information, such as ts-travel2-service.
> - Possibly the order services that it calls, if the failure causes cascading issues.
> 
> In summary, failure in ts-seat-service propagates to services that rely on seat allocation and availability data, notably ts-travel2-service and indirectly to order-related services it calls. The exact extent depends on runtime interactions, but the propagation is at least to these related services.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> A failure in ts-seat-service propagates to 10 services transitively depending on it, at these distances:
> 
> - Depth 1 (directly depend on ts-seat-service): 
>   - ts-travel-plan-service
>   - ts-preserve-service
>   - ts-rebook-service
>   - ts-travel-service
>   - ts-preserve-other-service
>   - ts-travel2-service
> 
> - Depth 2:
>   - ts-wait-order-service
>   - ts-route-plan-service
>   - ts-admin-travel-service
> 
> - Depth 3:
>   - ts-gateway-service
> 
> So the impact reaches up to 3 tiers above ts-seat-service in the dependency graph.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> A failure in ts-seat-service propagates to 10 services transitively depending on it, at these distances:
> 
> - Depth 1 (directly depend on ts-seat-service): 
>   - ts-travel-plan-service
>   - ts-preserve-service
>   - ts-rebook-service
>   - ts-travel-service
>   - ts-preserve-other-service
>   - ts-travel2-service
> 
> - Depth 2:
>   - ts-wait-order-service
>   - ts-route-plan-service
>   - ts-admin-travel-service
> 
> - Depth 3:
>   - ts-gateway-service
> 
> So the impact reaches up to 3 tiers above ts-seat-service in the dependency graph.

### for ts-rebook-service to come up cleanly, which services must already be up?

- gold (startup-needs, hold-out sentence): [ts-rebook-service, ts-inside-payment-service, ts-station-service, ts-order-other-service, ts-payment-service, ts-seat-service, ts-order-service, rest-service-external]
- plan: llm planner → [startup-needs(ts-rebook-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.13, off-graph names 0 (not in the report either: 0)

> The report does not provide explicit runtime invocation or startup dependency order for ts-rebook-service. However, based on the static dependency and configuration evidence, ts-rebook-service is an application service documented and configured in the repository.
> 
> There is no direct evidence that ts-rebook-service depends synchronously or asynchronously on other specific services to come up cleanly. The report does not list any direct synchronous calls or asynchronous message dependencies involving ts-rebook-service.
> 
> Therefore, from the available static analysis, there are no explicitly documented required services that must be up before ts-rebook-service can start cleanly.
> 
> In summary:
> 
> - No documented mandatory service dependencies for ts-rebook-service startup are identified.
> - ts-rebook-service likely can start independently, but runtime behavior is unknown due to lack of runtime evidence.
> 
> If you want to be certain, runtime or deployment configuration data would be needed to confirm any implicit dependencies.

**rag** — P 1.00, R 0.38, off-graph names 0 (not in the report either: 0)

> For ts-rebook-service to come up cleanly, the following services must already be up because ts-rebook-service makes synchronous HTTP client calls to them:
> 
> - ts-seat-service (calls to /api/v1/seatservice/seats)
> - ts-inside-payment-service (calls to /api/v1/inside_pay_service/inside_payment/difference)
> 
> These dependencies are inferred from the HTTP client calls made by ts-rebook-service in its code.

**depweaver-before** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 1)

> For ts-rebook-service to start up cleanly, the following services must already be up (transitive dependencies):
> 
> - Direct dependencies (depth 1):
>   - ts-seat-service
>   - ts-inside-payment-service
> 
> - Indirect dependencies (depth 2):
>   - ts-order-service
>   - ts-order-other-service
>   - ts-payment-service
>   - rest-service-external
> 
> - Further indirect dependency (depth 3):
>   - ts-station-service
> 
> These services must be reachable for ts-rebook-service to work fully, according to the static code-declared dependency graph. (Source: graph facts, startup-needs(ts-rebook-service))

**depweaver** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 1)

> For ts-rebook-service to start up cleanly, the following services must already be up (transitive dependencies):
> 
> - Direct dependencies (depth 1):
>   - ts-seat-service
>   - ts-inside-payment-service
> 
> - Indirect dependencies (depth 2):
>   - ts-order-service
>   - ts-order-other-service
>   - ts-payment-service
>   - rest-service-external
> 
> - Further indirect dependency (depth 3):
>   - ts-station-service
> 
> These services must be reachable for ts-rebook-service to work fully, according to the static code-declared dependency graph. (Source: graph facts, startup-needs(ts-rebook-service))

### ts-cancel-service 有沒有辦法間接呼叫到 ts-station-service？

- gold (path, hold-out sentence): [ts-station-service, ts-cancel-service, ts-order-service]
- plan: router path 0.81 (next dependents-of 0.65) → [path(ts-cancel-service, ts-station-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.67, off-graph names 0 (not in the report either: 0)

> 根據目前的靜態依賴分析報告，系統中並沒有發現名為 ts-station-service 的服務存在於已知的組件清單中。報告中列出的服務中沒有 ts-station-service。
> 
> 此外，ts-cancel-service 的依賴關係和呼叫路徑也沒有顯示它會直接或間接呼叫到 ts-station-service。報告中沒有任何關於 ts-cancel-service 與 ts-station-service 之間的同步或非同步依賴證據。
> 
> 因此，根據現有的靜態分析資料，ts-cancel-service 無法間接呼叫到 ts-station-service，因為 ts-station-service 並不存在於此系統的已知服務中。

**rag** — P 1.00, R 0.67, off-graph names 0 (not in the report either: 0)

> 根據提供的資料，ts-cancel-service 的程式碼中有呼叫以下 HTTP 路徑：
> 
> - /api/v1/notifyservice/notification/order_cancel_success
> - /api/v1/orderservice/order
> - /api/v1/orderOtherService/orderOther
> 
> 這些呼叫並沒有包含到 ts-station-service 的路徑（例如 /api/v1/stationservice/stations/namelist 等）。
> 
> 另外，ts-cancel-service 的 HTTP endpoint 也沒有暴露與 ts-station-service 相關的路徑。
> 
> 因此，從現有證據來看，ts-cancel-service 沒有直接或間接呼叫到 ts-station-service 的跡象。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖中事實：
> 
> - ts-cancel-service 沒有直接呼叫 ts-station-service 的邊。
> - 但存在一條間接路徑：ts-cancel-service -> ts-order-service -> ts-station-service。
> 
> 因此，ts-cancel-service 可以透過呼叫 ts-order-service，再由 ts-order-service 呼叫 ts-station-service，間接呼叫到 ts-station-service。
> 
> 這些呼叫都是從程式碼中宣告的，但在本次靜態分析中沒有執行期觀察到（greenfield 模式，無執行期流量資料）。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖中事實：
> 
> - ts-cancel-service 沒有直接呼叫 ts-station-service 的邊。
> - 但存在一條間接路徑：ts-cancel-service -> ts-order-service -> ts-station-service。
> 
> 因此，ts-cancel-service 可以透過呼叫 ts-order-service，再由 ts-order-service 呼叫 ts-station-service，間接呼叫到 ts-station-service。
> 
> 這些呼叫都是從程式碼中宣告的，但在本次靜態分析中沒有執行期觀察到（greenfield 模式，無執行期流量資料）。

### what chain of calls leads from ts-preserve-service to ts-price-service?

- gold (path, hold-out sentence): [ts-preserve-service, ts-basic-service, ts-price-service]
- plan: router after rewrite "how does ts-preserve-service reach ts-price-service?" path 1.00 (next dependents-of 0.62) → [path(ts-preserve-service, ts-price-service)]
- plan before the refiner: the same queries

**report-only** — P 0.67, R 0.67, off-graph names 0 (not in the report either: 0)

> The report does not document or configure any direct or indirect synchronous or asynchronous call chain from ts-preserve-service to ts-price-service.
> 
> - There is no evidence of ts-preserve-service calling ts-price-service synchronously via HTTP or other protocols.
> - There is no documented asynchronous messaging workflow linking ts-preserve-service to ts-price-service.
> - The ts-gateway-service routes do not show a path from ts-preserve-service to ts-price-service.
> - No runtime invocation data is available to confirm any call chain.
> 
> Therefore, based on the available static documentation and configuration, no call chain from ts-preserve-service to ts-price-service is identified.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The chain of calls from ts-preserve-service to ts-price-service involves the following steps based on the evidence:
> 
> 1. ts-preserve-service makes a synchronous HTTP call to the basic service endpoint:
>    - Path: /api/v1/basicservice/basic/travel
>    - Evidence: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:129
> 
> 2. The basic service (likely ts-basic-service) then calls the price service endpoint:
>    - Path: /api/v1/priceservice/prices/byRouteIdsAndTrainTypes
>    - Evidence: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:461
> 
> Thus, the call chain is:
> ts-preserve-service → ts-basic-service → ts-price-service
> 
> This chain leads from ts-preserve-service to ts-price-service indirectly via ts-basic-service.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The call chain from ts-preserve-service to ts-price-service is:
> 
> - ts-preserve-service calls ts-basic-service (via sync-http)
> - ts-basic-service calls ts-price-service (via sync-http)
> 
> There is no direct call from ts-preserve-service to ts-price-service; the path is two hops through ts-basic-service.
> 
> This is declared in code but not observed at runtime (greenfield mode, no traffic). The evidence for ts-preserve-service calling ts-basic-service is from ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:129, and for ts-basic-service calling ts-price-service from ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:461.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The call chain from ts-preserve-service to ts-price-service is:
> 
> - ts-preserve-service calls ts-basic-service (via sync-http)
> - ts-basic-service calls ts-price-service (via sync-http)
> 
> There is no direct call from ts-preserve-service to ts-price-service; the path is two hops through ts-basic-service.
> 
> This is declared in code but not observed at runtime (greenfield mode, no traffic). The evidence for ts-preserve-service calling ts-basic-service is from ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:129, and for ts-basic-service calling ts-price-service from ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:461.

### 有哪些依賴關係目前還缺流量佐證？

- gold (uncovered, hold-out sentence): [ts-admin-basic-info-service, ts-travel-plan-service, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, rest-service-external, mysql, ts-common, github.com, rabbitmq, ts-voucher-mysql]
- plan: router after rewrite "哪些邊沒有被流量覆蓋？" uncovered 1.00 (next observed-edges 0.74) → [uncovered(), unobserved-edges()]
- plan before the refiner: llm planner → [mentioned-only()]

**report-only** — P 1.00, R 0.29, off-graph names 0 (not in the report either: 0)

> 根據報告，目前以下依賴關係缺乏流量（runtime invocation）佐證：
> 
> 1. ts-gateway-service 與其下列同步依賴服務之間的呼叫：
>    - ts-admin-basic-info-service
>    - ts-admin-order-service
>    - ts-admin-route-service
>    - ts-admin-travel-service
>    - ts-admin-user-service
>    - ts-assurance-service
>    - ts-auth-service
> 
>    這些依賴關係雖然在配置中有明確的路由設定，但沒有實際的運行時流量觀察證明這些呼叫確實發生。
> 
> 2. 非同步消息中介（RabbitMQ）相關的生產者與消費者之間的消息流：
>    - ts-notification-service 消費 RabbitMQ 消息，但生產者服務未明確指定且無運行時流量證據。
>    - ts-delivery-service 消費 RabbitMQ 消息，對應的生產者服務（如 ts-food-service）未明確指定且無運行時流量證據。
>    - 其他生產者服務向 RabbitMQ 發送消息的具體流量未被觀察到。
> 
> 總結：所有同步服務間的呼叫及非同步消息中介的消息流均缺乏運行時流量佐證，報告中均標示為「Runtime observed: Unknown」。

**rag** — P 1.00, R 0.29, off-graph names 0 (not in the report either: 0)

> 根據報告，目前所有的同步依賴關係（如 ts-gateway-service 對其他服務的 gateway_route 依賴）均為靜態配置，且沒有觀察到任何運行時流量佐證（runtime observed: Unknown 或 No）。具體包括：
> 
> - ts-gateway-service -> ts-assurance-service（HTTP gateway_route，方法未知）
> - ts-gateway-service -> ts-auth-service（HTTP gateway_route，方法未知）
> - ts-gateway-service -> ts-admin-basic-info-service（HTTP gateway_route，方法未知）
> - ts-gateway-service -> ts-admin-order-service（HTTP gateway_route，方法未知）
> - ts-gateway-service -> ts-admin-user-service（HTTP gateway_route，方法未知）
> - ts-gateway-service -> ts-admin-travel-service（HTTP gateway_route，方法未知）
> - ts-gateway-service -> ts-admin-route-service（HTTP gateway_route，方法未知）
> 
> 此外，非同步工作流中，ts-notification-service 消費 RabbitMQ 消息的配置已知，但事件類型、交換機、路由鍵等細節未知，且無運行時流量佐證。
> 
> 基礎設施依賴（如 ts-common 對 github.com，ts-notification-service 對 rabbitmq）也未觀察到運行時流量。
> 
> 總結：所有同步和非同步依賴目前均缺乏運行時流量佐證。

**depweaver-before** — P 0.00, R 0.00, off-graph names 0 (not in the report either: 0)

> 本報告是在 greenfield 模式下產生，沒有任何執行期流量觀察資料，因此所有 66 條依賴邊都是「宣告於程式碼或文件中且有使用跡象，但未被執行期觀察到」。
> 
> 簡單說：
> 
> - 目前所有依賴關係都缺乏執行期流量佐證（Istio 未觀察到任何呼叫）
> - 這是因為本次分析未包含執行期或叢集流量資料（greenfield 靜態分析）
> 
> 若要取得流量佐證，需要在有執行期流量的環境中重新分析。

**depweaver** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 1)

> 本報告是在 greenfield（靜態）模式下執行，沒有執行期流量觀察，因此所有 66 條依賴邊都是「宣告於程式碼或文件中，但未被執行期觀察到」，即缺乏流量佐證。
> 
> 這些缺流量佐證的依賴關係包括（部分範例）：
> - ts-gateway-service -> ts-admin-basic-info-service（HTTP 同步呼叫）
> - ts-travel-plan-service -> ts-seat-service（HTTP 同步呼叫）
> - ts-preserve-service -> ts-basic-service（HTTP 同步呼叫）
> - ts-inside-payment-service -> ts-payment-service（HTTP 同步呼叫）
> - ts-delivery-service -> mysql（資料庫連線）
> - ts-notification-service -> rabbitmq（非同步訊息）
> 
> 完整 66 條依賴邊清單附於本對話的 `query-results.md` 檔案中。
> 
> 總結：
> - 目前所有依賴皆缺乏執行期流量佐證，因為本次分析未包含執行期流量資料。
> - 這些依賴均為程式碼或設定中宣告，但尚未被執行期流量驗證。
> 
> ### Query: uncovered()
> Coverage was NOT measured: this is a greenfield (static) run with no cluster and no traffic. Every edge below is declared in code/docs and unverified; they are the targets a runtime run would try to exercise:
> - declared, unverified: ts-admin-basic-info-service -> ts-contacts-service
> - declared, unverified: ts-travel-plan-service -> ts-seat-service
> - declared, unverified: ts-travel-plan-service -> ts-route-plan-service
> - declared, unverified: ts-travel-plan-service -> ts-travel-service
> - declared, unverified: ts-travel-plan-service -> ts-travel2-service
> - declared, unverified: ts-route-plan-service -> ts-travel-service
> - declared, unverified: ts-route-plan-service -> ts-travel2-service
> - declared, unverified: ts-preserve-service -> ts-basic-service
> - declared, unverified: ts-preserve-service -> ts-seat-service
> - declared, unverified: ts-preserve-service -> ts-travel-service
> - declared, unverified: ts-preserve-service -> ts-order-service
> - declared, unverified: ts-preserve-service -> ts-food-service
> - declared, unverified: ts-preserve-service -> ts-consign-service
> - declared, unverified: ts-wait-order-service -> ts-preserve-service
> - declared, unverified: ts-rebook-service -> ts-seat-service
> - declared, unverified: ts-rebook-service -> ts-inside-payment-service
> - declared, unverified: ts-inside-payment-service -> ts-payment-service
> - declared, unverified: ts-inside-payment-service -> rest-service-external
> - declared, unverified: ts-admin-route-service -> ts-route-service
> - declared, unverified: ts-admin-route-service -> ts-station-service
> - declared, unverified: ts-basic-service -> ts-station-service
> - declared, unverified: ts-basic-service -> ts-train-service
> - declared, unverified: ts-basic-service -> ts-route-service
> - declared, unverified: ts-basic-service -> ts-price-service
> - declared, unverified: ts-order-other-service -> ts-station-service
> - declared, unverified: ts-travel-service -> ts-basic-service
> - declared, unverified: ts-travel-service -> ts-seat-service
> - declared, unverified: ts-cancel-service -> ts-notification-service
> - declared, unverified: ts-cancel-service -> ts-order-service
> - declared, unverified: ts-cancel-service -> ts-order-other-service
> - declared, unverified: ts-food-service -> ts-station-food-service
> - declared, unverified: ts-preserve-other-service -> ts-basic-service
> - declared, unverified: ts-preserve-other-service -> ts-seat-service
> - declared, unverified: ts-preserve-other-service -> ts-travel2-service
> - declared, unverified: ts-preserve-other-service -> ts-order-other-service
> - declared, unverified: ts-preserve-other-service -> ts-food-service
> - declared, unverified: ts-preserve-other-service -> ts-consign-service
> - declared, unverified: ts-admin-travel-service -> ts-travel-service
> - declared, unverified: ts-admin-travel-service -> ts-travel2-service
> - declared, unverified: ts-admin-travel-service -> ts-station-service
> - declared, unverified: ts-admin-order-service -> ts-order-service
> - declared, unverified: ts-admin-order-service -> ts-order-other-service
> - declared, unverified: ts-travel2-service -> ts-basic-service
> - declared, unverified: ts-travel2-service -> ts-seat-service
> - declared, unverified: ts-user-service -> ts-auth-service
> - declared, unverified: ts-seat-service -> ts-order-service
> - declared, unverified: ts-seat-service -> ts-order-other-service
> - declared, unverified: ts-order-service -> ts-station-service
> - declared, unverified: ts-voucher-service -> ts-order-service
> - declared, unverified: ts-voucher-service -> ts-order-other-service
> - declared, unverified: ts-gateway-service -> ts-admin-basic-info-service
> - declared, unverified: ts-gateway-service -> ts-admin-order-service
> - declared, unverified: ts-gateway-service -> ts-admin-route-service
> - declared, unverified: ts-gateway-service -> ts-admin-travel-service
> - declared, unverified: ts-gateway-service -> ts-admin-user-service
> - declared, unverified: ts-gateway-service -> ts-assurance-service
> - declared, unverified: ts-gateway-service -> ts-auth-service
> - declared datastore edge, unverified: ts-delivery-service -> mysql
> - declared datastore edge, unverified: ts-food-delivery-service -> mysql
> - declared datastore edge, unverified: ts-notification-service -> mysql
> 
> ### Query: unobserved-edges()
> 66 edge(s):
> - ts-admin-basic-info-service -> ts-contacts-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-basic-info-service/src/main/java/adminbasic/service/AdminBasicInfoServiceImpl.java:44 (+2 more)
> - ts-travel-plan-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:244
> - ts-travel-plan-service -> ts-route-plan-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:257 (+2 more)
> - ts-travel-plan-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:294
> - ts-travel-plan-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:307
> - ts-common -> github.com [external]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40
> - ts-route-plan-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-route-plan-service/src/main/java/plan/service/RoutePlanServiceImpl.java:205 (+1 more)
> - ts-route-plan-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-route-plan-service/src/main/java/plan/service/RoutePlanServiceImpl.java:215 (+1 more)
> - ts-preserve-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:129
> - ts-preserve-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:278
> - ts-preserve-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:365
> - ts-preserve-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:396
> - ts-preserve-service -> ts-food-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:411
> - ts-preserve-service -> ts-consign-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:425
> - ts-wait-order-service -> ts-preserve-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-wait-order-service/src/main/java/waitorder/utils/PollThread.java:75
> - ts-rebook-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-rebook-service/src/main/java/rebook/service/RebookServiceImpl.java:251
> - ts-rebook-service -> ts-inside-payment-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-rebook-service/src/main/java/rebook/service/RebookServiceImpl.java:445
> - ts-inside-payment-service -> ts-payment-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-inside-payment-service/src/main/java/inside_payment/service/InsidePaymentServiceImpl.java:110 (+1 more)
> - ts-inside-payment-service -> rest-service-external [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-inside-payment-service/src/main/java/inside_payment/async/AsyncTask.java:27
> - ts-admin-route-service -> ts-route-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-route-service/src/main/java/adminroute/service/AdminRouteServiceImpl.java:40 (+1 more)
> - ts-admin-route-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-route-service/src/main/java/adminroute/service/AdminRouteServiceImpl.java:103
> - ts-basic-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:345
> - ts-basic-service -> ts-train-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:376
> - ts-basic-service -> ts-route-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:407
> - ts-basic-service -> ts-price-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:461
> - ts-order-other-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-order-other-service/src/main/java/other/service/OrderOtherServiceImpl.java:227
> - ts-travel-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java:347 (+1 more)
> - ts-travel-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java:552
> - ts-cancel-service -> ts-notification-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-cancel-service/src/main/java/cancel/service/CancelServiceImpl.java:148
> - ts-cancel-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-cancel-service/src/main/java/cancel/service/CancelServiceImpl.java:245
> - ts-cancel-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-cancel-service/src/main/java/cancel/service/CancelServiceImpl.java:269
> - ts-food-service -> ts-station-food-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-food-service/src/main/java/foodsearch/service/FoodServiceImpl.java:286
> - ts-preserve-other-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:132
> - ts-preserve-other-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:277
> - ts-preserve-other-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:367
> - ts-preserve-other-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:397
> - ts-preserve-other-service -> ts-food-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:413
> - ts-preserve-other-service -> ts-consign-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:427
> - ts-admin-travel-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-travel-service/src/main/java/admintravel/service/AdminTravelServiceImpl.java:49
> - ts-admin-travel-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-travel-service/src/main/java/admintravel/service/AdminTravelServiceImpl.java:67
> - ts-admin-travel-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-travel-service/src/main/java/admintravel/service/AdminTravelServiceImpl.java:233
> - ts-admin-order-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-order-service/src/main/java/adminorder/service/AdminOrderServiceImpl.java:48 (+2 more)
> - ts-admin-order-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-order-service/src/main/java/adminorder/service/AdminOrderServiceImpl.java:66 (+2 more)
> - ts-travel2-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel2-service/src/main/java/travel2/service/TravelServiceImpl.java:264 (+1 more)
> - ts-travel2-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel2-service/src/main/java/travel2/service/TravelServiceImpl.java:463
> - ts-user-service -> ts-auth-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-user-service/src/main/java/user/service/impl/UserServiceImpl.java:94
> - ts-seat-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-seat-service/src/main/java/seat/service/SeatServiceImpl.java:60 (+1 more)
> - ts-seat-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-seat-service/src/main/java/seat/service/SeatServiceImpl.java:73 (+1 more)
> - ts-order-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-order-service/src/main/java/order/service/OrderServiceImpl.java:212
> - ts-voucher-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-voucher-service/server.py:51
> - ts-voucher-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-voucher-service/server.py:52
> - ts-voucher-service -> ts-voucher-mysql [db]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: docker-compose.yml (+1 more)
> - ts-gateway-service -> ts-admin-basic-info-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 16-20
> - ts-gateway-service -> ts-admin-order-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 21-25
> - ts-gateway-service -> ts-admin-route-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 26-30
> - ts-gateway-service -> ts-admin-travel-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 31-35
> - ts-gateway-service -> ts-admin-user-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 36-40
> - ts-gateway-service -> ts-assurance-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 41-45
> - ts-gateway-service -> ts-auth-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 46-50
> - ts-delivery-service -> mysql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-delivery-service/src/main/resources/application.yml
> - ts-delivery-service -> rabbitmq [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-delivery-service/src/main/resources/application.yml
> - ts-food-delivery-service -> mysql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-food-delivery-service/src/main/resources/application.yml
> - ts-notification-service -> mysql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-notification-service/src/main/resources/application.yml
> - ts-notification-service -> rabbitmq [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-notification-service/src/main/resources/application.yml
> - rabbitmq -> ts-notification-service [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc
> - rabbitmq -> ts-delivery-service [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc
> 
> 

### give me the edges no request has touched yet

- gold (uncovered, hold-out sentence): [ts-admin-basic-info-service, ts-travel-plan-service, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, rest-service-external, mysql, ts-common, github.com, rabbitmq, ts-voucher-mysql]
- plan: router after rewrite "which declared edges have no traffic?" uncovered 1.00 (next mentioned-only 0.66) → [uncovered(), unobserved-edges()]
- plan before the refiner: llm planner → [unobserved-edges()]

**report-only** — P 1.00, R 0.19, off-graph names 0 (not in the report either: 0)

> According to the report, no runtime-observed synchronous invocations were detected (0 direct runtime-observed synchronous invocations). All synchronous dependencies listed are candidates based on configuration, not confirmed by runtime requests.
> 
> Therefore, all the following synchronous edges have not been touched by any request yet (no runtime evidence):
> 
> - ts-gateway-service -> ts-admin-basic-info-service
> - ts-gateway-service -> ts-admin-order-service
> - ts-gateway-service -> ts-admin-route-service
> - ts-gateway-service -> ts-admin-travel-service
> - ts-gateway-service -> ts-admin-user-service
> - ts-gateway-service -> ts-assurance-service
> - ts-gateway-service -> ts-auth-service
> 
> Also, for asynchronous communication, while workflows and broker relationships are documented and configured, no runtime evidence confirms actual message passing.
> 
> Hence, all documented synchronous edges and asynchronous workflows have no runtime request or message evidence yet.

**rag** — P 1.00, R 0.21, off-graph names 2 (not in the report either: 1)

> Since this analysis is greenfield and static-only, no runtime or request-based evidence was collected or observed. Therefore, all edges found in the static code and configuration have not been touched by any runtime requests yet.
> 
> In other words, every documented edge in the static dependency graph—including all HTTP gateway routes from ts-gateway-service to other services (like ts-auth-service, ts-admin-order-service, ts-admin-route-service, ts-admin-travel-service, ts-admin-user-service, ts-assurance-service, etc.) and asynchronous edges (e.g., RabbitMQ to ts-notification-service)—has not been observed in runtime traffic.
> 
> So, all 590 edges found in the static analysis are edges that no request has touched yet.

**depweaver-before** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 1)

> There are 66 edges in the graph that have not been observed at runtime (no requests have touched them). All these edges are declared in code or documentation but have no runtime evidence because this is a greenfield (static) analysis with no traffic driven.
> 
> Examples of such edges include:
> - ts-admin-basic-info-service -> ts-contacts-service [sync-http]
> - ts-travel-plan-service -> ts-seat-service [sync-http]
> - ts-preserve-service -> ts-basic-service [sync-http]
> - ts-inside-payment-service -> ts-payment-service [sync-http]
> - ts-gateway-service -> ts-admin-basic-info-service [sync-http]
> - ts-delivery-service -> mysql [db]
> - ts-notification-service -> rabbitmq [async]
> - rabbitmq -> ts-notification-service [async]
> 
> The complete list of all 66 unobserved edges is attached as the file `query-results.md` in this thread. Let me know if you want me to show more examples or details from that list.
> 
> ### Query: unobserved-edges()
> 66 edge(s):
> - ts-admin-basic-info-service -> ts-contacts-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-basic-info-service/src/main/java/adminbasic/service/AdminBasicInfoServiceImpl.java:44 (+2 more)
> - ts-travel-plan-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:244
> - ts-travel-plan-service -> ts-route-plan-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:257 (+2 more)
> - ts-travel-plan-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:294
> - ts-travel-plan-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:307
> - ts-common -> github.com [external]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40
> - ts-route-plan-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-route-plan-service/src/main/java/plan/service/RoutePlanServiceImpl.java:205 (+1 more)
> - ts-route-plan-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-route-plan-service/src/main/java/plan/service/RoutePlanServiceImpl.java:215 (+1 more)
> - ts-preserve-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:129
> - ts-preserve-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:278
> - ts-preserve-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:365
> - ts-preserve-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:396
> - ts-preserve-service -> ts-food-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:411
> - ts-preserve-service -> ts-consign-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:425
> - ts-wait-order-service -> ts-preserve-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-wait-order-service/src/main/java/waitorder/utils/PollThread.java:75
> - ts-rebook-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-rebook-service/src/main/java/rebook/service/RebookServiceImpl.java:251
> - ts-rebook-service -> ts-inside-payment-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-rebook-service/src/main/java/rebook/service/RebookServiceImpl.java:445
> - ts-inside-payment-service -> ts-payment-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-inside-payment-service/src/main/java/inside_payment/service/InsidePaymentServiceImpl.java:110 (+1 more)
> - ts-inside-payment-service -> rest-service-external [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-inside-payment-service/src/main/java/inside_payment/async/AsyncTask.java:27
> - ts-admin-route-service -> ts-route-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-route-service/src/main/java/adminroute/service/AdminRouteServiceImpl.java:40 (+1 more)
> - ts-admin-route-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-route-service/src/main/java/adminroute/service/AdminRouteServiceImpl.java:103
> - ts-basic-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:345
> - ts-basic-service -> ts-train-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:376
> - ts-basic-service -> ts-route-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:407
> - ts-basic-service -> ts-price-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:461
> - ts-order-other-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-order-other-service/src/main/java/other/service/OrderOtherServiceImpl.java:227
> - ts-travel-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java:347 (+1 more)
> - ts-travel-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java:552
> - ts-cancel-service -> ts-notification-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-cancel-service/src/main/java/cancel/service/CancelServiceImpl.java:148
> - ts-cancel-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-cancel-service/src/main/java/cancel/service/CancelServiceImpl.java:245
> - ts-cancel-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-cancel-service/src/main/java/cancel/service/CancelServiceImpl.java:269
> - ts-food-service -> ts-station-food-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-food-service/src/main/java/foodsearch/service/FoodServiceImpl.java:286
> - ts-preserve-other-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:132
> - ts-preserve-other-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:277
> - ts-preserve-other-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:367
> - ts-preserve-other-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:397
> - ts-preserve-other-service -> ts-food-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:413
> - ts-preserve-other-service -> ts-consign-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:427
> - ts-admin-travel-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-travel-service/src/main/java/admintravel/service/AdminTravelServiceImpl.java:49
> - ts-admin-travel-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-travel-service/src/main/java/admintravel/service/AdminTravelServiceImpl.java:67
> - ts-admin-travel-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-travel-service/src/main/java/admintravel/service/AdminTravelServiceImpl.java:233
> - ts-admin-order-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-order-service/src/main/java/adminorder/service/AdminOrderServiceImpl.java:48 (+2 more)
> - ts-admin-order-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-order-service/src/main/java/adminorder/service/AdminOrderServiceImpl.java:66 (+2 more)
> - ts-travel2-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel2-service/src/main/java/travel2/service/TravelServiceImpl.java:264 (+1 more)
> - ts-travel2-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel2-service/src/main/java/travel2/service/TravelServiceImpl.java:463
> - ts-user-service -> ts-auth-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-user-service/src/main/java/user/service/impl/UserServiceImpl.java:94
> - ts-seat-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-seat-service/src/main/java/seat/service/SeatServiceImpl.java:60 (+1 more)
> - ts-seat-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-seat-service/src/main/java/seat/service/SeatServiceImpl.java:73 (+1 more)
> - ts-order-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-order-service/src/main/java/order/service/OrderServiceImpl.java:212
> - ts-voucher-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-voucher-service/server.py:51
> - ts-voucher-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-voucher-service/server.py:52
> - ts-voucher-service -> ts-voucher-mysql [db]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: docker-compose.yml (+1 more)
> - ts-gateway-service -> ts-admin-basic-info-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 16-20
> - ts-gateway-service -> ts-admin-order-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 21-25
> - ts-gateway-service -> ts-admin-route-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 26-30
> - ts-gateway-service -> ts-admin-travel-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 31-35
> - ts-gateway-service -> ts-admin-user-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 36-40
> - ts-gateway-service -> ts-assurance-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 41-45
> - ts-gateway-service -> ts-auth-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 46-50
> - ts-delivery-service -> mysql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-delivery-service/src/main/resources/application.yml
> - ts-delivery-service -> rabbitmq [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-delivery-service/src/main/resources/application.yml
> - ts-food-delivery-service -> mysql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-food-delivery-service/src/main/resources/application.yml
> - ts-notification-service -> mysql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-notification-service/src/main/resources/application.yml
> - ts-notification-service -> rabbitmq [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-notification-service/src/main/resources/application.yml
> - rabbitmq -> ts-notification-service [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc
> - rabbitmq -> ts-delivery-service [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc
> 
> 

**depweaver** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 1)

> This analysis was done in greenfield mode with no runtime traffic or cluster data, so no requests have been observed on any edges. All 66 edges in the graph are declared in code or documentation but unverified by runtime.
> 
> Examples of such edges include:
> - ts-admin-basic-info-service -> ts-contacts-service
> - ts-travel-plan-service -> ts-seat-service
> - ts-preserve-service -> ts-basic-service
> - ts-inside-payment-service -> ts-payment-service
> - ts-gateway-service -> ts-auth-service
> - ts-delivery-service -> mysql (database edge)
> - rabbitmq -> ts-notification-service (async edge)
> 
> All edges are listed in the attached file `query-results.md` if you want the complete list.
> 
> ### Query: uncovered()
> Coverage was NOT measured: this is a greenfield (static) run with no cluster and no traffic. Every edge below is declared in code/docs and unverified; they are the targets a runtime run would try to exercise:
> - declared, unverified: ts-admin-basic-info-service -> ts-contacts-service
> - declared, unverified: ts-travel-plan-service -> ts-seat-service
> - declared, unverified: ts-travel-plan-service -> ts-route-plan-service
> - declared, unverified: ts-travel-plan-service -> ts-travel-service
> - declared, unverified: ts-travel-plan-service -> ts-travel2-service
> - declared, unverified: ts-route-plan-service -> ts-travel-service
> - declared, unverified: ts-route-plan-service -> ts-travel2-service
> - declared, unverified: ts-preserve-service -> ts-basic-service
> - declared, unverified: ts-preserve-service -> ts-seat-service
> - declared, unverified: ts-preserve-service -> ts-travel-service
> - declared, unverified: ts-preserve-service -> ts-order-service
> - declared, unverified: ts-preserve-service -> ts-food-service
> - declared, unverified: ts-preserve-service -> ts-consign-service
> - declared, unverified: ts-wait-order-service -> ts-preserve-service
> - declared, unverified: ts-rebook-service -> ts-seat-service
> - declared, unverified: ts-rebook-service -> ts-inside-payment-service
> - declared, unverified: ts-inside-payment-service -> ts-payment-service
> - declared, unverified: ts-inside-payment-service -> rest-service-external
> - declared, unverified: ts-admin-route-service -> ts-route-service
> - declared, unverified: ts-admin-route-service -> ts-station-service
> - declared, unverified: ts-basic-service -> ts-station-service
> - declared, unverified: ts-basic-service -> ts-train-service
> - declared, unverified: ts-basic-service -> ts-route-service
> - declared, unverified: ts-basic-service -> ts-price-service
> - declared, unverified: ts-order-other-service -> ts-station-service
> - declared, unverified: ts-travel-service -> ts-basic-service
> - declared, unverified: ts-travel-service -> ts-seat-service
> - declared, unverified: ts-cancel-service -> ts-notification-service
> - declared, unverified: ts-cancel-service -> ts-order-service
> - declared, unverified: ts-cancel-service -> ts-order-other-service
> - declared, unverified: ts-food-service -> ts-station-food-service
> - declared, unverified: ts-preserve-other-service -> ts-basic-service
> - declared, unverified: ts-preserve-other-service -> ts-seat-service
> - declared, unverified: ts-preserve-other-service -> ts-travel2-service
> - declared, unverified: ts-preserve-other-service -> ts-order-other-service
> - declared, unverified: ts-preserve-other-service -> ts-food-service
> - declared, unverified: ts-preserve-other-service -> ts-consign-service
> - declared, unverified: ts-admin-travel-service -> ts-travel-service
> - declared, unverified: ts-admin-travel-service -> ts-travel2-service
> - declared, unverified: ts-admin-travel-service -> ts-station-service
> - declared, unverified: ts-admin-order-service -> ts-order-service
> - declared, unverified: ts-admin-order-service -> ts-order-other-service
> - declared, unverified: ts-travel2-service -> ts-basic-service
> - declared, unverified: ts-travel2-service -> ts-seat-service
> - declared, unverified: ts-user-service -> ts-auth-service
> - declared, unverified: ts-seat-service -> ts-order-service
> - declared, unverified: ts-seat-service -> ts-order-other-service
> - declared, unverified: ts-order-service -> ts-station-service
> - declared, unverified: ts-voucher-service -> ts-order-service
> - declared, unverified: ts-voucher-service -> ts-order-other-service
> - declared, unverified: ts-gateway-service -> ts-admin-basic-info-service
> - declared, unverified: ts-gateway-service -> ts-admin-order-service
> - declared, unverified: ts-gateway-service -> ts-admin-route-service
> - declared, unverified: ts-gateway-service -> ts-admin-travel-service
> - declared, unverified: ts-gateway-service -> ts-admin-user-service
> - declared, unverified: ts-gateway-service -> ts-assurance-service
> - declared, unverified: ts-gateway-service -> ts-auth-service
> - declared datastore edge, unverified: ts-delivery-service -> mysql
> - declared datastore edge, unverified: ts-food-delivery-service -> mysql
> - declared datastore edge, unverified: ts-notification-service -> mysql
> 
> ### Query: unobserved-edges()
> 66 edge(s):
> - ts-admin-basic-info-service -> ts-contacts-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-basic-info-service/src/main/java/adminbasic/service/AdminBasicInfoServiceImpl.java:44 (+2 more)
> - ts-travel-plan-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:244
> - ts-travel-plan-service -> ts-route-plan-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:257 (+2 more)
> - ts-travel-plan-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:294
> - ts-travel-plan-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:307
> - ts-common -> github.com [external]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40
> - ts-route-plan-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-route-plan-service/src/main/java/plan/service/RoutePlanServiceImpl.java:205 (+1 more)
> - ts-route-plan-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-route-plan-service/src/main/java/plan/service/RoutePlanServiceImpl.java:215 (+1 more)
> - ts-preserve-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:129
> - ts-preserve-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:278
> - ts-preserve-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:365
> - ts-preserve-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:396
> - ts-preserve-service -> ts-food-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:411
> - ts-preserve-service -> ts-consign-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:425
> - ts-wait-order-service -> ts-preserve-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-wait-order-service/src/main/java/waitorder/utils/PollThread.java:75
> - ts-rebook-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-rebook-service/src/main/java/rebook/service/RebookServiceImpl.java:251
> - ts-rebook-service -> ts-inside-payment-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-rebook-service/src/main/java/rebook/service/RebookServiceImpl.java:445
> - ts-inside-payment-service -> ts-payment-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-inside-payment-service/src/main/java/inside_payment/service/InsidePaymentServiceImpl.java:110 (+1 more)
> - ts-inside-payment-service -> rest-service-external [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-inside-payment-service/src/main/java/inside_payment/async/AsyncTask.java:27
> - ts-admin-route-service -> ts-route-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-route-service/src/main/java/adminroute/service/AdminRouteServiceImpl.java:40 (+1 more)
> - ts-admin-route-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-route-service/src/main/java/adminroute/service/AdminRouteServiceImpl.java:103
> - ts-basic-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:345
> - ts-basic-service -> ts-train-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:376
> - ts-basic-service -> ts-route-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:407
> - ts-basic-service -> ts-price-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:461
> - ts-order-other-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-order-other-service/src/main/java/other/service/OrderOtherServiceImpl.java:227
> - ts-travel-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java:347 (+1 more)
> - ts-travel-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java:552
> - ts-cancel-service -> ts-notification-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-cancel-service/src/main/java/cancel/service/CancelServiceImpl.java:148
> - ts-cancel-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-cancel-service/src/main/java/cancel/service/CancelServiceImpl.java:245
> - ts-cancel-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-cancel-service/src/main/java/cancel/service/CancelServiceImpl.java:269
> - ts-food-service -> ts-station-food-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-food-service/src/main/java/foodsearch/service/FoodServiceImpl.java:286
> - ts-preserve-other-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:132
> - ts-preserve-other-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:277
> - ts-preserve-other-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:367
> - ts-preserve-other-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:397
> - ts-preserve-other-service -> ts-food-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:413
> - ts-preserve-other-service -> ts-consign-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-preserve-other-service/src/main/java/preserveOther/service/PreserveOtherServiceImpl.java:427
> - ts-admin-travel-service -> ts-travel-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-travel-service/src/main/java/admintravel/service/AdminTravelServiceImpl.java:49
> - ts-admin-travel-service -> ts-travel2-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-travel-service/src/main/java/admintravel/service/AdminTravelServiceImpl.java:67
> - ts-admin-travel-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-travel-service/src/main/java/admintravel/service/AdminTravelServiceImpl.java:233
> - ts-admin-order-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-order-service/src/main/java/adminorder/service/AdminOrderServiceImpl.java:48 (+2 more)
> - ts-admin-order-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-admin-order-service/src/main/java/adminorder/service/AdminOrderServiceImpl.java:66 (+2 more)
> - ts-travel2-service -> ts-basic-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel2-service/src/main/java/travel2/service/TravelServiceImpl.java:264 (+1 more)
> - ts-travel2-service -> ts-seat-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-travel2-service/src/main/java/travel2/service/TravelServiceImpl.java:463
> - ts-user-service -> ts-auth-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-user-service/src/main/java/user/service/impl/UserServiceImpl.java:94
> - ts-seat-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-seat-service/src/main/java/seat/service/SeatServiceImpl.java:60 (+1 more)
> - ts-seat-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-seat-service/src/main/java/seat/service/SeatServiceImpl.java:73 (+1 more)
> - ts-order-service -> ts-station-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-order-service/src/main/java/order/service/OrderServiceImpl.java:212
> - ts-voucher-service -> ts-order-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-voucher-service/server.py:51
> - ts-voucher-service -> ts-order-other-service [sync-http]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: ts-voucher-service/server.py:52
> - ts-voucher-service -> ts-voucher-mysql [db]; confidence=documented; provenance=code; runtime observed: no; provenance ref: code: docker-compose.yml (+1 more)
> - ts-gateway-service -> ts-admin-basic-info-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 16-20
> - ts-gateway-service -> ts-admin-order-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 21-25
> - ts-gateway-service -> ts-admin-route-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 26-30
> - ts-gateway-service -> ts-admin-travel-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 31-35
> - ts-gateway-service -> ts-admin-user-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 36-40
> - ts-gateway-service -> ts-assurance-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 41-45
> - ts-gateway-service -> ts-auth-service [sync-http]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-gateway-service/src/main/resources/application.yml lines 46-50
> - ts-delivery-service -> mysql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-delivery-service/src/main/resources/application.yml
> - ts-delivery-service -> rabbitmq [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-delivery-service/src/main/resources/application.yml
> - ts-food-delivery-service -> mysql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-food-delivery-service/src/main/resources/application.yml
> - ts-notification-service -> mysql [db]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-notification-service/src/main/resources/application.yml
> - ts-notification-service -> rabbitmq [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc: ts-notification-service/src/main/resources/application.yml
> - rabbitmq -> ts-notification-service [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc
> - rabbitmq -> ts-delivery-service [async]; confidence=documented; provenance=doc; runtime observed: no; provenance ref: doc
> 
> 

### 哪些微服務有自己的資料表？

- gold (db-users, hold-out sentence): [ts-delivery-service, ts-food-delivery-service, ts-notification-service, mysql]
- plan: router after rewrite "哪些服務會寫入 DB？" db-users 1.00 (next dependents-of 0.58) → [db-users()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的基礎設施依賴部分，有以下微服務明確宣告使用了資料庫（通常意味著有自己的資料表）：
> 
> - ts-delivery-service（使用 MySQL）
> - ts-food-delivery-service（使用 MySQL）
> - ts-notification-service（使用 MySQL）
> 
> 這三個服務在其配置文件或文件中有使用 MySQL 的證據，通常代表它們各自管理自己的資料表。
> 
> 其他服務雖然有文檔和配置，但沒有明確指出使用資料庫，因此無法確定它們是否有自己的資料表。

**rag** — P 0.20, R 0.50, off-graph names 0 (not in the report either: 0)

> 根據報告中的配置檔案資訊，以下微服務有自己的資料表（資料庫連線設定）：
> 
> - ts-travel-service（使用 MySQL，配置檔案中有 spring.datasource.url）
> - ts-payment-service（使用 MySQL，配置檔案中有 spring.datasource.url）
> - ts-food-delivery-service（使用 MySQL，配置檔案中有 spring.datasource.url）
> - ts-assurance-service（使用 MySQL，配置檔案中有 spring.datasource.url）
> - ts-train-service（使用 MySQL，配置檔案中有 spring.datasource.url）
> - ts-contacts-service（使用 MySQL，配置檔案中有 spring.datasource.url）
> - ts-food-service（使用 MySQL，配置檔案中有 spring.datasource.url）
> - ts-auth-service（使用 MySQL，配置檔案中有 spring.datasource.url）
> - ts-train-food-service（使用 MySQL，配置檔案中有 spring.datasource.url）
> 
> 這些服務在其資源檔（如 application.yml 或 application.yaml）中設定了資料庫連線字串，表示它們各自管理自己的資料表。

**depweaver-before** — P 1.00, R 0.75, off-graph names 0 (not in the report either: 0)

> 根據報告中的資料庫使用邊（db-users查詢結果），以下微服務有自己的資料表（即連接到mysql資料庫）：
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> 這些連接是從文件中宣告的，但在本次靜態分析中未觀察到執行期流量。

**depweaver** — P 1.00, R 0.75, off-graph names 0 (not in the report either: 0)

> 根據報告中的資料庫使用邊（db-users查詢結果），以下微服務有自己的資料表（即連接到mysql資料庫）：
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> 這些連接是從文件中宣告的，但在本次靜態分析中未觀察到執行期流量。

### where does data get persisted, and by which services?

- gold (db-users, hold-out sentence): [ts-delivery-service, ts-food-delivery-service, ts-notification-service, mysql]
- plan: router db-users 0.85 (next undeployed 0.42) → [db-users()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Based on the dependency analysis report, data persistence is indicated by the services that have documented dependencies on databases. Specifically:
> 
> - **ts-delivery-service** persists data in a MySQL database.
> - **ts-food-delivery-service** persists data in a MySQL database.
> - **ts-notification-service** persists data in a MySQL database.
> 
> These services have configuration or documentation evidence showing their connection to MySQL databases. No other services are explicitly documented to persist data in databases according to the report.

**rag** — P 1.00, R 0.75, off-graph names 1 (not in the report either: 0)

> The report indicates that database usage is documented and configured for relevant services, but specific schema or usage details are limited. The services documented to use databases or handle data persistence include:
> 
> - ts-delivery-service: Handles delivery-related services and uses a database (details limited).
> - ts-food-delivery-service: Manages food delivery services and uses a database (details limited).
> - ts-notification-service: Handles sending notifications and uses a database (details limited).
> 
> Other services may also persist data, but explicit database usage is only documented for these services in the report. The exact database schemas or persistence mechanisms are not detailed.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Data persistence in this system is done via the single database node named "mysql." The services that are documented to use this database for persistence are:
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> These three services have documented database edges to "mysql" based on repository documentation (application.yml files), but no runtime invocation was observed since this is a static (greenfield) analysis.
> 
> Summary:
> - Database: mysql
> - Persisting services: ts-delivery-service, ts-food-delivery-service, ts-notification-service
> - Evidence: documented in configuration files (application.yml)
> - Runtime usage: not observed (static analysis)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Data persistence in this system is done via the single database node named "mysql." The services that are documented to use this database for persistence are:
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> These three services have documented database edges to "mysql" based on repository documentation (application.yml files), but no runtime invocation was observed since this is a static (greenfield) analysis.
> 
> Summary:
> - Database: mysql
> - Persisting services: ts-delivery-service, ts-food-delivery-service, ts-notification-service
> - Evidence: documented in configuration files (application.yml)
> - Runtime usage: not observed (static analysis)

### 按依賴關係，服務要分幾批依序上線？

- gold (deploy-order, hold-out sentence): [ts-admin-basic-info-service, ts-travel-plan-service, ts-common, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, github.com, rest-service-external, mysql, rabbitmq]
- plan: llm planner → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 0.95, R 0.46, off-graph names 0 (not in the report either: 0)

> 根據靜態依賴分析報告，系統中服務之間的同步依賴主要體現在 ts-gateway-service 作為入口，依賴多個後端服務的路由配置。異步依賴方面，主要是 ts-notification-service 和 ts-delivery-service 消費 RabbitMQ 消息，且有其他服務向 RabbitMQ 發送消息。
> 
> 由於沒有明確的服務間同步調用鏈路，只能根據依賴關係和消息隊列消費者的先後關係來推斷上線批次。
> 
> 建議的上線批次如下：
> 
> 1. **基礎設施和消息中間件**
>    - RabbitMQ（消息隊列）
>    - MySQL（數據庫）
> 
> 2. **基礎服務和核心後端服務**
>    - ts-auth-service（認證服務）
>    - ts-config-service（配置服務）
>    - ts-basic-service（基礎服務）
>    - ts-admin-basic-info-service（管理基礎信息）
>    - ts-admin-order-service（管理訂單）
>    - ts-admin-route-service（管理路線）
>    - ts-admin-travel-service（管理旅行）
>    - ts-assurance-service（保險服務）
>    - ts-route-service（路線服務）
>    - ts-route-plan-service（路線規劃）
>    - ts-seat-service（座位服務）
>    - ts-price-service（價格服務）
>    - ts-preserve-service（訂票服務）
>    - ts-rebook-service（改簽服務）
> 
> 3. **消息生產者服務**
>    - 可能向 RabbitMQ 發送消息的服務，如 ts-preserve-service、ts-food-delivery-service（具體生產者未明確）
> 
> 4. **消息消費者服務**
>    - ts-delivery-service（消費 food_delivery 隊列）
>    - ts-notification-service（消費 notification_queue 隊列）
> 
> 5. **入口服務**
>    - ts-gateway-service（作為所有服務的統一入口）
> 
> 總結：
> 
> - 先部署基礎設施（RabbitMQ、MySQL）
> - 再部署核心後端服務，確保業務邏輯和數據服務可用
> - 部署消息生產者服務，開始產生異步事件
> - 部署消息消費者服務，處理異步消息
> - 最後部署網關服務，對外提供統一入口
> 
> 這樣分批上線可以確保依賴的基礎設施和服務先可用，避免因依賴服務未就緒導致調用失敗。

**rag** — P 0.00, R 0.00, off-graph names 26 (not in the report either: 0)

> 根據依賴關係分析報告和服務間的同步HTTP調用路徑，系統中各服務存在相互依賴，需分批次依序上線以確保依賴服務先行可用。從提供的資料可推測主要依賴關係如下：
> 
> 1. 基礎服務（如 basic-service、station-service、travel-service、seat-service、price-service 等）  
>    - 這些服務提供基礎數據和功能，其他服務多依賴它們的API。
> 
> 2. 訂單相關服務（order-service、order-other-service、admin-order-service）  
>    - 依賴基礎服務提供的車站、座位、行程等資訊。
> 
> 3. 預訂、改簽、候補等服務（preserve-service、rebook-service、wait-order-service）  
>    - 依賴訂單服務和基礎服務。
> 
> 4. 餐飲相關服務（food-service、food-delivery-service、station-food-service）  
>    - 依賴基礎服務和訂單服務。
> 
> 5. 內部支付服務（inside-payment-service）  
>    - 依賴訂單服務和支付相關服務。
> 
> 6. 管理類服務（admin-basic-info-service、admin-travel-service、admin-route-service、admin-user-service）  
>    - 依賴基礎服務和訂單服務。
> 
> 7. 認證授權服務（auth-service、user-service、security-service）  
>    - 其他服務依賴認證授權服務。
> 
> 8. 其他輔助服務（contacts-service、consign-service、cancel-service、avatar-service 等）
> 
> 綜合以上，建議分為以下批次依序上線：
> 
> - **第一批（基礎服務）**：basic-service、station-service、travel-service、seat-service、price-service  
> - **第二批（認證授權服務）**：auth-service、user-service、security-service  
> - **第三批（訂單服務）**：order-service、order-other-service、admin-order-service  
> - **第四批（預訂及候補服務）**：preserve-service、rebook-service、wait-order-service  
> - **第五批（餐飲服務）**：food-service、food-delivery-service、station-food-service  
> - **第六批（支付服務）**：inside-payment-service  
> - **第七批（管理服務）**：admin-basic-info-service、admin-travel-service、admin-route-service、admin-user-service  
> - **第八批（輔助服務）**：contacts-service、consign-service、cancel-service、avatar-service  
> 
> 此分批順序確保每批服務所依賴的服務已經上線並可用，避免啟動時因依賴缺失導致錯誤。

**depweaver-before** — P 1.00, R 0.98, off-graph names 0 (not in the report either: 0)

> 根據依賴關係，服務需要分 7 批依序上線，從最底層開始，確保每個服務啟動時其依賴的服務已經運行：
> 
> 1. 第1批（tier 6）：mysql、rabbitmq
> 2. 第2批（tier 5）：ts-station-service
> 3. 第3批（tier 4）：ts-order-other-service、ts-train-service、ts-price-service、ts-order-service、ts-route-service
> 4. 第4批（tier 3）：ts-basic-service、ts-station-food-service、ts-seat-service
> 5. 第5批（tier 2）：ts-consign-service、ts-travel-service、ts-payment-service、ts-contacts-service、ts-food-service、ts-travel2-service、rest-service-external
> 6. 第6批（tier 1）：ts-admin-basic-info-service、ts-route-plan-service、ts-preserve-service、ts-inside-payment-service、ts-assurance-service、ts-admin-route-service、ts-auth-service、ts-admin-user-service、ts-admin-travel-service、ts-admin-order-service、ts-notification-service
> 7. 第7批（tier 0）：ts-travel-plan-service、ts-common、ts-wait-order-service、ts-delivery-service、ts-rebook-service、ts-voucher-service、ts-food-delivery-service、ts-cancel-service、ts-preserve-other-service、ts-user-service、ts-gateway-service
> 
> 這個順序是根據服務間的呼叫深度計算得出，確保每個服務啟動時其依賴的服務已經可用。

**depweaver** — P 1.00, R 0.98, off-graph names 0 (not in the report either: 0)

> 根據依賴關係，服務需要分 7 批依序上線，從最底層開始，確保每個服務啟動時其依賴的服務已經運行：
> 
> 1. 第1批（tier 6）：mysql、rabbitmq
> 2. 第2批（tier 5）：ts-station-service
> 3. 第3批（tier 4）：ts-order-other-service、ts-train-service、ts-price-service、ts-order-service、ts-route-service
> 4. 第4批（tier 3）：ts-basic-service、ts-station-food-service、ts-seat-service
> 5. 第5批（tier 2）：ts-consign-service、ts-travel-service、ts-payment-service、ts-contacts-service、ts-food-service、ts-travel2-service、rest-service-external
> 6. 第6批（tier 1）：ts-admin-basic-info-service、ts-route-plan-service、ts-preserve-service、ts-inside-payment-service、ts-assurance-service、ts-admin-route-service、ts-auth-service、ts-admin-user-service、ts-admin-travel-service、ts-admin-order-service、ts-notification-service
> 7. 第7批（tier 0）：ts-travel-plan-service、ts-common、ts-wait-order-service、ts-delivery-service、ts-rebook-service、ts-voucher-service、ts-food-delivery-service、ts-cancel-service、ts-preserve-other-service、ts-user-service、ts-gateway-service
> 
> 這個順序是根據服務間的呼叫深度計算得出，確保每個服務啟動時其依賴的服務已經可用。

### what's a safe bring-up sequence for all the services?

- gold (deploy-order, hold-out sentence): [ts-admin-basic-info-service, ts-travel-plan-service, ts-common, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, github.com, rest-service-external, mysql, rabbitmq]
- plan: router deploy-order 0.56 (next undeployed 0.44), second opinion AGREE → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 0.88, R 0.51, off-graph names 2 (not in the report either: 0)

> Based on the static dependency analysis report for the `FudanSELab/train-ticket` microservice system, a safe bring-up sequence should consider the dependencies and roles of each service, especially infrastructure dependencies like databases and message brokers, and the gateway service that routes requests to application services.
> 
> Here is a recommended safe bring-up sequence:
> 
> 1. **Infrastructure Services**
>    - Start external infrastructure dependencies first:
>      - MySQL database (used by ts-delivery-service, ts-food-delivery-service, ts-notification-service)
>      - RabbitMQ message broker (used by ts-delivery-service, ts-notification-service, and others producing/consuming messages)
> 
> 2. **Core Configuration and Authentication Services**
>    - `ts-config-service` (manages system configurations)
>    - `ts-auth-service` (provides user authentication services)
> 
> 3. **Basic and Administrative Services**
>    - `ts-basic-service` (provides basic services)
>    - Administrative services:
>      - `ts-admin-basic-info-service`
>      - `ts-admin-order-service`
>      - `ts-admin-route-service`
>      - `ts-admin-travel-service`
>      - `ts-admin-user-service` (not explicitly listed in components but referenced in gateway routes; if exists, start here)
> 
> 4. **Business Logic Services**
>    - `ts-route-service` and `ts-route-plan-service` (manage and plan train routes)
>    - `ts-seat-service` (manages seat allocation)
>    - `ts-price-service` (calculates ticket pricing)
>    - `ts-preserve-service` (manages ticket reservation)
>    - `ts-assurance-service` (handles ticket assurance)
>    - `ts-cancel-service` (handles order cancellation and refunds)
>    - `ts-rebook-service` (handles ticket rebooking)
>    - `ts-execute-service` (executes ticket collection)
> 
> 5. **Delivery and Notification Services**
>    - `ts-food-delivery-service` (manages food delivery)
>    - `ts-delivery-service` (handles delivery-related services)
>    - `ts-notification-service` (handles sending notifications)
> 
> 6. **Gateway Service**
>    - `ts-gateway-service` (acts as the single entry point for all service calls)
> 
> 7. **Other Services**
>    - `ts-news-service` (provides news-related services)
> 
> **Notes:**
> - The gateway service should be started last after all backend services it routes to are up and running to avoid routing to unavailable services.
> - Infrastructure services (MySQL, RabbitMQ) must be available before dependent services start.
> - Some services depend on asynchronous messaging via RabbitMQ (e.g., ts-notification-service consumes messages), so RabbitMQ must be ready before these services start.
> - Since runtime invocation and exact dependencies are not fully confirmed, this sequence is based on documented roles and dependencies from static analysis.
> 
> This sequence aims to ensure that dependent services have their required infrastructure and upstream services available when they start.

**rag** — P 0.95, R 0.46, off-graph names 5 (not in the report either: 2)

> The report does not provide an explicit safe bring-up sequence for all services. However, based on the documented roles and dependencies, a reasonable approach can be inferred:
> 
> 1. Start foundational services that provide basic and authentication capabilities:
>    - ts-basic-service (provides basic services)
>    - ts-auth-service (provides user authentication services)
> 
> 2. Start core application services that other services depend on, such as:
>    - ts-gateway-service (acts as the single entry point for all service calls)
>    - ts-assurance-service (handles assurance-related services)
>    - ts-delivery-service (handles delivery-related services)
>    - ts-notification-service (handles sending notifications)
>    - ts-route-plan-service (provides train route planning services)
>    - ts-news-service (provides news-related services)
>    - ts-cancel-service (handles order cancellations and refunds)
> 
> 3. Start specialized services that depend on the above, such as:
>    - ts-admin-order-service (admin order management)
>    - ts-preserve-service and ts-preserve-other-service (preservation-related services)
>    - ts-food-service and ts-food-delivery-service (food-related services)
>    - ts-seat-service (seat management)
>    - ts-rebook-service (rebooking services)
>    - ts-inside-payment-service (payment processing)
>    - ts-user-service (user management)
>    - ts-wait-order-service (waiting order management)
>    - ts-admin-user-service (admin user management)
> 
> Because the ts-gateway-service acts as the single entry point and routes requests to other services, it should be started early after foundational services.
> 
> Note that the exact HTTP methods, ports, and runtime dependencies are not fully documented, so this sequence is based on static configuration and roles. It is recommended to validate the sequence with runtime testing and adjust as needed.
> 
> In summary, bring up foundational and gateway services first, then core application services, followed by specialized dependent services.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The safe bring-up (deployment) sequence for all services, starting from the deepest tier so each service finds its dependencies already running, is:
> 
> 1. Tier 6: mysql, rabbitmq  
> 2. Tier 5: ts-station-service  
> 3. Tier 4: ts-order-other-service, ts-train-service, ts-price-service, ts-order-service, ts-route-service  
> 4. Tier 3: ts-basic-service, ts-station-food-service, ts-seat-service  
> 5. Tier 2: ts-consign-service, ts-travel-service, ts-payment-service, ts-contacts-service, ts-food-service, ts-travel2-service, rest-service-external  
> 6. Tier 1: ts-admin-basic-info-service, ts-route-plan-service, ts-preserve-service, ts-inside-payment-service, ts-assurance-service, ts-admin-route-service, ts-auth-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-notification-service  
> 7. Tier 0: ts-travel-plan-service, ts-common, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-food-delivery-service, ts-cancel-service, ts-preserve-other-service, ts-user-service, ts-gateway-service  
> 
> External hosts like github.com are assumed reachable and not deployed here.
> 
> This order ensures all hard dependencies are started before the services that depend on them. (Source: Graph Facts, deploy-order())

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The safe bring-up (deployment) sequence for all services, starting from the deepest tier so each service finds its dependencies already running, is:
> 
> 1. Tier 6: mysql, rabbitmq  
> 2. Tier 5: ts-station-service  
> 3. Tier 4: ts-order-other-service, ts-train-service, ts-price-service, ts-order-service, ts-route-service  
> 4. Tier 3: ts-basic-service, ts-station-food-service, ts-seat-service  
> 5. Tier 2: ts-consign-service, ts-travel-service, ts-payment-service, ts-contacts-service, ts-food-service, ts-travel2-service, rest-service-external  
> 6. Tier 1: ts-admin-basic-info-service, ts-route-plan-service, ts-preserve-service, ts-inside-payment-service, ts-assurance-service, ts-admin-route-service, ts-auth-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-notification-service  
> 7. Tier 0: ts-travel-plan-service, ts-common, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-food-delivery-service, ts-cancel-service, ts-preserve-other-service, ts-user-service, ts-gateway-service  
> 
> External hosts like github.com are assumed reachable and not deployed here.
> 
> This order ensures all hard dependencies are started before the services that depend on them. (Source: Graph Facts, deploy-order())

### 有沒有需要開 ServiceEntry 才能連的外部服務？

- gold (externals, hold-out sentence): [ts-common, github.com]
- plan: router externals 0.59 (next async 0.46) → [externals()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據分析報告，系統中有一個外部服務依賴：
> 
> - ts-common 依賴 github.com（外部服務）
> 
> 這是一個外部的 GitHub 服務，從代碼和文檔中有使用證據，但沒有運行時觀察到的連接。
> 
> 因此，如果系統部署在 Kubernetes 且使用 Istio 等服務網格，且需要訪問 github.com，通常需要配置 ServiceEntry 來允許集群內服務訪問該外部服務。
> 
> 總結：是的，ts-common 需要訪問 github.com，可能需要開啟 ServiceEntry 才能連接該外部服務。

**rag** — P 0.00, R 0.00, off-graph names 0 (not in the report either: 0)

> 根據提供的報告內容，所有服務的 URL 配置均指向內部服務名稱（如 ts-order-service、ts-security-service 等）或內部 Kubernetes 服務名稱，並未發現明確指向外部網路或外部服務的 URL。
> 
> 此外，報告中也沒有提及任何需要透過 ServiceEntry（Istio 中用於允許外部服務訪問的資源）來連接的外部服務。
> 
> 因此，根據目前的資料，沒有需要開啟 ServiceEntry 才能連接的外部服務。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實：
> 
> - 唯一的外部服務節點是 github.com，ts-common 服務有一條指向 github.com 的邊，這條邊是由程式碼文件宣告的，但沒有執行期觀察到。
> 
> - 這條邊屬於「documented」信心等級，且沒有執行期流量觀察。
> 
> 報告中沒有提及需要 Kubernetes 的 ServiceEntry 來連接外部服務的設定或需求。
> 
> 因此，根據本報告，目前沒有明確指出需要開啟 ServiceEntry 才能連的外部服務。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實：
> 
> - 唯一的外部服務節點是 github.com，ts-common 服務有一條指向 github.com 的邊，這條邊是由程式碼文件宣告的，但沒有執行期觀察到。
> 
> - 這條邊屬於「documented」信心等級，且沒有執行期流量觀察。
> 
> 報告中沒有提及需要 Kubernetes 的 ServiceEntry 來連接外部服務的設定或需求。
> 
> 因此，根據本報告，目前沒有明確指出需要開啟 ServiceEntry 才能連的外部服務。

### which calls go out to hosts outside the mesh?

- gold (externals, hold-out sentence): [ts-common, github.com]
- plan: router externals 0.60 (next dependents-of 0.45) → [externals()]
- plan before the refiner: the same queries

**report-only** — P 0.50, R 1.00, off-graph names 1 (not in the report either: 1)

> The provided dependency analysis report does not contain any evidence or documentation of calls going out to hosts outside the service mesh. All identified dependencies and service calls are internal to the microservice system or involve infrastructure components like databases and message brokers, which are not explicitly indicated as external hosts outside the mesh.
> 
> Specifically:
> 
> - The report lists internal microservices and their synchronous HTTP gateway routes.
> - Infrastructure dependencies include MySQL databases and RabbitMQ message brokers, but these are not confirmed as external hosts outside the mesh.
> - There is a mention of an external dependency: ts-common depends on github.com (an external service), but this is a code-level dependency (e.g., for Swagger configuration) and not a runtime service call outside the mesh.
> - No runtime or cluster data is available to confirm actual network calls or external host communication.
> 
> Therefore, based on the static analysis report, no outgoing calls to hosts outside the mesh are documented or observed.

**rag** — P 0.00, R 0.00, off-graph names 1 (not in the report either: 0)

> Based on the provided static analysis and code extraction data, there is only one explicit call to an external host outside the service mesh:
> 
> - HTTP GET request to URL: http://rest-service-external:16100/greet  
>   Evidence: ts-inside-payment-service/src/main/java/inside_payment/async/AsyncTask.java:27, High confidence
> 
> All other HTTP client calls use paths that appear to be internal API endpoints (e.g., /api/v1/...), with hosts coming from variables or properties, presumably internal services within the mesh. No other external hosts are explicitly identified in the code or configuration.
> 
> Therefore, the only known outgoing call to a host outside the mesh is from the inside-payment-service to rest-service-external at port 16100.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the graph facts and code extraction in this greenfield (static) analysis:
> 
> - Only one external host outside the mesh is identified: github.com.
> - There is one documented edge from the service ts-common to github.com.
> - This edge is declared in code (ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40) with high confidence but was not observed at runtime (no runtime traffic data in greenfield mode).
> - No other external hosts or calls outside the mesh are found in the graph.
> 
> So, the only call going out to a host outside the mesh is from ts-common to github.com, declared in code but not runtime-observed.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the graph facts and code extraction in this greenfield (static) analysis:
> 
> - Only one external host outside the mesh is identified: github.com.
> - There is one documented edge from the service ts-common to github.com.
> - This edge is declared in code (ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40) with high confidence but was not observed at runtime (no runtime traffic data in greenfield mode).
> - No other external hosts or calls outside the mesh are found in the graph.
> 
> So, the only call going out to a host outside the mesh is from ts-common to github.com, declared in code but not runtime-observed.

### 有哪些溝通是非同步、不等回應的？

- gold (async, hold-out sentence): [ts-delivery-service, ts-notification-service, rabbitmq]
- plan: router async 0.70 (next undeployed 0.42) → [async()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據分析報告，系統中存在以下非同步、不等回應的溝通：
> 
> 1. PreserveService 透過 RabbitMQ 發送通知訊息（Producer角色），但具體是哪個服務作為Producer未明確指出。
> 
> 2. ts-notification-service 作為 RabbitMQ 的消費者（Consumer），透過 AMQP 協議從隊列 notification_queue 接收通知訊息。
> 
> 3. ts-delivery-service 作為 RabbitMQ 的消費者（Consumer），透過 AMQP 協議從隊列 food_delivery 接收配送相關訊息。
> 
> 4. 另一個未明確指定的服務作為 Producer，向 RabbitMQ 的 food_delivery 隊列發送訊息。
> 
> 總結：系統中利用 RabbitMQ 實現了非同步消息傳遞，ts-notification-service 和 ts-delivery-service 是已知的消費者，PreserveService 和某個未明確指定的服務是消息生產者。這些溝通均為非同步、不等回應的模式。

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告內容，系統中有使用RabbitMQ作為訊息代理的非同步溝通方式：
> 
> - ts-delivery-service 是 RabbitMQ 的消費者，使用 AMQP 協議，透過 @RabbitListener 監聽佇列處理 Delivery 物件。
> - ts-notification-service 也是 RabbitMQ 的消費者，使用 AMQP 協議，透過 @RabbitListener 監聽佇列處理 NotifyInfo 物件。
> 
> 這些非同步溝通是透過訊息佇列進行，通常是非同步且不等回應的。報告中未明確指出具體的事件類型或交換機名稱，但確認了這些服務與 RabbitMQ 的非同步關係。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，非同步且不等回應的溝通有以下幾條邊，都是透過 RabbitMQ 訊息佇列進行的 AMQP 非同步通訊：
> 
> - ts-delivery-service -> rabbitmq（非同步，文件中有記錄，未觀察到執行期流量）
> - ts-notification-service -> rabbitmq（非同步，文件中有記錄，未觀察到執行期流量）
> - rabbitmq -> ts-notification-service（非同步，文件中有記錄，未觀察到執行期流量）
> - rabbitmq -> ts-delivery-service（非同步，文件中有記錄，未觀察到執行期流量）
> 
> 這些非同步關係均由文件與設定宣告，執行期未觀察到流量（因為是靜態分析模式）。它們是典型的生產者-佇列-消費者模式，雙向非同步通訊。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，非同步且不等回應的溝通有以下幾條邊，都是透過 RabbitMQ 訊息佇列進行的 AMQP 非同步通訊：
> 
> - ts-delivery-service -> rabbitmq（非同步，文件中有記錄，未觀察到執行期流量）
> - ts-notification-service -> rabbitmq（非同步，文件中有記錄，未觀察到執行期流量）
> - rabbitmq -> ts-notification-service（非同步，文件中有記錄，未觀察到執行期流量）
> - rabbitmq -> ts-delivery-service（非同步，文件中有記錄，未觀察到執行期流量）
> 
> 這些非同步關係均由文件與設定宣告，執行期未觀察到流量（因為是靜態分析模式）。它們是典型的生產者-佇列-消費者模式，雙向非同步通訊。

### which services emit or listen for events?

- gold (async, hold-out sentence): [ts-delivery-service, ts-notification-service, rabbitmq]
- plan: router after rewrite "any queues or events?" async 1.00 (next about-report 0.40) → [async()]
- plan before the refiner: the same queries

**report-only** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> Based on the dependency analysis report:
> 
> Services that listen for events (consume messages) from RabbitMQ:
> - ts-notification-service (consumes from notification_queue)
> - ts-delivery-service (consumes from food_delivery queue)
> 
> Services that emit events (produce messages) to RabbitMQ:
> - The specific producers are not explicitly defined in the report, but:
>   - PreserveService is documented to send notifications via RabbitMQ.
>   - There is an unknown producer sending messages to the notification_queue.
>   - There is an unknown producer sending messages to the food_delivery queue, possibly related to ts-food-service.
> 
> In summary:
> - Consumers: ts-notification-service, ts-delivery-service
> - Producers: PreserveService (for notifications), unknown producers for notification_queue and food_delivery queue (possibly ts-food-service or others)

**rag** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> The services involved in emitting or listening for events via RabbitMQ are:
> 
> - ts-notification-service: Listens for notifications via RabbitMQ queues (evidence: RabbitReceive class with @RabbitListener processing NotifyInfo objects). The specific producer service and exact event type are not explicitly defined.
> 
> - ts-delivery-service: Listens on the "food_delivery" queue in RabbitMQ (evidence: RabbitListener class processing Delivery objects). The specific producer service for this queue is unknown.
> 
> - ts-food-service: Defines the "food_delivery" queue in RabbitMQ (evidence: Queues.java). It is implied as a producer for the food_delivery queue but not explicitly confirmed.
> 
> RabbitMQ is the broker used for these asynchronous workflows. Exact event types, exchanges, routing keys, and producers for some queues remain unknown or undocumented.

**depweaver-before** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> From the report's asynchronous workflow analysis:
> 
> - Services emitting (producing) events to RabbitMQ:
>   - ts-delivery-service (emits events to RabbitMQ)
>   - ts-notification-service (emits events to RabbitMQ)
>   - ts-food-service (implied producer for queue food_delivery, but not explicitly confirmed)
> 
> - Services listening (consuming) events from RabbitMQ:
>   - ts-delivery-service (consumes from RabbitMQ)
>   - ts-notification-service (consumes from RabbitMQ)
> 
> Details:
> - The exact event types, exchanges, routing keys, and topics are unknown due to missing explicit configuration.
> - Evidence includes RabbitListener annotations in ts-delivery-service and ts-notification-service, and configuration files referencing RabbitMQ.
> - Confidence is high for these asynchronous dependencies, but runtime observation is not available (greenfield mode).
> 
> Summary:
> - ts-delivery-service and ts-notification-service both produce and consume events via RabbitMQ.
> - ts-food-service is documented as producing to the food_delivery queue consumed by ts-delivery-service, but the producer service is not explicitly defined.
> 
> This is based on documented configuration and code annotations; no runtime traffic was observed.

**depweaver** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> From the report's asynchronous workflow analysis:
> 
> - Services emitting (producing) events to RabbitMQ:
>   - ts-delivery-service (emits events to RabbitMQ)
>   - ts-notification-service (emits events to RabbitMQ)
>   - ts-food-service (implied producer for queue food_delivery, but not explicitly confirmed)
> 
> - Services listening (consuming) events from RabbitMQ:
>   - ts-delivery-service (consumes from RabbitMQ)
>   - ts-notification-service (consumes from RabbitMQ)
> 
> Details:
> - The exact event types, exchanges, routing keys, and topics are unknown due to missing explicit configuration.
> - Evidence includes RabbitListener annotations in ts-delivery-service and ts-notification-service, and configuration files referencing RabbitMQ.
> - Confidence is high for these asynchronous dependencies, but runtime observation is not available (greenfield mode).
> 
> Summary:
> - ts-delivery-service and ts-notification-service both produce and consume events via RabbitMQ.
> - ts-food-service is documented as producing to the food_delivery queue consumed by ts-delivery-service, but the producer service is not explicitly defined.
> 
> This is based on documented configuration and code annotations; no runtime traffic was observed.


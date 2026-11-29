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
| report-only | 0.723 | 0.429 | 0.427 | 0.00 | 0.00 | 7 |
| rag | 0.734 | 0.324 | 0.391 | 1.10 | 0.30 | 7 |
| depweaver-before | 1.000 | 1.000 | 1.000 | 0.00 | 0.00 | 0 |
| depweaver | 1.000 | 1.000 | 1.000 | 0.00 | 0.00 | 0 |

## Hold-out sentences

19 sentences of the 2026-09-14 router hold-out for this project: one expected intent, a non-empty node set as the engine's answer for it. They were written to be phrased unlike the router's examples; the refiner had a say on **11** of them and the queries that were run differ on **2**. Kept apart from the table above so that one stays comparable with the earlier rounds.

| arm | precision | recall | F1 | off-graph names / question | of those, not in the report | names beyond the question, "nothing" questions |
|---|---|---|---|---|---|---|
| report-only | 0.870 | 0.530 | 0.582 | 0.16 | 0.11 | — |
| rag | 0.677 | 0.420 | 0.482 | 1.00 | 0.11 | — |
| depweaver-before | 0.934 | 0.896 | 0.890 | 0.00 | 0.00 | — |
| depweaver | 0.987 | 1.000 | 0.992 | 0.00 | 0.00 | — |

- chat calls: 129 (568327 prompt + 17980 completion tokens)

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
| give me the edges no request has touched yet | mentioned-only 0.56 (next uncovered 0.54) unsure (unsure) | rewritten: "which declared edges have no traffic?" → uncovered 1.00 (next mentioned-only 0.66) | [mentioned-only()] | **[uncovered(), unobserved-edges()]** |
| 哪些微服務有自己的資料表？ | db-users 0.65 (next undeployed 0.57) unsure (unsure) | rewritten: "哪些服務有用到資料庫？" → db-users 1.00 (next dependents-of 0.58) | [db-users()] | same |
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

> 根據靜態分析報告，ts-preserve-service 本身被記錄為管理訂票流程的應用服務，但報告中沒有直接指出 ts-preserve-service 會同步呼叫其他服務。
> 
> 不過，從非同步通訊部分可推測，ts-preserve-service 可能會透過 RabbitMQ 發送通知訊息，這些訊息會被 ts-notification-service 消費。具體來說：
> 
> - ts-preserve-service 透過 RabbitMQ 發送通知（Producer角色，雖然報告未明確指定是 ts-preserve-service，但 Wiki 文件指出 PreserveService 會發送通知）。
> - ts-notification-service 從 RabbitMQ 消費通知訊息。
> 
> 因此，ts-preserve-service 主要的服務呼叫關係是透過 RabbitMQ 與 ts-notification-service 進行非同步通訊。
> 
> 總結：
> - ts-preserve-service 沒有明確的同步呼叫其他服務的證據。
> - ts-preserve-service 會透過 RabbitMQ 發送通知，間接與 ts-notification-service 互動。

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
> - travelservice
> - orderservice
> - foodservice
> - consignservice
> - basicservice
> - seatservice
> 
> 因此，ts-preserve-service 會呼叫的服務包括：
> - travelservice
> - orderservice
> - foodservice
> - consignservice
> - basicservice
> - seatservice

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
> 這些呼叫的證據均來自 ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java 的程式碼行。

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
> 這些呼叫的證據均來自 ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java 的程式碼行。

### Which services call ts-seat-service?

- gold (dependents-of): [ts-travel-plan-service, ts-preserve-service, ts-rebook-service, ts-travel-service, ts-preserve-other-service, ts-travel2-service, ts-seat-service]
- plan: router dependents-of 0.90 (next dependencies-of 0.85) → [dependents-of(ts-seat-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.14, off-graph names 0 (not in the report either: 0)

> The dependency analysis report does not document or configure any service calling ts-seat-service. There is no evidence of synchronous or asynchronous calls to ts-seat-service from other services in the static analysis.

**rag** — P 0.67, R 0.29, off-graph names 1 (not in the report either: 1)

> The services that call ts-seat-service based on the extracted code evidence are:
> 
> - ts-travel2-service: calls ts-seat-service at path /api/v1/seatservice/seats/left_tickets
> - ts-seat-service itself: calls ts-seat-service at paths /api/v1/orderservice/order/tickets and /api/v1/orderOtherService/orderOther/tickets (self-calls)
> - ts-order-service: calls ts-seat-service at path /api/v1/orderservice/order/tickets
> 
> So, explicitly, ts-travel2-service and ts-order-service call ts-seat-service. Also, ts-seat-service makes some self-calls.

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
> All these edges are documented in code with usage signals but have no runtime observation. The calls are referenced in specific source files, for example ts-travel-plan-service calls ts-seat-service at ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:244.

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
> All these edges are documented in code with usage signals but have no runtime observation. The calls are referenced in specific source files, for example ts-travel-plan-service calls ts-seat-service at ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:244.

### ts-basic-service 掛掉會影響哪些服務？

- gold (impact-of): [ts-travel-plan-service, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-basic-service, ts-travel-service, ts-preserve-other-service, ts-admin-travel-service, ts-travel2-service, ts-gateway-service]
- plan: router after rewrite "如果 ts-basic-service 掛了會影響誰？" impact-of 1.00 (next dependents-of 0.59) → [impact-of(ts-basic-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.10, off-graph names 0 (not in the report either: 0)

> 根据报告中的静态依赖和配置分析，ts-basic-service 服务本身被文档和配置中确认存在，但报告中没有显示其他服务对 ts-basic-service 有直接的同步调用依赖或异步消息依赖。
> 
> 具体来说：
> 
> - 在同步依赖候选中，没有发现任何服务通过网关或其他方式调用 ts-basic-service。
> - 在异步通信和消息队列依赖中，也没有提及 ts-basic-service 作为生产者或消费者。
> - 基础设施依赖部分也没有显示 ts-basic-service 依赖其他服务或被其他服务依赖。
> 
> 因此，基于当前静态分析报告，ts-basic-service 挂掉不会直接影响其他已知的服务。但需要注意：
> 
> - 该结论基于静态配置和文档，缺乏运行时调用数据。
> - 如果存在未记录的运行时调用或隐式依赖，可能会影响其他服务。
> 
> 总结：根据现有静态证据，ts-basic-service 挂掉不会影响其他服务。

**rag** — P 1.00, R 0.50, off-graph names 0 (not in the report either: 0)

> 根據提供的資料，ts-basic-service 提供基本服務，並且有多個 HTTP 端點供其他服務調用。從同步 HTTP 客戶端調用的證據來看，有以下服務會呼叫 ts-basic-service 的 API：
> 
> - ts-travel-service：呼叫 /api/v1/basicservice/basic/travels 和 /api/v1/basicservice/basic/travel 端點。
> - ts-preserve-other-service：呼叫 /api/v1/basicservice/basic/travel 和 /api/v1/seatservice/seats 端點（其中 basicservice 相關端點屬於 ts-basic-service）。
> - ts-travel2-service：呼叫 /api/v1/basicservice/basic/travels 和 /api/v1/basicservice/basic/travel 端點。
> 
> 此外，ts-basic-service 也被 ts-gateway-service 透過 gateway 路由配置代理，表示外部請求可能透過 gateway 進入 ts-basic-service。
> 
> 綜合以上，若 ts-basic-service 掛掉，會影響至少以下服務的功能：
> 
> - ts-travel-service（旅遊相關服務）
> - ts-preserve-other-service（保留相關服務）
> - ts-travel2-service（另一旅遊相關服務）
> - 透過 ts-gateway-service 的相關路由請求
> 
> 這些服務依賴 ts-basic-service 提供的基本服務接口，ts-basic-service 掛掉會導致它們無法正常取得基本服務資料或功能。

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
> 這些服務若 ts-basic-service 出現故障，可能會受到影響。此資訊來自程式碼宣告的相依關係，因為本次分析為靜態（greenfield）模式，無執行期流量觀察。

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
> 這些服務若 ts-basic-service 出現故障，可能會受到影響。此資訊來自程式碼宣告的相依關係，因為本次分析為靜態（greenfield）模式，無執行期流量觀察。

### What must be running before ts-preserve-service works?

- gold (startup-needs): [ts-preserve-service, ts-station-service, ts-consign-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-train-service, ts-food-service, ts-price-service, ts-seat-service, ts-order-service, ts-route-service]
- plan: router startup-needs 0.98 (next dependents-of 0.64) → [startup-needs(ts-preserve-service)]
- plan before the refiner: the same queries

**report-only** — P 0.33, R 0.08, off-graph names 0 (not in the report either: 0)

> Based on the static dependency analysis report, ts-preserve-service is documented as managing the ticket reservation process. However, there is no explicit runtime or synchronous dependency evidence showing which services must be running before ts-preserve-service works.
> 
> From the asynchronous communication section, it is indicated that ts-preserve-service sends notifications via RabbitMQ, which means:
> 
> - RabbitMQ message broker must be running for ts-preserve-service to send notifications asynchronously.
> 
> No direct synchronous service dependencies are documented for ts-preserve-service in the report.
> 
> Therefore, before ts-preserve-service works properly, at minimum:
> 
> - The RabbitMQ message broker must be running and accessible.
> 
> Other services that consume or produce messages related to ts-preserve-service (like ts-notification-service consuming from RabbitMQ) should ideally be running for full workflow, but this is not explicitly required for ts-preserve-service to function.
> 
> In summary:
> 
> - RabbitMQ must be running before ts-preserve-service works.
> - No other mandatory service dependencies are explicitly documented for ts-preserve-service in the report.

**rag** — P 1.00, R 0.38, off-graph names 0 (not in the report either: 0)

> Before ts-preserve-service works, the following services it calls via HTTP client calls must be running:
> 
> - ts-travel-service (path: /api/v1/travelservice/trip_detail)
> - ts-order-service (path: /api/v1/orderservice/order)
> - ts-food-service (path: /api/v1/foodservice/orders)
> - ts-consign-service (path: /api/v1/consignservice/consigns)
> 
> These dependencies are inferred from the synchronous HTTP client calls made by ts-preserve-service to these services' API endpoints.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before ts-preserve-service can work fully, the following services must be running (its transitive dependencies):
> 
> - Direct dependencies (depth 1):
>   - ts-basic-service
>   - ts-seat-service
>   - ts-travel-service
>   - ts-order-service
>   - ts-food-service
>   - ts-consign-service
> 
> - Indirect dependencies (depth 2):
>   - ts-station-service
>   - ts-train-service
>   - ts-route-service
>   - ts-price-service
>   - ts-order-other-service
>   - ts-station-food-service
> 
> These 12 services must be reachable for ts-preserve-service to function properly, according to the static code-declared dependency graph. No runtime observations are available.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before ts-preserve-service can work fully, the following services must be running (its transitive dependencies):
> 
> - Direct dependencies (depth 1):
>   - ts-basic-service
>   - ts-seat-service
>   - ts-travel-service
>   - ts-order-service
>   - ts-food-service
>   - ts-consign-service
> 
> - Indirect dependencies (depth 2):
>   - ts-station-service
>   - ts-train-service
>   - ts-route-service
>   - ts-price-service
>   - ts-order-other-service
>   - ts-station-food-service
> 
> These 12 services must be reachable for ts-preserve-service to function properly, according to the static code-declared dependency graph. No runtime observations are available.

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
> 這三個服務在其 application.yml 文件中宣告了對 mysql 的資料庫連線設定。報告中沒有其他服務直接用到資料庫 mysql 的紀錄。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，以下服務直接使用資料庫 mysql（宣告於文件中，但未觀察到執行期流量）：
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> 這三個服務在其 application.yml 文件中宣告了對 mysql 的資料庫連線設定。報告中沒有其他服務直接用到資料庫 mysql 的紀錄。

### Which dependencies have no runtime evidence?

- gold (unobserved-edges): [ts-admin-basic-info-service, ts-travel-plan-service, ts-common, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, github.com, rest-service-external, mysql, rabbitmq, ts-voucher-mysql]
- plan: llm planner, second opinion DISAGREE → [unobserved-edges()]
- plan before the refiner: router uncovered 0.66 (next externals 0.55) → [uncovered(), unobserved-edges()]

**report-only** — P 1.00, R 0.17, off-graph names 0 (not in the report either: 0)

> According to the report, all dependencies have no runtime evidence because this is a greenfield (static) analysis with no cluster or runtime data collected. Specifically:
> 
> - No synchronous service-to-service invocations were directly observed at runtime.
> - Infrastructure dependencies such as ts-common -> github.com, ts-delivery-service -> mysql and rabbitmq, ts-food-delivery-service -> mysql, ts-notification-service -> mysql and rabbitmq are declared but not observed at runtime.
> - Asynchronous communication workflows involving RabbitMQ queues (e.g., notification_queue, food_delivery) are documented and configured but lack runtime observation.
> 
> In summary, all documented dependencies lack runtime invocation or connection evidence in this analysis.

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

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> There are 66 dependencies with no runtime evidence in this greenfield (static) analysis. They are declared in code or documentation but not observed at runtime. Examples include:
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

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> There are 66 dependencies with no runtime evidence (not observed at runtime). They are all declared in code or documentation with usage signals but have no runtime invocation observed because this is a greenfield (static) analysis with no runtime or cluster data.
> 
> Examples include:
> - ts-admin-basic-info-service -> ts-contacts-service [sync-http]
> - ts-travel-plan-service -> ts-seat-service [sync-http]
> - ts-preserve-service -> ts-basic-service [sync-http]
> - ts-inside-payment-service -> ts-payment-service [sync-http]
> - ts-admin-route-service -> ts-route-service [sync-http]
> - ts-basic-service -> ts-station-service [sync-http]
> - ts-travel-service -> ts-basic-service [sync-http]
> - ts-cancel-service -> ts-notification-service [sync-http]
> - ts-food-service -> ts-station-food-service [sync-http]
> - ts-voucher-service -> ts-voucher-mysql [db]
> 
> All these edges are documented or configured but not runtime observed.
> 
> The complete list of these 66 edges is attached as `query-results.md` in this thread.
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
> - mysql 資料庫：由 ts-delivery-service、ts-food-delivery-service、ts-notification-service 宣告使用，未觀察到執行時連線，推測為外部管理的資料庫。
> - rabbitmq 訊息代理：由 ts-delivery-service、ts-notification-service 宣告使用，未觀察到執行時連線，推測為外部管理的訊息代理。
> 
> 總結來說，系統會連接到 github.com、MySQL 資料庫和 RabbitMQ 訊息代理這些外部主機，但目前沒有執行時的連線證據。

**rag** — P 0.00, R 0.00, off-graph names 9 (not in the report either: 1)

> 根據提供的報告內容，系統中各服務的配置中多數外部主機是以環境變數或預設主機名稱形式出現，這些主機名稱通常是服務名稱對應的主機，並非明確的外部主機IP或域名。以下是系統會連接的主要主機（多為內部服務主機）：
> 
> - ts-station-food-service（站點餐飲服務主機）
> - ts-auth-mysql（認證服務的MySQL資料庫主機）
> - ts-train-food-mysql（列車餐飲服務的MySQL資料庫主機）
> - ts-voucher-mysql（憑證服務的MySQL資料庫主機）
> - ts-rabbitmq（RabbitMQ訊息隊列主機，預設localhost）
> - ts-food-mysql（餐飲服務的MySQL資料庫主機）
> - ts-station-service（站點服務主機）
> - ts-travel-service（旅遊服務主機）
> - ts-train-food-service（列車餐飲服務主機）
> - ts-train-service（列車服務主機）
> - ts-order-service（訂單服務主機）
> - ts-route-service（路線服務主機）
> - ts-basic-service（基礎服務主機）
> - ts-seat-service（座位服務主機）
> - ts-payment-mysql（支付服務的MySQL資料庫主機）
> - ts-inside-payment-mysql（內部支付服務的MySQL資料庫主機）
> - ts-station-mysql（站點服務的MySQL資料庫主機）
> - ts-notification-mysql（通知服務的MySQL資料庫主機）
> - ts-admin-basic-info-service（管理基礎信息服務主機）
> - ts-admin-order-service（管理訂單服務主機）
> - ts-admin-route-service（管理路線服務主機）
> - ts-admin-travel-service（管理旅遊服務主機）
> - ts-order-other-service（其他訂單服務主機）
> - ts-consign-price-service（貨運價格服務主機）
> - ts-consign-service（貨運服務主機）
> - ts-contacts-service（聯絡人服務主機）
> - ts-execute-service（執行服務主機）
> - ts-food-service（餐飲服務主機）
> - ts-inside-payment-service（內部支付服務主機）
> - ts-notification-service（通知服務主機）
> - ts-wait-order-service（等待訂單服務主機）
> - ts-delivery-mysql（配送服務的MySQL資料庫主機）
> - ts-delivery-service（配送服務主機）
> 
> 此外，RabbitMQ的主機預設為localhost，可能是本地部署。
> 
> 沒有明確證據顯示系統會連接到外部公開網路的主機，主要是內部服務主機和資料庫主機。若有外部郵件服務，郵件地址為trainticket_notify@163.com，但未明確指出連接的郵件伺服器主機。
> 
> 總結：系統主要連接的是內部微服務主機和資料庫主機，沒有明確的外部主機連接資訊。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的圖形事實，這個系統只連到一個外部主機：
> 
> - github.com（由 ts-common 服務宣告依賴，來源於程式碼，未在執行期觀察到）
> 
> 沒有其他外部主機的連線被宣告或觀察到。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的圖形事實，這個系統只連到一個外部主機：
> 
> - github.com（由 ts-common 服務宣告依賴，來源於程式碼，未在執行期觀察到）
> 
> 沒有其他外部主機的連線被宣告或觀察到。

### List the deployment order the dependencies imply.

- gold (deploy-order): [ts-admin-basic-info-service, ts-travel-plan-service, ts-common, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, github.com, rest-service-external, mysql, rabbitmq]
- plan: llm planner → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 0.88, R 0.56, off-graph names 0 (not in the report either: 0)

> Based on the static dependency analysis report, the deployment order implied by dependencies should ensure that infrastructure services and dependencies are available before the application services that depend on them, and that gateway routes are configured after the backend services they route to are deployed.
> 
> From the report, the dependencies imply the following deployment order:
> 
> 1. **Infrastructure dependencies:**
>    - Deploy external infrastructure services first:
>      - MySQL database (used by ts-delivery-service, ts-food-delivery-service, ts-notification-service)
>      - RabbitMQ message broker (used by ts-delivery-service, ts-notification-service, and other producers)
>      - External services like github.com (used by ts-common)
> 
> 2. **Core backend services without explicit dependencies on others:**
>    - ts-common (library/common code, assumed prerequisite)
>    - ts-config-service (system configuration management)
>    - ts-auth-service (authentication service)
>    - ts-basic-service (basic services)
> 
> 3. **Administrative and domain services:**
>    - ts-admin-basic-info-service
>    - ts-admin-order-service
>    - ts-admin-route-service
>    - ts-admin-travel-service
>    - ts-admin-user-service (mentioned in gateway routes but not detailed in components)
>    - ts-assurance-service
> 
> 4. **Ticket and route related services:**
>    - ts-route-service
>    - ts-route-plan-service
>    - ts-seat-service
>    - ts-price-service
>    - ts-preserve-service (ticket reservation)
>    - ts-execute-service (ticket collection)
>    - ts-rebook-service
>    - ts-cancel-service
> 
> 5. **Delivery and notification services:**
>    - ts-food-delivery-service (depends on MySQL and RabbitMQ)
>    - ts-delivery-service (depends on MySQL and RabbitMQ)
>    - ts-notification-service (depends on MySQL and RabbitMQ)
> 
> 6. **Other services:**
>    - ts-news-service
> 
> 7. **Gateway:**
>    - ts-gateway-service (acts as the single entry point, routes to all above services)
> 
> This order respects that infrastructure services must be ready before dependent services start, backend services before gateway, and asynchronous consumers after producers are available.
> 
> Note: Some services like ts-admin-user-service are referenced in gateway routes but not detailed in the component list; they should be deployed before the gateway as well.
> 
> Because no runtime invocation data is available, this order is inferred from static dependency and configuration evidence only.

**rag** — P 0.85, R 0.27, off-graph names 1 (not in the report either: 1)

> Based on the documented and configured dependencies among the microservices and infrastructure components, the implied deployment order is as follows:
> 
> 1. **Infrastructure dependencies:**
>    - Deploy the MySQL databases first, as multiple services depend on MySQL instances:
>      - MySQL for ts-delivery-service
>      - MySQL for ts-food-delivery-service
>      - MySQL for ts-notification-service
>      - MySQL for ts-security-service
>      - MySQL for ts-order-service and ts-order-other-service
>    - Deploy RabbitMQ message broker next, since ts-notification-service and ts-delivery-service depend on it.
> 
> 2. **Core services with no upstream dependencies:**
>    - Deploy foundational services such as:
>      - ts-config-service (manages system configurations)
>      - ts-security-service (depends on its own MySQL, but no other services depend on it synchronously)
>      - ts-common (depends on external GitHub service, but no internal dependencies)
> 
> 3. **Services depending on databases and message broker:**
>    - Deploy ts-delivery-service (depends on MySQL and RabbitMQ)
>    - Deploy ts-food-delivery-service (depends on MySQL)
>    - Deploy ts-notification-service (depends on MySQL and RabbitMQ)
> 
> 4. **Order-related services:**
>    - Deploy ts-order-service and ts-order-other-service (depend on their respective MySQL databases)
>    - Deploy ts-admin-order-service (provides administrative order functionalities, likely depends on order services)
> 
> 5. **Gateway and other services:**
>    - Deploy ts-gateway-service last, as it routes requests to other services like ts-admin-order-service and ts-auth-service.
> 
> This order respects the infrastructure dependencies (databases and message brokers first), then core services, followed by dependent application services, and finally the gateway service that routes requests to others.
> 
> Note: This deployment order is inferred from static configuration and documentation; runtime deployment or invocation data is not available to confirm actual usage.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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
> External hosts like github.com are assumed reachable and not part of this deployment order.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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
> External hosts like github.com are assumed reachable and not part of this deployment order.

### ts-travel-plan-service 到 ts-basic-service 之間走哪條路？

- gold (path): [ts-travel-plan-service, ts-basic-service, ts-travel-service]
- plan: router path 0.77 (next uncovered 0.53) → [path(ts-travel-plan-service, ts-travel-service)]
- plan before the refiner: the same queries

**report-only** — P 0.67, R 0.67, off-graph names 0 (not in the report either: 0)

> 根據提供的依賴分析報告，沒有發現名為 ts-travel-plan-service 的服務。報告中有一個名為 ts-route-plan-service 的服務，但沒有提到 ts-travel-plan-service。
> 
> 此外，報告中也沒有任何關於 ts-route-plan-service（或其他服務）與 ts-basic-service 之間的直接依賴或路由關係的記錄。
> 
> 因此，根據目前的靜態分析資料，無法確認 ts-travel-plan-service（或 ts-route-plan-service）到 ts-basic-service 之間有任何路由或依賴路徑。

**rag** — P 1.00, R 0.67, off-graph names 0 (not in the report either: 0)

> 根據提供的資料，ts-travel-plan-service 呼叫 ts-basic-service 的路徑是透過 HTTP 請求，具體路徑如下：
> 
> - ts-travel-plan-service 會呼叫 ts-basic-service 的路徑 /api/v1/basicservice/basic/travel（見 ts-travel-plan-service/src/main/java/travelplan/service/TravelPlanServiceImpl.java:294）
> 
> 此外，從 gateway 配置來看，ts-basic-service 的服務名稱是 ts-basic-service，gateway 中的路由配置為：
> 
> - spring.cloud.gateway.routes[9].uri=lb://${BASIC_SERVICE_HOST:ts-basic-service}
> 
> 因此，ts-travel-plan-service 到 ts-basic-service 的路徑是透過服務發現（service discovery）和負載均衡（load balancing）機制，經由 gateway 或直接呼叫 ts-basic-service 的 /api/v1/basicservice/basic/travel 端點。
> 
> 總結：ts-travel-plan-service 透過 HTTP 請求呼叫 ts-basic-service 的 /api/v1/basicservice/basic/travel 路徑，並且在 gateway 配置中有對應的服務路由。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ts-travel-plan-service 到 ts-basic-service 沒有直接邊，但有一條間接路徑，經過 ts-travel-service：
> 
> - ts-travel-plan-service -> ts-travel-service (1 hop)
> - ts-travel-service -> ts-basic-service (1 hop)
> 
> 這是唯一從 ts-travel-plan-service 到 ts-basic-service 的路徑，兩條邊都是程式碼中宣告的同步 HTTP 呼叫，且在本次靜態分析中未觀察到執行期流量。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ts-travel-plan-service 到 ts-basic-service 沒有直接邊，但有一條間接路徑，經過 ts-travel-service：
> 
> - ts-travel-plan-service -> ts-travel-service (1 hop)
> - ts-travel-service -> ts-basic-service (1 hop)
> 
> 這是唯一從 ts-travel-plan-service 到 ts-basic-service 的路徑，兩條邊都是程式碼中宣告的同步 HTTP 呼叫，且在本次靜態分析中未觀察到執行期流量。

### 哪些依賴只有文件提到、沒有使用證據？

- gold (mentioned-only): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router mentioned-only 0.86 (next db-users 0.58) → [mentioned-only()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 7 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告中的基礎設施依賴部分，以下依賴是只有文件提到，但沒有觀察到運行時使用證據的：
> 
> - ts-common -> github.com（外部服務）
> - ts-delivery-service -> mysql（資料庫）
> - ts-delivery-service -> rabbitmq（消息代理）
> - ts-food-delivery-service -> mysql（資料庫）
> - ts-notification-service -> mysql（資料庫）
> - ts-notification-service -> rabbitmq（消息代理）
> 
> 這些依賴在代碼或配置文件中有聲明和使用證據，但沒有運行時觀察到連接或調用。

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
> 這些依賴均有高信心的文件或配置證據，但缺少運行時觀察到的使用證據。

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實（GRAPH FACTS）：
> 
> - 沒有任何依賴是「只有文件提到，沒有使用證據」的（即沒有「mentioned only」的邊）。
> - 所有依賴邊都有使用證據（宣告於程式碼或文件中，且有使用訊號），但沒有執行期觀察到的流量（因為是 greenfield 模式，無執行期資料）。
> 
> 總結：
> - 依賴都是「宣告於程式碼/文件且有使用證據，但未被執行期觀察到」。
> - 沒有純粹只有文件提到、沒有使用證據的依賴。

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實（GRAPH FACTS）：
> 
> - 沒有任何依賴是「只有文件提到，沒有使用證據」的（即沒有「mentioned only」的邊）。
> - 所有依賴邊都有使用證據（宣告於程式碼或文件中，且有使用訊號），但沒有執行期觀察到的流量（因為是 greenfield 模式，無執行期資料）。
> 
> 總結：
> - 依賴都是「宣告於程式碼/文件且有使用證據，但未被執行期觀察到」。
> - 沒有純粹只有文件提到、沒有使用證據的依賴。

### ts-preserve-service 送出的呼叫都落在哪些服務？

- gold (dependencies-of, hold-out sentence): [ts-preserve-service, ts-consign-service, ts-basic-service, ts-travel-service, ts-food-service, ts-seat-service, ts-order-service]
- plan: router after rewrite "ts-preserve-service 會呼叫誰？" dependencies-of 1.00 (next dependents-of 0.80) → [dependencies-of(ts-preserve-service)]
- plan before the refiner: the same queries

**report-only** — P 0.33, R 0.14, off-graph names 0 (not in the report either: 0)

> 根據報告中靜態文件與配置的分析，ts-preserve-service（票務預訂服務）送出的呼叫在異步方面會透過 RabbitMQ 發送通知訊息，消費者是 ts-notification-service（通知服務）。不過，報告中沒有明確指出 ts-preserve-service 直接同步呼叫了哪些服務。
> 
> 總結：
> 
> - ts-preserve-service 透過 RabbitMQ 發送通知，ts-notification-service 是該訊息的消費者。
> - 沒有發現 ts-preserve-service 直接同步呼叫其他服務的明確證據。
> 
> 因此，ts-preserve-service 送出的呼叫主要落在 ts-notification-service（透過 RabbitMQ 非同步通知）。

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
> 這些路徑代表 ts-preserve-service 呼叫了 travelservice、orderservice、foodservice、consignservice、seatservice、basicservice 以及 travel2service 等服務。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ts-preserve-service 送出的呼叫（全部為同步 HTTP）落在以下服務，這些依賴皆由程式碼宣告，但在本次靜態分析中未觀察到執行期流量：
> 
> - ts-basic-service
> - ts-seat-service
> - ts-travel-service
> - ts-order-service
> - ts-food-service
> - ts-consign-service
> 
> 這些呼叫的程式碼位置都在 ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java，分別在第129、278、365、396、411、425行附近。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ts-preserve-service 送出的呼叫（全部為同步 HTTP）落在以下服務，這些依賴皆由程式碼宣告，但在本次靜態分析中未觀察到執行期流量：
> 
> - ts-basic-service
> - ts-seat-service
> - ts-travel-service
> - ts-order-service
> - ts-food-service
> - ts-consign-service
> 
> 這些呼叫的程式碼位置都在 ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java，分別在第129、278、365、396、411、425行附近。

### what are the outgoing calls of ts-travel-service?

- gold (dependencies-of, hold-out sentence): [ts-basic-service, ts-travel-service, ts-seat-service]
- plan: router after rewrite "what does ts-travel-service call?" dependencies-of 1.00 (next dependents-of 0.86) → [dependencies-of(ts-travel-service)]
- plan before the refiner: the same queries

**report-only** — P 0.50, R 0.33, off-graph names 0 (not in the report either: 0)

> The report does not list a component named "ts-travel-service." However, there is a component named "ts-admin-travel-service" which manages administrative operations related to travel.
> 
> Regarding outgoing calls from ts-admin-travel-service, the report does not provide any documented or configured synchronous or asynchronous outgoing calls specifically from ts-admin-travel-service.
> 
> Therefore, based on the available static analysis data, there is no evidence of outgoing calls from ts-admin-travel-service.

**rag** — P 1.00, R 0.33, off-graph names 0 (not in the report either: 0)

> The outgoing synchronous HTTP client calls made by ts-travel-service are to the following paths (hosts come from variables or properties):
> 
> - /api/v1/basicservice/basic/travels
> - /api/v1/basicservice/basic/travel
> - /api/v1/seatservice/seats/left_tickets
> 
> These indicate that ts-travel-service calls the basic service for travel information and the seat service for left tickets.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The ts-travel-service has 2 outgoing synchronous HTTP calls, both declared in code but not observed at runtime (greenfield mode):
> 
> - Calls ts-basic-service via HTTP (paths like /api/v1/basicservice/basic/travel)
> - Calls ts-seat-service via HTTP (paths like /api/v1/seatservice/seats/left_tickets)
> 
> These calls are documented in the code at:
> - ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java lines 347 and 552 respectively.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The ts-travel-service has 2 outgoing synchronous HTTP calls, both declared in code but not observed at runtime (greenfield mode):
> 
> - Calls ts-basic-service via HTTP (paths like /api/v1/basicservice/basic/travel)
> - Calls ts-seat-service via HTTP (paths like /api/v1/seatservice/seats/left_tickets)
> 
> These calls are documented in the code at:
> - ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java lines 347 and 552 respectively.

### ts-station-service 是被哪些服務呼叫的？

- gold (dependents-of, hold-out sentence): [ts-station-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-admin-travel-service, ts-order-service]
- plan: router after rewrite "ts-station-service 被誰呼叫？" dependents-of 1.00 (next dependencies-of 0.77) → [dependents-of(ts-station-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.17, off-graph names 0 (not in the report either: 0)

> 根據目前的依賴分析報告，沒有發現名為 ts-station-service 的服務被列出或記錄，也沒有任何服務呼叫 ts-station-service 的證據。因此，ts-station-service 不是本報告中已知的服務，也沒有資料顯示有其他服務呼叫它。

**rag** — P 0.75, R 0.50, off-graph names 0 (not in the report either: 0)

> 根據同步 HTTP 客戶端呼叫的路徑資訊，以下服務呼叫了 ts-station-service：
> 
> - ts-order-other-service 呼叫了路徑 /api/v1/stationservice/stations/namelist
> - ts-order-service 呼叫了路徑 /api/v1/stationservice/stations/namelist
> - ts-food-service 配置了 station-service.url 指向 ts-station-service，且呼叫了相關 API（如 /api/v1/stationservice）
> 
> 因此，ts-station-service 被 ts-order-other-service、ts-order-service 和 ts-food-service 呼叫。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，ts-station-service 被以下 5 個服務呼叫（同步 HTTP 呼叫，宣告於程式碼中，未在執行期觀察到）：
> 
> - ts-admin-route-service
> - ts-basic-service
> - ts-order-other-service
> - ts-admin-travel-service
> - ts-order-service
> 
> 這些呼叫均有程式碼路徑證據，但目前沒有執行期流量觀察到。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，ts-station-service 被以下 5 個服務呼叫（同步 HTTP 呼叫，宣告於程式碼中，未在執行期觀察到）：
> 
> - ts-admin-route-service
> - ts-basic-service
> - ts-order-other-service
> - ts-admin-travel-service
> - ts-order-service
> 
> 這些呼叫均有程式碼路徑證據，但目前沒有執行期流量觀察到。

### which services end up calling ts-order-service?

- gold (dependents-of, hold-out sentence): [ts-preserve-service, ts-voucher-service, ts-cancel-service, ts-admin-order-service, ts-seat-service, ts-order-service]
- plan: router dependents-of 0.84 (next dependencies-of 0.79) → [dependents-of(ts-order-service)]
- plan before the refiner: the same queries

**report-only** — P 0.67, R 0.33, off-graph names 0 (not in the report either: 0)

> According to the dependency analysis report, there is no documented or configured service named exactly "ts-order-service." However, there is a service named "ts-admin-order-service" which provides administrative functionalities for order management.
> 
> Regarding calls to "ts-admin-order-service," the report shows that the "ts-gateway-service" routes requests to "ts-admin-order-service" via the gateway route path `/api/v1/adminorderservice/**`. This is a configured synchronous gateway route, but no runtime invocation evidence is available.
> 
> No other services are documented or configured as calling "ts-admin-order-service" or any "ts-order-service."
> 
> Summary:
> - The "ts-gateway-service" is the only documented service that routes calls to "ts-admin-order-service."
> - No other services are documented as calling "ts-admin-order-service" or "ts-order-service."
> - No runtime invocation data is available to confirm actual calls.
> 
> If you meant a different service by "ts-order-service," please clarify.

**rag** — P 0.80, R 0.67, off-graph names 1 (not in the report either: 1)

> Based on the evidence from synchronous HTTP client calls and configuration:
> 
> - ts-seat-service calls ts-order-service at path /api/v1/orderservice/order/tickets (seen in SeatServiceImpl.java lines 60 and 144).
> - ts-travel2-service calls ts-order-service indirectly via paths related to seats (e.g., /api/v1/seatservice/seats/left_tickets), which may involve ts-seat-service that calls ts-order-service.
> - ts-cancel-service calls ts-order-service at path /api/v1/orderservice/order (CancelServiceImpl.java line 245).
> - ts-voucher-service references ts-order-service by URL http://ts-order-service:12031 (server.py line 51).
> 
> Therefore, the services that end up calling ts-order-service include at least:
> 
> - ts-seat-service
> - ts-cancel-service
> - ts-voucher-service
> 
> Indirectly, ts-travel2-service may also be involved through seat-related calls.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that call ts-order-service (incoming edges) are these five, all documented in code but not observed at runtime:
> 
> - ts-preserve-service (code reference: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:396)
> - ts-cancel-service (code reference: ts-cancel-service/src/main/java/cancel/service/CancelServiceImpl.java:245)
> - ts-admin-order-service (code reference: ts-admin-order-service/src/main/java/adminorder/service/AdminOrderServiceImpl.java:48 and others)
> - ts-seat-service (code reference: ts-seat-service/src/main/java/seat/service/SeatServiceImpl.java:60 and one more)
> - ts-voucher-service (code reference: ts-voucher-service/server.py:51)
> 
> These services directly depend on ts-order-service. Additionally, 14 services transitively depend on ts-order-service, meaning they rely on it indirectly.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that call ts-order-service (incoming edges) are these five, all documented in code but not observed at runtime:
> 
> - ts-preserve-service (code reference: ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:396)
> - ts-cancel-service (code reference: ts-cancel-service/src/main/java/cancel/service/CancelServiceImpl.java:245)
> - ts-admin-order-service (code reference: ts-admin-order-service/src/main/java/adminorder/service/AdminOrderServiceImpl.java:48 and others)
> - ts-seat-service (code reference: ts-seat-service/src/main/java/seat/service/SeatServiceImpl.java:60 and one more)
> - ts-voucher-service (code reference: ts-voucher-service/server.py:51)
> 
> These services directly depend on ts-order-service. Additionally, 14 services transitively depend on ts-order-service, meaning they rely on it indirectly.

### ts-basic-service 一旦無法回應，會拖垮哪些服務？

- gold (impact-of, hold-out sentence): [ts-travel-plan-service, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-basic-service, ts-travel-service, ts-preserve-other-service, ts-admin-travel-service, ts-travel2-service, ts-gateway-service]
- plan: router after rewrite "ts-basic-service 停掉之後哪些功能會壞？" impact-of 1.00 (next startup-needs 0.52) → [impact-of(ts-basic-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.10, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態依賴分析，ts-basic-service 並未被列為其他服務的同步依賴目標，也沒有顯示有其他服務通過網關或異步消息依賴它。因此，從目前的靜態配置和文檔來看，ts-basic-service 一旦無法回應，不會直接拖垮其他已知的服務。
> 
> 不過，由於缺乏運行時調用數據，無法完全排除存在未記錄的依賴關係。建議在系統運行時進行監控和調用鏈追蹤，以確認實際依賴情況。

**rag** — P 1.00, R 0.60, off-graph names 0 (not in the report either: 0)

> 根據現有資料，ts-basic-service 提供基本服務，並且有多個服務呼叫它的 API，若 ts-basic-service 無法回應，可能會影響以下服務：
> 
> 1. ts-travel-service：呼叫了 ts-basic-service 的 /api/v1/basicservice/basic/travels 和 /api/v1/basicservice/basic/travel 端點。
> 2. ts-travel2-service：同樣呼叫了 ts-basic-service 的 /api/v1/basicservice/basic/travels 和 /api/v1/basicservice/basic/travel 端點。
> 3. ts-preserve-other-service：呼叫了 ts-basic-service 的 /api/v1/basicservice/basic/travel 端點。
> 4. ts-preserve-service：呼叫了 ts-basic-service 的 /api/v1/basicservice/basic/travel 端點。
> 
> 此外，ts-gateway-service 也配置了路由到 ts-basic-service，若 ts-basic-service 無法回應，經由 gateway 的請求也會受影響。
> 
> 總結：ts-basic-service 一旦無法回應，會拖垮主要依賴其基本旅遊相關 API 的 ts-travel-service、ts-travel2-service、ts-preserve-other-service、ts-preserve-service 以及經由 ts-gateway-service 的相關請求。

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
> 這些服務都會因為 ts-basic-service 不可用而受到影響。 (來源：GRAPH FACTS)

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
> 這些服務都會因為 ts-basic-service 不可用而受到影響。 (來源：GRAPH FACTS)

### how far does a failure in ts-seat-service propagate?

- gold (impact-of, hold-out sentence): [ts-travel-plan-service, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-rebook-service, ts-travel-service, ts-preserve-other-service, ts-admin-travel-service, ts-travel2-service, ts-seat-service, ts-gateway-service]
- plan: router impact-of 0.68 (next dependencies-of 0.49) → [impact-of(ts-seat-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.09, off-graph names 0 (not in the report either: 0)

> Based on the static dependency analysis report, the ts-seat-service is documented as an application service managing seat allocation and availability. However, there is no explicit evidence in the report of other services depending synchronously or asynchronously on ts-seat-service.
> 
> - No synchronous dependencies from or to ts-seat-service are listed.
> - No asynchronous messaging involving ts-seat-service is documented.
> - No runtime invocation or traffic data is available to confirm actual call chains.
> 
> Therefore, a failure in ts-seat-service would likely affect only its own functionality related to seat management. Without documented dependencies, the failure propagation to other services cannot be confirmed from the available static evidence.
> 
> In summary: The failure impact of ts-seat-service is limited to itself as per current static documentation; no direct propagation to other services is documented.

**rag** — P 0.50, R 0.18, off-graph names 0 (not in the report either: 0)

> Based on the available information, ts-seat-service manages seat allocation and availability. It makes synchronous HTTP calls to other services, specifically:
> 
> - Calls ts-order-service at /api/v1/orderservice/order/tickets (evidenced in ts-seat-service code)
> - Calls ts-order-other-service at /api/v1/orderOtherService/orderOther/tickets (evidenced in ts-seat-service code)
> 
> Thus, a failure in ts-seat-service could directly impact:
> 
> - ts-order-service and ts-order-other-service, since ts-seat-service calls them to manage ticket orders.
> 
> However, there is no direct evidence that other services call ts-seat-service synchronously, nor runtime-observed synchronous invocations to ts-seat-service were found. The ts-gateway-service routes to many services but ts-seat-service is not explicitly listed among them.
> 
> Therefore, the failure propagation from ts-seat-service is likely limited to the services it calls (ts-order-service and ts-order-other-service). Downstream services depending on those order services might be indirectly affected, but no direct evidence is available.
> 
> In summary: A failure in ts-seat-service primarily propagates to ts-order-service and ts-order-other-service, which it calls synchronously for ticket ordering. Other services are not documented or observed to be directly impacted by ts-seat-service failure.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> A failure in ts-seat-service propagates to 10 services transitively depending on it, at these distances:
> 
> - Depth 1 (directly depends on ts-seat-service): 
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
> So the impact reaches up to 3 tiers above ts-seat-service in the dependency graph. (Graph facts)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> A failure in ts-seat-service propagates to 10 services transitively depending on it, at these distances:
> 
> - Depth 1 (directly depends on ts-seat-service): 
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
> So the impact reaches up to 3 tiers above ts-seat-service in the dependency graph. (Graph facts)

### for ts-rebook-service to come up cleanly, which services must already be up?

- gold (startup-needs, hold-out sentence): [ts-rebook-service, ts-inside-payment-service, ts-station-service, ts-order-other-service, ts-payment-service, ts-seat-service, ts-order-service, rest-service-external]
- plan: llm planner → [startup-needs(ts-rebook-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.13, off-graph names 0 (not in the report either: 0)

> Based on the static dependency analysis report, there is no explicit runtime or configuration evidence indicating that ts-rebook-service has direct synchronous or asynchronous dependencies on other services that must be up before it can start cleanly.
> 
> The report does not list any direct service-to-service invocation or required dependencies for ts-rebook-service. It is documented as an application service handling ticket rebooking, but no prerequisite services are explicitly mentioned as required to be running before ts-rebook-service can come up.
> 
> Therefore, from the available static evidence, there are no mandatory services that must already be up for ts-rebook-service to start cleanly. However, in practice, it might depend on infrastructure components like databases or message brokers, but these are not explicitly documented as dependencies for ts-rebook-service in the report.
> 
> Summary:
> - No documented mandatory service dependencies for ts-rebook-service startup.
> - Infrastructure dependencies (e.g., databases, message brokers) for ts-rebook-service are not specified.
> - No runtime invocation or deployment data to confirm implicit dependencies.
> 
> If you need to ensure smooth startup, consider verifying infrastructure availability and any implicit dependencies in the source code or deployment scripts beyond this static analysis.

**rag** — P 1.00, R 0.38, off-graph names 0 (not in the report either: 0)

> For ts-rebook-service to come up cleanly, the following services must already be up because ts-rebook-service makes synchronous HTTP client calls to them:
> 
> - ts-seat-service (calls to /api/v1/seatservice/seats)
> - ts-inside-payment-service (calls to /api/v1/inside_pay_service/inside_payment/difference)
> 
> These dependencies are inferred from the HTTP client calls made by ts-rebook-service in its code.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> For ts-rebook-service to start up cleanly, the following services must already be running (transitive dependencies):
> 
> - ts-seat-service (direct dependency)
> - ts-inside-payment-service (direct dependency)
> - ts-order-service (indirect, depth 2)
> - ts-order-other-service (indirect, depth 2)
> - ts-payment-service (indirect, depth 2)
> - rest-service-external (indirect, depth 2)
> - ts-station-service (indirect, depth 3)
> 
> This is based on the declared dependencies in code (no runtime observed calls since this is a static analysis). The deeper tier services must be available first for ts-rebook-service to work fully.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> For ts-rebook-service to start up cleanly, the following services must already be running (transitive dependencies):
> 
> - ts-seat-service (direct dependency)
> - ts-inside-payment-service (direct dependency)
> - ts-order-service (indirect, depth 2)
> - ts-order-other-service (indirect, depth 2)
> - ts-payment-service (indirect, depth 2)
> - rest-service-external (indirect, depth 2)
> - ts-station-service (indirect, depth 3)
> 
> This is based on the declared dependencies in code (no runtime observed calls since this is a static analysis). The deeper tier services must be available first for ts-rebook-service to work fully.

### ts-cancel-service 有沒有辦法間接呼叫到 ts-station-service？

- gold (path, hold-out sentence): [ts-station-service, ts-cancel-service, ts-order-service]
- plan: router path 0.81 (next dependents-of 0.65) → [path(ts-cancel-service, ts-station-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.67, off-graph names 0 (not in the report either: 0)

> 根據目前的靜態分析報告，系統中並沒有發現名為 ts-station-service 的服務組件。報告中列出的服務組件中沒有 ts-station-service，因此無法判定 ts-cancel-service 是否能直接或間接呼叫到 ts-station-service。
> 
> 此外，報告中也沒有任何同步或非同步依賴顯示 ts-cancel-service 呼叫其他服務的資訊，且沒有 runtime 呼叫證據。
> 
> 結論是：在現有的靜態分析資料中，找不到 ts-station-service，也沒有證據顯示 ts-cancel-service 能間接呼叫到 ts-station-service。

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
> 這是根據程式碼宣告的依賴關係，且目前沒有執行期觀察到的流量。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖中事實：
> 
> - ts-cancel-service 沒有直接呼叫 ts-station-service 的邊。
> - 但存在一條間接路徑：ts-cancel-service -> ts-order-service -> ts-station-service。
> 
> 因此，ts-cancel-service 可以透過呼叫 ts-order-service，再由 ts-order-service 呼叫 ts-station-service，間接呼叫到 ts-station-service。
> 
> 這是根據程式碼宣告的依賴關係，且目前沒有執行期觀察到的流量。

### what chain of calls leads from ts-preserve-service to ts-price-service?

- gold (path, hold-out sentence): [ts-preserve-service, ts-basic-service, ts-price-service]
- plan: router after rewrite "how does ts-preserve-service reach ts-price-service?" path 1.00 (next dependents-of 0.62) → [path(ts-preserve-service, ts-price-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.67, off-graph names 0 (not in the report either: 0)

> Based on the dependency analysis report, there is no documented or configured direct or indirect synchronous or asynchronous call chain from ts-preserve-service to ts-price-service.
> 
> The report lists ts-preserve-service and ts-price-service as separate application services, but it does not provide any evidence of ts-preserve-service calling ts-price-service directly or through other services.
> 
> Therefore, no chain of calls from ts-preserve-service to ts-price-service can be identified from the available static documentation and configuration data.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The chain of calls from ts-preserve-service to ts-price-service involves the following steps based on the evidence:
> 
> 1. ts-preserve-service makes a synchronous HTTP call to ts-basic-service at the path /api/v1/basicservice/basic/travel (seen in PreserveServiceImpl.java:129).
> 2. ts-basic-service then makes a synchronous HTTP call to ts-price-service at the path /api/v1/priceservice/prices/byRouteIdsAndTrainTypes (seen in BasicServiceImpl.java:461).
> 
> So the call chain is:
> 
> ts-preserve-service -> ts-basic-service -> ts-price-service
> 
> This is the indirect chain leading from ts-preserve-service to ts-price-service.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The call chain from ts-preserve-service to ts-price-service is:
> 
> - ts-preserve-service calls ts-basic-service (sync-http)
> - ts-basic-service calls ts-price-service (sync-http)
> 
> This is a 2-hop path: ts-preserve-service -> ts-basic-service -> ts-price-service.
> 
> All these edges are declared in code but were not observed at runtime in this static (greenfield) analysis. The evidence for these calls comes from code files:
> - ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java (line 129)
> - ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java (line 461)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The call chain from ts-preserve-service to ts-price-service is:
> 
> - ts-preserve-service calls ts-basic-service (sync-http)
> - ts-basic-service calls ts-price-service (sync-http)
> 
> This is a 2-hop path: ts-preserve-service -> ts-basic-service -> ts-price-service.
> 
> All these edges are declared in code but were not observed at runtime in this static (greenfield) analysis. The evidence for these calls comes from code files:
> - ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java (line 129)
> - ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java (line 461)

### 有哪些依賴關係目前還缺流量佐證？

- gold (uncovered, hold-out sentence): [ts-admin-basic-info-service, ts-travel-plan-service, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, rest-service-external, mysql, ts-common, github.com, rabbitmq, ts-voucher-mysql]
- plan: router after rewrite "哪些邊沒有被流量覆蓋？" uncovered 1.00 (next observed-edges 0.74) → [uncovered(), unobserved-edges()]
- plan before the refiner: llm planner → [mentioned-only()]

**report-only** — P 1.00, R 0.26, off-graph names 0 (not in the report either: 0)

> 根據報告，目前缺乏流量佐證（runtime invocation evidence）的依賴關係包括：
> 
> 1. 所有同步呼叫依賴：
>    - ts-gateway-service 對以下服務的 HTTP 路由依賴：
>      - ts-admin-basic-info-service
>      - ts-admin-order-service
>      - ts-admin-route-service
>      - ts-admin-travel-service
>      - ts-admin-user-service
>      - ts-assurance-service
>      - ts-auth-service
>    這些依賴雖在配置中明確，但沒有任何運行時流量或調用證據。
> 
> 2. 非同步消息中介（RabbitMQ）相關的生產者與消費者關係：
>    - ts-notification-service 消費 RabbitMQ 消息，但缺少具體生產者服務的運行時流量證據。
>    - ts-delivery-service 消費 RabbitMQ 消息，生產者服務未明確，且缺少運行時流量證據。
>    - 其他生產者（如 PreserveService、FoodService）向 RabbitMQ 發送消息，但缺少運行時流量佐證。
> 
> 總結：所有靜態配置中定義的同步和非同步依賴關係均缺乏運行時流量佐證，無法確認實際調用或消息傳遞情況。

**rag** — P 1.00, R 0.29, off-graph names 0 (not in the report either: 0)

> 根據報告內容，目前以下依賴關係缺乏流量（runtime）佐證：
> 
> 1. ts-gateway-service 對多個服務的 HTTP gateway_route 依賴：
>    - ts-assurance-service (/api/v1/assuranceservice/**)
>    - ts-auth-service (/api/v1/auth/**)
>    - ts-admin-basic-info-service (/api/v1/adminbasicservice/**)
>    - ts-admin-order-service (/api/v1/adminorderservice/**)
>    - ts-admin-user-service (/api/v1/adminuserservice/users/**)
>    - ts-admin-travel-service (/api/v1/admintravelservice/**)
>    - ts-admin-route-service (/api/v1/adminrouteservice/**)
> 
>    這些依賴均為靜態配置確認，HTTP 方法未知，且無運行時流量觀察證據。
> 
> 2. ts-notification-service 對 RabbitMQ 的非同步消息代理依賴：
>    - 雖然文檔和配置中有聲明，但無運行時流量觀察證據。
> 
> 3. ts-common 對外部服務 github.com 的依賴：
>    - 代碼中有使用證據，但無運行時流量觀察。
> 
> 總結：所有同步 HTTP gateway_route 依賴及部分基礎設施依賴（RabbitMQ、github.com）均缺乏運行時流量佐證。

**depweaver-before** — P 1.00, R 0.02, off-graph names 0 (not in the report either: 0)

> 本報告是在 greenfield 模式下產生，沒有任何執行期流量觀察資料，因此所有 66 條依賴邊都是「宣告於程式碼或文件且有使用跡象，但未被執行期觀察到」。
> 
> 簡單說：
> 
> - 66 條依賴邊全部缺乏執行期流量佐證
> - 包含所有同步服務間呼叫與基礎設施依賴（如資料庫、訊息佇列）
> - 例如 ts-gateway-service 到各服務的 gateway_route 依賴皆未被執行期觀察
> 
> 這是 greenfield 靜態分析的正常狀況，並非缺失，只是尚未有執行期流量來驗證。若要取得流量佐證，需在 Kubernetes 叢集部署並驅動流量。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 本報告是在 greenfield（靜態）模式下執行，沒有執行期流量觀察，因此所有 66 條服務間依賴邊都是「宣告於程式碼或文件中，但尚無執行期流量佐證」。這些依賴關係包括：
> 
> - ts-gateway-service 對多個管理服務（如 ts-admin-basic-info-service、ts-admin-order-service、ts-admin-route-service、ts-admin-travel-service、ts-admin-user-service、ts-assurance-service、ts-auth-service）的 HTTP 路由依賴
> - 多個業務服務間的同步 HTTP 呼叫，如 ts-travel-plan-service -> ts-seat-service、ts-preserve-service -> ts-basic-service、ts-seat-service -> ts-order-service 等
> - 多個服務對資料庫（mysql）和訊息佇列（rabbitmq）的依賴，如 ts-delivery-service -> mysql、ts-notification-service -> rabbitmq 等
> - 外部服務依賴，如 ts-common -> github.com
> 
> 以上依賴皆有程式碼或文件證據，但無執行期流量觀察。完整清單附於本對話的 `query-results.md` 檔案中。若需部分範例，我可提供。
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
- plan before the refiner: llm planner → [mentioned-only()]

**report-only** — P 1.00, R 0.21, off-graph names 0 (not in the report either: 0)

> According to the report, no runtime-observed synchronous invocations were detected (0 direct runtime-observed synchronous invocations). All synchronous dependency candidates are based on static configuration only, with no runtime evidence of requests having touched them.
> 
> The synchronous edges that have not been touched by any request yet (only configured but not runtime-observed) are:
> 
> - ts-gateway-service -> ts-admin-basic-info-service (HTTP /api/v1/adminbasicservice/**)
> - ts-gateway-service -> ts-admin-order-service (HTTP /api/v1/adminorderservice/**)
> - ts-gateway-service -> ts-admin-route-service (HTTP /api/v1/adminrouteservice/**)
> - ts-gateway-service -> ts-admin-travel-service (HTTP /api/v1/admintravelservice/**)
> - ts-gateway-service -> ts-admin-user-service (HTTP /api/v1/adminuserservice/users/**)
> - ts-gateway-service -> ts-assurance-service (HTTP /api/v1/assuranceservice/**)
> - ts-gateway-service -> ts-auth-service (HTTP /api/v1/auth/**)
> 
> Also, asynchronous workflows are documented and configured but lack runtime confirmation, so the RabbitMQ broker relationships and workflows are also not confirmed as touched by requests at runtime.
> 
> In summary, all documented synchronous edges from ts-gateway-service to other services and all asynchronous broker workflows have no runtime evidence of being invoked yet.

**rag** — P 0.00, R 0.00, off-graph names 1 (not in the report either: 0)

> Since this is a greenfield static-only analysis, no runtime data was collected or observed. Therefore, no requests have touched any edges yet. All edges found in the static analysis are based on code and configuration, but none have runtime evidence of being invoked.
> 
> In summary:
> - No runtime-observed service-to-service calls exist.
> - No runtime-observed database connections exist.
> - No runtime-observed HTTP requests or asynchronous events have been recorded.
> 
> Hence, all 590 edges found in the static graph are edges that no request has touched yet.

**depweaver-before** — P 0.00, R 0.00, off-graph names 0 (not in the report either: 0)

> In this report's context (greenfield mode), no runtime traffic was observed at all. Therefore:
> 
> - All 66 edges in the graph are declared in code or documentation with usage signals but have NOT been observed at runtime.
> - There are zero edges that have been touched by requests (runtime-observed edges = 0).
> - So, every edge in the graph is "no request has touched yet."
> 
> This means all edges are known statically but unconfirmed by runtime traffic.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> This analysis was done in greenfield mode with no runtime traffic observed, so no requests have touched any edges yet. All 66 edges in the graph are declared in code or documentation but unverified by runtime.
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
> The complete list of all 66 unobserved edges is attached as `query-results.md` for your reference.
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
- plan: router after rewrite "哪些服務有用到資料庫？" db-users 1.00 (next dependents-of 0.58) → [db-users()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的基礎設施依賴部分，有以下微服務明確宣告使用了資料庫（MySQL），因此可以推斷這些微服務有自己的資料表：
> 
> - ts-delivery-service（使用 MySQL）
> - ts-food-delivery-service（使用 MySQL）
> - ts-notification-service（使用 MySQL）
> 
> 其他微服務沒有明確的資料庫依賴證據，因此無法確定是否有自己的資料表。

**rag** — P 0.20, R 0.50, off-graph names 0 (not in the report either: 0)

> 根據報告中的配置檔案資訊，以下微服務有自己的資料表（資料庫連線設定）：
> 
> - ts-travel-service（使用 MySQL）
> - ts-payment-service（使用 MySQL）
> - ts-food-delivery-service（使用 MySQL）
> - ts-assurance-service（使用 MySQL）
> - ts-train-service（使用 MySQL）
> - ts-contacts-service（使用 MySQL）
> - ts-food-service（使用 MySQL）
> - ts-train-food-service（使用 MySQL）
> - ts-auth-service（使用 MySQL）
> 
> 這些服務在其 application.yml 或 application.yaml 中設定了 spring.datasource.url、username、password 等資料庫連線資訊，表示它們各自管理自己的資料表。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的資料庫使用邊（db-users）資訊，以下微服務有自己的資料表（連接到 mysql 資料庫）：
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> 這些連接是從文件設定中宣告的，但在本次靜態分析中未觀察到執行期流量。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的資料庫使用邊（db-users）資訊，以下微服務有自己的資料表（連接到 mysql 資料庫）：
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> 這些連接是從文件設定中宣告的，但在本次靜態分析中未觀察到執行期流量。

### where does data get persisted, and by which services?

- gold (db-users, hold-out sentence): [ts-delivery-service, ts-food-delivery-service, ts-notification-service, mysql]
- plan: router db-users 0.85 (next undeployed 0.42) → [db-users()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Based on the dependency analysis report, data persistence occurs via MySQL databases used by the following services:
> 
> - ts-delivery-service: persists data in MySQL (evidence from application.yml configuration).
> - ts-food-delivery-service: persists data in MySQL.
> - ts-notification-service: persists data in MySQL.
> 
> These services have documented and configured dependencies on MySQL databases for data storage. Other services do not have explicit database dependencies documented in the report.

**rag** — P 1.00, R 0.75, off-graph names 1 (not in the report either: 0)

> The report indicates that database usage is documented and configured for relevant services, but specific schema or usage details are limited. The services documented to use databases or handle data persistence include:
> 
> - ts-delivery-service: Handles delivery-related services and uses a database (details limited).
> - ts-food-delivery-service: Manages food delivery services and uses a database (details limited).
> - ts-notification-service: Handles sending notifications and uses a database (details limited).
> 
> Other services may also persist data, but explicit database usage is only documented for these services in the report. The exact database schemas or persistence mechanisms are not detailed.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Data persistence in this system is done via the single database node named "mysql." The services that are documented to use this database are:
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> These three services have documented database edges to "mysql" as per configuration files, but no runtime invocation was observed (greenfield mode). This means they are declared to persist data there, but runtime usage is not confirmed in this report.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Data persistence in this system is done via the single database node named "mysql." The services that are documented to use this database are:
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> These three services have documented database edges to "mysql" as per configuration files, but no runtime invocation was observed (greenfield mode). This means they are declared to persist data there, but runtime usage is not confirmed in this report.

### 按依賴關係，服務要分幾批依序上線？

- gold (deploy-order, hold-out sentence): [ts-admin-basic-info-service, ts-travel-plan-service, ts-common, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, github.com, rest-service-external, mysql, rabbitmq]
- plan: llm planner → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 0.86, R 0.46, off-graph names 0 (not in the report either: 0)

> 根據靜態依賴分析報告，系統中服務之間的同步依賴主要體現在 ts-gateway-service 作為入口，依賴多個後端服務的路由配置，且存在部分服務對基礎設施（如 MySQL、RabbitMQ）的依賴。沒有明確的服務間同步調用鏈條，且異步消息隊列的生產者服務未完全明確，但可根據依賴關係和基礎設施依賴做合理的分批上線建議。
> 
> 建議分批上線方案如下：
> 
> 第一批（基礎設施與核心服務）：
> - 部署基礎設施：MySQL、RabbitMQ（消息隊列）
> - 部署基礎服務：
>   - ts-config-service（系統配置管理）
>   - ts-auth-service（用戶認證服務）
>   - ts-basic-service（基礎服務）
>   - ts-notification-service（通知服務，依賴 MySQL 和 RabbitMQ）
>   - ts-delivery-service（配送服務，依賴 MySQL 和 RabbitMQ）
>   - ts-food-delivery-service（食品配送服務，依賴 MySQL）
> 
> 第二批（管理與業務核心服務）：
> - ts-admin-basic-info-service（管理基本信息）
> - ts-admin-order-service（訂單管理）
> - ts-admin-route-service（路線管理）
> - ts-admin-travel-service（旅行管理）
> - ts-assurance-service（保險服務）
> - ts-preserve-service（訂票預約）
> - ts-price-service（票價計算）
> - ts-route-plan-service（路線規劃）
> - ts-route-service（路線信息管理）
> - ts-seat-service（座位管理）
> - ts-rebook-service（改簽服務）
> - ts-execute-service（取票執行）
> - ts-news-service（新聞服務）
> 
> 第三批（入口服務）：
> - ts-gateway-service（API Gateway，作為所有服務的統一入口）
> 
> 說明：
> - 第一批先部署基礎設施和依賴基礎設施的核心服務，確保消息隊列和數據庫可用。
> - 第二批部署業務相關的管理和核心服務，這些服務提供具體業務功能，且可能相互依賴。
> - 第三批部署網關服務，作為統一入口，路由到後端各服務。
> 
> 此分批方案基於靜態依賴和配置文件分析，缺乏運行時調用數據，實際部署時可根據運行狀況調整。

**rag** — P 0.92, R 0.54, off-graph names 11 (not in the report either: 0)

> 根據依賴關係分析報告和服務間的同步HTTP調用路徑，可以推測服務上線的批次順序如下：
> 
> 1. **基礎服務層**（底層服務，無明顯依賴其他服務）：
>    - ts-basic-service
>    - ts-station-service
>    - ts-seat-service
>    - ts-travel-service
>    - ts-travel2-service
>    - ts-auth-service
>    - ts-admin-basic-info-service
>    - ts-security-service
>    - ts-avatar-service
> 
> 2. **中間業務服務層**（依賴基礎服務）：
>    - ts-order-other-service（依賴stationservice、basicservice等）
>    - ts-order-service（依賴stationservice、basicservice、seatservice等）
>    - ts-food-service（依賴stationfoodservice、basicservice等）
>    - ts-preserve-other-service（依賴basicservice、seatservice、travel2service、orderOtherService等）
>    - ts-seat-service（依賴orderservice、orderOtherService）
>    - ts-inside-payment-service（依賴paymentservice）
>    - ts-admin-travel-service（依賴travel2service、orderservice、orderOtherService）
>    - ts-admin-order-service（依賴orderservice、orderOtherService）
> 
> 3. **高階業務服務層**（依賴中間業務服務）：
>    - ts-preserve-service（依賴travelservice、orderservice、foodservice、consignservice）
>    - ts-wait-order-service（依賴contactservice、seatservice）
>    - ts-rebook-service（依賴seatservice、inside_payment_service）
>    - ts-food-delivery-service（依賴foodservice）
>    - ts-consign-service（依賴其他服務）
> 
> 4. **門戶與管理服務層**：
>    - ts-gateway-service（作為API Gateway，路由到admin-order-service等）
>    - ts-admin-route-service
>    - ts-admin-user-service
>    - ts-admin-basic-info-service
> 
> 總結：
> 
> - **第一批**：基礎服務（station、basic、seat、travel、auth等）
> - **第二批**：中間業務服務（order-other、order、food、preserve-other、seat、inside-payment、admin-travel、admin-order）
> - **第三批**：高階業務服務（preserve、wait-order、rebook、food-delivery、consign）
> - **第四批**：門戶與管理服務（gateway、admin-route、admin-user、admin-basic-info）
> 
> 此順序確保服務依賴的下游服務先行上線，避免調用失敗。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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
> 外部主機（如 github.com）不在此部署順序中，假設可達。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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
> 外部主機（如 github.com）不在此部署順序中，假設可達。

### what's a safe bring-up sequence for all the services?

- gold (deploy-order, hold-out sentence): [ts-admin-basic-info-service, ts-travel-plan-service, ts-common, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, github.com, rest-service-external, mysql, rabbitmq]
- plan: router deploy-order 0.56 (next undeployed 0.44), second opinion AGREE → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 0.91, R 0.51, off-graph names 2 (not in the report either: 1)

> Based on the static dependency analysis report for the `FudanSELab/train-ticket` microservice system, a safe bring-up sequence should consider the dependencies and roles of services, especially infrastructure dependencies like databases and message brokers, and the gateway service that routes requests.
> 
> Here is a recommended safe bring-up sequence:
> 
> 1. **Infrastructure Services**
>    - Start external infrastructure dependencies first:
>      - **MySQL database** (used by ts-delivery-service, ts-food-delivery-service, ts-notification-service)
>      - **RabbitMQ message broker** (used by ts-delivery-service, ts-notification-service, and others producing/consuming messages)
> 
> 2. **Core Application Services**
>    - Start foundational services that other services may depend on:
>      - `ts-config-service` (manages system configurations)
>      - `ts-auth-service` (provides user authentication)
>      - `ts-basic-service` (provides basic services)
> 
> 3. **Administrative Services**
>    - Start admin-related services:
>      - `ts-admin-basic-info-service`
>      - `ts-admin-order-service`
>      - `ts-admin-route-service`
>      - `ts-admin-travel-service`
>      - `ts-admin-user-service` (not explicitly listed in components but referenced in gateway routes)
> 
> 4. **Business Logic Services**
>    - Start services related to ticketing and travel:
>      - `ts-preserve-service` (ticket reservation)
>      - `ts-seat-service` (seat allocation)
>      - `ts-price-service` (ticket pricing)
>      - `ts-route-service` and `ts-route-plan-service` (route management and planning)
>      - `ts-assurance-service` (ticket assurance)
>      - `ts-rebook-service` (ticket rebooking)
>      - `ts-cancel-service` (order cancellation and refund)
>      - `ts-execute-service` (ticket collection execution)
> 
> 5. **Supporting Services**
>    - Start services that handle notifications, delivery, and food delivery:
>      - `ts-notification-service` (notification sending, consumes RabbitMQ)
>      - `ts-delivery-service` (delivery-related services, consumes RabbitMQ)
>      - `ts-food-delivery-service` (food delivery services)
> 
> 6. **Gateway Service**
>    - Finally, start the `ts-gateway-service` which acts as the single entry point for all service calls and handles routing, permission verification, and monitoring.
> 
> This sequence ensures that infrastructure dependencies are ready before services that rely on them start, core services are available before dependent business logic services, and the gateway is started last to route requests only when all backend services are up.
> 
> Note: Since runtime invocation and exact dependencies are not fully confirmed, monitor logs and health checks during bring-up to adjust the sequence if needed.

**rag** — P 0.95, R 0.44, off-graph names 4 (not in the report either: 1)

> The report does not provide an explicit safe bring-up sequence for all services. However, based on the documented roles and dependencies, a reasonable approach can be inferred:
> 
> 1. Start foundational services that provide basic and authentication capabilities:
>    - ts-basic-service (provides basic services)
>    - ts-auth-service (provides user authentication services)
> 
> 2. Start core application services that other services depend on, such as:
>    - ts-gateway-service (acts as the single entry point for all service calls)
>    - ts-assurance-service (handles assurance-related services for tickets)
>    - ts-delivery-service (handles delivery-related services)
>    - ts-notification-service (handles sending notifications)
>    - ts-route-plan-service (provides train route planning services)
>    - ts-news-service (provides news-related services)
>    - ts-cancel-service (handles order cancellations and refunds)
> 
> 3. Start specialized services that depend on the above, such as:
>    - ts-admin-order-service (admin order management)
>    - ts-food-delivery-service (food delivery)
>    - ts-seat-service (seat management)
>    - ts-preserve-service and ts-preserve-other-service (preservation services)
>    - ts-rebook-service (rebooking services)
>    - ts-inside-payment-service (payment processing)
>    - ts-user-service (user-related services)
>    - ts-admin-user-service (admin user management)
>    - ts-wait-order-service (waiting order management)
> 
> Because the ts-gateway-service acts as the single entry point and routes requests to other services, it should be started early but after foundational services like authentication and basic services are up.
> 
> Note that the exact dependencies and HTTP methods are not fully documented, so this sequence is based on service roles and typical microservice architecture patterns. It is recommended to verify with runtime testing or detailed documentation before deployment.
> 
> In summary, bring up foundational services first, then core services including the gateway, followed by specialized services.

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
> This order ensures all hard dependencies are available before a service starts. (Source: Graph facts, deploy-order())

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
> This order ensures all hard dependencies are available before a service starts. (Source: Graph facts, deploy-order())

### 有沒有需要開 ServiceEntry 才能連的外部服務？

- gold (externals, hold-out sentence): [ts-common, github.com]
- plan: router externals 0.59 (next async 0.46) → [externals()]
- plan before the refiner: the same queries

**report-only** — P 0.50, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態分析結果，系統中有一個外部服務依賴：
> 
> - ts-common 依賴 github.com（外部服務）
> 
> 這是一個外部的公共服務，理論上如果系統部署在 Kubernetes 集群中且有網路策略或 Istio 等服務網格限制外部訪問，可能需要配置 ServiceEntry 來允許訪問 github.com。
> 
> 其他基礎設施依賴如 mysql 和 rabbitmq，報告中未標明為外部公共服務，可能是內部管理的服務，不一定需要 ServiceEntry。
> 
> 總結：  
> - 需要開 ServiceEntry 的外部服務是 github.com（由 ts-common 依賴）。  
> - 其他外部服務未明確指出。

**rag** — P 0.00, R 0.00, off-graph names 0 (not in the report either: 0)

> 根據提供的報告內容，沒有明確提到需要開啟 ServiceEntry 才能連接的外部服務。所有服務的 URL 配置均指向內部服務名稱（如 ts-order-service、ts-security-service 等）或內部 Kubernetes 服務主機名稱，並未顯示有連接外部第三方服務的情況。
> 
> 因此，從目前資料看來，系統內的微服務間通信均在內部網路中進行，沒有需要特別開啟 ServiceEntry 以允許外部服務連接的記錄。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實：
> 
> - 只有一個外部服務節點是 github.com，且它是由 ts-common 透過程式碼宣告依賴，但沒有在執行期觀察到連線。
> - 此外部服務的依賴屬於「documented」類型，且沒有執行期流量證據。
> 
> 因此，本系統中唯一的外部服務是 github.com，且沒有執行期連線觀察。
> 
> 結論：
> - 只有 github.com 是外部服務，且沒有執行期連線觀察。
> - 是否需要開 ServiceEntry 取決於實際執行期流量需求，但本報告無執行期資料，無法判定必須開啟。
> - 若要確定是否需要開 ServiceEntry，需在有執行期流量的環境中觀察或根據實際外部呼叫需求判斷。
> 
> 簡言之，本報告中沒有明確需要開 ServiceEntry 才能連的外部服務紀錄。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實：
> 
> - 只有一個外部服務節點是 github.com，且它是由 ts-common 透過程式碼宣告依賴，但沒有在執行期觀察到連線。
> - 此外部服務的依賴屬於「documented」類型，且沒有執行期流量證據。
> 
> 因此，本系統中唯一的外部服務是 github.com，且沒有執行期連線觀察。
> 
> 結論：
> - 只有 github.com 是外部服務，且沒有執行期連線觀察。
> - 是否需要開 ServiceEntry 取決於實際執行期流量需求，但本報告無執行期資料，無法判定必須開啟。
> - 若要確定是否需要開 ServiceEntry，需在有執行期流量的環境中觀察或根據實際外部呼叫需求判斷。
> 
> 簡言之，本報告中沒有明確需要開 ServiceEntry 才能連的外部服務紀錄。

### which calls go out to hosts outside the mesh?

- gold (externals, hold-out sentence): [ts-common, github.com]
- plan: router externals 0.60 (next dependents-of 0.45) → [externals()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 1)

> The analysis report does not provide any evidence or documentation of calls going out to hosts outside the service mesh. All identified dependencies and service calls are internal to the microservice system or involve infrastructure components like databases and message brokers, which are not explicitly stated as external hosts outside the mesh.
> 
> Specifically:
> 
> - The only external dependency mentioned is ts-common depending on github.com, but this is a code-level dependency (e.g., for Swagger configuration) and not a runtime service call.
> - No runtime or cluster data was collected to observe actual outbound calls.
> - No external service calls or external API endpoints are documented or configured in the analyzed files.
> 
> Therefore, based on the available static analysis, there are no documented or configured calls going out to hosts outside the mesh.

**rag** — P 0.00, R 0.00, off-graph names 1 (not in the report either: 0)

> Based on the provided static analysis and code extraction, there is only one call explicitly identified to an external host outside the service mesh:
> 
> - HTTP GET request to URL: http://rest-service-external:16100/greet  
>   Evidence: ts-inside-payment-service/src/main/java/inside_payment/async/AsyncTask.java:27, High confidence
> 
> All other HTTP client calls use paths without explicit external hosts, implying they target internal services within the mesh (hosts are from variables or properties, likely internal).
> 
> Therefore, the only known outbound call to a host outside the mesh is from the inside-payment-service to rest-service-external at port 16100.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the graph facts and code extraction in this report:
> 
> - Only one external host outside the mesh is identified: github.com.
> - There is one documented edge from the service ts-common to github.com.
> - This edge is declared in code (ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40) but was not observed at runtime (greenfield mode, no runtime data).
> - No other external hosts or calls outside the mesh are documented or observed.
> 
> So, the only call going out to a host outside the mesh is from ts-common to github.com, declared in code but not runtime-observed.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the graph facts and code extraction in this report:
> 
> - Only one external host outside the mesh is identified: github.com.
> - There is one documented edge from the service ts-common to github.com.
> - This edge is declared in code (ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40) but was not observed at runtime (greenfield mode, no runtime data).
> - No other external hosts or calls outside the mesh are documented or observed.
> 
> So, the only call going out to a host outside the mesh is from ts-common to github.com, declared in code but not runtime-observed.

### 有哪些溝通是非同步、不等回應的？

- gold (async, hold-out sentence): [ts-delivery-service, ts-notification-service, rabbitmq]
- plan: router async 0.70 (next undeployed 0.42) → [async()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據分析報告，系統中存在以下非同步、不等回應的溝通：
> 
> 1. 使用 RabbitMQ 作為消息中介的非同步通信。
> 
> 2. ts-notification-service 是 RabbitMQ 消息的消費者，從 notification_queue 隊列接收消息。
> 
> 3. ts-delivery-service 是 RabbitMQ 消息的消費者，從 food_delivery 隊列接收消息。
> 
> 4. PreserveService（具體服務名稱未知）會向 RabbitMQ 發送通知消息。
> 
> 5. 另一個未知服務會向 RabbitMQ 的 food_delivery 隊列發送消息。
> 
> 總結：非同步通信主要通過 RabbitMQ 消息隊列實現，生產者服務將消息發送到隊列，消費者服務（如 ts-notification-service 和 ts-delivery-service）從隊列接收並處理消息，這種通信方式是非同步且不等回應的。

**rag** — P 0.00, R 0.00, off-graph names 0 (not in the report either: 0)

> 根據報告內容，系統中有使用RabbitMQ作為消息代理的非同步溝通方式，且這些溝通是不等回應的。具體如下：
> 
> - ts-delivery-service作為RabbitMQ的消費者，使用AMQP協議，透過@RabbitListener監聽隊列處理Delivery物件。
> - ts-notification-service作為RabbitMQ的消費者，使用AMQP協議，透過@RabbitListener監聽隊列處理NotifyInfo物件。
> 
> 這些非同步溝通是透過消息隊列實現，生產者與消費者之間不直接等待回應，屬於非同步、不等回應的溝通方式。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，非同步且不等回應的溝通有以下幾條邊，都是透過 RabbitMQ 訊息佇列進行的 AMQP 非同步通訊：
> 
> - ts-delivery-service -> rabbitmq（非同步，文件中有記錄，未觀察到執行期流量）
> - ts-notification-service -> rabbitmq（非同步，文件中有記錄，未觀察到執行期流量）
> - rabbitmq -> ts-notification-service（非同步，文件中有記錄，未觀察到執行期流量）
> - rabbitmq -> ts-delivery-service（非同步，文件中有記錄，未觀察到執行期流量）
> 
> 這些非同步關係均為文件與設定中宣告，執行期未觀察到流量（因為是靜態分析模式）。它們代表 ts-delivery-service 與 ts-notification-service 透過 RabbitMQ 進行事件驅動的非同步通訊。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，非同步且不等回應的溝通有以下幾條邊，都是透過 RabbitMQ 訊息佇列進行的 AMQP 非同步通訊：
> 
> - ts-delivery-service -> rabbitmq（非同步，文件中有記錄，未觀察到執行期流量）
> - ts-notification-service -> rabbitmq（非同步，文件中有記錄，未觀察到執行期流量）
> - rabbitmq -> ts-notification-service（非同步，文件中有記錄，未觀察到執行期流量）
> - rabbitmq -> ts-delivery-service（非同步，文件中有記錄，未觀察到執行期流量）
> 
> 這些非同步關係均為文件與設定中宣告，執行期未觀察到流量（因為是靜態分析模式）。它們代表 ts-delivery-service 與 ts-notification-service 透過 RabbitMQ 進行事件驅動的非同步通訊。

### which services emit or listen for events?

- gold (async, hold-out sentence): [ts-delivery-service, ts-notification-service, rabbitmq]
- plan: router after rewrite "any queues or events?" async 1.00 (next about-report 0.40) → [async()]
- plan before the refiner: the same queries

**report-only** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> Based on the dependency analysis report:
> 
> **Services that listen for events (consume messages) from RabbitMQ:**
> - ts-notification-service: consumes messages from RabbitMQ queues, processing NotifyInfo objects.
> - ts-delivery-service: consumes messages from RabbitMQ queues, processing Delivery objects.
> 
> **Services that emit events (produce messages) to RabbitMQ:**
> - The specific producers are not explicitly defined for some queues, but:
>   - PreserveService is documented to send notifications via RabbitMQ.
>   - There is an unknown producer sending messages to the notification_queue consumed by ts-notification-service.
>   - There is an unknown producer sending messages to the food_delivery queue consumed by ts-delivery-service.
>   - ts-food-service defines a queue named food_delivery, implying it may be involved in producing or managing messages related to food delivery.
> 
> In summary:
> - Consumers: ts-notification-service, ts-delivery-service.
> - Producers: PreserveService (for notifications), unknown producers for notification_queue and food_delivery queue (possibly including ts-food-service).
> 
> No other services are documented as emitting or listening for events.

**rag** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> The services involved in emitting or listening for events via RabbitMQ are:
> 
> - ts-notification-service: Listens for notifications via RabbitMQ queues (evidence: RabbitReceive class with @RabbitListener processing NotifyInfo objects). The specific producer service and exact event type are not explicitly defined.
> 
> - ts-delivery-service: Consumes messages from the "food_delivery" queue on RabbitMQ (evidence: RabbitListener class processing Delivery objects). The specific producer service for this queue is unknown.
> 
> - ts-food-service: Defines the "food_delivery" queue in its Queues.java, indicating it is likely the producer for that queue.
> 
> RabbitMQ is the broker used for these asynchronous workflows. Exact event types, exchanges, routing keys, and topics are unknown or not explicitly defined in documentation or configuration.

**depweaver-before** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> From the report's static analysis (no runtime observed events), the services involved in asynchronous event workflows with RabbitMQ are:
> 
> - Emit (producers):
>   - ts-delivery-service (emits events to RabbitMQ)
>   - ts-notification-service (emits events to RabbitMQ)
>   - ts-food-service (likely emits events to the "food_delivery" queue in RabbitMQ, though the exact producer service is unknown)
> 
> - Listen (consumers):
>   - ts-delivery-service (listens to RabbitMQ queues)
>   - ts-notification-service (listens to RabbitMQ queues)
> 
> RabbitMQ acts as the message broker between these services.
> 
> Confidence is high based on documentation and configuration, but exact event types, exchanges, routing keys, and specific producer services for some queues are not explicitly defined.
> 
> References:  
> - doc: ts-delivery-service/src/main/resources/application.yml  
> - doc: ts-notification-service/src/main/resources/application.yml  
> - ts-food-service Queues.java and ts-delivery-service RabbitListener class  
> - ts-notification-service RabbitReceive class with @RabbitListener annotations

**depweaver** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> From the report's static analysis (no runtime observed events), the services involved in asynchronous event workflows with RabbitMQ are:
> 
> - Emit (producers):
>   - ts-delivery-service (emits events to RabbitMQ)
>   - ts-notification-service (emits events to RabbitMQ)
>   - ts-food-service (likely emits events to the "food_delivery" queue in RabbitMQ, though the exact producer service is unknown)
> 
> - Listen (consumers):
>   - ts-delivery-service (listens to RabbitMQ queues)
>   - ts-notification-service (listens to RabbitMQ queues)
> 
> RabbitMQ acts as the message broker between these services.
> 
> Confidence is high based on documentation and configuration, but exact event types, exchanges, routing keys, and specific producer services for some queues are not explicitly defined.
> 
> References:  
> - doc: ts-delivery-service/src/main/resources/application.yml  
> - doc: ts-notification-service/src/main/resources/application.yml  
> - ts-food-service Queues.java and ts-delivery-service RabbitListener class  
> - ts-notification-service RabbitReceive class with @RabbitListener annotations


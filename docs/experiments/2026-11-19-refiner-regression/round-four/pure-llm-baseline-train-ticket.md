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
| report-only | 0.741 | 0.437 | 0.442 | 0.10 | 0.00 | 7 |
| rag | 0.673 | 0.315 | 0.357 | 1.20 | 0.20 | 7 |
| depweaver-before | 1.000 | 1.000 | 1.000 | 0.10 | 0.10 | 0 |
| depweaver | 1.000 | 1.000 | 1.000 | 0.10 | 0.10 | 0 |
| depweaver, reply only | 1.000 | 0.929 | 0.947 | 0.10 | 0.10 | 0 |

## Hold-out sentences

19 sentences of the 2026-09-14 router hold-out for this project: one expected intent, a non-empty node set as the engine's answer for it. They were written to be phrased unlike the router's examples; the refiner had a say on **11** of them and the queries that were run differ on **2**. Kept apart from the table above so that one stays comparable with the earlier rounds.

| arm | precision | recall | F1 | off-graph names / question | of those, not in the report | names beyond the question, "nothing" questions |
|---|---|---|---|---|---|---|
| report-only | 0.833 | 0.532 | 0.553 | 0.05 | 0.05 | — |
| rag | 0.757 | 0.469 | 0.526 | 0.53 | 0.16 | — |
| depweaver-before | 0.934 | 0.946 | 0.939 | 0.00 | 0.00 | — |
| depweaver | 0.987 | 0.999 | 0.992 | 0.00 | 0.00 | — |
| depweaver, reply only | 0.987 | 0.947 | 0.956 | 0.00 | 0.00 | — |

- chat calls: 129 (571724 prompt + 18087 completion tokens)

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

> 根據靜態分析報告，ts-preserve-service 本身是管理訂票流程的應用服務，但報告中沒有直接記錄 ts-preserve-service 呼叫其他服務的同步或非同步依賴。
> 
> 不過，從非同步通訊部分可推測：
> - ts-preserve-service 會透過 RabbitMQ 發送通知訊息（Producer角色），而 ts-notification-service 是該 RabbitMQ 的消費者（Consumer），負責接收通知。
> 
> 因此，ts-preserve-service 會以非同步方式透過 RabbitMQ 與 ts-notification-service 進行間接通訊。
> 
> 報告中沒有其他明確記錄 ts-preserve-service 呼叫其他服務的資訊。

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

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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

> The dependency analysis report does not document or configure any service calling ts-seat-service. There is no evidence of synchronous or asynchronous calls to ts-seat-service from other services in the static configuration or documentation.

**rag** — P 0.67, R 0.29, off-graph names 1 (not in the report either: 1)

> The services that call ts-seat-service based on the evidence of HTTP client calls to its API paths are:
> 
> - ts-travel2-service calls ts-seat-service at path /api/v1/seatservice/seats/left_tickets
> - ts-seat-service itself calls ts-seat-service at paths /api/v1/orderservice/order/tickets and /api/v1/orderOtherService/orderOther/tickets (self-calls)
> - ts-order-service calls ts-seat-service at path /api/v1/orderservice/order/tickets
> - ts-seat-service calls ts-order-service at path /api/v1/orderservice/order/tickets (indicating mutual calls between ts-seat-service and ts-order-service)
> 
> So, the main external service calling ts-seat-service is ts-travel2-service and ts-order-service. Also, ts-seat-service calls itself and ts-order-service.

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

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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

**report-only** — P 1.00, R 0.20, off-graph names 0 (not in the report either: 0)

> 根据报告中的静态依赖和配置分析，ts-basic-service 服务本身被识别为一个基础服务，但报告中没有明确显示其他服务对 ts-basic-service 有直接的同步调用或依赖关系配置。
> 
> 具体来看：
> 
> - 在同步依赖候选中，ts-basic-service 并未被列为 ts-gateway-service 的路由目标，也没有其他服务明确声明依赖 ts-basic-service。
> - 报告中没有提及 ts-basic-service 作为消息队列的生产者或消费者。
> - 也没有显示其他服务通过异步消息或数据库依赖 ts-basic-service。
> 
> 因此，基于当前静态分析报告，ts-basic-service 掛掉不会直接影响其他已知的服务调用或消息流程。但由于缺少运行时调用数据，不能完全排除间接影响或隐藏依赖。
> 
> 总结：  
> - ts-basic-service 掛掉，报告中未显示明确受影响的其他服务。  
> - 可能存在未被静态分析捕获的间接依赖，建议结合运行时监控进一步确认。

**rag** — P 1.00, R 0.40, off-graph names 0 (not in the report either: 0)

> 根據提供的資料，ts-basic-service 提供基本服務，並且有多個 HTTP 端點供其他服務調用。從同步 HTTP 客戶端調用的證據來看，有以下服務會呼叫 ts-basic-service 的 API：
> 
> - ts-travel-service：呼叫 /api/v1/basicservice/basic/travels 和 /api/v1/basicservice/basic/travel 端點。
> - ts-travel2-service：呼叫 /api/v1/basicservice/basic/travels 和 /api/v1/basicservice/basic/travel 端點。
> - ts-preserve-other-service：呼叫 /api/v1/basicservice/basic/travel 端點。
> - ts-basic-service 本身也有內部調用（不影響其他服務）。
> 
> 因此，若 ts-basic-service 掛掉，會影響至少以下服務的功能：
> 
> - ts-travel-service（旅遊相關服務）
> - ts-travel2-service（另一旅遊相關服務）
> - ts-preserve-other-service（保留相關服務）
> 
> 這些服務依賴 ts-basic-service 提供的基本旅遊資訊或功能，ts-basic-service 掛掉會導致它們無法正常取得相關資料或完成相關操作。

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
> 這些服務若 ts-basic-service 發生故障，可能會受到影響。此資訊來自依賴圖譜的靜態分析（code 宣告），無執行期觀察。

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
> 這些服務若 ts-basic-service 發生故障，可能會受到影響。此資訊來自依賴圖譜的靜態分析（code 宣告），無執行期觀察。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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
> 這些服務若 ts-basic-service 發生故障，可能會受到影響。此資訊來自依賴圖譜的靜態分析（code 宣告），無執行期觀察。

### What must be running before ts-preserve-service works?

- gold (startup-needs): [ts-preserve-service, ts-station-service, ts-consign-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-train-service, ts-food-service, ts-price-service, ts-seat-service, ts-order-service, ts-route-service]
- plan: router startup-needs 0.98 (next dependents-of 0.64) → [startup-needs(ts-preserve-service)]
- plan before the refiner: the same queries

**report-only** — P 0.50, R 0.08, off-graph names 0 (not in the report either: 0)

> Based on the static dependency analysis report, ts-preserve-service is documented as managing the ticket reservation process. However, there is no explicit runtime or synchronous dependency evidence showing which services must be running before ts-preserve-service works.
> 
> From the asynchronous communication section, it is indicated that ts-preserve-service sends notifications via RabbitMQ, which means RabbitMQ must be running for its asynchronous messaging to function properly.
> 
> Also, ts-preserve-service likely depends on the infrastructure components such as databases or other services for ticket reservation, but no explicit dependencies on other microservices are documented in the report.
> 
> In summary, before ts-preserve-service works, the following must be running:
> 
> - RabbitMQ message broker (for sending notifications)
> - Any required databases (not explicitly documented for ts-preserve-service but generally needed for persistence)
> 
> No other specific microservices are explicitly documented as prerequisites for ts-preserve-service in the report.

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

> Before ts-preserve-service can work fully, the following services must be running (its direct and transitive dependencies):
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
> These 12 services form the startup dependency chain that ts-preserve-service needs available to function properly.
> 
> This is based on the static code-extracted dependency graph (no runtime observed calls).

**depweaver** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 1)

> Before ts-preserve-service can work fully, the following services must be running (its direct and transitive dependencies):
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
> These 12 services form the startup dependency chain that ts-preserve-service needs available to function properly.
> 
> This is based on the static code-extracted dependency graph (no runtime observed calls).

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 1 (not in the report either: 1)

> Before ts-preserve-service can work fully, the following services must be running (its direct and transitive dependencies):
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
> These 12 services form the startup dependency chain that ts-preserve-service needs available to function properly.
> 
> This is based on the static code-extracted dependency graph (no runtime observed calls).

### 哪些服務直接用到資料庫？

- gold (db-users): [ts-delivery-service, ts-food-delivery-service, ts-notification-service, mysql]
- plan: router db-users 0.93 (next dependents-of 0.59) → [db-users()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據分析報告中的靜態文件和配置證據，以下服務直接使用了資料庫（MySQL）：
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> 這三個服務在其配置文件中明確宣告了對 MySQL 資料庫的依賴。其他服務沒有明確的資料庫使用證據。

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
> - ts-price-service
> - ts-user-service
> - ts-station-food-service
> - ts-travel2-service
> - ts-consign-price-service
> - ts-consign-service
> - ts-config-service
> 
> 這些服務的配置檔中都有spring.datasource.url、username、password等資料庫連線設定，表示它們直接連接並使用資料庫。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，以下服務直接使用資料庫 mysql（宣告於文件中，但未觀察到執行期流量）：
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> 這三個服務在其 application.yml 文件中宣告了對 mysql 的資料庫連線設定。其他服務若有資料庫使用，報告中未列出直接連接 mysql 的邊。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，以下服務直接使用資料庫 mysql（宣告於文件中，但未觀察到執行期流量）：
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> 這三個服務在其 application.yml 文件中宣告了對 mysql 的資料庫連線設定。其他服務若有資料庫使用，報告中未列出直接連接 mysql 的邊。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，以下服務直接使用資料庫 mysql（宣告於文件中，但未觀察到執行期流量）：
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> 這三個服務在其 application.yml 文件中宣告了對 mysql 的資料庫連線設定。其他服務若有資料庫使用，報告中未列出直接連接 mysql 的邊。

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
> All these dependencies are declared in code or documentation with usage evidence but have not been observed at runtime.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> There are 66 dependencies declared in code or documentation but with no runtime evidence (no observed invocation or traffic). These are all "declared, unverified" edges in the graph.
> 
> Examples include (but are not limited to):
> - ts-admin-basic-info-service -> ts-contacts-service
> - ts-travel-plan-service -> ts-seat-service
> - ts-preserve-service -> ts-basic-service
> - ts-inside-payment-service -> ts-payment-service
> - ts-basic-service -> ts-station-service
> - ts-travel-service -> ts-basic-service
> - ts-cancel-service -> ts-notification-service
> - ts-food-service -> ts-station-food-service
> - ts-admin-travel-service -> ts-travel-service
> - ts-seat-service -> ts-order-service
> - ts-voucher-service -> ts-order-service
> - ts-gateway-service -> ts-auth-service
> - ts-delivery-service -> mysql (database)
> - ts-delivery-service -> rabbitmq (message broker)
> - ts-notification-service -> mysql (database)
> - ts-notification-service -> rabbitmq (message broker)
> 
> All these dependencies are documented or configured but have no runtime invocation observed because this is a greenfield static analysis with no runtime or cluster data.
> 
> The complete list of these 66 unobserved dependencies is attached as `query-results.md`.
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

> There are 66 dependencies with no runtime evidence in this report. They are all declared in code or documentation with usage signals but were not observed at runtime (because this is a greenfield static analysis with no runtime data).
> 
> Examples include:
> - ts-admin-basic-info-service -> ts-contacts-service (sync-http)
> - ts-travel-plan-service -> ts-seat-service (sync-http)
> - ts-preserve-service -> ts-basic-service (sync-http)
> - ts-inside-payment-service -> ts-payment-service (sync-http)
> - ts-gateway-service -> ts-admin-basic-info-service (sync-http)
> - ts-delivery-service -> mysql (database)
> - ts-notification-service -> rabbitmq (async message broker)
> - ts-common -> github.com (external service)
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

**depweaver, reply only** — P 1.00, R 0.36, off-graph names 0 (not in the report either: 0)

> There are 66 dependencies with no runtime evidence in this report. They are all declared in code or documentation with usage signals but were not observed at runtime (because this is a greenfield static analysis with no runtime data).
> 
> Examples include:
> - ts-admin-basic-info-service -> ts-contacts-service (sync-http)
> - ts-travel-plan-service -> ts-seat-service (sync-http)
> - ts-preserve-service -> ts-basic-service (sync-http)
> - ts-inside-payment-service -> ts-payment-service (sync-http)
> - ts-gateway-service -> ts-admin-basic-info-service (sync-http)
> - ts-delivery-service -> mysql (database)
> - ts-notification-service -> rabbitmq (async message broker)
> - ts-common -> github.com (external service)
> 
> The complete list of these 66 edges is attached as `query-results.md` in this thread.

### 這個系統會連到哪些外部主機？

- gold (externals): [ts-common, github.com]
- plan: router externals 0.66 (next dependencies-of 0.48) → [externals()]
- plan before the refiner: the same queries

**report-only** — P 0.29, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據分析報告，這個系統會連到以下外部主機：
> 
> - github.com：由 ts-common 組件在程式碼中宣告使用，但未觀察到執行時連線。
> - mysql：由 ts-delivery-service、ts-food-delivery-service、ts-notification-service 等服務宣告使用，為資料庫服務，未觀察到執行時連線。
> - rabbitmq：由 ts-delivery-service、ts-notification-service 等服務宣告使用，為訊息佇列服務，未觀察到執行時連線。
> 
> 以上外部主機皆為系統所依賴的基礎設施服務，但目前無執行時連線的直接觀察證據。

**rag** — P 0.00, R 0.00, off-graph names 11 (not in the report either: 1)

> 根據提供的報告內容，系統中各服務的配置中多數外部主機是以環境變數或預設主機名稱形式出現，這些主機名稱通常是內部服務名稱或資料庫主機名稱，並未明確指出連接到真正的外部主機（如公網IP或外部域名）。以下是系統中會連接的主機類型：
> 
> 1. 各服務的MySQL資料庫主機，例如：
>    - ts-voucher-mysql
>    - ts-auth-mysql
>    - ts-train-food-mysql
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
> 2. 各服務的RabbitMQ主機，預設為localhost或由環境變數設定。
> 
> 3. 各微服務主機名稱，例如：
>    - ts-station-food-service
>    - ts-station-service
>    - ts-travel-service
>    - ts-train-food-service
>    - ts-order-service
>    - ts-basic-service
>    - ts-seat-service
>    - ts-inside-payment-service
>    - ts-notification-service
>    - ts-order-other-service
>    - ts-admin-basic-info-service
>    - ts-admin-order-service
>    - ts-admin-route-service
>    - ts-admin-travel-service
>    - ts-admin-order-service
>    - ts-consign-price-service
>    - ts-consign-service
>    - ts-contacts-service
>    - ts-execute-service
>    - ts-food-service
> 
> 4. 另外有一個郵件地址設定為trainticket_notify@163.com，但未明確指出連接的郵件伺服器主機。
> 
> 總結：系統主要連接的是內部微服務主機名稱和內部MySQL資料庫主機，並未明確指出連接到外部公網主機。RabbitMQ主機預設為localhost或由環境變數設定，可能是內部服務。沒有證據顯示系統會連接到外部公網主機。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的分析，系統中唯一連到的外部主機是：
> 
> - github.com（由 ts-common 服務宣告依賴，來源於程式碼文件 ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40）
> 
> 此連線是宣告在程式碼中，但未在執行期觀察到。
> 
> 報告中沒有其他外部主機的連線紀錄。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的分析，系統中唯一連到的外部主機是：
> 
> - github.com（由 ts-common 服務宣告依賴，來源於程式碼文件 ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40）
> 
> 此連線是宣告在程式碼中，但未在執行期觀察到。
> 
> 報告中沒有其他外部主機的連線紀錄。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的分析，系統中唯一連到的外部主機是：
> 
> - github.com（由 ts-common 服務宣告依賴，來源於程式碼文件 ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40）
> 
> 此連線是宣告在程式碼中，但未在執行期觀察到。
> 
> 報告中沒有其他外部主機的連線紀錄。

### List the deployment order the dependencies imply.

- gold (deploy-order): [ts-admin-basic-info-service, ts-travel-plan-service, ts-common, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, github.com, rest-service-external, mysql, rabbitmq]
- plan: llm planner → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 0.88, R 0.54, off-graph names 1 (not in the report either: 0)

> Based on the static dependency analysis report, the deployment order implied by dependencies should ensure that infrastructure services and dependencies are available before the application services that depend on them, and that gateway routes are configured after the backend services they route to are deployed.
> 
> A reasonable deployment order inferred from the dependencies is:
> 
> 1. **Infrastructure services:**
>    - MySQL (database) — required by ts-delivery-service, ts-food-delivery-service, ts-notification-service
>    - RabbitMQ (message broker) — required by ts-delivery-service, ts-notification-service, and producers like ts-preserve-service and ts-food-service
> 
> 2. **Core backend services without explicit dependencies:**
>    - ts-common (library, if deployed separately)
>    - ts-config-service (system configuration management)
>    - ts-auth-service (authentication service)
> 
> 3. **Administrative and domain services:**
>    - ts-admin-basic-info-service
>    - ts-admin-order-service
>    - ts-admin-route-service
>    - ts-admin-travel-service
>    - ts-admin-user-service (mentioned in gateway routes)
>    - ts-assurance-service
>    - ts-route-service
>    - ts-route-plan-service
>    - ts-price-service
>    - ts-seat-service
>    - ts-preserve-service (ticket reservation, produces messages to RabbitMQ)
>    - ts-rebook-service
>    - ts-cancel-service
>    - ts-execute-service (ticket collection execution)
>    - ts-news-service
> 
> 4. **Delivery-related services consuming RabbitMQ messages:**
>    - ts-food-delivery-service (consumes from RabbitMQ)
>    - ts-delivery-service (consumes from RabbitMQ)
> 
> 5. **Notification service consuming RabbitMQ messages:**
>    - ts-notification-service
> 
> 6. **Gateway service:**
>    - ts-gateway-service (routes to all above backend services)
> 
> This order ensures that:
> 
> - Databases and message brokers are ready before services that depend on them start.
> - Backend services are deployed before the gateway that routes requests to them.
> - Services consuming asynchronous messages are deployed after producers and infrastructure are ready.
> 
> Note: This order is inferred from static dependencies and configuration; actual runtime dependencies or startup requirements may vary.

**rag** — P 0.80, R 0.29, off-graph names 0 (not in the report either: 0)

> Based on the documented and configured dependencies among the microservices and infrastructure components, the implied deployment order is as follows:
> 
> 1. **Infrastructure dependencies:**
>    - Deploy the MySQL databases first, since multiple services depend on MySQL:
>      - MySQL instances for ts-delivery-service, ts-food-delivery-service, ts-notification-service, ts-order-service, ts-route-service, ts-security-service, ts-order-other-service.
>    - Deploy RabbitMQ message broker next, as ts-notification-service and ts-delivery-service depend on it.
> 
> 2. **Core services with no upstream dependencies:**
>    - ts-common (depends on external GitHub service, but no internal dependencies)
>    - ts-config-service (manages system configurations)
> 
> 3. **Services depending on infrastructure and core services:**
>    - ts-security-service (depends on MySQL and calls ts-order-service and ts-order-other-service)
>    - ts-order-service (depends on MySQL)
>    - ts-order-other-service (depends on MySQL)
>    - ts-route-service (depends on MySQL)
> 
> 4. **Services depending on message broker and databases:**
>    - ts-delivery-service (depends on RabbitMQ and MySQL)
>    - ts-food-delivery-service (depends on MySQL)
>    - ts-notification-service (depends on RabbitMQ and MySQL)
> 
> 5. **Services providing business functionalities:**
>    - ts-execute-service (executes ticket collection, no explicit dependencies documented)
>    - ts-admin-order-service (provides administrative order management)
> 
> 6. **Gateway service:**
>    - ts-gateway-service (routes to ts-admin-order-service and ts-auth-service)
> 
> 7. **Other services:**
>    - ts-auth-service (routed by gateway, no explicit dependencies documented)
> 
> Summary of deployment order:
> 
> 1. MySQL databases
> 2. RabbitMQ message broker
> 3. ts-common, ts-config-service
> 4. ts-security-service, ts-order-service, ts-order-other-service, ts-route-service
> 5. ts-delivery-service, ts-food-delivery-service, ts-notification-service
> 6. ts-execute-service, ts-admin-order-service
> 7. ts-auth-service
> 8. ts-gateway-service
> 
> Note: This order is inferred from static configuration and documentation; actual runtime dependencies and invocation order may vary.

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
> External hosts like github.com are assumed reachable and not deployed here.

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
> External hosts like github.com are assumed reachable and not deployed here.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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

> 根據提供的依賴分析報告，沒有發現名為 ts-travel-plan-service 的服務。報告中有 ts-route-plan-service（提供列車路線規劃服務）和 ts-basic-service（提供基礎服務），但沒有 ts-travel-plan-service。
> 
> 此外，報告中也沒有任何關於 ts-route-plan-service 或其他服務與 ts-basic-service 之間的同步或異步依賴路徑的明確記錄。
> 
> 因此，根據目前的靜態分析資料，無法確認 ts-travel-plan-service（或 ts-route-plan-service）到 ts-basic-service 之間存在任何路徑或依賴關係。

**rag** — P 0.50, R 0.67, off-graph names 0 (not in the report either: 0)

> 根據提供的資料，ts-travel-plan-service 呼叫 ts-basic-service 的路徑是透過 HTTP 路徑 /api/v1/basicservice/basic/travel。
> 
> 具體證據：
> - ts-travel-plan-service 內有 HTTP client 呼叫路徑 /api/v1/basicservice/basic/travel（見 ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:129 及其他相關呼叫）
> - 在 gateway 配置中，ts-basic-service 對應的服務主機名稱為 ts-basic-service（見 ts-gateway-service/src/main/resources/application.yml 中 spring.cloud.gateway.routes[9].uri=lb://${BASIC_SERVICE_HOST:ts-basic-service}）
> 
> 因此，ts-travel-plan-service 透過 HTTP 請求呼叫 ts-basic-service 的 /api/v1/basicservice/basic/travel 端點，並且這條路徑是經由服務網關（gateway）轉發到 ts-basic-service。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ts-travel-plan-service 到 ts-basic-service 沒有直接邊，但有一條間接路徑，經過 ts-travel-service：
> 
> - ts-travel-plan-service -> ts-travel-service（1跳，sync-http，宣告於程式碼，未觀察到執行期流量）
> - ts-travel-service -> ts-basic-service（1跳，sync-http，宣告於程式碼，未觀察到執行期流量）
> 
> 因此路徑是 ts-travel-plan-service → ts-travel-service → ts-basic-service。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ts-travel-plan-service 到 ts-basic-service 沒有直接邊，但有一條間接路徑，經過 ts-travel-service：
> 
> - ts-travel-plan-service -> ts-travel-service（1跳，sync-http，宣告於程式碼，未觀察到執行期流量）
> - ts-travel-service -> ts-basic-service（1跳，sync-http，宣告於程式碼，未觀察到執行期流量）
> 
> 因此路徑是 ts-travel-plan-service → ts-travel-service → ts-basic-service。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ts-travel-plan-service 到 ts-basic-service 沒有直接邊，但有一條間接路徑，經過 ts-travel-service：
> 
> - ts-travel-plan-service -> ts-travel-service（1跳，sync-http，宣告於程式碼，未觀察到執行期流量）
> - ts-travel-service -> ts-basic-service（1跳，sync-http，宣告於程式碼，未觀察到執行期流量）
> 
> 因此路徑是 ts-travel-plan-service → ts-travel-service → ts-basic-service。

### 哪些依賴只有文件提到、沒有使用證據？

- gold (mentioned-only): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router mentioned-only 0.86 (next db-users 0.58) → [mentioned-only()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 7 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告第5節「Infrastructure Dependencies」的描述，以下依賴是只有文件中提到，但沒有觀察到運行時使用證據的：
> 
> - ts-common -> github.com（外部服務）
> - ts-delivery-service -> mysql（資料庫）
> - ts-delivery-service -> rabbitmq（消息代理）
> - ts-food-delivery-service -> mysql（資料庫）
> - ts-notification-service -> mysql（資料庫）
> - ts-notification-service -> rabbitmq（消息代理）
> 
> 這些依賴均為中等信心（Medium Confidence），因為它們在代碼或配置文件中有聲明，但沒有運行時觀察到的證據。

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
> 這些依賴在配置文件或文檔中有明確記錄和配置，但沒有運行時觀察到的證據。

**depweaver-before** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實（GRAPH FACTS）：
> 
> - 沒有任何依賴是「只有文件提到，沒有使用證據」的（mentioned-only）。
> - 所有邊都有使用證據（usage signal），但都是「宣告於程式碼或文件中，未被執行期觀察到」（declared in code/docs with a usage signal but not observed）。
> 
> 因此，本系統中不存在純粹只有文件提及但無任何使用證據的依賴。

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實（GRAPH FACTS）：
> 
> - 沒有任何依賴是「只有文件提到，沒有使用證據」的（mentioned-only）。
> - 所有邊都有使用證據（usage signal），但都是「宣告於程式碼或文件中，未被執行期觀察到」（declared in code/docs with a usage signal but not observed）。
> 
> 因此，本系統中不存在純粹只有文件提及但無任何使用證據的依賴。

**depweaver, reply only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實（GRAPH FACTS）：
> 
> - 沒有任何依賴是「只有文件提到，沒有使用證據」的（mentioned-only）。
> - 所有邊都有使用證據（usage signal），但都是「宣告於程式碼或文件中，未被執行期觀察到」（declared in code/docs with a usage signal but not observed）。
> 
> 因此，本系統中不存在純粹只有文件提及但無任何使用證據的依賴。

### ts-preserve-service 送出的呼叫都落在哪些服務？

- gold (dependencies-of, hold-out sentence): [ts-preserve-service, ts-consign-service, ts-basic-service, ts-travel-service, ts-food-service, ts-seat-service, ts-order-service]
- plan: router after rewrite "ts-preserve-service 會呼叫誰？" dependencies-of 1.00 (next dependents-of 0.80) → [dependencies-of(ts-preserve-service)]
- plan before the refiner: the same queries

**report-only** — P 0.33, R 0.14, off-graph names 0 (not in the report either: 0)

> 根據報告中靜態文件與配置的分析，ts-preserve-service（票務預訂服務）送出的呼叫在異步方面會透過 RabbitMQ 發送通知訊息，消費者是 ts-notification-service（通知服務）。報告中並未明確指出 ts-preserve-service 直接同步呼叫了哪些服務。
> 
> 總結：
> 
> - ts-preserve-service 透過 RabbitMQ 發送通知，消費者是 ts-notification-service。
> - 沒有靜態證據顯示 ts-preserve-service 有同步呼叫其他服務。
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
> - /api/v1/orderOtherService/orderOther （orderOtherService）
> 
> 這些路徑代表 ts-preserve-service 呼叫了 travelservice、orderservice、foodservice、consignservice、seatservice、basicservice、travel2service 以及 orderOtherService 等服務。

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

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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
> Therefore, based on the available static analysis data, there is no evidence of outgoing calls from ts-admin-travel-service.

**rag** — P 1.00, R 0.33, off-graph names 0 (not in the report either: 0)

> The outgoing HTTP client calls made by ts-travel-service are to the following paths (hosts come from variables or properties):
> 
> - /api/v1/basicservice/basic/travels
> - /api/v1/basicservice/basic/travel
> - /api/v1/seatservice/seats/left_tickets
> 
> These calls indicate that ts-travel-service interacts with the basic service and seat service to retrieve travel and seat availability information.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The ts-travel-service has 2 outgoing synchronous HTTP calls, both declared in code but not observed at runtime (greenfield mode):
> 
> - Calls ts-basic-service via HTTP (paths like /api/v1/basicservice/basic/travel)
> - Calls ts-seat-service via HTTP (paths like /api/v1/seatservice/seats/left_tickets)
> 
> These calls are documented in the code at:
> - ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java lines 347 and 552.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The ts-travel-service has 2 outgoing synchronous HTTP calls, both declared in code but not observed at runtime (greenfield mode):
> 
> - Calls ts-basic-service via HTTP (paths like /api/v1/basicservice/basic/travel)
> - Calls ts-seat-service via HTTP (paths like /api/v1/seatservice/seats/left_tickets)
> 
> These calls are documented in the code at:
> - ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java lines 347 and 552.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The ts-travel-service has 2 outgoing synchronous HTTP calls, both declared in code but not observed at runtime (greenfield mode):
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

> 根據目前的依賴分析報告，沒有發現名為 ts-station-service 的服務被列出或記錄，也沒有任何服務顯示呼叫了 ts-station-service。
> 
> 報告中列出的服務中沒有 ts-station-service，且在同步或非同步依賴中也未見該服務的相關呼叫紀錄。
> 
> 因此，根據現有資料，無法確認 ts-station-service 被哪些服務呼叫。

**rag** — P 0.60, R 0.50, off-graph names 0 (not in the report either: 0)

> 根據同步 HTTP 客戶端呼叫的資訊，ts-station-service 被以下服務呼叫：
> 
> - ts-order-other-service：呼叫路徑 /api/v1/stationservice/stations/namelist
> - ts-order-service：呼叫路徑 /api/v1/stationservice/stations/namelist
> - ts-food-service：設定中有 station-service.url 指向 ts-station-service，且可能透過該 URL 呼叫
> 
> 此外，ts-gateway-service 也有設定路由指向 ts-station-service。
> 
> 總結：
> - ts-order-other-service
> - ts-order-service
> - ts-food-service (可能)
> - ts-gateway-service (作為 API Gateway 路由)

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

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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

> According to the dependency analysis report, there is no documented or configured service named exactly "ts-order-service." However, there is a service named "ts-admin-order-service" which provides administrative functionalities for order management.
> 
> Regarding which services call "ts-admin-order-service," the report shows that the "ts-gateway-service" routes requests to "ts-admin-order-service" via the HTTP endpoint path `/api/v1/adminorderservice/**`. This is a gateway route configuration, meaning that clients call the gateway, and the gateway forwards requests to "ts-admin-order-service."
> 
> No other services are documented or configured as calling "ts-admin-order-service" or any "order-service" directly.
> 
> Therefore, the only service that ends up calling "ts-admin-order-service" is the "ts-gateway-service" acting as the gateway.
> 
> If you meant a different "ts-order-service," it is not listed in the report.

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
> These services directly call ts-order-service via synchronous HTTP. Additionally, 14 services transitively depend on ts-order-service (i.e., they depend on services that call it), but the direct callers are the five listed above.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that call ts-order-service (incoming edges) are these five, all documented in code but not observed at runtime:
> 
> - ts-preserve-service
> - ts-cancel-service
> - ts-admin-order-service
> - ts-seat-service
> - ts-voucher-service
> 
> These services directly call ts-order-service via synchronous HTTP. Additionally, 14 services transitively depend on ts-order-service (i.e., they depend on services that call it), but the direct callers are the five listed above.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that call ts-order-service (incoming edges) are these five, all documented in code but not observed at runtime:
> 
> - ts-preserve-service
> - ts-cancel-service
> - ts-admin-order-service
> - ts-seat-service
> - ts-voucher-service
> 
> These services directly call ts-order-service via synchronous HTTP. Additionally, 14 services transitively depend on ts-order-service (i.e., they depend on services that call it), but the direct callers are the five listed above.

### ts-basic-service 一旦無法回應，會拖垮哪些服務？

- gold (impact-of, hold-out sentence): [ts-travel-plan-service, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-basic-service, ts-travel-service, ts-preserve-other-service, ts-admin-travel-service, ts-travel2-service, ts-gateway-service]
- plan: router after rewrite "ts-basic-service 停掉之後哪些功能會壞？" impact-of 1.00 (next startup-needs 0.52) → [impact-of(ts-basic-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.10, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態依賴分析，ts-basic-service 並未被列為其他服務的同步依賴目標，也沒有明確的異步依賴關係指向它。因此，從目前的靜態配置和文件中，無法判定 ts-basic-service 無法回應會直接拖垮哪些其他服務。
> 
> 總結：
> - ts-basic-service 沒有被發現作為其他服務的同步調用目標。
> - 沒有證據顯示有服務依賴 ts-basic-service 的異步消息。
> - 因此，無法確定 ts-basic-service 無法回應會拖垮哪些服務。
> 
> 若需更準確判斷，建議收集運行時調用數據或服務間調用日誌。

**rag** — P 0.86, R 0.60, off-graph names 0 (not in the report either: 0)

> 根據現有資料，ts-basic-service 提供基本服務，並且有多個服務呼叫它的 API，這些服務在 ts-basic-service 無法回應時可能會受到影響。具體包括：
> 
> 1. ts-travel-service：呼叫了 ts-basic-service 的 /api/v1/basicservice/basic/travels 和 /api/v1/basicservice/basic/travel 端點。
> 2. ts-travel2-service：同樣呼叫了 ts-basic-service 的 /api/v1/basicservice/basic/travels 和 /api/v1/basicservice/basic/travel 端點。
> 3. ts-preserve-other-service：呼叫了 ts-basic-service 的 /api/v1/basicservice/basic/travel 端點。
> 4. ts-preserve-service：呼叫了 ts-basic-service 的 /api/v1/basicservice/basic/travel 端點。
> 5. ts-admin-basic-info-service：呼叫了與基本服務相關的其他服務（雖然沒有直接呼叫 ts-basic-service 的證據，但可能間接依賴）。
> 6. ts-travel-plan-service：呼叫了與座位和路線相關的服務，可能間接依賴 ts-basic-service。
> 
> 綜合來看，主要直接依賴 ts-basic-service 的是 ts-travel-service、ts-travel2-service、ts-preserve-other-service 和 ts-preserve-service，這些服務在 ts-basic-service 無法回應時會受到拖累。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據依賴圖，ts-basic-service 無法回應時，會影響以下服務（深度由近及遠）：
> 
> - 直接依賴它的服務（深度 1）：
>   - ts-preserve-service
>   - ts-travel-service
>   - ts-preserve-other-service
>   - ts-travel2-service
> 
> - 間接依賴它的服務（深度 2）：
>   - ts-wait-order-service
>   - ts-travel-plan-service
>   - ts-route-plan-service
>   - ts-admin-travel-service
> 
> - 更遠層級依賴（深度 3）：
>   - ts-gateway-service
> 
> 總計有 9 個服務會被拖垮。這些服務都依賴 ts-basic-service 的同步 HTTP 呼叫，若 ts-basic-service 無法回應，這些服務的功能可能會受影響。 (依據 GRAPH FACTS)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據依賴圖，ts-basic-service 無法回應時，會影響以下服務（深度由近及遠）：
> 
> - 直接依賴它的服務（深度 1）：
>   - ts-preserve-service
>   - ts-travel-service
>   - ts-preserve-other-service
>   - ts-travel2-service
> 
> - 間接依賴它的服務（深度 2）：
>   - ts-wait-order-service
>   - ts-travel-plan-service
>   - ts-route-plan-service
>   - ts-admin-travel-service
> 
> - 更遠層級依賴（深度 3）：
>   - ts-gateway-service
> 
> 總計有 9 個服務會被拖垮。這些服務都依賴 ts-basic-service 的同步 HTTP 呼叫，若 ts-basic-service 無法回應，這些服務的功能可能會受影響。 (依據 GRAPH FACTS)

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據依賴圖，ts-basic-service 無法回應時，會影響以下服務（深度由近及遠）：
> 
> - 直接依賴它的服務（深度 1）：
>   - ts-preserve-service
>   - ts-travel-service
>   - ts-preserve-other-service
>   - ts-travel2-service
> 
> - 間接依賴它的服務（深度 2）：
>   - ts-wait-order-service
>   - ts-travel-plan-service
>   - ts-route-plan-service
>   - ts-admin-travel-service
> 
> - 更遠層級依賴（深度 3）：
>   - ts-gateway-service
> 
> 總計有 9 個服務會被拖垮。這些服務都依賴 ts-basic-service 的同步 HTTP 呼叫，若 ts-basic-service 無法回應，這些服務的功能可能會受影響。 (依據 GRAPH FACTS)

### how far does a failure in ts-seat-service propagate?

- gold (impact-of, hold-out sentence): [ts-travel-plan-service, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-rebook-service, ts-travel-service, ts-preserve-other-service, ts-admin-travel-service, ts-travel2-service, ts-seat-service, ts-gateway-service]
- plan: router impact-of 0.68 (next dependencies-of 0.49) → [impact-of(ts-seat-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.09, off-graph names 0 (not in the report either: 0)

> Based on the static dependency analysis report, the ts-seat-service is documented as an application service managing seat allocation and availability. However, there is no explicit evidence in the report of other services depending synchronously or asynchronously on ts-seat-service.
> 
> - No synchronous dependencies from or to ts-seat-service are documented.
> - No asynchronous messaging involving ts-seat-service is documented.
> - No runtime invocation or traffic data is available to confirm actual call chains.
> 
> Therefore, from the available static evidence, a failure in ts-seat-service would likely affect only its own functionality (seat management) and any clients directly calling it (if any). Since no other services are documented as depending on ts-seat-service, the failure propagation is limited or unknown beyond ts-seat-service itself.
> 
> In summary: The failure impact of ts-seat-service is limited to itself and its direct clients; no further propagation to other services is documented in the static analysis.

**rag** — P 0.50, R 0.18, off-graph names 1 (not in the report either: 1)

> Based on the available information, ts-seat-service manages seat allocation and availability. It makes synchronous HTTP calls to other services, specifically:
> 
> - Calls to ts-order-service at /api/v1/orderservice/order/tickets (evidenced in ts-seat-service code)
> - Calls to ts-order-other-service at /api/v1/orderOtherService/orderOther/tickets (evidenced in ts-seat-service code)
> 
> This indicates that ts-seat-service depends on these order-related services for ticket information.
> 
> Regarding incoming dependencies, there is no direct runtime evidence of other services calling ts-seat-service synchronously, but ts-travel2-service calls ts-seat-service at /api/v1/seatservice/seats/left_tickets, indicating that ts-travel2-service depends on ts-seat-service.
> 
> Therefore, a failure in ts-seat-service would likely impact:
> 
> - ts-travel2-service, which depends on seat availability data from ts-seat-service.
> - Potentially the order services indirectly, if ts-seat-service cannot provide seat allocation info needed for orders.
> 
> In summary, failure in ts-seat-service propagates at least to ts-travel2-service and possibly affects order-related services that rely on seat allocation, impacting ticket booking and order processing flows.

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
> So the impact can reach up to 3 tiers above ts-seat-service in the call hierarchy. (Graph facts)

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
> So the impact can reach up to 3 tiers above ts-seat-service in the call hierarchy. (Graph facts)

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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
> So the impact can reach up to 3 tiers above ts-seat-service in the call hierarchy. (Graph facts)

### for ts-rebook-service to come up cleanly, which services must already be up?

- gold (startup-needs, hold-out sentence): [ts-rebook-service, ts-inside-payment-service, ts-station-service, ts-order-other-service, ts-payment-service, ts-seat-service, ts-order-service, rest-service-external]
- plan: llm planner → [startup-needs(ts-rebook-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.13, off-graph names 0 (not in the report either: 0)

> Based on the static dependency analysis report, there is no explicit runtime or configuration evidence indicating that ts-rebook-service has direct synchronous or asynchronous dependencies on other services that must be up before it can start cleanly.
> 
> The report does not document any direct service-to-service calls or required dependencies for ts-rebook-service. Also, no infrastructure dependencies specific to ts-rebook-service are mentioned.
> 
> Therefore, from the available static evidence, ts-rebook-service does not have explicitly documented prerequisite services that must be running before it can come up cleanly. However, in practice, it might depend on infrastructure components like databases or message brokers, but these are not specified in the report for ts-rebook-service.
> 
> In summary:
> 
> - No documented required services must be up before ts-rebook-service starts.
> - No explicit infrastructure dependencies are listed for ts-rebook-service.
> - It is recommended to verify runtime dependencies during deployment for confirmation.

**rag** — P 1.00, R 0.38, off-graph names 0 (not in the report either: 0)

> For ts-rebook-service to come up cleanly, the following services must already be up because ts-rebook-service makes synchronous HTTP client calls to them:
> 
> - ts-seat-service (calls to /api/v1/seatservice/seats)
> - ts-inside-payment-service (calls to /api/v1/inside_pay_service/inside_payment/difference)
> 
> These dependencies are inferred from the HTTP client calls made by ts-rebook-service in its code.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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
> 此外，ts-cancel-service 的依賴關係和呼叫路徑也沒有顯示它會直接或間接呼叫到 ts-station-service。報告中沒有任何關於 ts-cancel-service 與 ts-station-service 之間的同步或非同步依賴或通訊的證據。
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
> 這些邊都是從程式碼宣告中擷取的，尚未在執行期被觀察到（因為是 greenfield 靜態分析）。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖中事實：
> 
> - ts-cancel-service 沒有直接呼叫 ts-station-service 的邊。
> - 但存在一條間接路徑：ts-cancel-service -> ts-order-service -> ts-station-service。
> 
> 因此，ts-cancel-service 可以透過呼叫 ts-order-service，再由 ts-order-service 呼叫 ts-station-service，間接呼叫到 ts-station-service。
> 
> 這些邊都是從程式碼宣告中擷取的，尚未在執行期被觀察到（因為是 greenfield 靜態分析）。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖中事實：
> 
> - ts-cancel-service 沒有直接呼叫 ts-station-service 的邊。
> - 但存在一條間接路徑：ts-cancel-service -> ts-order-service -> ts-station-service。
> 
> 因此，ts-cancel-service 可以透過呼叫 ts-order-service，再由 ts-order-service 呼叫 ts-station-service，間接呼叫到 ts-station-service。
> 
> 這些邊都是從程式碼宣告中擷取的，尚未在執行期被觀察到（因為是 greenfield 靜態分析）。

### what chain of calls leads from ts-preserve-service to ts-price-service?

- gold (path, hold-out sentence): [ts-preserve-service, ts-basic-service, ts-price-service]
- plan: router after rewrite "how does ts-preserve-service reach ts-price-service?" path 1.00 (next dependents-of 0.62) → [path(ts-preserve-service, ts-price-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.67, off-graph names 0 (not in the report either: 0)

> The dependency analysis report does not document or configure any direct or indirect synchronous or asynchronous call chain from ts-preserve-service to ts-price-service.
> 
> - There is no evidence of ts-preserve-service calling ts-price-service synchronously via HTTP or other protocols.
> - There is no documented asynchronous message broker workflow linking ts-preserve-service to ts-price-service.
> - The report only shows ts-preserve-service as a standalone application service managing ticket reservation, and ts-price-service as a separate service providing ticket pricing.
> - No intermediate services or dependencies connecting these two services are mentioned in the report.
> 
> Therefore, based on the available static documentation and configuration evidence, there is no known chain of calls from ts-preserve-service to ts-price-service.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The chain of calls from ts-preserve-service to ts-price-service involves the following steps based on the evidence:
> 
> 1. ts-preserve-service makes a synchronous HTTP call to ts-basic-service at the path /api/v1/basicservice/basic/travel (seen in PreserveServiceImpl.java line 129).
> 2. ts-basic-service then calls ts-price-service at the path /api/v1/priceservice/prices/byRouteIdsAndTrainTypes (seen in BasicServiceImpl.java line 461).
> 
> So the call chain is:
> 
> ts-preserve-service -> ts-basic-service -> ts-price-service
> 
> There is no direct call from ts-preserve-service to ts-price-service; it goes through ts-basic-service.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The call chain from ts-preserve-service to ts-price-service is:
> 
> - ts-preserve-service calls ts-basic-service (via sync-http)
> - ts-basic-service calls ts-price-service (via sync-http)
> 
> There is no direct call from ts-preserve-service to ts-price-service; the path goes through ts-basic-service as an intermediate service.
> 
> This is based on declared code dependencies (no runtime observed calls since this is a static greenfield run). The evidence for ts-preserve-service calling ts-basic-service is from ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:129, and for ts-basic-service calling ts-price-service from ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:461.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The call chain from ts-preserve-service to ts-price-service is:
> 
> - ts-preserve-service calls ts-basic-service (via sync-http)
> - ts-basic-service calls ts-price-service (via sync-http)
> 
> There is no direct call from ts-preserve-service to ts-price-service; the path goes through ts-basic-service as an intermediate service.
> 
> This is based on declared code dependencies (no runtime observed calls since this is a static greenfield run). The evidence for ts-preserve-service calling ts-basic-service is from ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:129, and for ts-basic-service calling ts-price-service from ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:461.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The call chain from ts-preserve-service to ts-price-service is:
> 
> - ts-preserve-service calls ts-basic-service (via sync-http)
> - ts-basic-service calls ts-price-service (via sync-http)
> 
> There is no direct call from ts-preserve-service to ts-price-service; the path goes through ts-basic-service as an intermediate service.
> 
> This is based on declared code dependencies (no runtime observed calls since this is a static greenfield run). The evidence for ts-preserve-service calling ts-basic-service is from ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java:129, and for ts-basic-service calling ts-price-service from ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java:461.

### 有哪些依賴關係目前還缺流量佐證？

- gold (uncovered, hold-out sentence): [ts-admin-basic-info-service, ts-travel-plan-service, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, rest-service-external, mysql, ts-common, github.com, rabbitmq, ts-voucher-mysql]
- plan: router after rewrite "哪些邊沒有被流量覆蓋？" uncovered 1.00 (next observed-edges 0.74) → [uncovered(), unobserved-edges()]
- plan before the refiner: llm planner → [mentioned-only()]

**report-only** — P 1.00, R 0.26, off-graph names 0 (not in the report either: 0)

> 根據報告，目前以下依賴關係缺乏流量（runtime invocation）佐證：
> 
> 1. 同步呼叫依賴：
>    - ts-gateway-service 對多個服務的 HTTP 路由依賴（如 ts-admin-basic-info-service、ts-admin-order-service、ts-admin-route-service、ts-admin-travel-service、ts-admin-user-service、ts-assurance-service、ts-auth-service）均有配置，但沒有觀察到實際的運行時呼叫流量。
> 
> 2. 非同步消息依賴：
>    - RabbitMQ 消息中介者相關的生產者與消費者關係（例如 ts-notification-service 消費 RabbitMQ 消息、ts-delivery-service 消費 RabbitMQ 消息，以及其他生產者發送消息到 RabbitMQ）均有文檔和配置支持，但缺乏運行時消息流量的觀察證據。
> 
> 總結：所有同步服務間的呼叫和所有基於 RabbitMQ 的非同步消息流量，目前均缺乏運行時流量佐證。

**rag** — P 1.00, R 0.24, off-graph names 0 (not in the report either: 0)

> 根據報告，目前所有同步服務間的依賴關係（如 ts-gateway-service 對多個服務的 gateway_route 依賴）均為靜態配置且未有運行時流量佐證，具體包括：
> 
> - ts-gateway-service -> ts-assurance-service（HTTP gateway_route，方法未知）
> - ts-gateway-service -> ts-auth-service（HTTP gateway_route，方法未知）
> - ts-gateway-service -> ts-admin-basic-info-service（HTTP gateway_route，方法未知）
> - ts-gateway-service -> ts-admin-order-service（HTTP gateway_route，方法未知）
> - ts-gateway-service -> ts-admin-user-service（HTTP gateway_route，方法未知）
> - ts-gateway-service -> ts-admin-travel-service（HTTP gateway_route，方法未知）
> - ts-gateway-service -> ts-admin-route-service（HTTP gateway_route，方法未知）
> 
> 此外，非同步工作流中，ts-notification-service 消費 RabbitMQ 消息的配置有，但沒有運行時流量佐證。
> 
> 總結：目前所有同步和非同步依賴均缺乏運行時流量佐證，這是因為系統處於綠地（greenfield）靜態分析階段，尚未部署或未收集運行時數據。

**depweaver-before** — P 0.00, R 0.00, off-graph names 0 (not in the report either: 0)

> 本報告是在 greenfield 模式下產生，沒有執行期流量觀察資料，因此所有 66 條依賴邊都是「宣告於程式碼或文件中且有使用跡象，但未被執行期觀察到」。
> 
> 簡單說：
> 
> - 目前所有依賴關係都缺乏執行期流量佐證（Istio 未觀察到任何呼叫）
> - 這是因為本次分析沒有執行期或叢集流量資料（greenfield 靜態分析）
> 
> 若要取得流量佐證，需要在有執行期流量的環境中重新分析。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 本報告是在 greenfield（靜態）模式下執行，沒有執行期流量觀察，因此所有 66 條依賴邊都是「宣告於程式碼或文件中，但未被執行期流量觀察到」，即缺乏流量佐證。
> 
> 這些缺流量佐證的依賴關係包括（部分範例）：
> - ts-admin-basic-info-service -> ts-contacts-service
> - ts-travel-plan-service -> ts-seat-service
> - ts-travel-plan-service -> ts-route-plan-service
> - ts-preserve-service -> ts-basic-service
> - ts-preserve-service -> ts-seat-service
> - ts-inside-payment-service -> ts-payment-service
> - ts-admin-route-service -> ts-route-service
> - ts-basic-service -> ts-station-service
> - ts-travel-service -> ts-basic-service
> - ts-cancel-service -> ts-notification-service
> - ts-food-service -> ts-station-food-service
> - ts-preserve-other-service -> ts-basic-service
> - ts-admin-travel-service -> ts-travel-service
> - ts-admin-order-service -> ts-order-service
> - ts-travel2-service -> ts-basic-service
> - ts-user-service -> ts-auth-service
> - ts-seat-service -> ts-order-service
> - ts-order-service -> ts-station-service
> - ts-voucher-service -> ts-order-service
> - ts-gateway-service -> ts-admin-basic-info-service
> - ts-delivery-service -> mysql（資料庫）
> - ts-notification-service -> mysql（資料庫）
> - rabbitmq -> ts-notification-service（非同步訊息）
> 
> 完整清單包含 66 條邊，皆為宣告但未觀察到流量，詳見附加的 query-results.md 檔案。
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

**depweaver, reply only** — P 1.00, R 0.69, off-graph names 0 (not in the report either: 0)

> 本報告是在 greenfield（靜態）模式下執行，沒有執行期流量觀察，因此所有 66 條依賴邊都是「宣告於程式碼或文件中，但未被執行期流量觀察到」，即缺乏流量佐證。
> 
> 這些缺流量佐證的依賴關係包括（部分範例）：
> - ts-admin-basic-info-service -> ts-contacts-service
> - ts-travel-plan-service -> ts-seat-service
> - ts-travel-plan-service -> ts-route-plan-service
> - ts-preserve-service -> ts-basic-service
> - ts-preserve-service -> ts-seat-service
> - ts-inside-payment-service -> ts-payment-service
> - ts-admin-route-service -> ts-route-service
> - ts-basic-service -> ts-station-service
> - ts-travel-service -> ts-basic-service
> - ts-cancel-service -> ts-notification-service
> - ts-food-service -> ts-station-food-service
> - ts-preserve-other-service -> ts-basic-service
> - ts-admin-travel-service -> ts-travel-service
> - ts-admin-order-service -> ts-order-service
> - ts-travel2-service -> ts-basic-service
> - ts-user-service -> ts-auth-service
> - ts-seat-service -> ts-order-service
> - ts-order-service -> ts-station-service
> - ts-voucher-service -> ts-order-service
> - ts-gateway-service -> ts-admin-basic-info-service
> - ts-delivery-service -> mysql（資料庫）
> - ts-notification-service -> mysql（資料庫）
> - rabbitmq -> ts-notification-service（非同步訊息）
> 
> 完整清單包含 66 條邊，皆為宣告但未觀察到流量，詳見附加的 query-results.md 檔案。

### give me the edges no request has touched yet

- gold (uncovered, hold-out sentence): [ts-admin-basic-info-service, ts-travel-plan-service, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, rest-service-external, mysql, ts-common, github.com, rabbitmq, ts-voucher-mysql]
- plan: router after rewrite "which declared edges have no traffic?" uncovered 1.00 (next mentioned-only 0.66) → [uncovered(), unobserved-edges()]
- plan before the refiner: llm planner → [unobserved-edges()]

**report-only** — P 1.00, R 0.19, off-graph names 0 (not in the report either: 0)

> According to the report, no runtime-observed synchronous invocations were detected (0 direct runtime-observed synchronous invocations). All synchronous dependencies listed are candidates based on configuration but have not been confirmed by runtime evidence.
> 
> Therefore, all the following synchronous edges have not been touched by any request yet (no runtime invocation observed):
> 
> - ts-gateway-service -> ts-admin-basic-info-service
> - ts-gateway-service -> ts-admin-order-service
> - ts-gateway-service -> ts-admin-route-service
> - ts-gateway-service -> ts-admin-travel-service
> - ts-gateway-service -> ts-admin-user-service
> - ts-gateway-service -> ts-assurance-service
> - ts-gateway-service -> ts-auth-service
> 
> Similarly, for asynchronous communication, while workflows and broker relationships are documented and configured, no runtime evidence confirms actual message passing.
> 
> Hence, all documented synchronous edges and asynchronous workflows are edges that no request has touched yet according to the current static analysis and lack of runtime data.

**rag** — P 1.00, R 0.17, off-graph names 2 (not in the report either: 1)

> Since this analysis is greenfield and static-only, no runtime or request-based evidence was collected or observed. Therefore, all edges found in the static code and configuration have not yet been touched by any runtime requests.
> 
> In other words, every documented edge in the static dependency graph—including all HTTP gateway routes from ts-gateway-service to other services (e.g., ts-auth-service, ts-admin-order-service, ts-admin-route-service, ts-admin-travel-service, ts-admin-user-service, ts-assurance-service, etc.)—has not been observed in runtime traffic yet.
> 
> Summary:
> - No runtime-observed service-to-service calls exist.
> - No runtime-observed database connections exist.
> - All edges are purely static and have not been touched by requests.
> 
> If you want a list of specific edges, they include (but are not limited to):
> - ts-gateway-service -> ts-auth-service (HTTP /api/v1/auth/**)
> - ts-gateway-service -> ts-admin-order-service (HTTP /api/v1/adminorderservice/**)
> - ts-gateway-service -> ts-admin-route-service (HTTP /api/v1/adminrouteservice/**)
> - ts-gateway-service -> ts-admin-travel-service (HTTP /api/v1/admintravelservice/**)
> - ts-gateway-service -> ts-admin-user-service (HTTP /api/v1/adminuserservice/users/**)
> - ts-gateway-service -> ts-assurance-service (HTTP /api/v1/assuranceservice/**)
> 
> All these edges are configured and documented with high confidence but have no runtime evidence of being invoked yet.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> There are 66 edges in the graph that have not been observed at runtime (no requests have touched them). All these edges are declared in code or documentation but have no runtime evidence since this is a greenfield (static) analysis with no cluster or traffic data.
> 
> Examples of such unobserved edges include:
> - ts-admin-basic-info-service -> ts-contacts-service [sync-http]
> - ts-travel-plan-service -> ts-seat-service [sync-http]
> - ts-preserve-service -> ts-basic-service [sync-http]
> - ts-inside-payment-service -> ts-payment-service [sync-http]
> - ts-gateway-service -> ts-admin-basic-info-service [sync-http]
> - ts-delivery-service -> mysql [db]
> - ts-notification-service -> rabbitmq [async]
> - ts-seat-service -> ts-order-service [sync-http]
> - ts-voucher-service -> ts-voucher-mysql [db]
> - ts-gateway-service -> ts-auth-service [sync-http]
> 
> The complete list of all 66 unobserved edges is attached as the file `query-results.md` in this thread.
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
> The complete list of all 66 unobserved edges is attached as `query-results.md`. Let me know if you want me to show more examples or details from that list.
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

**depweaver, reply only** — P 1.00, R 0.33, off-graph names 0 (not in the report either: 0)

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
> The complete list of all 66 unobserved edges is attached as `query-results.md`. Let me know if you want me to show more examples or details from that list.

### 哪些微服務有自己的資料表？

- gold (db-users, hold-out sentence): [ts-delivery-service, ts-food-delivery-service, ts-notification-service, mysql]
- plan: router after rewrite "哪些服務會寫入 DB？" db-users 1.00 (next dependents-of 0.58) → [db-users()]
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

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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
> - ts-food-delivery-service: persists data in MySQL (evidence from application.yml configuration).
> - ts-notification-service: persists data in MySQL (evidence from application.yml configuration).
> 
> These three services have documented and configured dependencies on MySQL databases for data storage. No other services are explicitly documented to persist data in databases.

**rag** — P 1.00, R 0.75, off-graph names 1 (not in the report either: 0)

> The report indicates that database usage is documented and configured for relevant services, but specific schema or usage details are limited. The services documented to use databases or handle data persistence include:
> 
> - ts-delivery-service: Handles delivery-related services and uses a database (details limited).
> - ts-food-delivery-service: Manages food delivery services and uses a database (details limited).
> - ts-notification-service: Handles sending notifications and uses a database (details limited).
> 
> Other services may also persist data, but explicit details about data persistence or database usage are not provided in the available documentation. The exact schemas or database technologies used are unknown.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Data persistence in this system is done via the single database node named "mysql." The services that are documented to use this database are:
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> These three services have documented database edges to "mysql" based on configuration files (application.yml), but no runtime traffic was observed since this is a static (greenfield) analysis.
> 
> Summary:
> - Database: mysql
> - Services persisting data there: ts-delivery-service, ts-food-delivery-service, ts-notification-service
> - Evidence: documented in configuration files (application.yml)
> - Runtime usage: not observed (static analysis)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Data persistence in this system is done via the single database node named "mysql." The services that are documented to use this database are:
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> These three services have documented database edges to "mysql" based on configuration files (application.yml), but no runtime traffic was observed since this is a static (greenfield) analysis.
> 
> Summary:
> - Database: mysql
> - Services persisting data there: ts-delivery-service, ts-food-delivery-service, ts-notification-service
> - Evidence: documented in configuration files (application.yml)
> - Runtime usage: not observed (static analysis)

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Data persistence in this system is done via the single database node named "mysql." The services that are documented to use this database are:
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> These three services have documented database edges to "mysql" based on configuration files (application.yml), but no runtime traffic was observed since this is a static (greenfield) analysis.
> 
> Summary:
> - Database: mysql
> - Services persisting data there: ts-delivery-service, ts-food-delivery-service, ts-notification-service
> - Evidence: documented in configuration files (application.yml)
> - Runtime usage: not observed (static analysis)

### 按依賴關係，服務要分幾批依序上線？

- gold (deploy-order, hold-out sentence): [ts-admin-basic-info-service, ts-travel-plan-service, ts-common, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, github.com, rest-service-external, mysql, rabbitmq]
- plan: llm planner → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 0.88, R 0.51, off-graph names 0 (not in the report either: 0)

> 根據靜態依賴分析報告，系統中服務的依賴主要體現在以下幾個方面：
> 
> 1. **入口服務（Gateway）**：
>    - ts-gateway-service 是所有服務的統一入口，負責路由轉發、權限驗證、限流和監控。
>    - 它依賴多個後端服務的 HTTP 路由配置。
> 
> 2. **後端應用服務**：
>    - 多個管理類服務（如 ts-admin-basic-info-service、ts-admin-order-service、ts-admin-route-service、ts-admin-travel-service 等）被 ts-gateway-service 路由調用。
>    - 其他業務服務如 ts-auth-service、ts-assurance-service 等也由 ts-gateway-service 路由。
> 
> 3. **基礎設施依賴**：
>    - ts-delivery-service、ts-food-delivery-service、ts-notification-service 等服務依賴 MySQL 和 RabbitMQ。
>    - ts-notification-service 和 ts-delivery-service 是 RabbitMQ 消費者，消息生產者可能是其他服務（如 PreserveService、FoodService 等）。
> 
> 4. **異步消息依賴**：
>    - PreserveService 發送消息到 RabbitMQ，ts-notification-service 消費。
>    - FoodService 發送消息到 RabbitMQ，ts-delivery-service 消費。
> 
> ---
> 
> ### 建議的分批上線順序
> 
> 根據依賴關係，建議分為以下幾批依序上線：
> 
> #### 第一批：基礎設施和核心服務
> - 部署 MySQL 數據庫和 RabbitMQ 消息隊列（基礎設施，必須先行部署）。
> - 部署 ts-gateway-service（入口服務，需先部署以便後續服務註冊和路由）。
> - 部署 ts-auth-service（認證服務，通常是其他服務的依賴）。
> 
> #### 第二批：基礎和管理類服務
> - 部署 ts-admin-basic-info-service、ts-admin-order-service、ts-admin-route-service、ts-admin-travel-service 等管理服務。
> - 部署 ts-assurance-service、ts-basic-service、ts-config-service 等基礎服務。
> 
> #### 第三批：業務核心服務
> - 部署 ts-preserve-service（訂票預約服務，可能是消息生產者）。
> - 部署 ts-seat-service、ts-price-service、ts-route-plan-service、ts-route-service 等與訂票和路線相關的服務。
> 
> #### 第四批：訂單執行與取消服務
> - 部署 ts-execute-service（取票執行服務）。
> - 部署 ts-cancel-service（訂單取消和退款服務）。
> - 部署 ts-rebook-service（改簽服務）。
> 
> #### 第五批：通知與配送相關服務
> - 部署 ts-notification-service（消息消費者，依賴 RabbitMQ）。
> - 部署 ts-delivery-service（配送服務，依賴 MySQL 和 RabbitMQ）。
> - 部署 ts-food-delivery-service（餐飲配送服務，依賴 MySQL 和 RabbitMQ）。
> - 部署 ts-food-service（消息生產者，向 RabbitMQ 發送消息）。
> 
> #### 第六批：輔助服務
> - 部署 ts-news-service（新聞服務）。
> - 其他輔助服務根據需要部署。
> 
> ---
> 
> ### 總結
> 
> - 先部署基礎設施（MySQL、RabbitMQ）和入口服務（ts-gateway-service）。
> - 再部署認證和管理類基礎服務。
> - 接著部署核心業務服務和訂單相關服務。
> - 最後部署依賴消息隊列的通知和配送服務。
> 
> 這樣分批上線可以確保服務依賴的基礎設施和核心服務先可用，避免因依賴未就緒導致的錯誤。

**rag** — P 0.92, R 0.59, off-graph names 1 (not in the report either: 1)

> 根據依賴關係分析報告和服務間的同步HTTP調用路徑，系統中各服務存在相互依賴，需分批次依序上線以確保依賴服務先行可用。從提供的資料可推測如下批次：
> 
> 第一批（基礎服務及核心服務）：
> - ts-basic-service（提供基本資料如價格、路線等）
> - ts-station-service（車站相關服務）
> - ts-travel-service / ts-travel2-service（行程相關服務）
> - ts-seat-service（座位服務）
> - ts-auth-service / ts-user-service（認證與用戶服務）
> - ts-admin-basic-info-service（管理基礎資訊服務）
> 
> 第二批（訂單與相關服務）：
> - ts-order-other-service（訂單其他相關服務）
> - ts-orderservice（訂單服務，雖未明確列出，但由ts-seat-service調用）
> - ts-admin-order-service（管理訂單服務）
> - ts-cancel-service（訂單取消服務）
> - ts-preserve-service / ts-preserve-other-service（預訂服務）
> 
> 第三批（餐飲與配送服務）：
> - ts-food-service（餐飲服務）
> - ts-food-delivery-service（餐飲配送服務）
> - ts-station-food-service（車站餐飲服務）
> 
> 第四批（其他輔助服務）：
> - ts-wait-order-service（候補訂單服務）
> - ts-rebook-service（改簽服務）
> - ts-inside-payment-service（內部支付服務）
> - ts-consign-service（寄售服務）
> - ts-contacts-service（聯絡人服務）
> - ts-admin-route-service（管理路線服務）
> - ts-admin-travel-service（管理行程服務）
> - ts-admin-user-service（管理用戶服務）
> - ts-avatar-service（頭像服務）
> - ts-security-service（安全服務）
> 
> 總結：
> 系統可分為約四批依序上線，先上線基礎與核心服務，再上線訂單相關服務，接著餐飲配送服務，最後是其他輔助及管理服務。此順序可確保服務間依賴的API先行可用，避免啟動時因依賴缺失導致錯誤。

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
> 這是根據服務間呼叫深度計算出的部署順序。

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
> 這是根據服務間呼叫深度計算出的部署順序。

**depweaver, reply only** — P 1.00, R 0.98, off-graph names 0 (not in the report either: 0)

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
> 這是根據服務間呼叫深度計算出的部署順序。

### what's a safe bring-up sequence for all the services?

- gold (deploy-order, hold-out sentence): [ts-admin-basic-info-service, ts-travel-plan-service, ts-common, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, github.com, rest-service-external, mysql, rabbitmq]
- plan: router deploy-order 0.56 (next undeployed 0.44), second opinion AGREE → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 0.91, R 0.51, off-graph names 0 (not in the report either: 0)

> Based on the static dependency analysis report for the `FudanSELab/train-ticket` microservice system, a safe bring-up sequence should consider the dependencies and roles of services, especially infrastructure dependencies and gateway routing.
> 
> Key points from the report:
> - The ts-gateway-service acts as the single entry point and routes requests to various admin and functional services.
> - Some services depend on infrastructure components like MySQL and RabbitMQ.
> - Asynchronous communication involves RabbitMQ with ts-notification-service and ts-delivery-service as consumers.
> - No runtime invocation data is available, so the sequence is inferred from static dependencies and roles.
> 
> A recommended safe bring-up sequence:
> 
> 1. **Infrastructure services** (external dependencies):
>    - Start MySQL database(s) first, as multiple services depend on MySQL (ts-delivery-service, ts-food-delivery-service, ts-notification-service).
>    - Start RabbitMQ message broker next, since asynchronous communication depends on it.
> 
> 2. **Core foundational services**:
>    - Start ts-config-service (manages system configurations).
>    - Start ts-auth-service (provides user authentication).
>    - Start ts-common if it exists as a shared library or service (not explicitly listed as a service but mentioned as infrastructure dependency).
> 
> 3. **Administrative and basic services**:
>    - Start ts-admin-basic-info-service.
>    - Start ts-admin-order-service.
>    - Start ts-admin-route-service.
>    - Start ts-admin-travel-service.
>    - Start ts-admin-user-service (mentioned in gateway routes but not detailed in components; if it exists, start here).
> 
> 4. **Functional services related to ticketing and booking**:
>    - Start ts-preserve-service (ticket reservation).
>    - Start ts-seat-service (seat allocation).
>    - Start ts-price-service (ticket pricing).
>    - Start ts-route-service and ts-route-plan-service (route management and planning).
> 
> 5. **Order management and execution services**:
>    - Start ts-execute-service (ticket collection execution).
>    - Start ts-cancel-service (order cancellation and refund).
>    - Start ts-rebook-service (ticket rebooking).
>    - Start ts-assurance-service (ticket assurance).
> 
> 6. **Delivery and notification services**:
>    - Start ts-food-delivery-service.
>    - Start ts-delivery-service.
>    - Start ts-notification-service.
> 
> 7. **Gateway service**:
>    - Finally, start ts-gateway-service to route incoming requests to all backend services.
> 
> This sequence ensures that infrastructure and core services are available before dependent services start, and the gateway is started last to avoid routing requests to services that are not yet ready.
> 
> Note: Since runtime invocation and health checks are not available, it is recommended to monitor service readiness and logs during bring-up to adjust the sequence if needed.

**rag** — P 0.89, R 0.20, off-graph names 4 (not in the report either: 0)

> The report does not provide an explicit startup or bring-up sequence for the services. However, based on the documented roles and dependencies, a safe bring-up sequence can be inferred by starting foundational and gateway services first, followed by dependent application services.
> 
> A recommended safe bring-up sequence is:
> 
> 1. **ts-gateway-service**: Acts as the single entry point for all service calls, handling permission verification, rate limiting, and monitoring. It should be up first to route requests properly.
> 
> 2. **Core foundational services** that other services depend on, such as:
>    - ts-auth-service (provides user authentication)
>    - ts-basic-service (provides basic services)
> 
> 3. **Services handling critical domain functions**, such as:
>    - ts-assurance-service (assurance-related services)
>    - ts-delivery-service (delivery-related services)
>    - ts-notification-service (sending notifications)
>    - ts-route-plan-service (planning train routes)
>    - ts-news-service (news-related services)
>    - ts-cancel-service (order cancellation and refund processing)
> 
> 4. **Other application services** that depend on the above or are less foundational.
> 
> This sequence ensures that the gateway and authentication services are available before other services that rely on them. Since the system is documented as static-only with no runtime evidence, this inferred sequence is based on service roles and typical microservice dependencies.
> 
> Note: Specific HTTP methods, ports, and technology stacks are mostly unknown, so verify configurations before deployment.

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

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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

**report-only** — P 0.29, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的靜態分析結果，系統中有以下外部服務依賴：
> 
> - ts-common 依賴 github.com（外部服務）
> - ts-delivery-service、ts-food-delivery-service、ts-notification-service 依賴 mysql（資料庫）
> - ts-delivery-service、ts-notification-service 依賴 rabbitmq（訊息代理）
> 
> 這些外部服務都是系統外部管理的，且沒有在 Kubernetes 叢集內部部署的證據。
> 
> 報告中沒有提及 Kubernetes 的 ServiceEntry 配置或相關設定，也沒有收集到叢集運行時資料，因此無法確定是否需要在 Istio 中開啟 ServiceEntry 來允許這些外部服務的連線。
> 
> 總結：
> 
> - 靜態分析顯示存在外部服務依賴。
> - 但沒有證據顯示是否已配置或需要配置 ServiceEntry。
> - 若系統部署在 Istio 環境且外部服務需跨叢集訪問，通常需要配置 ServiceEntry。
> - 建議部署後進行運行時分析或檢查 Istio 配置，以確認是否需要開啟 ServiceEntry。
> 
> 因此，根據目前的靜態分析報告，無法確定是否需要開啟 ServiceEntry 才能連接外部服務。

**rag** — P 0.00, R 0.00, off-graph names 0 (not in the report either: 0)

> 根據提供的報告內容，所有服務的 URL 配置均指向內部 Kubernetes 服務名稱（例如 ts-order-service、ts-security-service 等）或內部網路負載均衡（lb://）的服務主機，並未發現明確指向外部公共網路服務的 URL 或 IP 地址。
> 
> 因此，從目前的資料來看，沒有明確需要開啟 ServiceEntry 才能連接的外部服務。所有服務間的通訊似乎都在內部網路環境中完成，不涉及外部網路訪問。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實：
> 
> - 唯一的外部服務節點是 github.com，且它是由 ts-common 透過程式碼宣告依賴，但在執行期未觀察到任何連線。
> - 此外部依賴的信心水準為「documented」（文件中有記載）。
> - 目前沒有執行期流量觀察，因此無法判定是否需要 Kubernetes 的 ServiceEntry 來允許連線。
> 
> 結論：
> 本報告中唯一的外部服務是 github.com，且沒有執行期觀察資料顯示連線需求，因此無法確定是否需要開啟 ServiceEntry。若要確認，需在有執行期流量的環境中觀察或補充相關設定資訊。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實：
> 
> - 唯一的外部服務節點是 github.com，且它是由 ts-common 透過程式碼宣告依賴，但在執行期未觀察到任何連線。
> - 此外部依賴的信心水準為「documented」（文件中有記載）。
> - 目前沒有執行期流量觀察，因此無法判定是否需要 Kubernetes 的 ServiceEntry 來允許連線。
> 
> 結論：
> 本報告中唯一的外部服務是 github.com，且沒有執行期觀察資料顯示連線需求，因此無法確定是否需要開啟 ServiceEntry。若要確認，需在有執行期流量的環境中觀察或補充相關設定資訊。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實：
> 
> - 唯一的外部服務節點是 github.com，且它是由 ts-common 透過程式碼宣告依賴，但在執行期未觀察到任何連線。
> - 此外部依賴的信心水準為「documented」（文件中有記載）。
> - 目前沒有執行期流量觀察，因此無法判定是否需要 Kubernetes 的 ServiceEntry 來允許連線。
> 
> 結論：
> 本報告中唯一的外部服務是 github.com，且沒有執行期觀察資料顯示連線需求，因此無法確定是否需要開啟 ServiceEntry。若要確認，需在有執行期流量的環境中觀察或補充相關設定資訊。

### which calls go out to hosts outside the mesh?

- gold (externals, hold-out sentence): [ts-common, github.com]
- plan: router externals 0.60 (next dependents-of 0.45) → [externals()]
- plan before the refiner: the same queries

**report-only** — P 0.50, R 1.00, off-graph names 1 (not in the report either: 1)

> The provided dependency analysis report does not contain any evidence or documentation of calls going out to hosts outside the service mesh. All documented dependencies and service calls are internal to the microservice system or involve infrastructure components like databases and message brokers, which are typically part of the internal environment.
> 
> Specifically:
> 
> - No runtime or cluster data was collected to observe actual network calls.
> - All synchronous dependencies are gateway routes to internal services.
> - Infrastructure dependencies (e.g., MySQL, RabbitMQ) are declared but not confirmed as external hosts.
> - The only external dependency mentioned is ts-common accessing github.com, but this is a code-level dependency, not a runtime service call.
> 
> Therefore, based on the static analysis report, there is no documented or observed evidence of calls going out to hosts outside the mesh.

**rag** — P 0.00, R 0.00, off-graph names 1 (not in the report either: 0)

> Based on the provided static analysis and code extraction, there is only one explicit call to an external host outside the service mesh:
> 
> - HTTP GET request to URL: http://rest-service-external:16100/greet  
>   Evidence: ts-inside-payment-service/src/main/java/inside_payment/async/AsyncTask.java:27, High confidence
> 
> All other HTTP client calls use paths that are internal API endpoints (e.g., /api/v1/...) with hosts coming from variables or properties, which are assumed to be internal services within the mesh.
> 
> Therefore, the only known external host call is from the inside-payment-service to rest-service-external on port 16100.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the graph facts and code extraction in this report:
> 
> - Only one external host outside the mesh is identified: github.com.
> - There is one documented edge from the service ts-common to github.com.
> - This edge is declared in code (ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40) with high confidence but was not observed at runtime (greenfield mode, no runtime data).
> - No other external hosts or calls outside the mesh are documented or observed.
> 
> So, the only known call going outside the mesh is from ts-common to github.com, declared in code but not runtime-observed.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the graph facts and code extraction in this report:
> 
> - Only one external host outside the mesh is identified: github.com.
> - There is one documented edge from the service ts-common to github.com.
> - This edge is declared in code (ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40) with high confidence but was not observed at runtime (greenfield mode, no runtime data).
> - No other external hosts or calls outside the mesh are documented or observed.
> 
> So, the only known call going outside the mesh is from ts-common to github.com, declared in code but not runtime-observed.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the graph facts and code extraction in this report:
> 
> - Only one external host outside the mesh is identified: github.com.
> - There is one documented edge from the service ts-common to github.com.
> - This edge is declared in code (ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40) with high confidence but was not observed at runtime (greenfield mode, no runtime data).
> - No other external hosts or calls outside the mesh are documented or observed.
> 
> So, the only known call going outside the mesh is from ts-common to github.com, declared in code but not runtime-observed.

### 有哪些溝通是非同步、不等回應的？

- gold (async, hold-out sentence): [ts-delivery-service, ts-notification-service, rabbitmq]
- plan: router async 0.70 (next undeployed 0.42) → [async()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據分析報告，系統中存在以下非同步、不等回應的溝通：
> 
> 1. 使用 RabbitMQ 作為消息中介的非同步通信。
> 
> 2. ts-notification-service 是 RabbitMQ 消息的消費者，透過 AMQP 協議從隊列 notification_queue 接收消息。
> 
> 3. ts-delivery-service 也是 RabbitMQ 消息的消費者，透過 AMQP 協議從隊列 food_delivery 接收消息。
> 
> 4. PreserveService（具體服務名稱未知）會向 RabbitMQ 發送通知消息。
> 
> 5. 另一個未知服務會向 RabbitMQ 發送 food_delivery 隊列的消息。
> 
> 總結：系統中至少有兩個服務（ts-notification-service 和 ts-delivery-service）以非同步方式從 RabbitMQ 消費消息，且有未知的生產者服務向 RabbitMQ 發送消息，這些溝通均為非同步且不等回應。

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告內容，系統中有使用RabbitMQ作為訊息代理的非同步溝通方式，且這種溝通通常是不等回應的。具體如下：
> 
> - ts-delivery-service 與 RabbitMQ 的關係：ts-delivery-service 是 RabbitMQ 的消費者，透過 AMQP 協議接收訊息，處理 Delivery 物件。
> - ts-notification-service 與 RabbitMQ 的關係：ts-notification-service 也是 RabbitMQ 的消費者，透過 AMQP 協議接收訊息，處理 NotifyInfo 物件。
> 
> 這兩個服務透過 RabbitMQ 進行非同步訊息消費，且報告中指出這些非同步工作流程的具體事件類型、交換機、路由鍵等細節未完全明確，但確實存在非同步、不等回應的溝通。
> 
> 總結：系統中非同步、不等回應的溝通主要是透過 RabbitMQ 進行，涉及的服務有 ts-delivery-service 和 ts-notification-service。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，非同步且不等回應的溝通有以下幾條：
> 
> - ts-delivery-service 與 rabbitmq 之間的非同步通訊（ts-delivery-service 是消費者，使用 AMQP 協議）
> - ts-notification-service 與 rabbitmq 之間的非同步通訊（ts-notification-service 是消費者，使用 AMQP 協議）
> - rabbitmq 與 ts-notification-service 之間的非同步通訊
> - rabbitmq 與 ts-delivery-service 之間的非同步通訊
> 
> 這些非同步邊都是由文件中配置和文件說明支持，但在執行期未被觀察到（greenfield 模式下無執行期資料）。
> 
> 總結：
> - 非同步通訊均通過 RabbitMQ 消息代理實現
> - 角色包括 ts-delivery-service 和 ts-notification-service 作為消費者
> - 無執行期流量觀察，僅文件和設定中宣告
> 
> 以上即為本報告中確認的非同步、不等回應的溝通。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，非同步且不等回應的溝通有以下幾條：
> 
> - ts-delivery-service 與 rabbitmq 之間的非同步通訊（ts-delivery-service 是消費者，使用 AMQP 協議）
> - ts-notification-service 與 rabbitmq 之間的非同步通訊（ts-notification-service 是消費者，使用 AMQP 協議）
> - rabbitmq 與 ts-notification-service 之間的非同步通訊
> - rabbitmq 與 ts-delivery-service 之間的非同步通訊
> 
> 這些非同步邊都是由文件中配置和文件說明支持，但在執行期未被觀察到（greenfield 模式下無執行期資料）。
> 
> 總結：
> - 非同步通訊均通過 RabbitMQ 消息代理實現
> - 角色包括 ts-delivery-service 和 ts-notification-service 作為消費者
> - 無執行期流量觀察，僅文件和設定中宣告
> 
> 以上即為本報告中確認的非同步、不等回應的溝通。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，非同步且不等回應的溝通有以下幾條：
> 
> - ts-delivery-service 與 rabbitmq 之間的非同步通訊（ts-delivery-service 是消費者，使用 AMQP 協議）
> - ts-notification-service 與 rabbitmq 之間的非同步通訊（ts-notification-service 是消費者，使用 AMQP 協議）
> - rabbitmq 與 ts-notification-service 之間的非同步通訊
> - rabbitmq 與 ts-delivery-service 之間的非同步通訊
> 
> 這些非同步邊都是由文件中配置和文件說明支持，但在執行期未被觀察到（greenfield 模式下無執行期資料）。
> 
> 總結：
> - 非同步通訊均通過 RabbitMQ 消息代理實現
> - 角色包括 ts-delivery-service 和 ts-notification-service 作為消費者
> - 無執行期流量觀察，僅文件和設定中宣告
> 
> 以上即為本報告中確認的非同步、不等回應的溝通。

### which services emit or listen for events?

- gold (async, hold-out sentence): [ts-delivery-service, ts-notification-service, rabbitmq]
- plan: router after rewrite "any queues or events?" async 1.00 (next about-report 0.40) → [async()]
- plan before the refiner: the same queries

**report-only** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> Based on the dependency analysis report:
> 
> **Services that listen for events (consume messages) from RabbitMQ:**
> - ts-notification-service: Consumes messages from RabbitMQ queues, processing NotifyInfo objects.
> - ts-delivery-service: Consumes messages from RabbitMQ queues, processing Delivery objects.
> 
> **Services that emit events (produce messages) to RabbitMQ:**
> - The specific producers are not explicitly defined for some queues, but:
>   - PreserveService is documented to send notifications via RabbitMQ.
>   - There is an unknown producer for the notification_queue consumed by ts-notification-service.
>   - There is an unknown producer for the food_delivery queue consumed by ts-delivery-service.
>   - ts-food-service is implied to produce messages to the food_delivery queue (based on queue naming and documentation).
> 
> In summary:
> - ts-notification-service and ts-delivery-service are confirmed consumers.
> - PreserveService and ts-food-service are likely producers.
> - Some producers remain unspecified in the documentation.

**rag** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> The services involved in emitting or listening for events via RabbitMQ are:
> 
> - ts-notification-service: Listens for notifications via RabbitMQ queues (evidence: RabbitReceive class with @RabbitListener processing NotifyInfo objects). The specific producer service and exact event type are not explicitly defined.
> 
> - ts-delivery-service: Consumes messages from the "food_delivery" queue on RabbitMQ (evidence: RabbitListener class processing Delivery objects). The specific producer service for this queue is unknown.
> 
> - ts-food-service: Defines the "food_delivery" queue in its Queues.java, indicating it is likely the producer for that queue.
> 
> RabbitMQ is the broker used for these asynchronous workflows. Exact event types, exchanges, routing keys, and topics are not explicitly defined in documentation or configuration, so some details remain unknown.

**depweaver-before** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> From the report's asynchronous workflow analysis:
> 
> - Services that emit (produce) events to RabbitMQ:
>   - ts-delivery-service (emits events to RabbitMQ)
>   - ts-notification-service (emits events to RabbitMQ)
>   - ts-food-service (implied producer for queue food_delivery, but specific producer service not explicitly defined)
> 
> - Services that listen (consume) events from RabbitMQ:
>   - ts-delivery-service (consumes from RabbitMQ)
>   - ts-notification-service (consumes from RabbitMQ)
> 
> - RabbitMQ acts as the message broker between these services.
> 
> All these asynchronous edges are documented in configuration and docs but not observed at runtime (greenfield mode).
> 
> References: doc: ts-delivery-service/src/main/resources/application.yml, ts-notification-service/src/main/resources/application.yml, ts-food-service Queues.java, RabbitListener annotations in ts-delivery-service and ts-notification-service.

**depweaver** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> From the report's asynchronous workflow analysis:
> 
> - Services that emit (produce) events to RabbitMQ:
>   - ts-delivery-service (emits events to RabbitMQ)
>   - ts-notification-service (emits events to RabbitMQ)
>   - ts-food-service (implied producer for queue food_delivery, but specific producer service not explicitly defined)
> 
> - Services that listen (consume) events from RabbitMQ:
>   - ts-delivery-service (consumes from RabbitMQ)
>   - ts-notification-service (consumes from RabbitMQ)
> 
> - RabbitMQ acts as the message broker between these services.
> 
> All these asynchronous edges are documented in configuration and docs but not observed at runtime (greenfield mode).
> 
> References: doc: ts-delivery-service/src/main/resources/application.yml, ts-notification-service/src/main/resources/application.yml, ts-food-service Queues.java, RabbitListener annotations in ts-delivery-service and ts-notification-service.

**depweaver, reply only** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> From the report's asynchronous workflow analysis:
> 
> - Services that emit (produce) events to RabbitMQ:
>   - ts-delivery-service (emits events to RabbitMQ)
>   - ts-notification-service (emits events to RabbitMQ)
>   - ts-food-service (implied producer for queue food_delivery, but specific producer service not explicitly defined)
> 
> - Services that listen (consume) events from RabbitMQ:
>   - ts-delivery-service (consumes from RabbitMQ)
>   - ts-notification-service (consumes from RabbitMQ)
> 
> - RabbitMQ acts as the message broker between these services.
> 
> All these asynchronous edges are documented in configuration and docs but not observed at runtime (greenfield mode).
> 
> References: doc: ts-delivery-service/src/main/resources/application.yml, ts-notification-service/src/main/resources/application.yml, ts-food-service Queues.java, RabbitListener annotations in ts-delivery-service and ts-notification-service.


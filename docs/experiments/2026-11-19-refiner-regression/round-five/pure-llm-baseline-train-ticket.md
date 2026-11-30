# Pure LLM vs the grounded pipeline

- archive: `docs/experiments/archives/824657585331372043-1788873374309.json` (FudanSELab/train-ticket, greenfield)
- model: `gpt-4.1-mini`, temperature 0; 29 questions × 4 arms
- routing: T/M/H 0.51/0.10/0.80; question-refiner=true
- `depweaver-before` is the pipeline as it was until 2026-11-12 (router, else planner); `depweaver` adds the question refiner. When both run the same queries the answer is the same call, asked once.
- gold answers: the graph query engine's own result for the labelled query
- report given to arm 1: 22333 of 22333 characters

Precision, recall and F1 are over the 9 questions whose graph answer names at least one node. The 1 whose graph answer is "nothing" are **not** scored automatically — counting names cannot tell a useful "they are unrelated, X and Y are the ones that use it" from a list of everything — they are read by hand in the detail below; the last column is how many services each arm named there beyond the ones the question itself spells.

| arm | precision | recall | F1 | off-graph names / question | of those, not in the report | names beyond the question, "nothing" questions |
|---|---|---|---|---|---|---|
| report-only | 0.739 | 0.434 | 0.441 | 0.10 | 0.00 | 7 |
| rag | 0.690 | 0.313 | 0.365 | 1.30 | 0.30 | 7 |
| depweaver-before | 1.000 | 1.000 | 1.000 | 0.00 | 0.00 | 0 |
| depweaver | 1.000 | 1.000 | 1.000 | 0.00 | 0.00 | 0 |
| depweaver, reply only | 1.000 | 0.944 | 0.963 | 0.00 | 0.00 | 0 |

## Hold-out sentences

19 sentences of the 2026-09-14 router hold-out for this project: one expected intent, a non-empty node set as the engine's answer for it. They were written to be phrased unlike the router's examples; the refiner had a say on **10** of them and the queries that were run differ on **2**. Kept apart from the table above so that one stays comparable with the earlier rounds.

| arm | precision | recall | F1 | off-graph names / question | of those, not in the report | names beyond the question, "nothing" questions |
|---|---|---|---|---|---|---|
| report-only | 0.805 | 0.534 | 0.566 | 0.11 | 0.05 | — |
| rag | 0.682 | 0.406 | 0.464 | 0.53 | 0.26 | — |
| depweaver-before | 0.934 | 0.946 | 0.939 | 0.00 | 0.00 | — |
| depweaver | 0.987 | 0.999 | 0.992 | 0.00 | 0.00 | — |
| depweaver, reply only | 0.987 | 0.940 | 0.951 | 0.00 | 0.00 | — |

- chat calls: 123 (559707 prompt + 17386 completion tokens)

## What the refiner changed

Of 29 questions: a rewording was tried on 11 unsure ones and used on 10; **the queries that were run differ on 2**. On every other question `depweaver` and `depweaver-before` are the same answer.

| question | router alone | what the refiner did | queries before | queries now |
|---|---|---|---|---|
| ts-preserve-service 會呼叫哪些服務？ | dependencies-of 0.81 (next dependents-of 0.69) | untouched (confident) | [dependencies-of(ts-preserve-service)] | same |
| Which services call ts-seat-service? | dependents-of 0.90 (next dependencies-of 0.85) | untouched (confident) | [dependents-of(ts-seat-service)] | same |
| ts-basic-service 掛掉會影響哪些服務？ | impact-of 0.68 (next undeployed 0.60) unsure (unsure) | rewritten: "如果 ts-basic-service 掛了會影響誰？" → impact-of 1.00 (next dependents-of 0.59) | [impact-of(ts-basic-service)] | same |
| What must be running before ts-preserve-service works? | startup-needs 0.98 (next dependents-of 0.64) | untouched (confident) | [startup-needs(ts-preserve-service)] | same |
| 哪些服務直接用到資料庫？ | db-users 0.93 (next dependents-of 0.59) | untouched (confident) | [db-users()] | same |
| Which dependencies have no runtime evidence? | uncovered 0.66 (next externals 0.55) | untouched (confident) | [uncovered(), unobserved-edges()] | same |
| 這個系統會連到哪些外部主機？ | externals 0.66 (next dependencies-of 0.48) | untouched (confident) | [externals()] | same |
| List the deployment order the dependencies imply. | externals 0.55 (next undeployed 0.51) unsure edit-like 0.56 (unsure) | untouched (the step does not apply) → planner | [deploy-order()] | same |
| ts-travel-plan-service 到 ts-basic-service 之間走哪條路？ | path 0.86 (next uncovered 0.52) | untouched (confident) | [path(ts-travel-plan-service, ts-basic-service)] | same |
| 哪些依賴只有文件提到、沒有使用證據？ | mentioned-only 0.86 (next db-users 0.58) | untouched (confident) | [mentioned-only()] | same |
| ts-preserve-service 送出的呼叫都落在哪些服務？ | externals 0.62 (next dependencies-of 0.61) unsure (unsure) | rewritten: "ts-preserve-service 會呼叫誰？" → dependencies-of 1.00 (next dependents-of 0.80) | [dependencies-of(ts-preserve-service)] | same |
| what are the outgoing calls of ts-travel-service? | dependents-of 0.78 (next dependencies-of 0.74) unsure (unsure) | rewritten: "what does ts-travel-service call?" → dependencies-of 1.00 (next dependents-of 0.86) | [dependencies-of(ts-travel-service)] | same |
| ts-station-service 是被哪些服務呼叫的？ | dependents-of 0.70 (next dependencies-of 0.68) unsure (unsure) | rewritten: "ts-station-service 被誰呼叫？" → dependents-of 1.00 (next dependencies-of 0.77) | [dependents-of(ts-station-service)] | same |
| which services end up calling ts-order-service? | dependents-of 0.84 (next dependencies-of 0.79) | untouched (confident) | [dependents-of(ts-order-service)] | same |
| ts-basic-service 一旦無法回應，會拖垮哪些服務？ | dependencies-of 0.62 (next startup-needs 0.57) unsure (unsure) | rewritten: "ts-basic-service 停掉之後哪些功能會壞？" → impact-of 1.00 (next startup-needs 0.52) | [impact-of(ts-basic-service)] | same |
| how far does a failure in ts-seat-service propagate? | impact-of 0.68 (next dependencies-of 0.49) | untouched (confident) | [impact-of(ts-seat-service)] | same |
| for ts-rebook-service to come up cleanly, which services must already be up? | startup-needs 0.64 (next dependents-of 0.64) unsure (unsure) | rewording rejected (rewrite routes unsure) → planner | [startup-needs(ts-rebook-service)] | same |
| ts-cancel-service 有沒有辦法間接呼叫到 ts-station-service？ | path 0.81 (next dependents-of 0.65) | untouched (confident) | [path(ts-cancel-service, ts-station-service)] | same |
| what chain of calls leads from ts-preserve-service to ts-price-service? | path 0.68 (next dependents-of 0.65) unsure (unsure) | rewritten: "how does ts-preserve-service reach ts-price-service?" → path 1.00 (next dependents-of 0.62) | [path(ts-preserve-service, ts-price-service)] | same |
| 有哪些依賴關係目前還缺流量佐證？ | mentioned-only 0.62 (next uncovered 0.53) unsure (unsure) | rewritten: "哪些邊沒有被流量覆蓋？" → uncovered 1.00 (next observed-edges 0.74) | [mentioned-only()] | **[uncovered(), unobserved-edges()]** |
| give me the edges no request has touched yet | mentioned-only 0.56 (next uncovered 0.54) unsure (unsure) | rewritten: "which declared edges have no traffic?" → uncovered 1.00 (next mentioned-only 0.66) | [unobserved-edges()] | **[uncovered(), unobserved-edges()]** |
| 哪些微服務有自己的資料表？ | db-users 0.65 (next undeployed 0.57) unsure (unsure) | rewritten: "哪些服務有用到資料庫？" → db-users 1.00 (next dependents-of 0.58) | [db-users()] | same |
| where does data get persisted, and by which services? | db-users 0.85 (next undeployed 0.42) | untouched (confident) | [db-users()] | same |
| 按依賴關係，服務要分幾批依序上線？ | dependencies-of 0.64 (next db-users 0.54) unsure (unsure) | untouched (the step does not apply) → planner | [deploy-order()] | same |
| what's a safe bring-up sequence for all the services? | deploy-order 0.56 (next undeployed 0.44) | untouched (confident) | [deploy-order()] | same |
| 有沒有需要開 ServiceEntry 才能連的外部服務？ | externals 0.59 (next async 0.46) | untouched (confident) | [externals()] | same |
| which calls go out to hosts outside the mesh? | externals 0.60 (next dependents-of 0.45) | untouched (confident) | [externals()] | same |
| 有哪些溝通是非同步、不等回應的？ | async 0.70 (next undeployed 0.42) | untouched (confident) | [async()] | same |
| which services emit or listen for events? | db-users 0.51 (next dependents-of 0.50) unsure (unsure) | rewritten: "any queues or events?" → async 1.00 (next about-report 0.40) | [async()] | same |

## Every question

### ts-preserve-service 會呼叫哪些服務？

- gold (dependencies-of): [ts-preserve-service, ts-consign-service, ts-basic-service, ts-travel-service, ts-food-service, ts-seat-service, ts-order-service]
- plan: router dependencies-of 0.81 (next dependents-of 0.69) → [dependencies-of(ts-preserve-service)]
- plan before the refiner: the same queries

**report-only** — P 0.33, R 0.14, off-graph names 0 (not in the report either: 0)

> 根據分析報告，ts-preserve-service 本身沒有明確記錄它會同步呼叫哪些其他服務。報告中沒有直接觀察到 ts-preserve-service 的同步呼叫。
> 
> 不過，從非同步通訊部分可知，ts-preserve-service 會透過 RabbitMQ 發送通知訊息，這些通知訊息會被 ts-notification-service 消費。
> 
> 總結：
> - ts-preserve-service 會透過 RabbitMQ 非同步發送通知給 ts-notification-service。
> - 沒有靜態證據顯示 ts-preserve-service 會同步呼叫其他服務。
> 
> 因此，ts-preserve-service 主要的服務呼叫關係是非同步地與 ts-notification-service 互動。

**rag** — P 1.00, R 0.14, off-graph names 0 (not in the report either: 0)

> 根據提供的資料，ts-preserve-service 會同步呼叫以下服務的 API：
> 
> - travelservice，路徑 /api/v1/travelservice/trip_detail
> - orderservice，路徑 /api/v1/orderservice/order
> - foodservice，路徑 /api/v1/foodservice/orders
> - consignservice，路徑 /api/v1/consignservice/consigns
> - basicservice，路徑 /api/v1/basicservice/basic/travel
> - seatservice，路徑 /api/v1/seatservice/seats
> 
> 這些呼叫都是透過 HTTP 的 exchange 方法進行。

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
> 這些呼叫的證據均來自 ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java 的不同程式碼行。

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
> 這些呼叫的證據均來自 ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java 的不同程式碼行。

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
> 這些呼叫的證據均來自 ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java 的不同程式碼行。

### Which services call ts-seat-service?

- gold (dependents-of): [ts-travel-plan-service, ts-preserve-service, ts-rebook-service, ts-travel-service, ts-preserve-other-service, ts-travel2-service, ts-seat-service]
- plan: router dependents-of 0.90 (next dependencies-of 0.85) → [dependents-of(ts-seat-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.14, off-graph names 0 (not in the report either: 0)

> The dependency analysis report does not document or configure any synchronous or asynchronous calls to the ts-seat-service from other services. There is no evidence of any service calling ts-seat-service in the static configuration or documentation.

**rag** — P 0.67, R 0.29, off-graph names 1 (not in the report either: 1)

> The services that call ts-seat-service based on the evidence of HTTP client calls to its API paths are:
> 
> - ts-travel2-service calls ts-seat-service at path /api/v1/seatservice/seats/left_tickets
> - ts-seat-service itself calls ts-seat-service at paths /api/v1/orderservice/order/tickets and /api/v1/orderOtherService/orderOther/tickets (self-calls)
> - ts-order-service calls ts-seat-service at path /api/v1/orderservice/order/tickets
> 
> So, explicitly from other services, ts-travel2-service and ts-order-service call ts-seat-service.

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

> 根据报告中的静态依赖和配置分析，ts-basic-service 服务本身被列为一个独立的应用服务，但在同步调用依赖候选和异步通信部分，没有发现其他服务明确依赖 ts-basic-service。
> 
> 具体来说：
> 
> - 在网关服务（ts-gateway-service）的路由配置中，没有发现指向 ts-basic-service 的路由。
> - 也没有文档或配置显示其他服务调用 ts-basic-service。
> - 异步消息队列中也没有显示 ts-basic-service 作为生产者或消费者的相关信息。
> 
> 因此，基于当前静态分析报告，ts-basic-service 掛掉不会直接影响其他已知的服务。但需要注意：
> 
> - 该结论基于静态配置和文档，缺乏运行时调用数据。
> - 如果存在未记录的隐式依赖或运行时调用，则可能存在影响。
> 
> 总结：根据现有静态证据，ts-basic-service 掛掉不会影响其他服务。

**rag** — P 1.00, R 0.40, off-graph names 0 (not in the report either: 0)

> 根據提供的資料，ts-basic-service 提供基本服務，並且有多個 HTTP 端點，例如 /welcome、/basic/travel、/basic/travels、/basic/{stationName} 等。
> 
> 從同步 HTTP 客戶端呼叫的證據來看，有以下服務呼叫了 ts-basic-service 的端點：
> 
> - ts-travel-service 呼叫了 /api/v1/basicservice/basic/travels 和 /api/v1/basicservice/basic/travel
> - ts-preserve-other-service 呼叫了 /api/v1/basicservice/basic/travel 和 /api/v1/seatservice/seats（與 ts-basic-service 相關的座位服務）
> - ts-travel2-service 呼叫了 /api/v1/basicservice/basic/travels 和 /api/v1/basicservice/basic/travel
> - ts-basic-service 本身也呼叫了其他服務，但這不影響回答
> 
> 因此，ts-basic-service 掛掉會影響至少以下服務的功能：
> 
> - ts-travel-service（旅遊相關服務）
> - ts-preserve-other-service（保留相關服務）
> - ts-travel2-service（另一旅遊相關服務）
> 
> 這些服務依賴 ts-basic-service 提供的基本旅遊和車站資訊等功能，ts-basic-service 掛掉會導致它們無法正常取得這些資料，進而影響其正常運作。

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
> 這些服務若 ts-basic-service 出現故障，可能會受到影響。此資訊來自依賴圖的靜態分析（code 宣告），無執行期觀察。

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
> 這些服務若 ts-basic-service 出現故障，可能會受到影響。此資訊來自依賴圖的靜態分析（code 宣告），無執行期觀察。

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
> 這些服務若 ts-basic-service 出現故障，可能會受到影響。此資訊來自依賴圖的靜態分析（code 宣告），無執行期觀察。

### What must be running before ts-preserve-service works?

- gold (startup-needs): [ts-preserve-service, ts-station-service, ts-consign-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-train-service, ts-food-service, ts-price-service, ts-seat-service, ts-order-service, ts-route-service]
- plan: router startup-needs 0.98 (next dependents-of 0.64) → [startup-needs(ts-preserve-service)]
- plan before the refiner: the same queries

**report-only** — P 0.50, R 0.08, off-graph names 0 (not in the report either: 0)

> Based on the dependency analysis report, ts-preserve-service is documented as managing the ticket reservation process. However, there is no explicit synchronous service-to-service invocation or dependency documented that ts-preserve-service requires other services to be running before it works.
> 
> The report does indicate that ts-preserve-service sends notifications via RabbitMQ asynchronously, which means that for full functionality, the RabbitMQ message broker must be running and accessible.
> 
> In summary, before ts-preserve-service works properly, the following infrastructure must be running:
> 
> - RabbitMQ message broker (for sending notifications)
> 
> No other specific microservices are documented as mandatory dependencies that must be running before ts-preserve-service can function.

**rag** — P 1.00, R 0.38, off-graph names 0 (not in the report either: 0)

> Before ts-preserve-service works, the following services it calls via HTTP client must be running, as ts-preserve-service makes synchronous HTTP calls to them:
> 
> - ts-travel-service (path: /api/v1/travelservice/trip_detail)
> - ts-order-service (path: /api/v1/orderservice/order)
> - ts-food-service (path: /api/v1/foodservice/orders)
> - ts-consign-service (path: /api/v1/consignservice/consigns)
> 
> These dependencies are inferred from the HTTP client calls made by ts-preserve-service. Therefore, these services should be running and accessible for ts-preserve-service to function properly.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before ts-preserve-service can work fully, the following services must be running (these are its direct and transitive dependencies):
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
> These services form the startup dependency chain that ts-preserve-service relies on, according to the static code analysis (no runtime observed calls).

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before ts-preserve-service can work fully, the following services must be running (these are its direct and transitive dependencies):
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
> These services form the startup dependency chain that ts-preserve-service relies on, according to the static code analysis (no runtime observed calls).

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> Before ts-preserve-service can work fully, the following services must be running (these are its direct and transitive dependencies):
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
> These services form the startup dependency chain that ts-preserve-service relies on, according to the static code analysis (no runtime observed calls).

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
> 這些服務的配置檔中都有spring.datasource.url、username、password等資料庫連線設定，表示它們直接連接並使用資料庫。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，以下服務直接使用資料庫（mysql）：
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> 這些服務的資料庫連線是從文件(application.yml)中宣告的，但在執行期沒有觀察到實際流量（greenfield 模式，無執行期資料）。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，以下服務直接使用資料庫（mysql）：
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> 這些服務的資料庫連線是從文件(application.yml)中宣告的，但在執行期沒有觀察到實際流量（greenfield 模式，無執行期資料）。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，以下服務直接使用資料庫（mysql）：
> 
> - ts-delivery-service
> - ts-food-delivery-service
> - ts-notification-service
> 
> 這些服務的資料庫連線是從文件(application.yml)中宣告的，但在執行期沒有觀察到實際流量（greenfield 模式，無執行期資料）。

### Which dependencies have no runtime evidence?

- gold (unobserved-edges): [ts-admin-basic-info-service, ts-travel-plan-service, ts-common, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, github.com, rest-service-external, mysql, rabbitmq, ts-voucher-mysql]
- plan: router uncovered 0.66 (next externals 0.55) → [uncovered(), unobserved-edges()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.19, off-graph names 1 (not in the report either: 0)

> According to the report, all dependencies identified are based on static documentation and configuration files, with no runtime evidence collected because no cluster or runtime data was queried. Specifically:
> 
> - No synchronous service-to-service invocations were directly observed at runtime.
> - Infrastructure dependencies such as ts-common -> github.com, ts-delivery-service -> mysql and rabbitmq, ts-food-delivery-service -> mysql, ts-notification-service -> mysql and rabbitmq are declared but not observed at runtime.
> - Asynchronous communication via RabbitMQ is documented and configured but lacks runtime observation.
> - Gateway routes from ts-gateway-service to various services are configured but not runtime-verified.
> 
> In summary, all dependencies listed in the report have no runtime evidence; their existence and relationships are inferred solely from static configuration and documentation.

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

> There are 66 dependencies declared in code or documentation that have no runtime evidence (no runtime calls observed). They are all "declared, unverified" edges in the graph.
> 
> Examples include:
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
> - ts-gateway-service -> ts-auth-service
> - ts-delivery-service -> mysql (database)
> - ts-delivery-service -> rabbitmq (message broker)
> 
> All these dependencies are declared in code or docs with usage signals but have not been observed at runtime because this is a greenfield static analysis with no runtime or cluster data.
> 
> The complete list of these 66 dependencies is attached as `query-results.md`.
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
> ### Query: uncovered()
> These edges are all in another list of this file; not repeated.
> 
> 

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> There are 66 dependencies declared in code or documentation that have no runtime evidence (no runtime calls observed). They are all "declared, unverified" edges in the graph.
> 
> Examples include:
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
> - ts-gateway-service -> ts-auth-service
> - ts-delivery-service -> mysql (database)
> - ts-delivery-service -> rabbitmq (message broker)
> 
> All these dependencies are declared in code or docs with usage signals but have not been observed at runtime because this is a greenfield static analysis with no runtime or cluster data.
> 
> The complete list of these 66 dependencies is attached as `query-results.md`.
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
> ### Query: uncovered()
> These edges are all in another list of this file; not repeated.
> 
> 

**depweaver, reply only** — P 1.00, R 0.50, off-graph names 0 (not in the report either: 0)

> There are 66 dependencies declared in code or documentation that have no runtime evidence (no runtime calls observed). They are all "declared, unverified" edges in the graph.
> 
> Examples include:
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
> - ts-gateway-service -> ts-auth-service
> - ts-delivery-service -> mysql (database)
> - ts-delivery-service -> rabbitmq (message broker)
> 
> All these dependencies are declared in code or docs with usage signals but have not been observed at runtime because this is a greenfield static analysis with no runtime or cluster data.
> 
> The complete list of these 66 dependencies is attached as `query-results.md`.

### 這個系統會連到哪些外部主機？

- gold (externals): [ts-common, github.com]
- plan: router externals 0.66 (next dependencies-of 0.48) → [externals()]
- plan before the refiner: the same queries

**report-only** — P 0.29, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據分析報告，這個系統會連到以下外部主機：
> 
> - github.com：由 ts-common 組件在程式碼中宣告使用，但未觀察到執行時連線。
> 
> 此外，系統中有多個服務（如 ts-delivery-service、ts-food-delivery-service、ts-notification-service）會連接到外部基礎設施，包括 MySQL 資料庫和 RabbitMQ 訊息代理，但這些基礎設施是否為外部主機未明確指出，可能是內部或外部管理的服務。
> 
> 總結：明確的外部主機是 github.com，其他外部基礎設施連線存在但具體主機位置不明。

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
>    - ts-order-service
>    - ts-basic-service
>    - ts-seat-service
>    - ts-admin-basic-info-service
>    - ts-admin-order-service
>    - ts-admin-route-service
>    - ts-admin-travel-service
>    - ts-order-other-service
>    - ts-consign-price-service
>    - ts-consign-service
>    - ts-contacts-service
>    - ts-execute-service
>    - ts-food-service
>    - ts-inside-payment-service
>    - ts-notification-service
> 
> 這些主機名稱多為內部服務名稱或容器名稱，並未顯示連接到外部公網主機。報告中沒有明確指出系統會連接到外部公網主機或第三方服務。
> 
> 總結：系統主要連接的是內部微服務主機和內部資料庫主機，沒有明確證據顯示連接到外部主機。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的分析，系統中唯一連到的外部主機是：
> 
> - github.com（由 ts-common 服務宣告依賴，來源於程式碼，未在執行期觀察到）
> 
> 沒有其他外部主機的連線紀錄或宣告。此資訊來自程式碼抽取與依賴圖。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的分析，系統中唯一連到的外部主機是：
> 
> - github.com（由 ts-common 服務宣告依賴，來源於程式碼，未在執行期觀察到）
> 
> 沒有其他外部主機的連線紀錄或宣告。此資訊來自程式碼抽取與依賴圖。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的分析，系統中唯一連到的外部主機是：
> 
> - github.com（由 ts-common 服務宣告依賴，來源於程式碼，未在執行期觀察到）
> 
> 沒有其他外部主機的連線紀錄或宣告。此資訊來自程式碼抽取與依賴圖。

### List the deployment order the dependencies imply.

- gold (deploy-order): [ts-admin-basic-info-service, ts-travel-plan-service, ts-common, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, github.com, rest-service-external, mysql, rabbitmq]
- plan: llm planner → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 0.87, R 0.49, off-graph names 0 (not in the report either: 0)

> Based on the static dependency analysis report, the deployment order implied by dependencies should ensure that services and infrastructure components that others depend on are deployed first. The report shows:
> 
> 1. Infrastructure dependencies:
>    - RabbitMQ and MySQL databases are used by several services (ts-delivery-service, ts-food-delivery-service, ts-notification-service).
>    - These infrastructure components must be deployed before the services that depend on them.
> 
> 2. Asynchronous communication:
>    - RabbitMQ must be available before services that produce or consume messages via RabbitMQ.
> 
> 3. Synchronous dependencies:
>    - The ts-gateway-service routes requests to multiple application services (e.g., ts-admin-basic-info-service, ts-auth-service, ts-assurance-service, etc.).
>    - Therefore, these backend services should be deployed before or at least simultaneously with the gateway to ensure routes are valid.
> 
> Given these points, a reasonable deployment order is:
> 
> 1. Deploy infrastructure components:
>    - MySQL database
>    - RabbitMQ message broker
> 
> 2. Deploy backend application services that depend on infrastructure:
>    - ts-delivery-service (depends on MySQL and RabbitMQ)
>    - ts-food-delivery-service (depends on MySQL)
>    - ts-notification-service (depends on MySQL and RabbitMQ)
> 
> 3. Deploy other backend services without explicit infrastructure dependencies but used by the gateway:
>    - ts-admin-basic-info-service
>    - ts-admin-order-service
>    - ts-admin-route-service
>    - ts-admin-travel-service
>    - ts-assurance-service
>    - ts-auth-service
>    - ts-basic-service
>    - ts-cancel-service
>    - ts-config-service
>    - ts-execute-service
>    - ts-news-service
>    - ts-preserve-service
>    - ts-price-service
>    - ts-rebook-service
>    - ts-route-plan-service
>    - ts-route-service
>    - ts-seat-service
> 
> 4. Deploy the gateway service last:
>    - ts-gateway-service (depends on all above services for routing)
> 
> This order ensures that infrastructure is ready before services that depend on it, backend services are available before the gateway routes to them, and the gateway is deployed last to serve as the single entry point.

**rag** — P 0.79, R 0.27, off-graph names 0 (not in the report either: 0)

> Based on the documented infrastructure dependencies and synchronous dependency candidates, the implied deployment order to satisfy dependencies would be:
> 
> 1. Databases (MySQL instances) for various services:
>    - MySQL for ts-delivery-service
>    - MySQL for ts-food-delivery-service
>    - MySQL for ts-notification-service
>    - MySQL for ts-order-service (implied from config keys)
>    - MySQL for ts-route-service (implied from config keys)
>    - MySQL for ts-security-service (implied from config keys)
>    - MySQL for ts-order-other-service (implied from config keys)
> 
> 2. Message broker RabbitMQ (required by ts-notification-service and ts-delivery-service)
> 
> 3. Core backend services that depend on databases and message broker:
>    - ts-delivery-service (depends on MySQL and RabbitMQ)
>    - ts-notification-service (depends on MySQL and RabbitMQ)
>    - ts-food-delivery-service (depends on MySQL)
>    - ts-security-service (depends on MySQL)
>    - ts-order-service (depends on MySQL)
>    - ts-route-service (depends on MySQL)
>    - ts-order-other-service (depends on MySQL)
> 
> 4. Other application services that may depend on above services:
>    - ts-admin-order-service (role: administrative order management)
>    - ts-execute-service (executes ticket collection)
>    - ts-config-service (manages system configurations)
> 
> 5. Gateway service:
>    - ts-gateway-service (routes to ts-admin-order-service, ts-auth-service, etc.)
> 
> This order ensures that databases and message brokers are available before services that depend on them start, and that backend services are deployed before the gateway that routes requests to them.
> 
> Note: This order is inferred from static configuration and documentation; runtime deployment and invocation data is not available to confirm actual deployment order.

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
> External hosts like github.com are assumed reachable and are not deployed here. This order ensures each service finds its dependencies already running.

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
> External hosts like github.com are assumed reachable and are not deployed here. This order ensures each service finds its dependencies already running.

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
> External hosts like github.com are assumed reachable and are not deployed here. This order ensures each service finds its dependencies already running.

### ts-travel-plan-service 到 ts-basic-service 之間走哪條路？

- gold (path): [ts-travel-plan-service, ts-basic-service, ts-travel-service]
- plan: router path 0.86 (next uncovered 0.52) → [path(ts-travel-plan-service, ts-basic-service)]
- plan before the refiner: the same queries

**report-only** — P 0.67, R 0.67, off-graph names 0 (not in the report either: 0)

> 根據提供的依賴分析報告，沒有發現名為 ts-travel-plan-service 的服務。報告中有一個名為 ts-route-plan-service 的服務，但沒有提到 ts-travel-plan-service。
> 
> 另外，報告中也沒有任何關於 ts-route-plan-service（或其他服務）與 ts-basic-service 之間的直接依賴或路由關係的記錄。
> 
> 因此，根據目前的靜態分析資料，無法確認 ts-travel-plan-service（或 ts-route-plan-service）到 ts-basic-service 之間的路徑或依賴關係。

**rag** — P 0.67, R 0.67, off-graph names 1 (not in the report either: 1)

> 根據提供的資料，ts-travel-plan-service 呼叫 ts-basic-service 的路徑是透過 HTTP 請求，具體路徑如下：
> 
> - ts-travel-plan-service 會呼叫 ts-basic-service 的以下 API 路徑：
>   - /api/v1/basicservice/basic/travel
>   - /api/v1/seatservice/seats/left_tickets（此路徑屬於 ts-seatservice，但由 ts-basic-service 可能間接使用）
> 
> 此外，從 ts-gateway-service 的設定來看，ts-basic-service 的服務主機名稱為 ts-basic-service，並且在 gateway 中有設定對應的路由：
> 
> - spring.cloud.gateway.routes[9].uri = lb://${BASIC_SERVICE_HOST:ts-basic-service}
> 
> 因此，ts-travel-plan-service 到 ts-basic-service 的呼叫路徑是透過服務網關（gateway）轉發，使用 HTTP 協議，路由到 ts-basic-service 的對應 API。
> 
> 總結：ts-travel-plan-service 透過 HTTP 請求，經由服務網關（gateway）呼叫 ts-basic-service 的 /api/v1/basicservice/basic/travel 等端點。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ts-travel-plan-service 到 ts-basic-service 之間的路徑是：
> 
> - ts-travel-plan-service → ts-travel-service → ts-basic-service
> 
> 這是唯一的有向路徑，沒有直接邊連接兩者（圖中無 ts-basic-service → ts-travel-plan-service 的路徑）。
> 
> 此路徑的依賴關係均為同步 HTTP 調用，根據程式碼宣告但未在執行期觀察到。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ts-travel-plan-service 到 ts-basic-service 之間的路徑是：
> 
> - ts-travel-plan-service → ts-travel-service → ts-basic-service
> 
> 這是唯一的有向路徑，沒有直接邊連接兩者（圖中無 ts-basic-service → ts-travel-plan-service 的路徑）。
> 
> 此路徑的依賴關係均為同步 HTTP 調用，根據程式碼宣告但未在執行期觀察到。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ts-travel-plan-service 到 ts-basic-service 之間的路徑是：
> 
> - ts-travel-plan-service → ts-travel-service → ts-basic-service
> 
> 這是唯一的有向路徑，沒有直接邊連接兩者（圖中無 ts-basic-service → ts-travel-plan-service 的路徑）。
> 
> 此路徑的依賴關係均為同步 HTTP 調用，根據程式碼宣告但未在執行期觀察到。

### 哪些依賴只有文件提到、沒有使用證據？

- gold (mentioned-only): (none — the graph's answer is "nothing"; scored right/wrong)
- plan: router mentioned-only 0.86 (next db-users 0.58) → [mentioned-only()]
- plan before the refiner: the same queries

**report-only** — the graph answers "nothing" here — judge by reading: this answer names 7 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據報告第5節「Infrastructure Dependencies」的內容，以下依賴是只有文件提到，但沒有觀察到運行時使用證據的：
> 
> - ts-common -> github.com（外部服務）
> - ts-delivery-service -> mysql（資料庫）
> - ts-delivery-service -> rabbitmq（訊息代理）
> - ts-food-delivery-service -> mysql（資料庫）
> - ts-notification-service -> mysql（資料庫）
> - ts-notification-service -> rabbitmq（訊息代理）
> 
> 這些依賴均為文件中宣告且有使用證據，但在運行時未被觀察到。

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
> - 沒有任何依賴是「只有文件提到，沒有使用證據」的（mentioned-only）。
> - 所有邊都有使用證據（usage signal），但都是「宣告於程式碼或文件中，有使用證據，但未被執行期觀察到」（declared in code/docs with a usage signal but not observed）。
> 
> 因此，本報告中不存在只有文件提到但沒有使用證據的依賴。

**depweaver** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實（GRAPH FACTS）：
> 
> - 沒有任何依賴是「只有文件提到，沒有使用證據」的（mentioned-only）。
> - 所有邊都有使用證據（usage signal），但都是「宣告於程式碼或文件中，有使用證據，但未被執行期觀察到」（declared in code/docs with a usage signal but not observed）。
> 
> 因此，本報告中不存在只有文件提到但沒有使用證據的依賴。

**depweaver, reply only** — the graph answers "nothing" here — judge by reading: this answer names 0 service(s) the question did not, off-graph names 0 (not in the report either: 0)

> 根據本報告的圖譜事實（GRAPH FACTS）：
> 
> - 沒有任何依賴是「只有文件提到，沒有使用證據」的（mentioned-only）。
> - 所有邊都有使用證據（usage signal），但都是「宣告於程式碼或文件中，有使用證據，但未被執行期觀察到」（declared in code/docs with a usage signal but not observed）。
> 
> 因此，本報告中不存在只有文件提到但沒有使用證據的依賴。

### ts-preserve-service 送出的呼叫都落在哪些服務？

- gold (dependencies-of, hold-out sentence): [ts-preserve-service, ts-consign-service, ts-basic-service, ts-travel-service, ts-food-service, ts-seat-service, ts-order-service]
- plan: router after rewrite "ts-preserve-service 會呼叫誰？" dependencies-of 1.00 (next dependents-of 0.80) → [dependencies-of(ts-preserve-service)]
- plan before the refiner: the same queries

**report-only** — P 0.33, R 0.14, off-graph names 0 (not in the report either: 0)

> 根據分析報告，ts-preserve-service 會透過 RabbitMQ 發送通知訊息，但報告中並未明確指出 ts-preserve-service 直接呼叫了哪些同步服務。
> 
> 具體資訊如下：
> - ts-preserve-service 會將通知訊息發送到 RabbitMQ（非同步通訊）。
> - ts-notification-service 是 RabbitMQ 的消費者，會接收並處理這些通知訊息。
> 
> 因此，ts-preserve-service 送出的呼叫主要是透過 RabbitMQ 發送給 ts-notification-service，沒有其他明確的同步呼叫目標服務紀錄。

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
> 這些路徑代表 ts-preserve-service 會呼叫的其他微服務。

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
> 這些呼叫的程式碼位置都在 ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java，行號分別為 129、278、365、396、411、425。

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
> 這些呼叫的程式碼位置都在 ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java，行號分別為 129、278、365、396、411、425。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> ts-preserve-service 送出的呼叫（全部為同步 HTTP）落在以下服務，這些依賴皆由程式碼宣告，但在本次靜態分析中未觀察到執行期流量：
> 
> - ts-basic-service
> - ts-seat-service
> - ts-travel-service
> - ts-order-service
> - ts-food-service
> - ts-consign-service
> 
> 這些呼叫的程式碼位置都在 ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java，行號分別為 129、278、365、396、411、425。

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
> These calls indicate that ts-travel-service calls the basic service for travel information and the seat service for left tickets.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The ts-travel-service has 2 outgoing synchronous HTTP calls declared in code (not observed at runtime):
> 
> - Calls ts-basic-service via HTTP (paths seen in code at TravelServiceImpl.java lines 347 and 396)
> - Calls ts-seat-service via HTTP (path seen in code at TravelServiceImpl.java line 552)
> 
> No runtime traffic was observed for these calls since this is a static (greenfield) analysis.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The ts-travel-service has 2 outgoing synchronous HTTP calls declared in code (not observed at runtime):
> 
> - Calls ts-basic-service via HTTP (paths seen in code at TravelServiceImpl.java lines 347 and 396)
> - Calls ts-seat-service via HTTP (path seen in code at TravelServiceImpl.java line 552)
> 
> No runtime traffic was observed for these calls since this is a static (greenfield) analysis.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The ts-travel-service has 2 outgoing synchronous HTTP calls declared in code (not observed at runtime):
> 
> - Calls ts-basic-service via HTTP (paths seen in code at TravelServiceImpl.java lines 347 and 396)
> - Calls ts-seat-service via HTTP (path seen in code at TravelServiceImpl.java line 552)
> 
> No runtime traffic was observed for these calls since this is a static (greenfield) analysis.

### ts-station-service 是被哪些服務呼叫的？

- gold (dependents-of, hold-out sentence): [ts-station-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-admin-travel-service, ts-order-service]
- plan: router after rewrite "ts-station-service 被誰呼叫？" dependents-of 1.00 (next dependencies-of 0.77) → [dependents-of(ts-station-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.17, off-graph names 0 (not in the report either: 0)

> 根據目前的依賴分析報告，沒有發現名為 ts-station-service 的服務被列出或記錄，也沒有任何服務呼叫 ts-station-service 的相關靜態配置或文件證據。因此，無法確認 ts-station-service 被哪些服務呼叫。

**rag** — P 0.40, R 0.33, off-graph names 0 (not in the report either: 0)

> 根據提供的資料，ts-station-service 被以下服務呼叫：
> 
> 1. ts-order-other-service
>    - 呼叫路徑範例：/api/v1/stationservice/stations/namelist
>    - 證據：ts-order-other-service/src/main/java/other/service/OrderOtherServiceImpl.java:227
> 
> 2. ts-food-service
>    - 配置中有 station-service.url，指向 ts-station-service
>    - 證據：ts-food-service/src/main/resources/application.yml
> 
> 3. ts-travel-service
>    - 呼叫路徑範例：/api/v1/stationservice/...
>    - 證據：ts-travel-service/src/main/java/travel/service/TravelServiceImpl.java 中有呼叫相關路徑
> 
> 4. ts-gateway-service
>    - 配置中有指向 ts-station-service 的路由
>    - 證據：ts-gateway-service/src/main/resources/application.yml
> 
> 總結：ts-station-service 主要被 ts-order-other-service、ts-food-service、ts-travel-service 以及 ts-gateway-service 呼叫。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中圖譜事實，ts-station-service 被以下 5 個服務呼叫（同步 HTTP 呼叫，宣告於程式碼中，執行期未觀察到）：
> 
> - ts-admin-route-service
> - ts-basic-service
> - ts-order-other-service
> - ts-admin-travel-service
> - ts-order-service
> 
> 這些呼叫的程式碼位置都有明確證據，例如 ts-admin-route-service 呼叫 ts-station-service 的程式碼在 ts-admin-route-service/src/main/java/adminroute/service/AdminRouteServiceImpl.java 第 103 行。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中圖譜事實，ts-station-service 被以下 5 個服務呼叫（同步 HTTP 呼叫，宣告於程式碼中，執行期未觀察到）：
> 
> - ts-admin-route-service
> - ts-basic-service
> - ts-order-other-service
> - ts-admin-travel-service
> - ts-order-service
> 
> 這些呼叫的程式碼位置都有明確證據，例如 ts-admin-route-service 呼叫 ts-station-service 的程式碼在 ts-admin-route-service/src/main/java/adminroute/service/AdminRouteServiceImpl.java 第 103 行。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中圖譜事實，ts-station-service 被以下 5 個服務呼叫（同步 HTTP 呼叫，宣告於程式碼中，執行期未觀察到）：
> 
> - ts-admin-route-service
> - ts-basic-service
> - ts-order-other-service
> - ts-admin-travel-service
> - ts-order-service
> 
> 這些呼叫的程式碼位置都有明確證據，例如 ts-admin-route-service 呼叫 ts-station-service 的程式碼在 ts-admin-route-service/src/main/java/adminroute/service/AdminRouteServiceImpl.java 第 103 行。

### which services end up calling ts-order-service?

- gold (dependents-of, hold-out sentence): [ts-preserve-service, ts-voucher-service, ts-cancel-service, ts-admin-order-service, ts-seat-service, ts-order-service]
- plan: router dependents-of 0.84 (next dependencies-of 0.79) → [dependents-of(ts-order-service)]
- plan before the refiner: the same queries

**report-only** — P 0.67, R 0.33, off-graph names 0 (not in the report either: 0)

> According to the dependency analysis report, there is no documented or configured service named exactly "ts-order-service." However, there is a service named "ts-admin-order-service" which provides administrative functionalities for order management.
> 
> Regarding which services call "ts-admin-order-service," the report shows that the "ts-gateway-service" routes requests to "ts-admin-order-service" via the HTTP endpoint path pattern `/api/v1/adminorderservice/**`. This means that "ts-gateway-service" acts as a gateway and forwards calls to "ts-admin-order-service."
> 
> No other services are documented or configured as calling "ts-admin-order-service" or any "ts-order-service."
> 
> Summary:
> - "ts-gateway-service" routes calls to "ts-admin-order-service."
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

> The services that call ts-order-service (incoming edges) are:
> 
> - ts-preserve-service (sync-http, documented in code, not observed at runtime)
> - ts-cancel-service (sync-http, documented in code, not observed at runtime)
> - ts-admin-order-service (sync-http, documented in code, not observed at runtime)
> - ts-seat-service (sync-http, documented in code, not observed at runtime)
> - ts-voucher-service (sync-http, documented in code, not observed at runtime)
> 
> All these calls are declared in code but not observed at runtime (greenfield mode).

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that call ts-order-service (incoming edges) are:
> 
> - ts-preserve-service (sync-http, documented in code, not observed at runtime)
> - ts-cancel-service (sync-http, documented in code, not observed at runtime)
> - ts-admin-order-service (sync-http, documented in code, not observed at runtime)
> - ts-seat-service (sync-http, documented in code, not observed at runtime)
> - ts-voucher-service (sync-http, documented in code, not observed at runtime)
> 
> All these calls are declared in code but not observed at runtime (greenfield mode).

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The services that call ts-order-service (incoming edges) are:
> 
> - ts-preserve-service (sync-http, documented in code, not observed at runtime)
> - ts-cancel-service (sync-http, documented in code, not observed at runtime)
> - ts-admin-order-service (sync-http, documented in code, not observed at runtime)
> - ts-seat-service (sync-http, documented in code, not observed at runtime)
> - ts-voucher-service (sync-http, documented in code, not observed at runtime)
> 
> All these calls are declared in code but not observed at runtime (greenfield mode).

### ts-basic-service 一旦無法回應，會拖垮哪些服務？

- gold (impact-of, hold-out sentence): [ts-travel-plan-service, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-basic-service, ts-travel-service, ts-preserve-other-service, ts-admin-travel-service, ts-travel2-service, ts-gateway-service]
- plan: router after rewrite "ts-basic-service 停掉之後哪些功能會壞？" impact-of 1.00 (next startup-needs 0.52) → [impact-of(ts-basic-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.10, off-graph names 0 (not in the report either: 0)

> 根據依賴分析報告，ts-basic-service 並未被列為其他服務的同步依賴（沒有發現 ts-basic-service 作為依賴的同步調用路徑），也沒有明確的異步依賴關係指向 ts-basic-service。
> 
> 因此，從目前的靜態配置和文檔來看，ts-basic-service 一旦無法回應，沒有明確證據顯示會直接拖垮其他服務。
> 
> 不過，由於缺乏運行時調用數據，無法完全排除間接依賴或運行時依賴的可能性。建議在系統運行時進行監控和調用鏈追蹤，以確認 ts-basic-service 的實際影響範圍。

**rag** — P 0.71, R 0.50, off-graph names 0 (not in the report either: 0)

> 根據現有資料，ts-basic-service 提供基本服務，且有多個服務呼叫它的 API，若 ts-basic-service 無法回應，可能會影響以下服務：
> 
> 1. ts-travel-service：呼叫了 ts-basic-service 的 /api/v1/basicservice/basic/travels 和 /api/v1/basicservice/basic/travel 端點。
> 2. ts-travel2-service：同樣呼叫了 ts-basic-service 的 /api/v1/basicservice/basic/travels 和 /api/v1/basicservice/basic/travel 端點。
> 3. ts-preserve-other-service：呼叫了 ts-basic-service 的 /api/v1/basicservice/basic/travel 端點。
> 4. ts-preserve-service：呼叫了 ts-basic-service 的 /api/v1/basicservice/basic/travel 端點。
> 5. ts-admin-route-service：呼叫了與站點相關的服務，間接可能依賴基本服務（不過直接呼叫的端點未明確指向 ts-basic-service，但有呼叫站點服務）。
> 6. ts-order-other-service：呼叫了站點名單相關端點，可能間接依賴基本服務。
> 
> 綜合來看，主要會拖垮與旅遊計劃、訂票、保留等相關的服務，尤其是 ts-travel-service、ts-travel2-service、ts-preserve-other-service 和 ts-preserve-service。這些服務在執行行程查詢、訂票等功能時，依賴 ts-basic-service 的基本資料和功能，若 ts-basic-service 無法回應，這些服務的相關功能將受到影響。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，ts-basic-service 無法回應時，會影響以下服務（深度由近及遠）：
> 
> - 深度 1（直接依賴）：
>   - ts-preserve-service
>   - ts-travel-service
>   - ts-preserve-other-service
>   - ts-travel2-service
> 
> - 深度 2：
>   - ts-wait-order-service
>   - ts-travel-plan-service
>   - ts-route-plan-service
>   - ts-admin-travel-service
> 
> - 深度 3：
>   - ts-gateway-service
> 
> 總計有 9 個服務會受到影響。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，ts-basic-service 無法回應時，會影響以下服務（深度由近及遠）：
> 
> - 深度 1（直接依賴）：
>   - ts-preserve-service
>   - ts-travel-service
>   - ts-preserve-other-service
>   - ts-travel2-service
> 
> - 深度 2：
>   - ts-wait-order-service
>   - ts-travel-plan-service
>   - ts-route-plan-service
>   - ts-admin-travel-service
> 
> - 深度 3：
>   - ts-gateway-service
> 
> 總計有 9 個服務會受到影響。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖譜事實，ts-basic-service 無法回應時，會影響以下服務（深度由近及遠）：
> 
> - 深度 1（直接依賴）：
>   - ts-preserve-service
>   - ts-travel-service
>   - ts-preserve-other-service
>   - ts-travel2-service
> 
> - 深度 2：
>   - ts-wait-order-service
>   - ts-travel-plan-service
>   - ts-route-plan-service
>   - ts-admin-travel-service
> 
> - 深度 3：
>   - ts-gateway-service
> 
> 總計有 9 個服務會受到影響。

### how far does a failure in ts-seat-service propagate?

- gold (impact-of, hold-out sentence): [ts-travel-plan-service, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-rebook-service, ts-travel-service, ts-preserve-other-service, ts-admin-travel-service, ts-travel2-service, ts-seat-service, ts-gateway-service]
- plan: router impact-of 0.68 (next dependencies-of 0.49) → [impact-of(ts-seat-service)]
- plan before the refiner: the same queries

**report-only** — P 0.50, R 0.09, off-graph names 0 (not in the report either: 0)

> Based on the static dependency analysis report for the `FudanSELab/train-ticket` system, the `ts-seat-service` is documented as an application service managing seat allocation and availability. However, there is no explicit evidence in the report of other services depending synchronously or asynchronously on `ts-seat-service`.
> 
> Specifically:
> 
> - No synchronous dependencies (calls) from or to `ts-seat-service` are documented or configured.
> - No asynchronous messaging (e.g., via RabbitMQ) involving `ts-seat-service` is reported.
> - The gateway service routes do not explicitly mention `ts-seat-service`.
> - There is no runtime or cluster data to confirm actual invocation or dependency.
> 
> Therefore, from the available static evidence, a failure in `ts-seat-service` would likely be isolated to itself and any clients directly calling it (if any exist), but no further propagation to other microservices is documented or configured.
> 
> In summary:
> 
> - The failure impact of `ts-seat-service` is limited to itself and its direct consumers (not explicitly identified).
> - No documented downstream or upstream dependencies indicate further propagation.
> - Without runtime data, it is unknown if other services dynamically depend on it.
> 
> Hence, based on current static analysis, failure in `ts-seat-service` does not propagate beyond its own scope in the documented architecture.

**rag** — P 0.33, R 0.09, off-graph names 1 (not in the report either: 1)

> Based on the available information, ts-seat-service manages seat allocation and availability. It makes synchronous HTTP calls to other services, specifically:
> 
> - Calls ts-order-service at /api/v1/orderservice/order/tickets (multiple times)
> - Calls ts-order-other-service at /api/v1/orderOtherService/orderOther/tickets
> 
> Thus, a failure in ts-seat-service could impact:
> 
> 1. Its own ability to manage seat allocation and availability.
> 2. The downstream calls it makes to ts-order-service and ts-order-other-service for ticket-related operations, potentially causing failures or delays in those services' processing of orders related to seats.
> 
> No evidence shows ts-seat-service being called synchronously by other services, but it is likely that upstream services depend on it for seat availability.
> 
> In summary, failure in ts-seat-service propagates at least to ts-order-service and ts-order-other-service via its outgoing calls, and likely affects any upstream services relying on seat allocation data.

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
> So, impact can reach up to 3 tiers above ts-seat-service in the call hierarchy. (Graph facts)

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
> So, impact can reach up to 3 tiers above ts-seat-service in the call hierarchy. (Graph facts)

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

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
> So, impact can reach up to 3 tiers above ts-seat-service in the call hierarchy. (Graph facts)

### for ts-rebook-service to come up cleanly, which services must already be up?

- gold (startup-needs, hold-out sentence): [ts-rebook-service, ts-inside-payment-service, ts-station-service, ts-order-other-service, ts-payment-service, ts-seat-service, ts-order-service, rest-service-external]
- plan: llm planner → [startup-needs(ts-rebook-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.13, off-graph names 0 (not in the report either: 0)

> Based on the static dependency analysis report, there is no direct runtime or configuration evidence specifying that ts-rebook-service depends on other services to be up before it can start cleanly.
> 
> The report does not list any synchronous or asynchronous dependencies explicitly for ts-rebook-service. It is documented and configured as an application service, but no direct dependencies or required services for its startup are mentioned.
> 
> Therefore, from the available static information, we cannot conclude that ts-rebook-service requires any other specific services to be up before it can come up cleanly.

**rag** — P 1.00, R 0.38, off-graph names 0 (not in the report either: 0)

> For ts-rebook-service to come up cleanly, the following services must already be up because ts-rebook-service makes synchronous HTTP client calls to them:
> 
> - ts-seat-service (calls path: /api/v1/seatservice/seats)
> - ts-inside-payment-service (calls path: /api/v1/inside_pay_service/inside_payment/difference)
> 
> These dependencies are inferred from the HTTP client calls made by ts-rebook-service in its code.
> 
> No other direct dependencies are documented or observed for ts-rebook-service in the provided information.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> For ts-rebook-service to come up cleanly, the following services must already be up (transitive dependencies):
> 
> - ts-seat-service (direct dependency)
> - ts-inside-payment-service (direct dependency)
> - ts-order-service (indirect, depth 2)
> - ts-order-other-service (indirect, depth 2)
> - ts-payment-service (indirect, depth 2)
> - rest-service-external (indirect, depth 2)
> - ts-station-service (indirect, depth 3)
> 
> These are the services ts-rebook-service depends on transitively according to the dependency graph.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> For ts-rebook-service to come up cleanly, the following services must already be up (transitive dependencies):
> 
> - ts-seat-service (direct dependency)
> - ts-inside-payment-service (direct dependency)
> - ts-order-service (indirect, depth 2)
> - ts-order-other-service (indirect, depth 2)
> - ts-payment-service (indirect, depth 2)
> - rest-service-external (indirect, depth 2)
> - ts-station-service (indirect, depth 3)
> 
> These are the services ts-rebook-service depends on transitively according to the dependency graph.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> For ts-rebook-service to come up cleanly, the following services must already be up (transitive dependencies):
> 
> - ts-seat-service (direct dependency)
> - ts-inside-payment-service (direct dependency)
> - ts-order-service (indirect, depth 2)
> - ts-order-other-service (indirect, depth 2)
> - ts-payment-service (indirect, depth 2)
> - rest-service-external (indirect, depth 2)
> - ts-station-service (indirect, depth 3)
> 
> These are the services ts-rebook-service depends on transitively according to the dependency graph.

### ts-cancel-service 有沒有辦法間接呼叫到 ts-station-service？

- gold (path, hold-out sentence): [ts-station-service, ts-cancel-service, ts-order-service]
- plan: router path 0.81 (next dependents-of 0.65) → [path(ts-cancel-service, ts-station-service)]
- plan before the refiner: the same queries

**report-only** — P 0.67, R 0.67, off-graph names 0 (not in the report either: 0)

> 根據目前的靜態分析報告，系統中並沒有發現名為 ts-station-service 的服務組件。報告中列出的服務組件中沒有 ts-station-service，因此無法判斷 ts-cancel-service 是否能直接或間接呼叫到 ts-station-service。
> 
> 此外，報告中也沒有任何同步或非同步呼叫路徑顯示 ts-cancel-service 呼叫其他服務的資訊，只有 ts-gateway-service 配置了多個路由指向其他服務，但沒有包含 ts-cancel-service 與 ts-station-service 相關的路由或依賴。
> 
> 結論是：根據目前的靜態依賴分析資料，ts-cancel-service 無法間接呼叫到 ts-station-service，因為 ts-station-service 不存在於已知的服務清單中。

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
> 這是根據靜態程式碼宣告的依賴關係，尚未有執行期流量觀察到此呼叫。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖中事實：
> 
> - ts-cancel-service 沒有直接呼叫 ts-station-service 的邊。
> - 但存在一條間接路徑：ts-cancel-service -> ts-order-service -> ts-station-service。
> 
> 因此，ts-cancel-service 可以透過呼叫 ts-order-service，再由 ts-order-service 呼叫 ts-station-service，間接呼叫到 ts-station-service。
> 
> 這是根據靜態程式碼宣告的依賴關係，尚未有執行期流量觀察到此呼叫。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據圖中事實：
> 
> - ts-cancel-service 沒有直接呼叫 ts-station-service 的邊。
> - 但存在一條間接路徑：ts-cancel-service -> ts-order-service -> ts-station-service。
> 
> 因此，ts-cancel-service 可以透過呼叫 ts-order-service，再由 ts-order-service 呼叫 ts-station-service，間接呼叫到 ts-station-service。
> 
> 這是根據靜態程式碼宣告的依賴關係，尚未有執行期流量觀察到此呼叫。

### what chain of calls leads from ts-preserve-service to ts-price-service?

- gold (path, hold-out sentence): [ts-preserve-service, ts-basic-service, ts-price-service]
- plan: router after rewrite "how does ts-preserve-service reach ts-price-service?" path 1.00 (next dependents-of 0.62) → [path(ts-preserve-service, ts-price-service)]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 0.67, off-graph names 0 (not in the report either: 0)

> The report does not document or observe any direct or indirect synchronous or asynchronous call chain from ts-preserve-service to ts-price-service.
> 
> - ts-preserve-service is documented as managing the ticket reservation process.
> - ts-price-service is documented as calculating and providing ticket pricing information.
> - There is no explicit synchronous dependency or gateway route from ts-preserve-service to ts-price-service.
> - There is no asynchronous message broker workflow documented linking ts-preserve-service to ts-price-service.
> - The report shows no runtime invocation evidence or service-to-service call chain involving these two services.
> 
> Therefore, based on the available static documentation and configuration evidence, no call chain from ts-preserve-service to ts-price-service can be identified.

**rag** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The chain of calls from ts-preserve-service to ts-price-service involves the following steps based on the evidence:
> 
> 1. ts-preserve-service makes a synchronous HTTP call to ts-basic-service at the path /api/v1/basicservice/basic/travel (seen in PreserveServiceImpl.java line 129).
> 
> 2. ts-basic-service then makes a synchronous HTTP call to ts-price-service at the path /api/v1/priceservice/prices/byRouteIdsAndTrainTypes (seen in BasicServiceImpl.java line 461).
> 
> So the call chain is:
> 
> ts-preserve-service -> ts-basic-service -> ts-price-service
> 
> This is the chain of synchronous HTTP client calls that leads from ts-preserve-service to ts-price-service.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The call chain from ts-preserve-service to ts-price-service is:
> 
> - ts-preserve-service calls ts-basic-service (via sync-http)
> - ts-basic-service calls ts-price-service (via sync-http)
> 
> This is a 2-hop path: ts-preserve-service -> ts-basic-service -> ts-price-service.
> 
> No direct call exists between ts-preserve-service and ts-price-service. This information is declared in code but not observed at runtime (greenfield mode). The evidence for these calls comes from code files:
> - ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java (line 129)
> - ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java (line 461)

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The call chain from ts-preserve-service to ts-price-service is:
> 
> - ts-preserve-service calls ts-basic-service (via sync-http)
> - ts-basic-service calls ts-price-service (via sync-http)
> 
> This is a 2-hop path: ts-preserve-service -> ts-basic-service -> ts-price-service.
> 
> No direct call exists between ts-preserve-service and ts-price-service. This information is declared in code but not observed at runtime (greenfield mode). The evidence for these calls comes from code files:
> - ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java (line 129)
> - ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java (line 461)

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The call chain from ts-preserve-service to ts-price-service is:
> 
> - ts-preserve-service calls ts-basic-service (via sync-http)
> - ts-basic-service calls ts-price-service (via sync-http)
> 
> This is a 2-hop path: ts-preserve-service -> ts-basic-service -> ts-price-service.
> 
> No direct call exists between ts-preserve-service and ts-price-service. This information is declared in code but not observed at runtime (greenfield mode). The evidence for these calls comes from code files:
> - ts-preserve-service/src/main/java/preserve/service/PreserveServiceImpl.java (line 129)
> - ts-basic-service/src/main/java/fdse/microservice/service/BasicServiceImpl.java (line 461)

### 有哪些依賴關係目前還缺流量佐證？

- gold (uncovered, hold-out sentence): [ts-admin-basic-info-service, ts-travel-plan-service, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, rest-service-external, mysql, ts-common, github.com, rabbitmq, ts-voucher-mysql]
- plan: router after rewrite "哪些邊沒有被流量覆蓋？" uncovered 1.00 (next observed-edges 0.74) → [uncovered(), unobserved-edges()]
- plan before the refiner: llm planner → [mentioned-only()]

**report-only** — P 1.00, R 0.29, off-graph names 0 (not in the report either: 0)

> 根據報告，目前以下依賴關係缺乏流量（runtime invocation）佐證：
> 
> 1. 同步呼叫依賴：
>    - ts-gateway-service 對多個服務的 HTTP 路由依賴（如 ts-admin-basic-info-service、ts-admin-order-service、ts-admin-route-service、ts-admin-travel-service、ts-admin-user-service、ts-assurance-service、ts-auth-service）均有配置，但無任何運行時流量觀察到的直接同步調用證據。
> 
> 2. 非同步消息依賴：
>    - ts-notification-service 消費 RabbitMQ 消息隊列，但缺少具體生產者服務的運行時流量證據。
>    - ts-delivery-service 消費 RabbitMQ 消息隊列，同樣缺少具體生產者服務的運行時流量證據。
>    - PreserveService 發送消息到 RabbitMQ，但具體生產者身份及消息流量未被觀察到。
>    - ts-food-service 相關的 RabbitMQ 消息隊列生產者身份及流量未被觀察到。
> 
> 總結：所有同步和非同步的服務間依賴關係均缺乏運行時流量佐證，報告中均標示為「Runtime observed: Unknown」。

**rag** — P 1.00, R 0.29, off-graph names 0 (not in the report either: 0)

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
> 此外，基礎設施依賴如 ts-common 對 github.com 的外部服務依賴，以及 ts-notification-service 對 RabbitMQ 的消息代理依賴，也均未有運行時流量佐證。
> 
> 總結：目前所有同步和基礎設施依賴均缺乏運行時流量佐證，這是預期中的靜態分析限制，不影響整體依賴關係的高信心靜態完整性。

**depweaver-before** — P 0.00, R 0.00, off-graph names 0 (not in the report either: 0)

> 本報告是在 greenfield 模式下產生，沒有任何執行期流量觀察資料，因此所有 66 條依賴邊都是「宣告於程式碼或文件中且有使用跡象，但未被執行期觀察到」。
> 
> 簡單說：
> 
> - 目前所有依賴關係都缺乏執行期流量佐證（Istio 未觀察到任何呼叫）
> - 這是因為本次分析沒有執行期或叢集流量資料（greenfield 靜態分析）
> 
> 若要取得流量佐證，需要在有執行期環境並驅動流量後重新分析。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 本報告是在 greenfield（靜態）模式下執行，沒有執行期流量觀察，因此所有 66 條依賴邊都是「宣告於程式碼或文件中，但未被執行期觀察到」，缺乏流量佐證。
> 
> 這些缺流量佐證的依賴關係涵蓋多個服務間的同步 HTTP 呼叫與資料庫連線，例如：
> 
> - ts-gateway-service -> 各管理服務（如 ts-admin-basic-info-service、ts-admin-order-service、ts-admin-route-service 等）
> - ts-travel-plan-service -> ts-seat-service、ts-route-plan-service、ts-travel-service、ts-travel2-service
> - ts-preserve-service -> ts-basic-service、ts-seat-service、ts-travel-service、ts-order-service 等
> - ts-inside-payment-service -> ts-payment-service、rest-service-external
> - ts-notification-service -> mysql、rabbitmq
> - ts-delivery-service -> mysql、rabbitmq
> - 其他多個服務間的同步 HTTP 呼叫
> 
> 以上只是部分範例，完整的 66 條未觀察到流量的依賴關係清單已附於 query-results.md 檔案中。
> 
> 總結：目前所有宣告的依賴關係均缺乏執行期流量佐證，因為本次分析未包含執行期流量資料。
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
> ### Query: uncovered()
> These edges are all in another list of this file; not repeated.
> 
> 

**depweaver, reply only** — P 1.00, R 0.45, off-graph names 0 (not in the report either: 0)

> 本報告是在 greenfield（靜態）模式下執行，沒有執行期流量觀察，因此所有 66 條依賴邊都是「宣告於程式碼或文件中，但未被執行期觀察到」，缺乏流量佐證。
> 
> 這些缺流量佐證的依賴關係涵蓋多個服務間的同步 HTTP 呼叫與資料庫連線，例如：
> 
> - ts-gateway-service -> 各管理服務（如 ts-admin-basic-info-service、ts-admin-order-service、ts-admin-route-service 等）
> - ts-travel-plan-service -> ts-seat-service、ts-route-plan-service、ts-travel-service、ts-travel2-service
> - ts-preserve-service -> ts-basic-service、ts-seat-service、ts-travel-service、ts-order-service 等
> - ts-inside-payment-service -> ts-payment-service、rest-service-external
> - ts-notification-service -> mysql、rabbitmq
> - ts-delivery-service -> mysql、rabbitmq
> - 其他多個服務間的同步 HTTP 呼叫
> 
> 以上只是部分範例，完整的 66 條未觀察到流量的依賴關係清單已附於 query-results.md 檔案中。
> 
> 總結：目前所有宣告的依賴關係均缺乏執行期流量佐證，因為本次分析未包含執行期流量資料。

### give me the edges no request has touched yet

- gold (uncovered, hold-out sentence): [ts-admin-basic-info-service, ts-travel-plan-service, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, rest-service-external, mysql, ts-common, github.com, rabbitmq, ts-voucher-mysql]
- plan: router after rewrite "which declared edges have no traffic?" uncovered 1.00 (next mentioned-only 0.66) → [uncovered(), unobserved-edges()]
- plan before the refiner: llm planner → [unobserved-edges()]

**report-only** — P 1.00, R 0.26, off-graph names 0 (not in the report either: 0)

> According to the report, no runtime-observed synchronous invocations were detected (0 direct runtime-observed synchronous invocations). All synchronous dependency candidates are based on static configuration and documentation only, without runtime evidence of actual requests.
> 
> Therefore, the edges that no request has touched yet (i.e., no runtime invocation observed) are all the documented synchronous gateway routes:
> 
> - ts-gateway-service -> ts-admin-basic-info-service
> - ts-gateway-service -> ts-admin-order-service
> - ts-gateway-service -> ts-admin-route-service
> - ts-gateway-service -> ts-admin-travel-service
> - ts-gateway-service -> ts-admin-user-service
> - ts-gateway-service -> ts-assurance-service
> - ts-gateway-service -> ts-auth-service
> 
> Additionally, asynchronous communication edges involving RabbitMQ are documented and configured but have no runtime observed evidence either, so these edges also have no confirmed runtime requests:
> 
> - UNKNOWN producer -> RabbitMQ -> ts-notification-service (consumer)
> - UNKNOWN producer -> RabbitMQ -> ts-delivery-service (consumer)
> 
> In summary, all synchronous and asynchronous edges are currently only statically documented/configured but have no runtime invocation evidence, so effectively all edges have not been touched by requests yet.

**rag** — P 1.00, R 0.17, off-graph names 2 (not in the report either: 1)

> Since this analysis is greenfield and static-only, no runtime or request-based evidence was collected or observed. Therefore, all edges documented in the static analysis have not been touched by any runtime requests yet.
> 
> In other words, every edge found in the static dependency graph—including all HTTP gateway routes from ts-gateway-service to other services (e.g., ts-auth-service, ts-admin-order-service, ts-admin-route-service, ts-admin-travel-service, ts-admin-user-service, ts-assurance-service, etc.)—has not been observed in runtime traffic.
> 
> Summary:
> - No runtime-observed service-to-service calls exist.
> - No runtime-observed database connections exist.
> - All edges are purely static and have not been exercised by requests yet.
> 
> If you want a list of specific edges, they include (but are not limited to):
> - ts-gateway-service -> ts-auth-service (HTTP gateway route)
> - ts-gateway-service -> ts-admin-order-service (HTTP gateway route)
> - ts-gateway-service -> ts-admin-route-service (HTTP gateway route)
> - ts-gateway-service -> ts-admin-travel-service (HTTP gateway route)
> - ts-gateway-service -> ts-admin-user-service (HTTP gateway route)
> - ts-gateway-service -> ts-assurance-service (HTTP gateway route)
> 
> And similarly all other edges found in the static code and configuration analysis.
> 
> No runtime evidence means no requests have touched any of these edges yet.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> There are 66 edges in the graph that have not been observed at runtime (no requests have touched them). All these edges are declared in code or documentation but have no runtime evidence since this is a greenfield (static) analysis with no traffic driven.
> 
> Examples of such edges include:
> - ts-admin-basic-info-service -> ts-contacts-service [sync-http]
> - ts-travel-plan-service -> ts-seat-service [sync-http]
> - ts-preserve-service -> ts-basic-service [sync-http]
> - ts-inside-payment-service -> ts-payment-service [sync-http]
> - ts-gateway-service -> ts-admin-basic-info-service [sync-http]
> - ts-delivery-service -> mysql [db]
> - ts-notification-service -> rabbitmq [async]
> - ts-voucher-service -> ts-voucher-mysql [db]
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

> There are 66 edges declared in code or docs that have NOT been observed at runtime (no requests touched them). They are all documented but unverified in this greenfield (static) analysis.
> 
> Examples include:
> - ts-admin-basic-info-service -> ts-contacts-service
> - ts-travel-plan-service -> ts-seat-service
> - ts-preserve-service -> ts-basic-service
> - ts-inside-payment-service -> ts-payment-service
> - ts-admin-route-service -> ts-route-service
> - ts-basic-service -> ts-station-service
> - ts-travel-service -> ts-basic-service
> - ts-cancel-service -> ts-notification-service
> - ts-food-service -> ts-station-food-service
> - ts-gateway-service -> ts-auth-service
> 
> All 66 edges share the trait of being declared in code or configuration but never observed in runtime traffic (no Istio or TCP evidence).
> 
> The complete list of these edges is attached as the file `query-results.md` for your reference.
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
> ### Query: uncovered()
> These edges are all in another list of this file; not repeated.
> 
> 

**depweaver, reply only** — P 1.00, R 0.43, off-graph names 0 (not in the report either: 0)

> There are 66 edges declared in code or docs that have NOT been observed at runtime (no requests touched them). They are all documented but unverified in this greenfield (static) analysis.
> 
> Examples include:
> - ts-admin-basic-info-service -> ts-contacts-service
> - ts-travel-plan-service -> ts-seat-service
> - ts-preserve-service -> ts-basic-service
> - ts-inside-payment-service -> ts-payment-service
> - ts-admin-route-service -> ts-route-service
> - ts-basic-service -> ts-station-service
> - ts-travel-service -> ts-basic-service
> - ts-cancel-service -> ts-notification-service
> - ts-food-service -> ts-station-food-service
> - ts-gateway-service -> ts-auth-service
> 
> All 66 edges share the trait of being declared in code or configuration but never observed in runtime traffic (no Istio or TCP evidence).
> 
> The complete list of these edges is attached as the file `query-results.md` for your reference.

### 哪些微服務有自己的資料表？

- gold (db-users, hold-out sentence): [ts-delivery-service, ts-food-delivery-service, ts-notification-service, mysql]
- plan: router after rewrite "哪些服務有用到資料庫？" db-users 1.00 (next dependents-of 0.58) → [db-users()]
- plan before the refiner: the same queries

**report-only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據分析報告中的基礎設施依賴部分，有以下微服務明確宣告使用了資料庫（MySQL），因此可以推斷這些微服務有自己的資料表：
> 
> - ts-delivery-service（使用 MySQL）
> - ts-food-delivery-service（使用 MySQL）
> - ts-notification-service（使用 MySQL）
> 
> 報告中沒有其他微服務明確提到使用資料庫，因此只能確定上述三個微服務有自己的資料表。

**rag** — P 0.20, R 0.50, off-graph names 0 (not in the report either: 0)

> 根據報告中的配置檔案資訊，以下微服務有自己的資料庫連線設定，表示它們各自擁有自己的資料表：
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
> 這些服務在其 application.yml 或 application.yaml 中設定了 spring.datasource.url、username、password 等資料庫連線資訊，代表它們各自管理自己的資料表。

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
> These three services have documented and configured dependencies on MySQL databases for data storage. No other services have documented database dependencies in the report.

**rag** — P 1.00, R 0.75, off-graph names 2 (not in the report either: 1)

> From the provided report passages, data persistence is documented and configured for certain services, specifically those that handle domain-specific data. The relevant services that use databases or persist data include:
> 
> - ts-delivery-service: Handles delivery-related services and uses a database (specific schema or usage details are limited).
> - ts-food-delivery-service: Manages food delivery services and uses a database.
> - ts-notification-service: Handles sending notifications and uses a database.
> 
> Other services may also persist data, but explicit documentation and configuration evidence for database usage is noted only for these services. The exact database technology, schema, or detailed usage is not specified in the report.
> 
> Therefore, data persistence occurs primarily in ts-delivery-service, ts-food-delivery-service, and ts-notification-service according to the static documentation and configuration evidence.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the static analysis of the repository documentation and configuration:
> 
> - The only database node is **mysql**.
> - The following services are documented to persist data in the mysql database (edges labeled [db], documented but not runtime observed):
>   - ts-delivery-service -> mysql
>   - ts-food-delivery-service -> mysql
>   - ts-notification-service -> mysql
> 
> No other services are documented or observed to persist data in this database. This information comes from the documented configuration files (e.g., application.yml) referenced in the report. Runtime data is not available in this greenfield analysis.

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the static analysis of the repository documentation and configuration:
> 
> - The only database node is **mysql**.
> - The following services are documented to persist data in the mysql database (edges labeled [db], documented but not runtime observed):
>   - ts-delivery-service -> mysql
>   - ts-food-delivery-service -> mysql
>   - ts-notification-service -> mysql
> 
> No other services are documented or observed to persist data in this database. This information comes from the documented configuration files (e.g., application.yml) referenced in the report. Runtime data is not available in this greenfield analysis.

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the static analysis of the repository documentation and configuration:
> 
> - The only database node is **mysql**.
> - The following services are documented to persist data in the mysql database (edges labeled [db], documented but not runtime observed):
>   - ts-delivery-service -> mysql
>   - ts-food-delivery-service -> mysql
>   - ts-notification-service -> mysql
> 
> No other services are documented or observed to persist data in this database. This information comes from the documented configuration files (e.g., application.yml) referenced in the report. Runtime data is not available in this greenfield analysis.

### 按依賴關係，服務要分幾批依序上線？

- gold (deploy-order, hold-out sentence): [ts-admin-basic-info-service, ts-travel-plan-service, ts-common, ts-route-plan-service, ts-preserve-service, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-inside-payment-service, ts-station-service, ts-food-delivery-service, ts-assurance-service, ts-consign-service, ts-admin-route-service, ts-basic-service, ts-order-other-service, ts-station-food-service, ts-travel-service, ts-cancel-service, ts-payment-service, ts-train-service, ts-contacts-service, ts-food-service, ts-auth-service, ts-preserve-other-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-travel2-service, ts-price-service, ts-user-service, ts-seat-service, ts-order-service, ts-route-service, ts-notification-service, ts-gateway-service, github.com, rest-service-external, mysql, rabbitmq]
- plan: llm planner → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 0.90, R 0.46, off-graph names 0 (not in the report either: 0)

> 根據靜態依賴分析報告，系統中服務之間的同步依賴主要體現在 ts-gateway-service 作為入口，依賴多個後端服務的路由配置，且存在部分服務通過 RabbitMQ 進行異步通信。由於沒有明確的服務間同步調用鏈路，只能根據依賴關係和消息隊列消費者的角色來推斷上線順序。
> 
> 建議的分批上線順序如下：
> 
> 第一批（基礎入口與核心服務）：
> - ts-gateway-service（作為所有服務的入口，必須先上線）
> - ts-auth-service（認證服務，通常是基礎服務）
> - ts-admin-basic-info-service、ts-admin-order-service、ts-admin-route-service、ts-admin-travel-service（管理類服務，依賴較少，先上線）
> - ts-assurance-service（保險相關服務）
> 
> 第二批（業務核心服務）：
> - ts-preserve-service（訂票預訂服務）
> - ts-seat-service（座位管理服務）
> - ts-price-service（票價計算服務）
> - ts-route-service、ts-route-plan-service（路線相關服務）
> 
> 第三批（訂單執行與管理服務）：
> - ts-execute-service（票務執行服務）
> - ts-cancel-service（訂單取消與退款服務）
> - ts-rebook-service（改簽服務）
> 
> 第四批（通知與配送相關服務）：
> - ts-notification-service（通知服務，消費 RabbitMQ 消息）
> - ts-delivery-service（配送服務，消費 RabbitMQ 消息）
> - ts-food-delivery-service（餐飲配送服務）
> 
> 第五批（輔助與資訊服務）：
> - ts-basic-service（基礎服務）
> - ts-news-service（新聞服務）
> 
> 理由說明：
> - ts-gateway-service 必須最先上線，因為它是所有服務的統一入口。
> - 認證服務和管理類服務優先上線，確保系統管理和用戶認證功能可用。
> - 訂票、座位、價格和路線服務是業務核心，需在訂單執行前準備好。
> - 訂單執行、取消、改簽服務依賴前面核心服務，故稍後上線。
> - 通知和配送服務依賴消息隊列，且是消費者角色，應在生產者服務上線後啟動。
> - 輔助服務如新聞和基礎服務可最後上線，因為它們依賴較少。
> 
> 總結：
> 系統可分為五批依序上線，確保基礎入口和核心服務先行，後續依賴服務逐步啟動，最後啟動消息消費者和輔助服務。此方案基於靜態依賴配置，實際部署時可根據運行狀況調整。

**rag** — P 0.95, R 0.44, off-graph names 0 (not in the report either: 0)

> 根據依賴關係分析報告和服務間的同步HTTP調用路徑，系統中各服務存在相互調用的情況，需分批次依序上線以確保依賴服務先行可用。從提供的證據中，可以推測主要依賴關係如下：
> 
> 1. 基礎服務（如 ts-basic-service、ts-station-service、ts-seat-service、ts-travel-service、ts-auth-service 等）通常被多個服務調用，應該先行上線。
> 2. 管理類服務（如 ts-admin-basic-info-service、ts-admin-order-service、ts-admin-travel-service 等）依賴基礎服務，應在基礎服務之後上線。
> 3. 業務核心服務（如 ts-order-service、ts-order-other-service、ts-preserve-service、ts-wait-order-service、ts-rebook-service、ts-food-service、ts-food-delivery-service 等）依賴基礎服務和管理服務，應在上述服務上線後再上線。
> 4. 其他輔助服務（如 ts-inside-payment-service、ts-consign-service、ts-contacts-service、ts-avatar-service 等）依賴核心服務或基礎服務，最後上線。
> 
> 綜合以上，建議分為以下批次依序上線：
> 
> - 第一批：基礎服務（ts-basic-service、ts-station-service、ts-seat-service、ts-travel-service、ts-auth-service）
> - 第二批：管理服務（ts-admin-basic-info-service、ts-admin-order-service、ts-admin-travel-service）
> - 第三批：核心業務服務（ts-order-service、ts-order-other-service、ts-preserve-service、ts-wait-order-service、ts-rebook-service、ts-food-service、ts-food-delivery-service）
> - 第四批：輔助服務（ts-inside-payment-service、ts-consign-service、ts-contacts-service、ts-avatar-service）
> 
> 此分批次上線順序可確保服務依賴的先後關係，避免因依賴服務未啟動導致的錯誤。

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
- plan: router deploy-order 0.56 (next undeployed 0.44) → [deploy-order()]
- plan before the refiner: the same queries

**report-only** — P 0.88, R 0.51, off-graph names 1 (not in the report either: 0)

> Based on the static dependency and configuration analysis of the `FudanSELab/train-ticket` microservice system, a safe bring-up sequence should consider the dependencies among services, especially infrastructure dependencies like databases and message brokers, and the gateway routing configuration.
> 
> Here is a recommended safe bring-up sequence:
> 
> 1. **Infrastructure Services**
>    - Start external infrastructure dependencies first:
>      - MySQL database (used by ts-delivery-service, ts-food-delivery-service, ts-notification-service)
>      - RabbitMQ message broker (used by ts-delivery-service, ts-notification-service, and others)
> 
> 2. **Core Configuration and Basic Services**
>    - ts-config-service (manages system configurations)
>    - ts-common (if applicable, though not listed as a service, but referenced in code)
> 
> 3. **Authentication and Gateway**
>    - ts-auth-service (provides user authentication)
>    - ts-gateway-service (acts as the single entry point and routes requests to other services)
> 
> 4. **Administrative Services**
>    - ts-admin-basic-info-service
>    - ts-admin-order-service
>    - ts-admin-route-service
>    - ts-admin-travel-service
>    - ts-admin-user-service (mentioned in gateway routes but not detailed in components; if exists, start here)
> 
> 5. **Business Logic Services**
>    - ts-route-service (manages train route information)
>    - ts-route-plan-service (provides route planning)
>    - ts-seat-service (manages seat allocation)
>    - ts-price-service (calculates ticket pricing)
>    - ts-preserve-service (manages ticket reservation)
>    - ts-assurance-service (handles ticket assurance)
>    - ts-rebook-service (handles ticket rebooking)
>    - ts-cancel-service (handles order cancellation and refunds)
>    - ts-execute-service (executes ticket collection)
> 
> 6. **Supporting Services**
>    - ts-delivery-service (handles delivery, consumes RabbitMQ)
>    - ts-food-delivery-service (manages food delivery)
>    - ts-notification-service (handles notifications, consumes RabbitMQ)
>    - ts-news-service (provides news-related services)
> 
> This sequence ensures that infrastructure dependencies are ready before services that rely on them start. The gateway and authentication services start early to allow routing and security. Administrative and core business services start next, followed by supporting services that consume asynchronous messages.
> 
> Note: Since runtime invocation and exact dependencies are not fully confirmed, monitor logs and health checks during startup to adjust the sequence if needed.

**rag** — P 0.95, R 0.46, off-graph names 4 (not in the report either: 1)

> The report does not provide an explicit startup or bring-up sequence for the services. However, based on the documented roles and dependencies, a safe bring-up sequence can be inferred by starting foundational and gateway services first, followed by dependent application services.
> 
> A recommended safe bring-up sequence is:
> 
> 1. **ts-gateway-service**: Acts as the single entry point for all service calls, handling permission verification, rate limiting, and monitoring. It should be up first to route requests properly.
> 
> 2. **Core foundational services** that other services depend on, such as:
>    - ts-auth-service (provides user authentication)
>    - ts-basic-service (provides basic services)
>    - ts-notification-service (handles sending notifications)
>    - ts-delivery-service (handles delivery-related services)
> 
> 3. **Application services** that provide business capabilities, such as:
>    - ts-assurance-service (handles assurance-related services for tickets)
>    - ts-route-plan-service (provides train route planning)
>    - ts-news-service (provides news-related services)
>    - ts-cancel-service (handles order cancellations and refunds)
>    - ts-admin-order-service (admin order management)
>    - ts-preserve-service and ts-preserve-other-service (preservation services)
>    - ts-food-service and ts-food-delivery-service (food-related services)
>    - ts-seat-service (seat management)
>    - ts-rebook-service (rebooking services)
>    - ts-inside-payment-service (payment processing)
>    - ts-user-service (user management)
>    - ts-wait-order-service (waiting order management)
>    - ts-admin-user-service (admin user management)
> 
> Because the system is documented as a greenfield static analysis without runtime evidence, exact runtime dependencies and readiness checks are unknown. Therefore, starting the gateway and core services first ensures that dependent services can connect properly when they start.
> 
> In summary, start the gateway service first, then core foundational services (auth, basic, notification, delivery), then all other application services. This sequence minimizes startup errors due to missing dependencies.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The safe bring-up (deployment) sequence for all services, starting from the deepest tier so that each service finds its dependencies already running, is:
> 
> 1. Tier 6: mysql, rabbitmq  
> 2. Tier 5: ts-station-service  
> 3. Tier 4: ts-order-other-service, ts-train-service, ts-price-service, ts-order-service, ts-route-service  
> 4. Tier 3: ts-basic-service, ts-station-food-service, ts-seat-service  
> 5. Tier 2: ts-consign-service, ts-travel-service, ts-payment-service, ts-contacts-service, ts-food-service, ts-travel2-service, rest-service-external  
> 6. Tier 1: ts-admin-basic-info-service, ts-route-plan-service, ts-preserve-service, ts-inside-payment-service, ts-assurance-service, ts-admin-route-service, ts-auth-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-notification-service  
> 7. Tier 0: ts-travel-plan-service, ts-common, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-food-delivery-service, ts-cancel-service, ts-preserve-other-service, ts-user-service, ts-gateway-service  
> 
> This order ensures all dependencies are available before a service starts. External hosts like github.com are assumed reachable and not deployed here.
> 
> (Source: Graph facts, deploy-order())

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The safe bring-up (deployment) sequence for all services, starting from the deepest tier so that each service finds its dependencies already running, is:
> 
> 1. Tier 6: mysql, rabbitmq  
> 2. Tier 5: ts-station-service  
> 3. Tier 4: ts-order-other-service, ts-train-service, ts-price-service, ts-order-service, ts-route-service  
> 4. Tier 3: ts-basic-service, ts-station-food-service, ts-seat-service  
> 5. Tier 2: ts-consign-service, ts-travel-service, ts-payment-service, ts-contacts-service, ts-food-service, ts-travel2-service, rest-service-external  
> 6. Tier 1: ts-admin-basic-info-service, ts-route-plan-service, ts-preserve-service, ts-inside-payment-service, ts-assurance-service, ts-admin-route-service, ts-auth-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-notification-service  
> 7. Tier 0: ts-travel-plan-service, ts-common, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-food-delivery-service, ts-cancel-service, ts-preserve-other-service, ts-user-service, ts-gateway-service  
> 
> This order ensures all dependencies are available before a service starts. External hosts like github.com are assumed reachable and not deployed here.
> 
> (Source: Graph facts, deploy-order())

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> The safe bring-up (deployment) sequence for all services, starting from the deepest tier so that each service finds its dependencies already running, is:
> 
> 1. Tier 6: mysql, rabbitmq  
> 2. Tier 5: ts-station-service  
> 3. Tier 4: ts-order-other-service, ts-train-service, ts-price-service, ts-order-service, ts-route-service  
> 4. Tier 3: ts-basic-service, ts-station-food-service, ts-seat-service  
> 5. Tier 2: ts-consign-service, ts-travel-service, ts-payment-service, ts-contacts-service, ts-food-service, ts-travel2-service, rest-service-external  
> 6. Tier 1: ts-admin-basic-info-service, ts-route-plan-service, ts-preserve-service, ts-inside-payment-service, ts-assurance-service, ts-admin-route-service, ts-auth-service, ts-admin-user-service, ts-admin-travel-service, ts-admin-order-service, ts-notification-service  
> 7. Tier 0: ts-travel-plan-service, ts-common, ts-wait-order-service, ts-delivery-service, ts-rebook-service, ts-voucher-service, ts-food-delivery-service, ts-cancel-service, ts-preserve-other-service, ts-user-service, ts-gateway-service  
> 
> This order ensures all dependencies are available before a service starts. External hosts like github.com are assumed reachable and not deployed here.
> 
> (Source: Graph facts, deploy-order())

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
> 由於這是外部網絡服務，若系統部署在有網絡策略限制（如 Istio 或 Kubernetes NetworkPolicy）的環境中，通常需要配置 ServiceEntry 來允許訪問該外部服務。
> 
> 因此，若你的環境有網絡策略限制，則需要為訪問 github.com 配置相應的 ServiceEntry。報告中沒有提及其他外部服務需要開啟 ServiceEntry。

**rag** — P 0.00, R 0.00, off-graph names 1 (not in the report either: 1)

> 根據提供的報告內容，所有服務的 URL 配置均指向內部 Kubernetes 服務名稱（例如 ts-order-service、ts-security-service 等）或內部網路負載均衡（lb://ts-xxx-service），並未發現任何明確指向外部公共網路或外部第三方服務的 URL。
> 
> 因此，從目前的資料來看，沒有明確需要開啟 ServiceEntry 才能連接的外部服務。所有服務間的通訊似乎都在內部網路環境中完成。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的資訊：
> 
> - 只有一個外部服務節點：github.com
> - 這個外部服務由 ts-common 服務在程式碼中宣告（SwaggerConfig.java:40）
> - 但沒有在執行期觀察到任何連線（runtime observed: no）
> - 這是宣告於程式碼與文件中，但未被執行期流量使用的外部依賴
> 
> 因此，本系統中唯一的外部服務是 github.com，理論上若要連線此外部服務，可能需要 Kubernetes 的 ServiceEntry 來允許外部流量，但本報告沒有執行期觀察資料，無法確定是否實際需要。
> 
> 總結：
> - 唯一外部服務是 github.com（由 ts-common 宣告）
> - 可能需要開 ServiceEntry，但本報告無執行期流量資料無法確定
> 
> 若需確定，建議在有執行期流量的環境中觀察或查詢 Kubernetes 設定。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的資訊：
> 
> - 只有一個外部服務節點：github.com
> - 這個外部服務由 ts-common 服務在程式碼中宣告（SwaggerConfig.java:40）
> - 但沒有在執行期觀察到任何連線（runtime observed: no）
> - 這是宣告於程式碼與文件中，但未被執行期流量使用的外部依賴
> 
> 因此，本系統中唯一的外部服務是 github.com，理論上若要連線此外部服務，可能需要 Kubernetes 的 ServiceEntry 來允許外部流量，但本報告沒有執行期觀察資料，無法確定是否實際需要。
> 
> 總結：
> - 唯一外部服務是 github.com（由 ts-common 宣告）
> - 可能需要開 ServiceEntry，但本報告無執行期流量資料無法確定
> 
> 若需確定，建議在有執行期流量的環境中觀察或查詢 Kubernetes 設定。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據本報告的資訊：
> 
> - 只有一個外部服務節點：github.com
> - 這個外部服務由 ts-common 服務在程式碼中宣告（SwaggerConfig.java:40）
> - 但沒有在執行期觀察到任何連線（runtime observed: no）
> - 這是宣告於程式碼與文件中，但未被執行期流量使用的外部依賴
> 
> 因此，本系統中唯一的外部服務是 github.com，理論上若要連線此外部服務，可能需要 Kubernetes 的 ServiceEntry 來允許外部流量，但本報告沒有執行期觀察資料，無法確定是否實際需要。
> 
> 總結：
> - 唯一外部服務是 github.com（由 ts-common 宣告）
> - 可能需要開 ServiceEntry，但本報告無執行期流量資料無法確定
> 
> 若需確定，建議在有執行期流量的環境中觀察或查詢 Kubernetes 設定。

### which calls go out to hosts outside the mesh?

- gold (externals, hold-out sentence): [ts-common, github.com]
- plan: router externals 0.60 (next dependents-of 0.45) → [externals()]
- plan before the refiner: the same queries

**report-only** — P 0.50, R 1.00, off-graph names 1 (not in the report either: 1)

> The provided dependency analysis report does not include any evidence or documentation of calls going out to hosts outside the service mesh. All identified dependencies and service calls are internal to the microservice system or involve infrastructure components like databases and message brokers, which are not explicitly indicated as external hosts outside the mesh.
> 
> Specifically:
> 
> - The report lists internal microservices and their configured HTTP gateway routes.
> - Infrastructure dependencies such as MySQL databases and RabbitMQ message brokers are noted but without indication that these are external to the mesh.
> - An external dependency on github.com is mentioned for the ts-common component, but this is a code-level dependency (e.g., for Swagger configuration) and not a runtime service call.
> - No runtime or cluster data is available to confirm any external calls.
> 
> Therefore, based on the static analysis and documentation, there is no confirmed or documented outgoing call to hosts outside the mesh.

**rag** — P 0.00, R 0.00, off-graph names 0 (not in the report either: 0)

> From the provided information, there is one explicit call to an external host outside the mesh:
> 
> - ts-inside-payment-service makes an HTTP GET call to the external host "rest-service-external" at port 16100 with the path "/greet" (Evidence: ts-inside-payment-service/src/main/java/inside_payment/async/AsyncTask.java:27, High confidence).
> 
> No other calls to hosts outside the mesh are documented or found in the code extraction. All other HTTP client calls use paths without explicit external hosts, implying they are internal service-to-service calls within the mesh or use variable/placeholder hosts that are not resolved here.
> 
> Therefore, the only known external call is from ts-inside-payment-service to rest-service-external.

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the graph facts and code extraction in this report:
> 
> - There is one external host node: github.com.
> - One edge goes from ts-common to github.com.
> - This edge is declared in code (ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40).
> - It is documented with high confidence but was NOT observed at runtime (greenfield mode, no runtime data).
> 
> No other calls to hosts outside the mesh are declared or observed.
> 
> Summary:
> - Outgoing call to external host: ts-common -> github.com (declared in code, not runtime observed).

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the graph facts and code extraction in this report:
> 
> - There is one external host node: github.com.
> - One edge goes from ts-common to github.com.
> - This edge is declared in code (ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40).
> - It is documented with high confidence but was NOT observed at runtime (greenfield mode, no runtime data).
> 
> No other calls to hosts outside the mesh are declared or observed.
> 
> Summary:
> - Outgoing call to external host: ts-common -> github.com (declared in code, not runtime observed).

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> According to the graph facts and code extraction in this report:
> 
> - There is one external host node: github.com.
> - One edge goes from ts-common to github.com.
> - This edge is declared in code (ts-common/src/main/java/edu/fudan/common/config/SwaggerConfig.java:40).
> - It is documented with high confidence but was NOT observed at runtime (greenfield mode, no runtime data).
> 
> No other calls to hosts outside the mesh are declared or observed.
> 
> Summary:
> - Outgoing call to external host: ts-common -> github.com (declared in code, not runtime observed).

### 有哪些溝通是非同步、不等回應的？

- gold (async, hold-out sentence): [ts-delivery-service, ts-notification-service, rabbitmq]
- plan: router async 0.70 (next undeployed 0.42) → [async()]
- plan before the refiner: the same queries

**report-only** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據分析報告，以下溝通是非同步且不等回應的：
> 
> 1. PreserveService 透過 RabbitMQ 發送通知訊息（Producer）。
> 2. ts-notification-service 從 RabbitMQ 消費通知訊息（Consumer）。
> 3. ts-food-service 透過 RabbitMQ 發送食物配送相關訊息（Producer）。
> 4. ts-delivery-service 從 RabbitMQ 消費食物配送相關訊息（Consumer）。
> 
> 這些非同步溝通皆使用 AMQP 協議，透過 RabbitMQ 作為訊息中介者，生產者發送訊息後不等待回應，消費者異步接收並處理訊息。

**rag** — P 0.00, R 0.00, off-graph names 0 (not in the report either: 0)

> 根據報告內容，系統中有使用RabbitMQ作為消息代理的非同步溝通方式，且這些溝通是不等回應的（非同步）：
> 
> - ts-delivery-service作為RabbitMQ的消費者，使用AMQP協議，監聽隊列Queues.queueName，處理Delivery物件。
> - ts-notification-service作為RabbitMQ的消費者，使用AMQP協議，監聽隊列Queues.queueName，處理NotifyInfo物件。
> 
> 這兩個服務與RabbitMQ之間的溝通是非同步的，且不需要立即回應。報告中未明確指出具體的生產者服務，但這些消費者服務是基於消息隊列進行非同步處理的。

**depweaver-before** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，非同步且不等回應的溝通有以下幾條邊，都是透過 RabbitMQ 訊息佇列進行的 AMQP 協議：
> 
> - ts-delivery-service -> rabbitmq（非同步，文件中有記錄，未觀察到執行期流量）
> - ts-notification-service -> rabbitmq（非同步，文件中有記錄，未觀察到執行期流量）
> - rabbitmq -> ts-notification-service（非同步，文件中有記錄，未觀察到執行期流量）
> - rabbitmq -> ts-delivery-service（非同步，文件中有記錄，未觀察到執行期流量）
> 
> 這些非同步呼叫是由文件與設定宣告，但因為本次分析為 greenfield 模式，沒有執行期流量觀察資料，故無法確認是否實際執行。
> 
> 總結：
> - 非同步、不等回應的溝通皆透過 RabbitMQ 訊息佇列。
> - 相關服務為 ts-delivery-service 與 ts-notification-service。
> - 依據文件與設定宣告，執行期未觀察到流量。

**depweaver** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，非同步且不等回應的溝通有以下幾條邊，都是透過 RabbitMQ 訊息佇列進行的 AMQP 協議：
> 
> - ts-delivery-service -> rabbitmq（非同步，文件中有記錄，未觀察到執行期流量）
> - ts-notification-service -> rabbitmq（非同步，文件中有記錄，未觀察到執行期流量）
> - rabbitmq -> ts-notification-service（非同步，文件中有記錄，未觀察到執行期流量）
> - rabbitmq -> ts-delivery-service（非同步，文件中有記錄，未觀察到執行期流量）
> 
> 這些非同步呼叫是由文件與設定宣告，但因為本次分析為 greenfield 模式，沒有執行期流量觀察資料，故無法確認是否實際執行。
> 
> 總結：
> - 非同步、不等回應的溝通皆透過 RabbitMQ 訊息佇列。
> - 相關服務為 ts-delivery-service 與 ts-notification-service。
> - 依據文件與設定宣告，執行期未觀察到流量。

**depweaver, reply only** — P 1.00, R 1.00, off-graph names 0 (not in the report either: 0)

> 根據報告中的依賴圖事實，非同步且不等回應的溝通有以下幾條邊，都是透過 RabbitMQ 訊息佇列進行的 AMQP 協議：
> 
> - ts-delivery-service -> rabbitmq（非同步，文件中有記錄，未觀察到執行期流量）
> - ts-notification-service -> rabbitmq（非同步，文件中有記錄，未觀察到執行期流量）
> - rabbitmq -> ts-notification-service（非同步，文件中有記錄，未觀察到執行期流量）
> - rabbitmq -> ts-delivery-service（非同步，文件中有記錄，未觀察到執行期流量）
> 
> 這些非同步呼叫是由文件與設定宣告，但因為本次分析為 greenfield 模式，沒有執行期流量觀察資料，故無法確認是否實際執行。
> 
> 總結：
> - 非同步、不等回應的溝通皆透過 RabbitMQ 訊息佇列。
> - 相關服務為 ts-delivery-service 與 ts-notification-service。
> - 依據文件與設定宣告，執行期未觀察到流量。

### which services emit or listen for events?

- gold (async, hold-out sentence): [ts-delivery-service, ts-notification-service, rabbitmq]
- plan: router after rewrite "any queues or events?" async 1.00 (next about-report 0.40) → [async()]
- plan before the refiner: the same queries

**report-only** — P 0.60, R 1.00, off-graph names 0 (not in the report either: 0)

> Based on the dependency analysis report:
> 
> **Services that listen for events (consume messages) from RabbitMQ:**
> - ts-notification-service: Consumes messages from RabbitMQ queues, processing NotifyInfo objects.
> - ts-delivery-service: Consumes messages from RabbitMQ queues, processing Delivery objects.
> 
> **Services that emit events (produce messages) to RabbitMQ:**
> - ts-preserve-service: Documented to send notifications via RabbitMQ (producer role).
> - There is also an unspecified producer for the "food_delivery" queue, but the exact producer service is not explicitly defined in the report.
> 
> In summary:
> - Event consumers: ts-notification-service, ts-delivery-service.
> - Event producers: ts-preserve-service, and an unknown producer for the food_delivery queue (possibly ts-food-service, but not explicitly confirmed).

**rag** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> The services involved in emitting or listening for events via RabbitMQ are:
> 
> - ts-notification-service: Listens for notifications via RabbitMQ queues (evidence: RabbitReceive class with @RabbitListener processing NotifyInfo objects). The specific producer service and exact event type are not explicitly defined.
> 
> - ts-delivery-service: Listens on the "food_delivery" queue via RabbitMQ (evidence: RabbitListener class processing Delivery objects). The specific producer service for this queue is unknown.
> 
> - ts-food-service: Defines the "food_delivery" queue in its Queues.java configuration, indicating it is likely the producer for that queue.
> 
> RabbitMQ is the broker used for these asynchronous workflows. Exact event types, exchanges, routing keys, and topics are not explicitly defined in documentation or configuration, so some details remain unknown.

**depweaver-before** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> From the report's static analysis (no runtime observed events), the services involved in asynchronous event workflows with RabbitMQ are:
> 
> - Emit (producers):
>   - ts-delivery-service (emits events to RabbitMQ)
>   - ts-notification-service (emits events to RabbitMQ)
>   - ts-food-service (implied producer for queue food_delivery, but specific producer service not explicitly defined)
> 
> - Listen (consumers):
>   - ts-delivery-service (listens to RabbitMQ queues)
>   - ts-notification-service (listens to RabbitMQ queues)
> 
> RabbitMQ acts as the message broker between these services.
> 
> All these asynchronous edges are documented and configured but not observed at runtime in this greenfield analysis.
> 
> References:  
> - ts-delivery-service -> rabbitmq [async]  
> - ts-notification-service -> rabbitmq [async]  
> - rabbitmq -> ts-notification-service [async]  
> - rabbitmq -> ts-delivery-service [async]  
> - ts-food-service related queue food_delivery with ts-delivery-service consumer (producer unknown)  
> 
> No other services are documented as event emitters or listeners.

**depweaver** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> From the report's static analysis (no runtime observed events), the services involved in asynchronous event workflows with RabbitMQ are:
> 
> - Emit (producers):
>   - ts-delivery-service (emits events to RabbitMQ)
>   - ts-notification-service (emits events to RabbitMQ)
>   - ts-food-service (implied producer for queue food_delivery, but specific producer service not explicitly defined)
> 
> - Listen (consumers):
>   - ts-delivery-service (listens to RabbitMQ queues)
>   - ts-notification-service (listens to RabbitMQ queues)
> 
> RabbitMQ acts as the message broker between these services.
> 
> All these asynchronous edges are documented and configured but not observed at runtime in this greenfield analysis.
> 
> References:  
> - ts-delivery-service -> rabbitmq [async]  
> - ts-notification-service -> rabbitmq [async]  
> - rabbitmq -> ts-notification-service [async]  
> - rabbitmq -> ts-delivery-service [async]  
> - ts-food-service related queue food_delivery with ts-delivery-service consumer (producer unknown)  
> 
> No other services are documented as event emitters or listeners.

**depweaver, reply only** — P 0.75, R 1.00, off-graph names 0 (not in the report either: 0)

> From the report's static analysis (no runtime observed events), the services involved in asynchronous event workflows with RabbitMQ are:
> 
> - Emit (producers):
>   - ts-delivery-service (emits events to RabbitMQ)
>   - ts-notification-service (emits events to RabbitMQ)
>   - ts-food-service (implied producer for queue food_delivery, but specific producer service not explicitly defined)
> 
> - Listen (consumers):
>   - ts-delivery-service (listens to RabbitMQ queues)
>   - ts-notification-service (listens to RabbitMQ queues)
> 
> RabbitMQ acts as the message broker between these services.
> 
> All these asynchronous edges are documented and configured but not observed at runtime in this greenfield analysis.
> 
> References:  
> - ts-delivery-service -> rabbitmq [async]  
> - ts-notification-service -> rabbitmq [async]  
> - rabbitmq -> ts-notification-service [async]  
> - rabbitmq -> ts-delivery-service [async]  
> - ts-food-service related queue food_delivery with ts-delivery-service consumer (producer unknown)  
> 
> No other services are documented as event emitters or listeners.


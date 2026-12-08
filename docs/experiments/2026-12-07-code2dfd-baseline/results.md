# Code2DFD 對七個系統參考邊集的一致度（程式計分）

由 `map_and_score.py` 產生：讀 `raw/<name>/*_json_architecture.json` 與 `docs/generalization/truth/<name>.tsv`，
`variant` 類不計。P = 對的 / 工具畫的，R = 對的 / 參考邊集（非 variant），F1 = 調和平均。
「畫了」已排除碰到人類 `user` 節點的流（另列於「使用者流」欄）。

## directed：有方向（與 DepWeaver 表 VI 的計分規則相同）

| 系統 | 找到服務 | 原始流 | 使用者流 | 畫了 | 對 | 錯 | 漏 | 參考邊 | P | R | F1 | business R | data R | external R | control R |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| bank-of-anthos | 4 | 0 | 0 | 0 | 0 | 0 | 13 | 13 | — | 0.00 | 0.00 | 0/6 | 0/5 | 0/0 | 0/2 |
| ecommerce | 11 | 27 | 2 | 25 | 15 | 10 | 22 | 37 | 0.60 | 0.41 | 0.48 | 0/12 | 0/0 | 0/1 | 15/24 |
| ewolff-k8s | 3 | 8 | 2 | 6 | 2 | 4 | 3 | 5 | 0.33 | 0.40 | 0.36 | 2/2 | 0/0 | 0/0 | 0/3 |
| online-boutique | 0 | 0 | 0 | 0 | 0 | 0 | 18 | 18 | — | 0.00 | 0.00 | 0/15 | 0/1 | 0/0 | 0/2 |
| piggymetrics | 14 | 34 | 2 | 32 | 13 | 19 | 20 | 33 | 0.41 | 0.39 | 0.40 | 0/5 | 3/8 | 1/2 | 9/18 |
| robot-shop | 5 | 0 | 0 | 0 | 0 | 0 | 22 | 22 | — | 0.00 | 0.00 | 0/5 | 0/8 | 0/1 | 0/8 |
| teastore | 12 | 0 | 0 | 0 | 0 | 0 | 13 | 13 | — | 0.00 | 0.00 | 0/7 | 0/1 | 0/0 | 0/5 |
| **micro（總和）** | 49 | 69 | 6 | 63 | 30 | 33 | 111 | 141 | **0.48** | **0.21** | **0.29** | | | | |
| **macro（七系統平均，沒畫＝P 0）** |  |  |  |  |  |  |  |  | **0.19** | **0.17** | **0.18** | | | | |
| **macro（只算有畫出邊的 3 個系統）** |  |  |  |  |  |  |  |  | **0.45** | **0.40** | **0.42** | | | | |

## undirected：不分方向（DFD 箭頭是資料流向，配對不計方向）

| 系統 | 找到服務 | 原始流 | 使用者流 | 畫了 | 對 | 錯 | 漏 | 參考邊 | P | R | F1 | business R | data R | external R | control R |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| bank-of-anthos | 4 | 0 | 0 | 0 | 0 | 0 | 13 | 13 | — | 0.00 | 0.00 | 0/6 | 0/5 | 0/0 | 0/2 |
| ecommerce | 11 | 27 | 2 | 25 | 25 | 0 | 12 | 37 | 1.00 | 0.68 | 0.81 | 0/12 | 0/0 | 1/1 | 24/24 |
| ewolff-k8s | 3 | 8 | 2 | 5 | 2 | 3 | 3 | 5 | 0.40 | 0.40 | 0.40 | 2/2 | 0/0 | 0/0 | 0/3 |
| online-boutique | 0 | 0 | 0 | 0 | 0 | 0 | 18 | 18 | — | 0.00 | 0.00 | 0/15 | 0/1 | 0/0 | 0/2 |
| piggymetrics | 14 | 34 | 2 | 32 | 31 | 1 | 2 | 33 | 0.97 | 0.94 | 0.95 | 3/5 | 8/8 | 2/2 | 18/18 |
| robot-shop | 5 | 0 | 0 | 0 | 0 | 0 | 22 | 22 | — | 0.00 | 0.00 | 0/5 | 0/8 | 0/1 | 0/8 |
| teastore | 12 | 0 | 0 | 0 | 0 | 0 | 13 | 13 | — | 0.00 | 0.00 | 0/7 | 0/1 | 0/0 | 0/5 |
| **micro（總和）** | 49 | 69 | 6 | 62 | 58 | 4 | 83 | 141 | **0.94** | **0.41** | **0.57** | | | | |
| **macro（七系統平均，沒畫＝P 0）** |  |  |  |  |  |  |  |  | **0.34** | **0.29** | **0.31** | | | | |
| **macro（只算有畫出邊的 3 個系統）** |  |  |  |  |  |  |  |  | **0.79** | **0.67** | **0.72** | | | | |

## 逐條清單（directed）

### bank-of-anthos（directed）

漏（參考邊集有、工具沒畫）：
- balancereader -> ledger-db  ·  data  ·  kubernetes-manifests/balance-reader.yaml
- contacts -> accounts-db  ·  data  ·  kubernetes-manifests/contacts.yaml
- frontend -> balancereader  ·  business  ·  src/frontend/frontend.py:667
- frontend -> contacts  ·  business  ·  src/frontend/frontend.py:672
- frontend -> ledgerwriter  ·  business  ·  src/frontend/frontend.py:663
- frontend -> transactionhistory  ·  business  ·  src/frontend/frontend.py:669
- frontend -> userservice  ·  business  ·  src/frontend/frontend.py:665（USERSERVICE_API_ADDR）；runtime 2026-08 實測
- istio-ingressgateway -> frontend  ·  control  ·  extras/istio/frontend-ingress.yaml:42 VirtualService frontend-ingress（gateways: frontend-gateway；:16 Gateway selector istio: ingressgateway）route destination host: frontend
- ledgerwriter -> balancereader  ·  business  ·  src/ledger/ledgerwriter/src/main/java/anthos/samples/bankofanthos/ledgerwriter/LedgerWriterController.java:86
- ledgerwriter -> ledger-db  ·  data  ·  kubernetes-manifests/ledger-writer.yaml + @Entity
- loadgenerator -> frontend  ·  control  ·  src/loadgenerator/Dockerfile:49 ENTRYPOINT locust --host="http://${FRONTEND_ADDR}"；FRONTEND_ADDR 的值在 src/loadgenerator/k8s/base/loadgenerator.yaml:50（host 在命令列參數裡，不在 locustfile.py）
- transactionhistory -> ledger-db  ·  data  ·  kubernetes-manifests/transaction-history.yaml
- userservice -> accounts-db  ·  data  ·  kubernetes-manifests/userservice.yaml + SQLAlchemy Table()；runtime TCP 5/5

Code2DFD 沒有畫出任何可計分的邊。

### ecommerce（directed）

對（Code2DFD 原始流向 → 對應後的邊）：
- favourite-service -> service-discovery  ·  原始 `favourite-service -> service-discovery`
- order-service -> service-discovery  ·  原始 `order-service -> service-discovery`
- cloud-config -> service-discovery  ·  原始 `cloud-config -> service-discovery`
- product-service -> service-discovery  ·  原始 `product-service -> service-discovery`
- shipping-service -> service-discovery  ·  原始 `shipping-service -> service-discovery`
- proxy-client -> service-discovery  ·  原始 `proxy-client -> service-discovery`
- user-service -> service-discovery  ·  原始 `user-service -> service-discovery`
- payment-service -> service-discovery  ·  原始 `payment-service -> service-discovery`
- api-gateway -> product-service  ·  原始 `api-gateway -> product-service`
- api-gateway -> favourite-service  ·  原始 `api-gateway -> favourite-service`
- api-gateway -> order-service  ·  原始 `api-gateway -> order-service`
- api-gateway -> proxy-client  ·  原始 `api-gateway -> proxy-client`
- api-gateway -> payment-service  ·  原始 `api-gateway -> payment-service`
- api-gateway -> shipping-service  ·  原始 `api-gateway -> shipping-service`
- api-gateway -> user-service  ·  原始 `api-gateway -> user-service`

錯（工具畫了、參考邊集沒有）：
- github.com -> cloud-config  ·  原始 `github-repository -> cloud-config`  ·  類別判定 external
- cloud-config -> product-service  ·  原始 `cloud-config -> product-service`  ·  類別判定 control
- cloud-config -> api-gateway  ·  原始 `cloud-config -> api-gateway`  ·  類別判定 control
- cloud-config -> shipping-service  ·  原始 `cloud-config -> shipping-service`  ·  類別判定 control
- cloud-config -> payment-service  ·  原始 `cloud-config -> payment-service`  ·  類別判定 control
- cloud-config -> favourite-service  ·  原始 `cloud-config -> favourite-service`  ·  類別判定 control
- cloud-config -> order-service  ·  原始 `cloud-config -> order-service`  ·  類別判定 control
- cloud-config -> user-service  ·  原始 `cloud-config -> user-service`  ·  類別判定 control
- cloud-config -> proxy-client  ·  原始 `cloud-config -> proxy-client`  ·  類別判定 control
- service-discovery -> api-gateway  ·  原始 `service-discovery -> api-gateway`  ·  類別判定 control

漏（參考邊集有、工具沒畫）：
- api-gateway -> cloud-config  ·  control  ·  api-gateway/src/main/resources/application.yml（每個服務都有同型設定） spring.config.import=configserver:（預設 localhost）
- api-gateway -> service-discovery  ·  control  ·  api-gateway/src/main/java/com/selimhorri/app/ApiGatewayApplication.java:8 @EnableEurekaClient；pom.xml 引 spring-cloud-starter-netflix-eureka-client（repo 內外都沒有 eureka.client.* 設定，位址是 Spring Cloud 隱含預設 localhost:8761；README:154 也只寫 localhost:8761/eureka；其餘 client 同型）
- cloud-config -> github.com  ·  external  ·  cloud-config/src/main/resources/application.yml（spring.cloud.config.server.git.uri）
- favourite-service -> cloud-config  ·  control  ·  同上
- favourite-service -> product-service  ·  business  ·  favourite-service/src/main/java/com/selimhorri/app/service/impl/FavouriteServiceImpl.java（RestTemplate + PRODUCT_SERVICE_API_URL）
- favourite-service -> user-service  ·  business  ·  favourite-service/src/main/java/com/selimhorri/app/service/impl/FavouriteServiceImpl.java（USER_SERVICE_API_URL）
- order-service -> cloud-config  ·  control  ·  同上
- order-service -> user-service  ·  business  ·  order-service/src/main/java/com/selimhorri/app/service/impl/CartServiceImpl.java（USER_SERVICE_API_URL）
- payment-service -> cloud-config  ·  control  ·  同上
- payment-service -> order-service  ·  business  ·  payment-service/src/main/java/com/selimhorri/app/service/impl/PaymentServiceImpl.java:38
- product-service -> cloud-config  ·  control  ·  同上
- proxy-client -> cloud-config  ·  control  ·  同上
- proxy-client -> favourite-service  ·  business  ·  proxy-client/src/main/java/com/selimhorri/app/business/favourite/service/FavouriteClientService.java:19
- proxy-client -> order-service  ·  business  ·  proxy-client/src/main/java/com/selimhorri/app/business/order/service/OrderClientService.java:19
- proxy-client -> payment-service  ·  business  ·  proxy-client/src/main/java/com/selimhorri/app/business/payment/service/PaymentClientService.java:19
- proxy-client -> product-service  ·  business  ·  proxy-client/src/main/java/com/selimhorri/app/business/product/service/ProductClientService.java:19
- proxy-client -> shipping-service  ·  business  ·  proxy-client/src/main/java/com/selimhorri/app/business/orderItem/service/OrderItemClientService.java:19
- proxy-client -> user-service  ·  business  ·  proxy-client/src/main/java/com/selimhorri/app/business/user/service/UserClientService.java:19 @FeignClient(name="USER-SERVICE")
- shipping-service -> cloud-config  ·  control  ·  同上
- shipping-service -> order-service  ·  business  ·  shipping-service/src/main/java/com/selimhorri/app/service/impl/OrderItemServiceImpl.java:42
- shipping-service -> product-service  ·  business  ·  shipping-service/src/main/java/com/selimhorri/app/service/impl/OrderItemServiceImpl.java:40
- user-service -> cloud-config  ·  control  ·  同上

### ewolff-k8s（directed）

對（Code2DFD 原始流向 → 對應後的邊）：
- order -> catalog  ·  原始 `order -> catalog`
- order -> customer  ·  原始 `order -> customer`

錯（工具畫了、參考邊集沒有）：
- order -> order  ·  原始 `order -> order`  ·  類別判定 business
- catalog -> customer  ·  原始 `catalog -> customer`  ·  類別判定 control
- catalog -> catalog  ·  原始 `catalog -> catalog`  ·  類別判定 control
- catalog -> order  ·  原始 `catalog -> order`  ·  類別判定 control

漏（參考邊集有、工具沒畫）：
- apache -> catalog  ·  control  ·  microservice-kubernetes-demo/apache/000-default.conf:17
- apache -> customer  ·  control  ·  microservice-kubernetes-demo/apache/000-default.conf:20
- apache -> order  ·  control  ·  README「Apache HTTP is configured as a reverse proxy」+ microservice-kubernetes-demo/apache/000-default.conf:14

### online-boutique（directed）

漏（參考邊集有、工具沒畫）：
- cartservice -> redis-cart  ·  data  ·  kubernetes-manifests/cartservice.yaml:50 REDIS_ADDR，值 "redis-cart:6379"
- checkoutservice -> cartservice  ·  business  ·  src/checkoutservice/main.go:113 CART_SERVICE_ADDR；kubernetes-manifests/checkoutservice.yaml:67
- checkoutservice -> currencyservice  ·  business  ·  src/checkoutservice/main.go:114 CURRENCY_SERVICE_ADDR；kubernetes-manifests/checkoutservice.yaml:65
- checkoutservice -> emailservice  ·  business  ·  src/checkoutservice/main.go:115 EMAIL_SERVICE_ADDR；kubernetes-manifests/checkoutservice.yaml:63
- checkoutservice -> paymentservice  ·  business  ·  src/checkoutservice/main.go:116 PAYMENT_SERVICE_ADDR；kubernetes-manifests/checkoutservice.yaml:61
- checkoutservice -> productcatalogservice  ·  business  ·  src/checkoutservice/main.go:112 PRODUCT_CATALOG_SERVICE_ADDR；kubernetes-manifests/checkoutservice.yaml:57
- checkoutservice -> shippingservice  ·  business  ·  src/checkoutservice/main.go:111 SHIPPING_SERVICE_ADDR；kubernetes-manifests/checkoutservice.yaml:59
- frontend -> adservice  ·  business  ·  src/frontend/main.go:138 mustMapEnv(&svc.adSvcAddr, "AD_SERVICE_ADDR")；值在 kubernetes-manifests/frontend.yaml:82 value: "adservice:9555"
- frontend -> cartservice  ·  business  ·  src/frontend/main.go:134 CART_SERVICE_ADDR；kubernetes-manifests/frontend.yaml:74 value: "cartservice:7070"
- frontend -> checkoutservice  ·  business  ·  src/frontend/main.go:136 CHECKOUT_SERVICE_ADDR；kubernetes-manifests/frontend.yaml:80 value: "checkoutservice:5050"
- frontend -> currencyservice  ·  business  ·  src/frontend/main.go:133 CURRENCY_SERVICE_ADDR；kubernetes-manifests/frontend.yaml:72 value: "currencyservice:7000"
- frontend -> productcatalogservice  ·  business  ·  src/frontend/main.go:132 PRODUCT_CATALOG_SERVICE_ADDR；kubernetes-manifests/frontend.yaml:70 value: "productcatalogservice:3550"
- frontend -> recommendationservice  ·  business  ·  src/frontend/main.go:135 RECOMMENDATION_SERVICE_ADDR；kubernetes-manifests/frontend.yaml:76 value: "recommendationservice:8080"
- frontend -> shippingservice  ·  business  ·  src/frontend/main.go:137 SHIPPING_SERVICE_ADDR；kubernetes-manifests/frontend.yaml:78 value: "shippingservice:50051"
- frontend -> shoppingassistantservice  ·  business  ·  src/frontend/main.go:139 mustMapEnv(&svc.shoppingAssistantSvcAddr, "SHOPPING_ASSISTANT_SERVICE_ADDR")；值在 kubernetes-manifests/frontend.yaml:84 value: "shoppingassistantservice:80"（2026-09-26 補：README 的架構圖沒畫這個服務，照圖標註時漏了，是工具從 manifest 抓到的）
- istio-ingressgateway -> frontend  ·  control  ·  istio-manifests/frontend-gateway.yaml:42 VirtualService frontend-ingress（gateways: frontend-gateway；:16 Gateway selector istio: ingressgateway）route destination host: frontend
- loadgenerator -> frontend  ·  control  ·  kubernetes-manifests/loadgenerator.yaml:82 FRONTEND_ADDR，值 "frontend:80"（locust 的 --host 由它組成，不在 locustfile.py 裡）
- recommendationservice -> productcatalogservice  ·  business  ·  src/recommendationservice/recommendation_server.py:131；kubernetes-manifests/recommendationservice.yaml:60 PRODUCT_CATALOG_SERVICE_ADDR

Code2DFD 沒有畫出任何可計分的邊。

### piggymetrics（directed）

對（Code2DFD 原始流向 → 對應後的邊）：
- notification-service -> registry  ·  原始 `notification-service -> registry`
- statistics-service -> registry  ·  原始 `statistics-service -> registry`
- account-service -> registry  ·  原始 `account-service -> registry`
- turbine-stream-service -> registry  ·  原始 `turbine-stream-service -> registry`
- auth-service -> registry  ·  原始 `auth-service -> registry`
- gateway -> statistics-service  ·  原始 `gateway -> statistics-service`
- gateway -> notification-service  ·  原始 `gateway -> notification-service`
- gateway -> auth-service  ·  原始 `gateway -> auth-service`
- gateway -> account-service  ·  原始 `gateway -> account-service`
- statistics-service -> rabbitmq  ·  原始 `statistics-service -> rabbitmq`
- account-service -> rabbitmq  ·  原始 `account-service -> rabbitmq`
- notification-service -> rabbitmq  ·  原始 `notification-service -> rabbitmq`
- notification-service -> smtp.gmail.com  ·  原始 `notification-service -> mail-server`

錯（工具畫了、參考邊集沒有）：
- config -> statistics-service  ·  原始 `config -> statistics-service`  ·  類別判定 control
- config -> account-service  ·  原始 `config -> account-service`  ·  類別判定 control
- config -> notification-service  ·  原始 `config -> notification-service`  ·  類別判定 control
- config -> turbine-stream-service  ·  原始 `config -> turbine-stream-service`  ·  類別判定 control
- config -> registry  ·  原始 `config -> registry`  ·  類別判定 control
- config -> monitoring  ·  原始 `config -> monitoring`  ·  類別判定 control
- config -> auth-service  ·  原始 `config -> auth-service`  ·  類別判定 control
- config -> gateway  ·  原始 `config -> gateway`  ·  類別判定 control
- statistics-mongodb -> statistics-service  ·  原始 `statistics-mongodb -> statistics-service`  ·  類別判定 data
- account-mongodb -> account-service  ·  原始 `account-mongodb -> account-service`  ·  類別判定 data
- notification-mongodb -> notification-service  ·  原始 `notification-mongodb -> notification-service`  ·  類別判定 data
- auth-mongodb -> auth-service  ·  原始 `auth-mongodb -> auth-service`  ·  類別判定 data
- registry -> gateway  ·  原始 `registry -> gateway`  ·  類別判定 control
- auth-service -> statistics-service  ·  原始 `auth-service -> statistics-service`  ·  類別判定 business
- auth-service -> account-service  ·  原始 `auth-service -> account-service`  ·  類別判定 business
- auth-service -> notification-service  ·  原始 `auth-service -> notification-service`  ·  類別判定 business
- turbine-stream-service -> monitoring  ·  原始 `turbine-stream-service -> monitoring`  ·  類別判定 control
- rabbitmq -> turbine-stream-service  ·  原始 `rabbitmq -> turbine-stream-service`  ·  類別判定 data
- api.exchangeratesapi.io -> statistics-service  ·  原始 `external-website -> statistics-service`  ·  類別判定 external

漏（參考邊集有、工具沒畫）：
- account-service -> account-mongodb  ·  data  ·  README「Each microservice has its own database … MongoDB」+ config/src/main/resources/shared/account-service.yml spring.data.mongodb.host
- account-service -> auth-service  ·  business  ·  account-service/src/main/java/com/piggymetrics/account/client/AuthServiceClient.java:9 + config/src/main/resources/shared/account-service.yml accessTokenUri
- account-service -> config  ·  control  ·  account-service/src/main/resources/bootstrap.yml spring.cloud.config.uri
- account-service -> statistics-service  ·  business  ·  account-service/src/main/java/com/piggymetrics/account/client/StatisticsServiceClient.java:10
- auth-service -> auth-mongodb  ·  data  ·  config/src/main/resources/shared/auth-service.yml
- auth-service -> config  ·  control  ·  auth-service/src/main/resources/bootstrap.yml:6 spring.cloud.config.uri: http://config:8888
- gateway -> config  ·  control  ·  gateway/src/main/resources/bootstrap.yml:6 spring.cloud.config.uri: http://config:8888
- gateway -> registry  ·  control  ·  同上
- monitoring -> config  ·  control  ·  monitoring/src/main/resources/bootstrap.yml:6 spring.cloud.config.uri: http://config:8888
- notification-service -> account-service  ·  business  ·  notification-service/src/main/java/com/piggymetrics/notification/client/AccountServiceClient.java:9
- notification-service -> auth-service  ·  business  ·  config/src/main/resources/shared/notification-service.yml security.oauth2.client.accessTokenUri
- notification-service -> config  ·  control  ·  notification-service/src/main/resources/bootstrap.yml
- notification-service -> notification-mongodb  ·  data  ·  config/src/main/resources/shared/notification-service.yml
- registry -> config  ·  control  ·  registry/src/main/resources/bootstrap.yml
- statistics-service -> api.exchangeratesapi.io  ·  external  ·  config/src/main/resources/shared/statistics-service.yml rates.url + ExchangeRatesClient.java:10
- statistics-service -> auth-service  ·  business  ·  config/src/main/resources/shared/statistics-service.yml security.oauth2.client.accessTokenUri
- statistics-service -> config  ·  control  ·  statistics-service/src/main/resources/bootstrap.yml
- statistics-service -> statistics-mongodb  ·  data  ·  config/src/main/resources/shared/statistics-service.yml
- turbine-stream-service -> config  ·  control  ·  turbine-stream-service/src/main/resources/bootstrap.yml
- turbine-stream-service -> rabbitmq  ·  data  ·  turbine-stream-service/pom.xml spring-cloud-starter-stream-rabbit（consumer）

### robot-shop（directed）

漏（參考邊集有、工具沒畫）：
- cart -> catalogue  ·  business  ·  cart/server.js:362 request('http://' + catalogueHost + ':8080/product/')
- cart -> redis  ·  data  ·  cart/server.js:390 redis.createClient
- catalogue -> mongodb  ·  data  ·  catalogue/server.js:157
- dispatch -> rabbitmq  ·  data  ·  dispatch/main.go（consumer）
- istio-ingressgateway -> web  ·  control  ·  K8s/Istio/gateway.yaml:30 VirtualService robotshop（gateways: robotshop-gateway；:3 Gateway selector istio: ingressgateway）route destination host: web.robot-shop.svc.cluster.local
- load -> web  ·  control  ·  docker-compose-load.yaml HOST=http://web:8080
- payment -> cart  ·  business  ·  payment/payment.py:116 http://{cart}:8080/cart/
- payment -> paypal.com  ·  external  ·  payment/payment.py:26 PAYMENT_GATEWAY
- payment -> rabbitmq  ·  data  ·  payment/rabbitmq.py:6 AMQP_HOST
- payment -> user  ·  business  ·  payment/payment.py:64 http://{user}:8080/check/
- ratings -> catalogue  ·  business  ·  ratings/html/src/Service/CatalogueService.php:27 sprintf('%s/product/%s', $this->catalogueUrl)（host 由 ratings/html/src/Kernel.php:76 的 getenv('CATALOGUE_URL') ?: 'http://catalogue:8080' 注入；repo 沒有 config/services.yaml）
- ratings -> mysql  ·  data  ·  ratings/html/src/Database.php（mysql）
- shipping -> cart  ·  business  ·  shipping/src/main/java/com/instana/robotshop/shipping/Controller.java:24 String.format("http://%s/shipping/", getenv("CART_ENDPOINT","cart"))
- shipping -> mysql  ·  data  ·  shipping/src/main/java/com/instana/robotshop/shipping/JpaConfig.java:16 jdbc:mysql://mysql/cities
- user -> mongodb  ·  data  ·  user/server.js:272 mongodb://mongodb:27017/users
- user -> redis  ·  data  ·  user/server.js:258
- web -> cart  ·  control  ·  web/default.conf.template:69
- web -> catalogue  ·  control  ·  web/default.conf.template:61 proxy_pass
- web -> payment  ·  control  ·  web/default.conf.template:77
- web -> ratings  ·  control  ·  web/default.conf.template:81
- web -> shipping  ·  control  ·  web/default.conf.template:73
- web -> user  ·  control  ·  web/default.conf.template:65

Code2DFD 沒有畫出任何可計分的邊。

### teastore（directed）

漏（參考邊集有、工具沒畫）：
- teastore-auth -> teastore-persistence  ·  business  ·  services/tools.descartes.teastore.auth/src/main/java/tools/descartes/teastore/auth/rest/AuthUserActionsRest.java:96 sendEntityForCreation(Service.PERSISTENCE（auth 內 5 處）；目標由 registry 執行期解析
- teastore-auth -> teastore-registry  ·  control  ·  同上
- teastore-image -> teastore-persistence  ·  business  ·  services/tools.descartes.teastore.image/src/main/java/tools/descartes/teastore/image/setup/SetupController.java:158 loadBalanceRESTOperation(Service.PERSISTENCE（image 內 5 處）；目標由 registry 執行期解析
- teastore-image -> teastore-registry  ·  control  ·  同上
- teastore-persistence -> teastore-db  ·  data  ·  GET_STARTED「DB_HOST … only needed for persistence service」+ persistence/…/domain/*.java @Entity
- teastore-persistence -> teastore-registry  ·  control  ·  同上
- teastore-recommender -> teastore-persistence  ·  business  ·  services/tools.descartes.teastore.recommender/src/main/java/tools/descartes/teastore/recommender/servlet/TrainingSynchronizer.java:138 loadBalanceRESTOperation(Service.PERSISTENCE（recommender 內 6 處）；目標由 registry 執行期解析
- teastore-recommender -> teastore-registry  ·  control  ·  同上
- teastore-webui -> teastore-auth  ·  business  ·  services/tools.descartes.teastore.webui/src/main/java/tools/descartes/teastore/webui/servlet/StatusServlet.java:71 Service.AUTH（webui 內 2 處）；業務呼叫在共用模組 utilities/tools.descartes.teastore.registryclient/src/main/java/tools/descartes/teastore/registryclient/rest/LoadBalancedStoreOperations.java:56 對 Service.AUTH 發 REST，目標由 registry 執行期解析
- teastore-webui -> teastore-image  ·  business  ·  services/tools.descartes.teastore.webui/src/main/java/tools/descartes/teastore/webui/servlet/StatusServlet.java:110 multicastRESTOperation(Service.IMAGE（webui 內 3 處）；目標由 registry 執行期解析
- teastore-webui -> teastore-persistence  ·  business  ·  services/tools.descartes.teastore.webui/src/main/java/tools/descartes/teastore/webui/servlet/DataBaseActionServlet.java:67 loadBalanceRESTOperation(Service.PERSISTENCE（webui 內 21 處）；目標由 registry 執行期解析
- teastore-webui -> teastore-recommender  ·  business  ·  services/tools.descartes.teastore.webui/src/main/java/tools/descartes/teastore/webui/servlet/DataBaseActionServlet.java:84 multicastRESTOperation(Service.RECOMMENDER（webui 內 4 處）；目標由 registry 執行期解析
- teastore-webui -> teastore-registry  ·  control  ·  GET_STARTED「Services register at a separate simple registry」；REGISTRY_HOST env

Code2DFD 沒有畫出任何可計分的邊。
## 逐條清單（undirected）

### bank-of-anthos（undirected）

漏（參考邊集有、工具沒畫）：
- contacts -> accounts-db  ·  data  ·  kubernetes-manifests/contacts.yaml
- userservice -> accounts-db  ·  data  ·  kubernetes-manifests/userservice.yaml + SQLAlchemy Table()；runtime TCP 5/5
- frontend -> balancereader  ·  business  ·  src/frontend/frontend.py:667
- balancereader -> ledger-db  ·  data  ·  kubernetes-manifests/balance-reader.yaml
- ledgerwriter -> balancereader  ·  business  ·  src/ledger/ledgerwriter/src/main/java/anthos/samples/bankofanthos/ledgerwriter/LedgerWriterController.java:86
- frontend -> contacts  ·  business  ·  src/frontend/frontend.py:672
- istio-ingressgateway -> frontend  ·  control  ·  extras/istio/frontend-ingress.yaml:42 VirtualService frontend-ingress（gateways: frontend-gateway；:16 Gateway selector istio: ingressgateway）route destination host: frontend
- frontend -> ledgerwriter  ·  business  ·  src/frontend/frontend.py:663
- loadgenerator -> frontend  ·  control  ·  src/loadgenerator/Dockerfile:49 ENTRYPOINT locust --host="http://${FRONTEND_ADDR}"；FRONTEND_ADDR 的值在 src/loadgenerator/k8s/base/loadgenerator.yaml:50（host 在命令列參數裡，不在 locustfile.py）
- frontend -> transactionhistory  ·  business  ·  src/frontend/frontend.py:669
- frontend -> userservice  ·  business  ·  src/frontend/frontend.py:665（USERSERVICE_API_ADDR）；runtime 2026-08 實測
- ledgerwriter -> ledger-db  ·  data  ·  kubernetes-manifests/ledger-writer.yaml + @Entity
- transactionhistory -> ledger-db  ·  data  ·  kubernetes-manifests/transaction-history.yaml

Code2DFD 沒有畫出任何可計分的邊。

### ecommerce（undirected）

對（Code2DFD 原始流向 → 對應後的邊）：
- cloud-config -> github.com  ·  原始 `github-repository -> cloud-config`
- product-service -> cloud-config  ·  原始 `cloud-config -> product-service`
- api-gateway -> cloud-config  ·  原始 `cloud-config -> api-gateway`
- shipping-service -> cloud-config  ·  原始 `cloud-config -> shipping-service`
- payment-service -> cloud-config  ·  原始 `cloud-config -> payment-service`
- favourite-service -> cloud-config  ·  原始 `cloud-config -> favourite-service`
- order-service -> cloud-config  ·  原始 `cloud-config -> order-service`
- user-service -> cloud-config  ·  原始 `cloud-config -> user-service`
- proxy-client -> cloud-config  ·  原始 `cloud-config -> proxy-client`
- favourite-service -> service-discovery  ·  原始 `favourite-service -> service-discovery`
- order-service -> service-discovery  ·  原始 `order-service -> service-discovery`
- cloud-config -> service-discovery  ·  原始 `cloud-config -> service-discovery`
- product-service -> service-discovery  ·  原始 `product-service -> service-discovery`
- shipping-service -> service-discovery  ·  原始 `shipping-service -> service-discovery`
- proxy-client -> service-discovery  ·  原始 `proxy-client -> service-discovery`
- api-gateway -> service-discovery  ·  原始 `service-discovery -> api-gateway`
- user-service -> service-discovery  ·  原始 `user-service -> service-discovery`
- payment-service -> service-discovery  ·  原始 `payment-service -> service-discovery`
- api-gateway -> product-service  ·  原始 `api-gateway -> product-service`
- api-gateway -> favourite-service  ·  原始 `api-gateway -> favourite-service`
- api-gateway -> order-service  ·  原始 `api-gateway -> order-service`
- api-gateway -> proxy-client  ·  原始 `api-gateway -> proxy-client`
- api-gateway -> payment-service  ·  原始 `api-gateway -> payment-service`
- api-gateway -> shipping-service  ·  原始 `api-gateway -> shipping-service`
- api-gateway -> user-service  ·  原始 `api-gateway -> user-service`

漏（參考邊集有、工具沒畫）：
- favourite-service -> product-service  ·  business  ·  favourite-service/src/main/java/com/selimhorri/app/service/impl/FavouriteServiceImpl.java（RestTemplate + PRODUCT_SERVICE_API_URL）
- proxy-client -> favourite-service  ·  business  ·  proxy-client/src/main/java/com/selimhorri/app/business/favourite/service/FavouriteClientService.java:19
- favourite-service -> user-service  ·  business  ·  favourite-service/src/main/java/com/selimhorri/app/service/impl/FavouriteServiceImpl.java（USER_SERVICE_API_URL）
- payment-service -> order-service  ·  business  ·  payment-service/src/main/java/com/selimhorri/app/service/impl/PaymentServiceImpl.java:38
- proxy-client -> order-service  ·  business  ·  proxy-client/src/main/java/com/selimhorri/app/business/order/service/OrderClientService.java:19
- shipping-service -> order-service  ·  business  ·  shipping-service/src/main/java/com/selimhorri/app/service/impl/OrderItemServiceImpl.java:42
- order-service -> user-service  ·  business  ·  order-service/src/main/java/com/selimhorri/app/service/impl/CartServiceImpl.java（USER_SERVICE_API_URL）
- proxy-client -> payment-service  ·  business  ·  proxy-client/src/main/java/com/selimhorri/app/business/payment/service/PaymentClientService.java:19
- proxy-client -> product-service  ·  business  ·  proxy-client/src/main/java/com/selimhorri/app/business/product/service/ProductClientService.java:19
- shipping-service -> product-service  ·  business  ·  shipping-service/src/main/java/com/selimhorri/app/service/impl/OrderItemServiceImpl.java:40
- proxy-client -> shipping-service  ·  business  ·  proxy-client/src/main/java/com/selimhorri/app/business/orderItem/service/OrderItemClientService.java:19
- proxy-client -> user-service  ·  business  ·  proxy-client/src/main/java/com/selimhorri/app/business/user/service/UserClientService.java:19 @FeignClient(name="USER-SERVICE")

### ewolff-k8s（undirected）

對（Code2DFD 原始流向 → 對應後的邊）：
- order -> catalog  ·  原始 `order -> catalog`
- order -> customer  ·  原始 `order -> customer`

錯（工具畫了、參考邊集沒有）：
- order -> order  ·  原始 `order -> order`  ·  類別判定 business
- catalog -> customer  ·  原始 `catalog -> customer`  ·  類別判定 control
- catalog -> catalog  ·  原始 `catalog -> catalog`  ·  類別判定 control

漏（參考邊集有、工具沒畫）：
- apache -> catalog  ·  control  ·  microservice-kubernetes-demo/apache/000-default.conf:17
- apache -> customer  ·  control  ·  microservice-kubernetes-demo/apache/000-default.conf:20
- apache -> order  ·  control  ·  README「Apache HTTP is configured as a reverse proxy」+ microservice-kubernetes-demo/apache/000-default.conf:14

### online-boutique（undirected）

漏（參考邊集有、工具沒畫）：
- frontend -> adservice  ·  business  ·  src/frontend/main.go:138 mustMapEnv(&svc.adSvcAddr, "AD_SERVICE_ADDR")；值在 kubernetes-manifests/frontend.yaml:82 value: "adservice:9555"
- checkoutservice -> cartservice  ·  business  ·  src/checkoutservice/main.go:113 CART_SERVICE_ADDR；kubernetes-manifests/checkoutservice.yaml:67
- frontend -> cartservice  ·  business  ·  src/frontend/main.go:134 CART_SERVICE_ADDR；kubernetes-manifests/frontend.yaml:74 value: "cartservice:7070"
- cartservice -> redis-cart  ·  data  ·  kubernetes-manifests/cartservice.yaml:50 REDIS_ADDR，值 "redis-cart:6379"
- checkoutservice -> currencyservice  ·  business  ·  src/checkoutservice/main.go:114 CURRENCY_SERVICE_ADDR；kubernetes-manifests/checkoutservice.yaml:65
- checkoutservice -> emailservice  ·  business  ·  src/checkoutservice/main.go:115 EMAIL_SERVICE_ADDR；kubernetes-manifests/checkoutservice.yaml:63
- frontend -> checkoutservice  ·  business  ·  src/frontend/main.go:136 CHECKOUT_SERVICE_ADDR；kubernetes-manifests/frontend.yaml:80 value: "checkoutservice:5050"
- checkoutservice -> paymentservice  ·  business  ·  src/checkoutservice/main.go:116 PAYMENT_SERVICE_ADDR；kubernetes-manifests/checkoutservice.yaml:61
- checkoutservice -> productcatalogservice  ·  business  ·  src/checkoutservice/main.go:112 PRODUCT_CATALOG_SERVICE_ADDR；kubernetes-manifests/checkoutservice.yaml:57
- checkoutservice -> shippingservice  ·  business  ·  src/checkoutservice/main.go:111 SHIPPING_SERVICE_ADDR；kubernetes-manifests/checkoutservice.yaml:59
- frontend -> currencyservice  ·  business  ·  src/frontend/main.go:133 CURRENCY_SERVICE_ADDR；kubernetes-manifests/frontend.yaml:72 value: "currencyservice:7000"
- istio-ingressgateway -> frontend  ·  control  ·  istio-manifests/frontend-gateway.yaml:42 VirtualService frontend-ingress（gateways: frontend-gateway；:16 Gateway selector istio: ingressgateway）route destination host: frontend
- loadgenerator -> frontend  ·  control  ·  kubernetes-manifests/loadgenerator.yaml:82 FRONTEND_ADDR，值 "frontend:80"（locust 的 --host 由它組成，不在 locustfile.py 裡）
- frontend -> productcatalogservice  ·  business  ·  src/frontend/main.go:132 PRODUCT_CATALOG_SERVICE_ADDR；kubernetes-manifests/frontend.yaml:70 value: "productcatalogservice:3550"
- frontend -> recommendationservice  ·  business  ·  src/frontend/main.go:135 RECOMMENDATION_SERVICE_ADDR；kubernetes-manifests/frontend.yaml:76 value: "recommendationservice:8080"
- frontend -> shippingservice  ·  business  ·  src/frontend/main.go:137 SHIPPING_SERVICE_ADDR；kubernetes-manifests/frontend.yaml:78 value: "shippingservice:50051"
- frontend -> shoppingassistantservice  ·  business  ·  src/frontend/main.go:139 mustMapEnv(&svc.shoppingAssistantSvcAddr, "SHOPPING_ASSISTANT_SERVICE_ADDR")；值在 kubernetes-manifests/frontend.yaml:84 value: "shoppingassistantservice:80"（2026-09-26 補：README 的架構圖沒畫這個服務，照圖標註時漏了，是工具從 manifest 抓到的）
- recommendationservice -> productcatalogservice  ·  business  ·  src/recommendationservice/recommendation_server.py:131；kubernetes-manifests/recommendationservice.yaml:60 PRODUCT_CATALOG_SERVICE_ADDR

Code2DFD 沒有畫出任何可計分的邊。

### piggymetrics（undirected）

對（Code2DFD 原始流向 → 對應後的邊）：
- statistics-service -> config  ·  原始 `config -> statistics-service`
- account-service -> config  ·  原始 `config -> account-service`
- notification-service -> config  ·  原始 `config -> notification-service`
- turbine-stream-service -> config  ·  原始 `config -> turbine-stream-service`
- registry -> config  ·  原始 `config -> registry`
- monitoring -> config  ·  原始 `config -> monitoring`
- auth-service -> config  ·  原始 `config -> auth-service`
- gateway -> config  ·  原始 `config -> gateway`
- statistics-service -> statistics-mongodb  ·  原始 `statistics-mongodb -> statistics-service`
- account-service -> account-mongodb  ·  原始 `account-mongodb -> account-service`
- notification-service -> notification-mongodb  ·  原始 `notification-mongodb -> notification-service`
- auth-service -> auth-mongodb  ·  原始 `auth-mongodb -> auth-service`
- notification-service -> registry  ·  原始 `notification-service -> registry`
- statistics-service -> registry  ·  原始 `statistics-service -> registry`
- account-service -> registry  ·  原始 `account-service -> registry`
- turbine-stream-service -> registry  ·  原始 `turbine-stream-service -> registry`
- gateway -> registry  ·  原始 `registry -> gateway`
- auth-service -> registry  ·  原始 `auth-service -> registry`
- gateway -> statistics-service  ·  原始 `gateway -> statistics-service`
- gateway -> notification-service  ·  原始 `gateway -> notification-service`
- gateway -> auth-service  ·  原始 `gateway -> auth-service`
- gateway -> account-service  ·  原始 `gateway -> account-service`
- statistics-service -> auth-service  ·  原始 `auth-service -> statistics-service`
- account-service -> auth-service  ·  原始 `auth-service -> account-service`
- notification-service -> auth-service  ·  原始 `auth-service -> notification-service`
- turbine-stream-service -> rabbitmq  ·  原始 `rabbitmq -> turbine-stream-service`
- statistics-service -> rabbitmq  ·  原始 `statistics-service -> rabbitmq`
- account-service -> rabbitmq  ·  原始 `account-service -> rabbitmq`
- notification-service -> rabbitmq  ·  原始 `notification-service -> rabbitmq`
- statistics-service -> api.exchangeratesapi.io  ·  原始 `external-website -> statistics-service`
- notification-service -> smtp.gmail.com  ·  原始 `notification-service -> mail-server`

錯（工具畫了、參考邊集沒有）：
- monitoring -> turbine-stream-service  ·  原始 `turbine-stream-service -> monitoring`  ·  類別判定 control

漏（參考邊集有、工具沒畫）：
- notification-service -> account-service  ·  business  ·  notification-service/src/main/java/com/piggymetrics/notification/client/AccountServiceClient.java:9
- account-service -> statistics-service  ·  business  ·  account-service/src/main/java/com/piggymetrics/account/client/StatisticsServiceClient.java:10

### robot-shop（undirected）

漏（參考邊集有、工具沒畫）：
- cart -> catalogue  ·  business  ·  cart/server.js:362 request('http://' + catalogueHost + ':8080/product/')
- payment -> cart  ·  business  ·  payment/payment.py:116 http://{cart}:8080/cart/
- cart -> redis  ·  data  ·  cart/server.js:390 redis.createClient
- shipping -> cart  ·  business  ·  shipping/src/main/java/com/instana/robotshop/shipping/Controller.java:24 String.format("http://%s/shipping/", getenv("CART_ENDPOINT","cart"))
- web -> cart  ·  control  ·  web/default.conf.template:69
- catalogue -> mongodb  ·  data  ·  catalogue/server.js:157
- ratings -> catalogue  ·  business  ·  ratings/html/src/Service/CatalogueService.php:27 sprintf('%s/product/%s', $this->catalogueUrl)（host 由 ratings/html/src/Kernel.php:76 的 getenv('CATALOGUE_URL') ?: 'http://catalogue:8080' 注入；repo 沒有 config/services.yaml）
- web -> catalogue  ·  control  ·  web/default.conf.template:61 proxy_pass
- dispatch -> rabbitmq  ·  data  ·  dispatch/main.go（consumer）
- istio-ingressgateway -> web  ·  control  ·  K8s/Istio/gateway.yaml:30 VirtualService robotshop（gateways: robotshop-gateway；:3 Gateway selector istio: ingressgateway）route destination host: web.robot-shop.svc.cluster.local
- load -> web  ·  control  ·  docker-compose-load.yaml HOST=http://web:8080
- user -> mongodb  ·  data  ·  user/server.js:272 mongodb://mongodb:27017/users
- ratings -> mysql  ·  data  ·  ratings/html/src/Database.php（mysql）
- shipping -> mysql  ·  data  ·  shipping/src/main/java/com/instana/robotshop/shipping/JpaConfig.java:16 jdbc:mysql://mysql/cities
- payment -> paypal.com  ·  external  ·  payment/payment.py:26 PAYMENT_GATEWAY
- payment -> rabbitmq  ·  data  ·  payment/rabbitmq.py:6 AMQP_HOST
- payment -> user  ·  business  ·  payment/payment.py:64 http://{user}:8080/check/
- web -> payment  ·  control  ·  web/default.conf.template:77
- web -> ratings  ·  control  ·  web/default.conf.template:81
- user -> redis  ·  data  ·  user/server.js:258
- web -> shipping  ·  control  ·  web/default.conf.template:73
- web -> user  ·  control  ·  web/default.conf.template:65

Code2DFD 沒有畫出任何可計分的邊。

### teastore（undirected）

漏（參考邊集有、工具沒畫）：
- teastore-auth -> teastore-persistence  ·  business  ·  services/tools.descartes.teastore.auth/src/main/java/tools/descartes/teastore/auth/rest/AuthUserActionsRest.java:96 sendEntityForCreation(Service.PERSISTENCE（auth 內 5 處）；目標由 registry 執行期解析
- teastore-auth -> teastore-registry  ·  control  ·  同上
- teastore-webui -> teastore-auth  ·  business  ·  services/tools.descartes.teastore.webui/src/main/java/tools/descartes/teastore/webui/servlet/StatusServlet.java:71 Service.AUTH（webui 內 2 處）；業務呼叫在共用模組 utilities/tools.descartes.teastore.registryclient/src/main/java/tools/descartes/teastore/registryclient/rest/LoadBalancedStoreOperations.java:56 對 Service.AUTH 發 REST，目標由 registry 執行期解析
- teastore-persistence -> teastore-db  ·  data  ·  GET_STARTED「DB_HOST … only needed for persistence service」+ persistence/…/domain/*.java @Entity
- teastore-image -> teastore-persistence  ·  business  ·  services/tools.descartes.teastore.image/src/main/java/tools/descartes/teastore/image/setup/SetupController.java:158 loadBalanceRESTOperation(Service.PERSISTENCE（image 內 5 處）；目標由 registry 執行期解析
- teastore-image -> teastore-registry  ·  control  ·  同上
- teastore-webui -> teastore-image  ·  business  ·  services/tools.descartes.teastore.webui/src/main/java/tools/descartes/teastore/webui/servlet/StatusServlet.java:110 multicastRESTOperation(Service.IMAGE（webui 內 3 處）；目標由 registry 執行期解析
- teastore-recommender -> teastore-persistence  ·  business  ·  services/tools.descartes.teastore.recommender/src/main/java/tools/descartes/teastore/recommender/servlet/TrainingSynchronizer.java:138 loadBalanceRESTOperation(Service.PERSISTENCE（recommender 內 6 處）；目標由 registry 執行期解析
- teastore-persistence -> teastore-registry  ·  control  ·  同上
- teastore-webui -> teastore-persistence  ·  business  ·  services/tools.descartes.teastore.webui/src/main/java/tools/descartes/teastore/webui/servlet/DataBaseActionServlet.java:67 loadBalanceRESTOperation(Service.PERSISTENCE（webui 內 21 處）；目標由 registry 執行期解析
- teastore-recommender -> teastore-registry  ·  control  ·  同上
- teastore-webui -> teastore-recommender  ·  business  ·  services/tools.descartes.teastore.webui/src/main/java/tools/descartes/teastore/webui/servlet/DataBaseActionServlet.java:84 multicastRESTOperation(Service.RECOMMENDER（webui 內 4 處）；目標由 registry 執行期解析
- teastore-webui -> teastore-registry  ·  control  ·  GET_STARTED「Services register at a separate simple registry」；REGISTRY_HOST env

Code2DFD 沒有畫出任何可計分的邊。

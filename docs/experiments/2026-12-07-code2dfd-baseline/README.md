# Code2DFD 工具基線（COMPSAC RQ1 的對照組）

回應審稿人會問的「為什麼只跟 LLM 比、不跟現有的靜態重建工具比」。把 **Code2DFD**（Schneider & Scandariato, JSS 2023，*Automatic Extraction of Security-Rich Dataflow Diagrams for Microservice Applications written in Java*）跑在 DepWeaver 泛化驗證的七個系統上，把它的 DFD 資料流對應成服務→服務的邊，用 **跟 DepWeaver 靜態層完全一樣的計分規則**（`GeneralizationScoreTest`）對同一份參考邊集計分。這份實驗沒有重跑 DepWeaver；DepWeaver 的數字取自 `docs/generalization/scores.md`（七系統 P/R 全部 1.00）。

## 跑了什麼

| 項目 | 內容 |
|---|---|
| 工具 | https://github.com/tuhh-softsec/code2DFD，分支 `main`，commit **`c65b4a081ed2ca1618319e5dabf9ecf590988059`**（2024-10-27 "fix: safeguarad against non-int port"） |
| clone 位置 | `~/Documents/depweaver-eval/external-tools/code2DFD`（新建的空目錄，程式碼未修改） |
| Python | `/usr/local/bin/python3.11`（3.11.6）建的 venv：`~/Documents/depweaver-eval/external-tools/venv`。**3.13 不行**：`PyYAML==6.0` 在 3.13 上無法建置（Cython 3 的 `cython_sources` 錯誤），所以退回 3.11 用現成 wheel |
| 套件 | `requirements.txt` 全部照裝（Flask 2.1.2、plantuml 0.3.0、PyYAML 6.0、ruamel.base 1.0.0、PyDriller 2.6、lxml 5.3.0）；另外補裝 **`ruamel.yaml` 0.19.1 與 `six` 1.17.0**——程式碼有 import 但 requirements.txt 漏列，不裝會在啟動時 `ModuleNotFoundError`。完整清單在 `raw/venv-freeze.txt` |
| 指令 | `run_code2dfd.sh`（本資料夾）。每個系統一個設定檔 `raw/<name>/config.ini`（`[Repository] url = <本機路徑>`，技術清單照上游 `config/config.ini` 的預設八項），然後 `cd runs/<name> && venv/bin/python code2DFD/code2DFD.py --config_path runs/<name>.ini`。工具是從它自己目錄**之外**當子行程跑的，輸出落在 cwd 的 `code2DFD_output/` |
| 給它看的 repo | **不是**評估用的 checkout 本身，而是各 checkout 的本機 `git clone`（`external-tools/analysed_repositories/<repo>`）。原因：PyDriller 對本機路徑不會 clone，而是直接在那個目錄上 `git checkout -f <commit>` 再切回 HEAD；給它 checkout 會動到 checkout 的狀態。複本的 commit 與 checkout 相同（見下表），工作樹沒有任何本地修改（`git status --porcelain` 為空） |
| 原始輸出 | `raw/<name>/`：`*_json_architecture.json`（計分用）、`*_edges.json`、`*_results.txt`、`*_uml.txt`、`*_traceability.json`、CodeableModels `*.py`、`code2DFD.log`、`stdout.txt`、`config.ini`。PNG 沒有：工具要連 plantuml.com 才畫得出來，這台機器沒連上，工具自己印 "No connection to the PlantUML server possible" 後略過 |

### 執行時間（wall-clock，單執行緒，Apple Silicon 筆電）

| 系統 | repo 目錄 | commit | 秒 | exit |
|---|---|---|---|---|
| bank-of-anthos | bank-of-anthos | db35fea9 | 12 | 0 |
| ewolff-k8s | microservice-kubernetes | db3af1b3 | 3 | 0 |
| ecommerce | ecommerce-microservice-backend-app | 695a6d49 | 14 | 0 |
| piggymetrics | piggymetrics | 6bb2cf9d | 5 | 0 |
| teastore（完整技術清單） | TeaStore | 34b37f7e | 9 | **1（崩潰）** |
| online-boutique | microservices-demo | 38e7348e | 24 | 0 |
| robot-shop | robot-shop | 55292e21 | 33 | 0 |
| teastore（拿掉 HTML 擷取器重跑） | TeaStore | 34b37f7e | 41 | 0 |

八次合計 **141 秒**（七個系統第一輪 100 秒＋TeaStore 重跑 41 秒）。原始數字在 `timings.tsv`。

**TeaStore 的崩潰**：HTML 擷取器用 `grep` 全庫搜 `href` 再 `stdout.decode()`，TeaStore 的 `services/tools.descartes.teastore.webui/src/main/webapp/WEB-INF/pages/about.jsp` 是 ISO-8859 編碼，解碼就 `UnicodeDecodeError`（完整 traceback 在 `raw/teastore/stdout.txt`）。沒有改程式碼；改用設定檔把 `("HTML", "html")` 從技術清單拿掉重跑一次（`raw/teastore/without-html-extractor/`），計分用這一次。兩次都保留。

## 輸出怎麼對應到參考邊集（`map_and_score.py`）

計分邏輯逐條照 `src/test/java/ntou/soselab/chatops4msa/Service/DependencyAnalysis/Graph/GeneralizationScoreTest.java`：邊＝`source -> target` 字串、節點名要跟參考邊集的 id **完全相同**、`variant` 類不進分子分母（畫到 variant 的邊也不算對不算錯）、其餘畫了而參考邊集沒有的＝錯、參考邊集有而沒畫的＝漏；P＝對／(對＋錯)、R＝對／非 variant 參考邊、F1 調和平均。

對應規則**全部套在節點上、對兩邊一致，沒有手改任何一條邊**：

| 規則 | 內容 | 影響到的節點 |
|---|---|---|
| N1 | 節點名＝Code2DFD 的 `name`，去頭尾空白、轉小寫 | 全部（實際上 Code2DFD 已全是小寫） |
| N2 | 外部元件若帶 `URL` tagged value → 取 URL 的主機名；若帶 `Host` → 取該主機 | `github-repository`→`github.com`、`external-website`→`api.exchangeratesapi.io`、`mail-server`→`smtp.gmail.com`。參考邊集的外部目標一律用主機名，不這樣對應外部邊永遠對不上；用的只是 Code2DFD 自己記下的值 |
| N3 | 人類使用者（stereotype `user_stereotype` 的外部元件）在參考邊集裡沒有對應類別，碰到它的流**丟掉並另計**（表中「使用者流」欄） | ecommerce 2、ewolff 2、piggymetrics 2，共 6 條 |
| 自迴圈 | Code2DFD 畫的 `order -> order`、`catalog -> catalog` **保留、算錯**：那是工具自己的主張 | ewolff 2 條 |
| 沒改的 | TeaStore 的 Maven artifactId（`tools.descartes.teastore.webui` vs 參考邊集 `teastore-webui`）、robot-shop 的 `web-app`（參考邊集 `web`）、ecommerce 的 `zipkin-server`（參考邊集 `zipkin-container`）。這些節點在這次執行裡**都沒有任何流經過**，不需要規則，也就沒有為了它們發明規則。若日後有流經過，要補規則並重算 | — |

**方向有兩種算法，兩個都報**。Code2DFD 的箭頭是 DFD 的*資料流向*（`config -> account-service`：設定從 config server 流向客戶端；`account-mongodb -> account-service`：資料從 DB 流向服務；`github-repository -> cloud-config`），參考邊集是*呼叫端→被呼叫端*。所以：

- **directed**：方向必須相同，跟 DepWeaver 表 VI 的計分一模一樣。Code2DFD 所有 control／data 邊都會因為箭頭反向被判「錯＋漏」各一次。
- **undirected**：兩端配對不計方向（兩邊都先把 pair 正規化、去重）。這是給 DFD 工具的合理寬待：「config 把設定送給 account-service」和「account-service 去 config 拿設定」是同一條相依關係。**論文若要引用 Code2DFD 的數字，建議用 undirected 那組**，directed 當註腳，否則審稿人會說是計分規則在幫我們。

每條畫出的流也用 Code2DFD 自己的 `type`／`stereotype_instances` 判一個類別（`database_component`／`message_broker`→data；外部元件→external；`configuration_server`／`service_discovery`／`gateway`／`tracing_server`／`monitoring_*`／`web_server`／`web_application`→control；其餘→business），只用來填表的 per-class 欄，不影響對錯。

跑法：`python3 -I map_and_score.py`（Python 3.11+，只用標準庫），輸出 `results.csv`、`results.md`（含逐條對／錯／漏清單與出處）。

## 結果

### undirected（建議引用）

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
| **macro（七系統平均，沒畫＝P 0）** | | | | | | | | | **0.34** | **0.29** | **0.31** | | | | |
| **macro（只算有畫出邊的 3 個系統）** | | | | | | | | | **0.79** | **0.67** | **0.72** | | | | |

### directed（與表 VI 同規則）

| 系統 | 畫了 | 對 | 錯 | 漏 | 參考邊 | P | R | F1 |
|---|---|---|---|---|---|---|---|---|
| bank-of-anthos | 0 | 0 | 0 | 13 | 13 | — | 0.00 | 0.00 |
| ecommerce | 25 | 15 | 10 | 22 | 37 | 0.60 | 0.41 | 0.48 |
| ewolff-k8s | 6 | 2 | 4 | 3 | 5 | 0.33 | 0.40 | 0.36 |
| online-boutique | 0 | 0 | 0 | 18 | 18 | — | 0.00 | 0.00 |
| piggymetrics | 32 | 13 | 19 | 20 | 33 | 0.41 | 0.39 | 0.40 |
| robot-shop | 0 | 0 | 0 | 22 | 22 | — | 0.00 | 0.00 |
| teastore | 0 | 0 | 0 | 13 | 13 | — | 0.00 | 0.00 |
| **micro（總和）** | 63 | 30 | 33 | 111 | 141 | **0.48** | **0.21** | **0.29** |
| **macro（七系統平均，沒畫＝P 0）** | | | | | | **0.19** | **0.17** | **0.18** |
| **macro（只算有畫出邊的 3 個系統）** | | | | | | **0.45** | **0.40** | **0.42** |

對照：DepWeaver 靜態層在同七個系統、同參考邊集、directed 規則下 P/R 全部 1.00（`docs/generalization/scores.md`，141 條邊全對）。

macro 的慣例：沒畫出任何邊的系統 P 無定義，macro 平均時當 0 計（對 Code2DFD 偏嚴），所以同時列「只算有畫出邊的 3 個系統」那一列；論文要用哪一列請明講。

## 錯誤分析（每條一句，說 Code2DFD 為什麼會這樣）

Code2DFD 的服務來源只有三種：Maven 模組（`pom.xml`）、Gradle 模組、Docker Compose 裡**映像名在它的已知清單裡**（mongo、mysql、rabbitmq、elasticsearch……）或對得上某個 pom 模組的服務。資料流來源：RestTemplate、FeignClient、RabbitMQ、Kafka、DB 連線設定、HTML `href`、Compose，以及 Spring Cloud 的設定檔（config server、Eureka、Zuul、Gateway、OAuth）。它不讀 Kubernetes manifest、不讀環境變數注入的位址、不懂 Python／Go／Node／C#／PHP。

### bank-of-anthos（Java＋Python，k8s manifest；**超出 Code2DFD 範圍**）
- 找到 4 個服務（`balancereader`、`ledgerwriter`、`transactionhistory`、`ledgermonolith`）＝`src/ledger` 下的 Maven 模組；`frontend`、`userservice`、`contacts`、`loadgenerator` 是 Python，沒有 pom 也沒有 Compose，看不見。
- 0 條流。唯一的 Java→Java 邊 `ledgerwriter -> balancereader` 寫成 `@Value("http://${BALANCES_API_ADDR}/balances")`（`LedgerWriterController.java:86`），主機在 k8s manifest 的環境變數裡，Code2DFD 不讀 manifest，也不會把 `${...}` 解到服務名。
- 5 條 data 邊（`*-db`）全在 manifest 的環境變數裡；2 條 control（`istio-ingressgateway`、`loadgenerator`）在 Istio VirtualService 與 Dockerfile ENTRYPOINT 裡。都不是它讀的檔案類型。

### ecommerce（Spring Boot／Spring Cloud；**在範圍內**，Code2DFD 最拿手的型態）
- undirected 25/25 全對、沒錯邊：7 條 Gateway 路由、16 條 Eureka／Config client、`cloud-config -> github.com`（從 `spring.cloud.config.server.git.uri` 認出 GitHub 外部元件）。
- 漏掉 **12 條 business 邊、一條都沒抓到**。6 條 `proxy-client -> *` 是 `@FeignClient(name = "ORDER-SERVICE", contextId = …)`：Code2DFD 的 Feign 解析是 `line.split("name")[1].split(",")[0].strip().strip('=)"')`，等號兩側有空白時會留下一個前導引號（`"ORDER-SERVICE`），跟服務名比對失敗（`fgn_entry.py:59`，用 Python 逐字重算確認過）。另 6 條 RestTemplate 邊的目標寫在常數 `"http://USER-SERVICE/user-service/api/users"`（`AppConstant.java`），是 Eureka 的大寫服務 id 而非 Compose 名，RestTemplate 擷取器沒對上。
- directed 另有 10 條「錯」：9 條 `cloud-config -> <client>` 與 1 條 `service-discovery -> api-gateway` 全是箭頭反向（參考邊集寫 `<client> -> cloud-config`），undirected 下全對。
- 找到 `zipkin-server` 節點但沒有流；參考邊集把 `→ zipkin-container` 列 variant，不影響分數。

### ewolff-k8s（Spring Boot＋Apache httpd 反向代理，k8s；**部分在範圍內**）
- 對 2 條：`order -> catalog`、`order -> customer`，來自 RestTemplate 擷取器（`CatalogClient.java`、`CustomerClient.java`）。
- 漏 3 條 control：`apache -> order/catalog/customer`。`apache` 在 Compose 裡只有 `build:` 沒有已知映像、也沒有 pom，Code2DFD 不把它當服務；它的 Apache httpd 偵測器反而把 `web_server` 這個 stereotype 貼到 `catalog` 上。
- 錯 3 條（undirected）：`catalog -> customer`、`catalog -> order`、`catalog -> catalog` 來自 HTML `href` 擷取器讀到 `apache/index.html:21,39` 的 `/customer/list.html`、`/order/` 連結，但把那個檔案歸給了 catalog（同上一條的誤歸屬）；`order -> order` 是 `orderlist.html:25` 的 `href="order/1"`。directed 多一條 `catalog -> order`（undirected 時與對的 `order -> catalog` 合併）。

### online-boutique（Go／C#／Node／Python／Java，純 k8s manifest；**超出範圍**）
- 0 服務、0 流。repo 根目錄沒有 `pom.xml`、沒有 Gradle、沒有 docker-compose；唯一的 Java 服務 `adservice` 用 Gradle 但是 gRPC，位址全在 `kubernetes-manifests/*.yaml` 的環境變數裡。Code2DFD 完全沒有輸入可讀。18 條參考邊全漏。

### piggymetrics（Spring Cloud 經典範例，**Code2DFD 論文自己的評估集之一**；在範圍內）
- undirected 31/33：8 條 `-> config`、6 條 `-> registry`、4 條 Zuul 路由、4 條 MongoDB、4 條 RabbitMQ、3 條 OAuth `-> auth-service`、2 條外部（`api.exchangeratesapi.io`、`smtp.gmail.com`）全對。
- 漏 2 條 business：`account-service -> statistics-service`（`StatisticsServiceClient.java:10`）、`notification-service -> account-service`（`AccountServiceClient.java:9`），都是 `@FeignClient(name = "…")` 等號帶空白，同 ecommerce 那個解析問題。第三個 Feign client `account-service -> auth-service` 之所以算對，是因為 Code2DFD 從 OAuth 設定另外畫了 `auth-service -> account-service`，undirected 下配上了。
- 錯 1 條：`turbine-stream-service -> monitoring`（Turbine 擷取器：Hystrix 儀表板讀 Turbine 串流）。這是遙測面的真實關係，參考邊集沒列（README 只列了 `monitoring -> config`）；是參考邊集的範圍選擇，不是工具瞎畫。論文可以註明。
- directed 另有 18 條因箭頭反向成「錯」：8 條 `config -> *`、4 條 `*-mongodb -> service`、`rabbitmq -> turbine-stream-service`、`registry -> gateway`、`external-website -> statistics-service`、3 條 `auth-service -> *`。

### robot-shop（Node／Python／Go／PHP／Java 一個，Compose＋k8s；**超出範圍，只有 shipping 是 Spring**）
- 找到 5 個節點：`shipping`（pom）、`rabbitmq`／`mysql`／`mongodb`（Compose 已知映像）、`web-app`（nginx 偵測器）。`cart`、`catalogue`、`user`、`payment`、`ratings`、`dispatch`、`web`、`redis` 的 Compose 映像是 `${REPO}/rs-*:${TAG}`，不在已知清單，被濾掉。
- 0 流。`shipping -> cart` 是 `String.format("http://%s/shipping/", getenv("CART_ENDPOINT","cart"))`（執行期組字串）；`shipping -> mysql` 的 `jdbc:mysql://mysql/cities` 在 `JpaConfig.java` 裡用程式碼設定而非 `application.yml`，DB 擷取器沒抓到。其餘 20 條邊的來源語言都不是 Java。

### teastore（Java 但 **Jakarta EE／Tomcat，不是 Spring**；超出範圍）
- 找到 12 個「服務」＝全部 Maven 模組（含 `registryclient`、`entities`、`dockerbase`、`kieker.probes` 這些函式庫模組）。
- 0 流。TeaStore 的服務間呼叫全走自家的 registry client：`loadBalanceRESTOperation(Service.PERSISTENCE, …)`，目標是 enum 常數、位址在執行期由 `teastore-registry` 解析，沒有 RestTemplate、Feign 或字面 URL；DB 位址在 `persistence.xml` 的環境變數；`-> teastore-registry` 在 `dockerbase/start.sh` 的 `REGISTRY_HOST`。
- 完整技術清單下工具直接崩潰（見上），拿掉 HTML 擷取器才跑完。

## 範圍聲明（避免論文誇大）

Code2DFD 的論文標題就寫明「written in Java」，README 的評估集 17 個全是 Spring Boot／Spring Cloud 專案。在這七個系統裡：

- **在範圍內**：ecommerce、piggymetrics（Spring Cloud 全家桶；piggymetrics 還是它自己論文的評估對象）。
- **部分在範圍內**：ewolff-k8s（Spring Boot，但入口是 Apache httpd、部署是 k8s）。
- **超出範圍**：bank-of-anthos（Java＋Python，k8s）、teastore（Jakarta EE 非 Spring）、online-boutique（多語言、純 k8s）、robot-shop（多語言、只有一個 Spring 服務）。

論文寫法建議：「在 Code2DFD 宣稱支援的兩個 Spring Cloud 系統上，不計方向時它的 control／data／external 邊幾乎全對（P 1.00／0.97），但 17 條 business 邊只配上 3 條（三條都是 OAuth 設定畫出的 `auth-service -> *` 反向邊，Feign 與 RestTemplate 的呼叫一條都沒抓到）；在另外五個系統上它找不到服務或畫不出任何邊。DepWeaver 的差距來自讀 Kubernetes／Compose manifest 與環境變數注入的位址，以及不綁語言，而不是來自 Spring 設定檔的解析本身。」**不要**寫成「Code2DFD 在七個系統上 F1 0.31」當頭條而不說明五個系統在它範圍外。

## 審稿人需要知道的三件事

1. **方向**：Code2DFD 畫的是資料流向、參考邊集是呼叫方向。directed 數字（跟表 VI 同規則）把這個表示法差異算成錯誤，micro P 0.48；undirected 才是公平的比較，micro P 0.94。兩個都列、說清楚為什麼。
2. **五個系統超出它宣稱的範圍**，其中 online-boutique 連一個服務都找不到、TeaStore 在預設設定下會崩潰。把這五個算進 macro 會把 Code2DFD 壓到 F1 0.31；只看它範圍內的三個是 0.72。這是「工具假設不同」的證據，不是「工具差」的證據。
3. **它範圍內的 business 邊召回也低（3/17，且沒有一條來自 Feign 或 RestTemplate）**，原因可以指到行：Feign 註解 `name = "…"` 帶空白時的字串解析（`fgn_entry.py:59`）、RestTemplate 目標是 Eureka 大寫 id 的常數。這一點對 DepWeaver 有利，但也要坦白：那是上游一個可修的解析問題，不是方法上的限制；論文裡要寫成「現版本的實作」而不是「方法做不到」。

另外兩點小的：(a) 參考邊集是 DepWeaver 作者整理的（`truth/README.md` 自己說明了建構效度問題），對 Code2DFD 和 DepWeaver 一樣適用；(b) `turbine-stream-service -> monitoring` 這條被算「錯」的邊是參考邊集的範圍選擇。

## 檔案

- `run_code2dfd.sh`：跑七個系統＋存原始輸出＋計時（TeaStore 的重跑是手動用 `runs/teastore-nohtml.ini`，記在 `timings.tsv` 最後一列）。
- `map_and_score.py`：對應＋計分，產 `results.csv`、`results.md`。
- `results.md`：兩種方向的總表＋每系統逐條對／錯／漏（漏的附參考邊集出處）。
- `raw/<name>/`：Code2DFD 全部原始輸出、設定檔、log、stdout；`raw/venv-freeze.txt` 套件版本。
- `timings.tsv`：每次執行的秒數、exit code、repo commit。

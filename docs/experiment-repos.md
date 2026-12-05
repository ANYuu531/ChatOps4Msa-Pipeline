# 參與實驗的系統總表（2026-12-05 整理）

來源：`~/Documents/depweaver-eval/regress.list`（23 個逐邊回歸系統）、`docs/generalization/**/heads.tsv`、`docs/generalization/external-agreement.md`、`docs/generalization/scores.md`、`docs/papers/src/compsac.txt` 表 IV／表 VIII、`src/test/resources/qa/*.tsv`。
P／R 為 2026-11-10 四個慣例統一與第 57 條擴充後的數字（COMPSAC 表 VIII 最後一欄）；「畫出」為最新一輪 `.summary.md` 的節點／邊數。

## 一、真環境（機器 A k3s＋Istio 叢集上部署過）

| 系統 | 來源 | 語言 | 部署描述檔 | 用途 | 結果 |
|---|---|---|---|---|---|
| sock-shop | microservices-demo/microservices-demo | Go、Node、Java | Kubernetes | 2026-07 叢集的第一個受測系統；路由 hold-out 問句 34 句的題材 | 只用於早期流量與問句，無參考邊集 |
| spring-petclinic-microservices（本研究 fork，去 Eureka 走 k8s DNS） | spring-petclinic/spring-petclinic-microservices | Java | Kubernetes（RQ4）、Compose（RQ1） | 執行期邊、覆蓋率、流量迭代（RQ4）；第三方對照（RQ1） | 執行期 9 邊帶次數、可驅動業務邊覆蓋率 4/4；egress 只在 TCP 層看到 config-server→github.com |
| Bank of Anthos | GoogleCloudPlatform/bank-of-anthos | Java、Python | Kubernetes、Istio | RQ0–RQ4；執行期融合、Tier 3 對話補值；問答題庫（答案 10 題、接續 12 題、路由 fresh 30 句） | 業務邊 7/7、資料層 5/5；關掉 repo 範例來源後最後 2 條由對話補齊 |

## 二、歸納用 7 系統（作者參考邊集 `docs/generalization/truth/`，第二標註者各一份）

| 系統 | 來源 | 語言 | 部署描述檔 | 參考邊（條，含 variant） | 畫出 | P／R |
|---|---|---|---|---|---|---|
| bank-of-anthos | GoogleCloudPlatform/bank-of-anthos | Java、Python | Kubernetes | 13 | 11 節點／13 邊 | 1.00／1.00 |
| ewolff-k8s | ewolff/microservice-kubernetes | Java | Kubernetes | 5 | 4／5 | 1.00／1.00 |
| ecommerce | SelimHorri/ecommerce-microservice-backend-app | Java | Compose | 48 | 12／47 | 1.00／1.00 |
| piggymetrics | sqshq/piggymetrics | Java | Compose | 33 | 16／33 | 1.00／1.00 |
| teastore | DescartesResearch/TeaStore | Java（Jakarta EE） | Kubernetes | 24 | 9／19 | 1.00／1.00 |
| online-boutique | GoogleCloudPlatform/microservices-demo | Go、C#、Node、Python、Java | Kubernetes | 18 | 14／18 | 1.00／1.00 |
| robot-shop | instana/robot-shop | Node、PHP、Go、Python、Java | Helm、Compose | 22 | 16／22 | 1.00／1.00 |

## 三、第三方參考邊集（MicroDepGraph 資料集，對齊 2019-08-19 前的 commit）

| 系統 | 來源 | commit（日期） | 資料集邊 | 畫到 | 一致度 |
|---|---|---|---|---|---|
| spring-petclinic | spring-petclinic/spring-petclinic-microservices | 1860fff（2019-05-14） | 13 | 13 | 1.00 |
| microservices-book | ewolff/microservice | c445384（2019-01-28） | 5 | 5 | 1.00 |
| tap-and-eat | jferrater/Tap-And-Eat-MicroServices | 3ad20b8（2017-01-04） | 4 | 4 | 1.00 |
| spring-cloud-netflix | yidongnan/spring-cloud-netflix-example | f0e57c3（2018-08-25） | 26 | 26 | 1.00 |
| spring-cloud-microservice | zpng/spring-cloud-microservice-examples | 6938297（2017-03-23） | 26 | 24 | 0.92（操作者答 3 個名稱問題後 26/26；也用於 RQ3、RQ4） |
| lakeside-mutual | Microservice-API-Patterns/LakesideMutual | 4fc6b43（2021-02-26） | 9 | 9 | 1.00 |
| robot-shop-2019 | instana/robot-shop | 5939f27（2019-07-16） | 12 | 12 | 1.00 |
| **合計** | 7 個系統 | | **95** | **93** | **0.98** |

## 四、Hold-out（規則歸納前選定，只量轉移；參考邊集在各組 `truth/`）

| 組 | 系統 | 來源 | commit（日期） | 語言 | 部署描述檔 | 參考邊（條） | 畫出 | P／R |
|---|---|---|---|---|---|---|---|---|
| B | opentelemetry-demo | open-telemetry/opentelemetry-demo | ad06a6f（2026-10-22） | Go、.NET、Node、Rust、Ruby、PHP、Kotlin、Java、Python、C++ | Compose | 102 | 34／89 | 0.97／0.95 |
| B | mall-swarm | macrozheng/mall-swarm | 04c442f（2026-05-21） | Java（Spring Cloud Alibaba） | Compose、Kubernetes | 50 | 18／37 | 0.96／0.96 |
| B | hotel-reservation | delimitrou/DeathStarBench（hotelReservation/） | 6ecb097（2024-06-27） | Go | Kubernetes、Compose、Helm | 51 | 23／31 | 1.00／1.00 |
| C | yas | nashtech-garage/yas | 179e813（2026-06-12） | Java（Spring Boot 3）、TypeScript | Compose、Helm | 132 | 38／92 | 1.00／0.97（第 57 條擴充後 1.00／0.98；對話改圖 8 情境的題材） |
| C | run-aspnetcore-microservices | aspnetrun/run-aspnetcore-microservices | e3549ab（2026-03-09） | C#（.NET 8） | Compose | 22 | 11／11 | 1.00／1.00 |
| D | travels | kiali/demos（travels/） | 38ceb5a（2026-07-31） | Go | Kubernetes（3 個 namespace）、Istio | 41 | 13／20 | 0.95／1.00 |
| D | skywalking-showcase | apache/skywalking-showcase | 7d955be（2026-10-15） | Java、Python、Go、Node | Helm、Compose（20 份） | 277 | 86／153 | 0.73／1.00 |
| E | go-food-delivery | mehdihadeli/go-food-delivery-microservices | 4a59535（2024-09-19） | Go | Compose（只有基礎設施） | 47 | 16／29 | 1.00／1.00（loopback 統一後 0/8→8/8，缺口已被看過，不算轉移） |

## 五、其他

| 系統 | 來源 | 語言 | 部署描述檔 | 用途 | 結果 |
|---|---|---|---|---|---|
| train-ticket | FudanSELab/train-ticket | Java | Kubernetes、Istio | 分層、固定邊數回歸測試（158 邊）；問答題庫（答案 10 題、流程 7 條、接續 8 題、路由 34＋30 句）；部分圖上限實驗 | 99 節點／158 邊；無參考邊集 |
| AICS（私有，NewKnowledge2022） | 13 個 repo 的 polyrepo | Python（FastAPI）、JavaScript | Kubernetes、Istio | 第 19–22 條規則的歸納來源；hold-out E 轉移對照 | 0.97／0.78 |
| 探勘語料 100 系統 | GitHub topic 搜尋＋機械條件＋作者篩選（`docs/generalization/mining/corpus.tsv`，固定 sha） | Java、C#、Go、TypeScript、JavaScript、Python、PHP、Kotlin | Compose、Kubernetes、Helm | 殘餘探勘，第 57–61 條規則的來源；邊審查抽樣 | 不寫參考邊集；慣例統一後 21 個系統改變，邊 +16／−137 |

## 計數

- 逐邊回歸（`regress.sh`）：23 個系統＝7 歸納＋7 第三方＋8 hold-out＋train-ticket（AICS 另列）。
- 論文摘要的「22 個開源系統、1 個私有系統、100 個探勘語料」：22＝上述 23 減 robot-shop 重複計算（robot-shop 與 robot-shop-2019 是同一 repo 的兩個 commit）。
- 問答實驗題材：bank-of-anthos、train-ticket、sock-shop 三個系統的圖。

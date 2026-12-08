# 硬問句 hold-out（第三批，2026-12-07）

## 為什麼要這一批

問句改寫（QuestionRefiner）的主張目前站不穩：

- 「直接回答的比例 35.3% → 76.5%、採用但錯 0」是在 9/14 的 102 句上量的，而改寫的五輪設計就是看著這 102 句的錯例改的（in-sample）。
- 11/29 的新 60 句（`router-holdout-fresh.tsv`）上，規劃器本來就全對，改寫沒變好、呼叫數翻倍。審稿人會問「那為什麼要留這一層」。

所以需要一批**規劃器可能會錯**的問句：口語、中英夾雜、服務名拼錯、先講目的再問、很長或很短——真人在 Discord 會打的樣子。如果改寫在這批上救得回來，主張就有證據；如果救不回來，論文改寫成「改寫加四道門保證不變差」，把 77% 拿掉。

## 問句集

`src/test/resources/qa/router-holdout-hard.tsv`，90 句：13 個圖意圖 × 每專案 3 句 × 2 專案（Bank of Anthos、train-ticket）＋ 每專案 6 句 `none`。

由一個獨立 agent 寫成，它只拿到：意圖名稱與一行說明、兩個專案的元件名、要求的風格。**沒拿到**路由例句、前兩批 hold-out、改寫 prompt、實驗資料夾。寫完只改過一句（和路由例句「which services use a database?」撞到，`RouterHoldoutDatasetTest` 抓出來，請同一個 agent 換一句）。

- 約 45 句中文、30 句英文、15 句中英夾雜。
- 37 句點名服務的句子裡 14 句拼錯（ledgerwritter、balance-reader、usersevice、legder-db、「user service」、「transaction history」、balancereder；ts-order-sevice、ts-station-sevice、ts-pirce-service、ts-presreve-service、ts-ui-dashbord、ts-food-delivery-sevice、ts-order-other-sevice）；另有英文錯字（dependancies、actualy、recomended）與中文同音錯字（部屬／部署、的／得）。
- 一句例外要知道：`does loadgenerator reach balancereder …`（path）點名 loadgenerator，RQ2 主存檔的圖上沒有這個節點（執行期存檔不含 loadgenerator），所以在那份存檔上「正確」是規劃器省略它或回空計畫。計分時這一句單獨看。

`RouterHoldoutDatasetTest.theHardHoldoutIsWellFormedAndRepeatsNothing`（離線）檢查：90 句、每類句數、沒有和例句、校準句、前兩批重複、意圖名存在。這批**不要求**句子點得到節點——拼錯就是重點。

## 怎麼跑（機器 B）

```bash
cd ~/ChatOps4Msa-Pipeline && git pull
bash docs/experiments/2026-12-07-hard-holdout/run-on-machine-b.sh
```

三段，都用 `-Dqa.holdout=hard`：

| 段 | 測試 | 看什麼 | 對照的先前數字 |
|---|---|---|---|
| 1/3 | `QuestionRefinerHoldoutTest`（定案設定：全部意圖、語言守門、「答案能否回答」判定） | 沒把握的句子：規劃器對／錯 vs 管線對／錯；採用、採用但錯；有把握比例 | 102 句：規劃器 60/3、管線 64/0、採用 42、採用但錯 0、35.3%→76.5% |
| 2/3 | `RefinerAnswerRegressionTest`（before／after／strict，重複 3 次） | 計畫落在預期類別的句數、錯、F1；沒有一句變低 | 68 句：33→36、2→0、0.943→0.989；新 60 句：29→29、0.999→0.999 |
| 3/3 | `PlannerModeComparisonTest`（prompt JSON vs tool calling） | 兩通道對／錯、計畫相同的題數 | 148 題：141/3 vs 139/5、134 相同 |

## 怎麼讀結果、論文怎麼改

- **規劃器在這批上有錯、管線錯得更少、採用但錯仍是 0** → 改寫的價值成立，論文 RQ2 加一列「硬問句 90 句」，結論保留直接回答比例的說法但改成以三批合計。
- **規劃器還是幾乎全對** → 改寫在正確率上量不出價值；論文把 35%→77% 從摘要與結論拿掉，主張改成「四道門保證不變差、省下進規劃器的呼叫」，表 VIII 留著當設計過程。
- **採用但錯 > 0** → 四道門沒守住，逐句看是哪一道漏的；這會回到設計。
- 拼錯服務名的句子要單獨看一欄：路由 embedding 對拼錯多半沒把握，所以這批就是改寫與規劃器各自處理拼錯的對照。

結果回來後填在這裡的「## 結果」。

## 結果（機器 B，2026-12-08，commit f2ab01a；檔案在 `results/`）

**落在第二種讀法：規劃器在這批幾乎全對，改寫沒有改變任何一句的答案。**

| 段 | 這批（90 句硬問句） | 對照（102 句） |
|---|---|---|
| 1/3 路由＋改寫 | 路由有把握 38（42.2%）；沒把握 52：規劃器對 51、錯 0、空計畫 1；改寫跑了 45（7 句沒點到節點或讀成改圖）、採用 26 全對、擋 19（重路由沒把握 10、模型選「都不是」9）；管線對 51 錯 0 空 1，**與規劃器無一句不同**；有把握 42.2%→71.1% | 規劃器 60/3、管線 64/0、採用 42、35.3%→76.5% |
| 2/3 前後回答 | 改寫插手 45 句，查詢只有 2 句不同（都是 unobserved-edges 多加一個 uncovered，兩者都對）；有標準答案的 20 句 F1 0.999→0.999；每句 1.00→2.02 次呼叫、0.74→1.84 s；strict 規劃器單獨 45 句 43 對（現行 44）、在路由有把握的 38 句上 35 對（路由 34） | 68 句 33→36、2→0、0.943→0.989 |
| 3/3 規劃器通道 | 110 題（20 有標準查詢＋90）：prompt 107 對／2 錯／1 空，tools 105／5，計畫相同 99；tools 的 5 錯有 4 是 edges-of-type 換運算子、1 真錯（「寫 python 呼叫 login API」套成 dependencies-of）；prompt 的 2 錯都是觀測到／未觀測到／僅文件提到之間選錯 | 148 題 141/3 vs 139/5 |

**新發現：有把握但錯不再是 0。** 路由有把握的 38 句錯 4：

| 問句 | 預期 | 路到 |
|---|---|---|
| 實際上 mesh 有看到哪些呼叫 不要宣告的 要真的有流量的 | observed-edges | uncovered 0.67 |
| 實際流量裡誰真的打過誰 宣告的不算 | observed-edges | uncovered 0.61 |
| show me the edges istio actually saw during the run not the declared ones | observed-edges | uncovered 0.71 |
| 這份報告幫我翻成英文丟給外國同事 | none | about-report 0.55 |

前三句同一個形狀：問「觀測到的」但句子裡同時有「宣告」兩個字，embedding 被拉向「未覆蓋」。改寫救不到，因為路由沒交出來。合計三批 126 句有把握錯 4（3.2%），Clopper–Pearson 95% 上界 7.1%（原本 88 句錯 0、上界 3.3%）。

**拼錯服務名的 14 句**：路由全部沒把握（如預期）；改寫只採用 3 句（拼錯原樣帶進改寫句，意圖詞仍路得過）；5 句因為點不到節點被跳過；規劃器 14 句全對（它看得到節點識別字清單，ledgerwritter→ledgerwriter 這種對得回去）。所以拼錯是規劃器處理的，不是改寫。

**一句例外**：`does loadgenerator reach balancereder …` 規劃器回空計畫，圖上沒有 loadgenerator，算對（見上方「問句集」）。tools 通道對同一句回了 path(ledgerwriter, balancereader)，是猜的，表上算「對」只因為運算子類別對。

### 論文怎麼改了（12/8，`docs/papers/src/compsac.txt`，未 commit）

- IV-D 改寫段：五輪那段末尾明寫「看著同一批 102 句改的、表 VIII 不是 hold-out 數字」；第二段改成三批（68／60／90）一起講，結論是「不主張改寫提高正確率；價值是四道門不變差（三批採用 97 句錯 0）＋省規劃器呼叫（35.3→76.5、42.2→71.1）」；加拼錯 14 句的觀察；「88 句錯 0、上界 3.3%」改成「126 句錯 4、上界 7.1%」並說明三句的形狀；strict 對照加硬問句 83 句 78 對 78。
- 表 IX 加「路由 hold-out 2026-12-07（硬問句）90：87／2、85／5、79」，合計 238：228／5、224／10、213；後文錯例描述同步。
- V-D 效度：加「硬問句由 LLM agent 寫成」；VI 結論：拿掉 35%→77%，改成「三批 218 句沒有一句變錯、省三到四成呼叫、量不出正確率提高；有把握但錯 126 句 4」。
- PDF 仍 12 頁。

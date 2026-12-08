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

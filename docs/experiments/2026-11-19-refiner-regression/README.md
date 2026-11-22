# 加了問句修飾之後，先前的實驗重做一次

> 老師（2026-11-19）：做了改寫句，前面的實驗也要重做，確保沒有變差。

## 問句修飾動到哪裡

11/12 之後的三個 commit（`ef9f842`、`bac0e4c`、`7fe9505`）在 `src/main` 只改了 `Qa/QuestionRefiner.java`、`Qa/ReportQaService.java`、`Qa/SemanticRouter.java`（加 `shortlist`，例句和門檻沒動）、兩個 prompt、properties 範本。也就是只有「thread 裡回答問題」這條路多了一步：路由沒把握 → 改寫再路由；有把握但剛好過門檻 → 第二意見。靜態分析、執行期觀測、畫圖、報告都沒有經過這段程式。

## 哪些實驗要重做

| 先前的實驗 | 會不會經過問句修飾 | 怎麼重做 | 在哪跑 |
|---|---|---|---|
| 靜態層 23 系統逐邊回歸（含 hold-out C／D、MicroDepGraph 那幾個專案） | 不會 | `regress.sh` 原樣重跑 | 本機（不打 OpenAI） |
| 離線測試全套 | 部分（替身模型） | `mvn -o test` | 本機 |
| 路由門檻掃描 102 句（9/14、11/10） | 不會（路由本身），但修飾用同一套門檻 | 原樣重跑，數字應該和 11/10 一樣 | 機器 B |
| 路由校準 33 句（11/6、11/10） | 原本的測試只量路由 | 原表照跑，**再加一段**：同樣 33 句走「路由＋修飾＋第二意見」。這 33 句沒拿來調過修飾，等於是修飾的另一批沒看過的句子 | 機器 B |
| 改圖 8 情境（11/6、11/10，yas） | 會（走 `ReportQaService.respond`） | 原樣重跑，修飾開著；逐字稿每一輪多記一行修飾做了什麼 | 機器 B |
| 純 LLM／RAG／DepWeaver 三組對照（9/21、9/23，Bank of Anthos 10 題） | **原本的測試沒有**：DepWeaver 那組是測試裡自己寫的「路由，不然 planner」 | DepWeaver 改成現在的正式流程，另外留一列 `depweaver-before`（加修飾前）；同一次跑、同一個模型，逐題列出計畫有沒有變 | 機器 B |
| 問句修飾自己的 102 句實驗（第五輪） | — | 已經是現在這版程式跑的（`../2026-11-12-question-refiner/refine-summary-k5-all-judge.md`），不用重跑 | — |
| top-k 消融（9/21） | 不會：撈段落用的是原問句和原問句的向量，改寫句只用來決定路由 | 不重跑 | — |
| 純 AI 重建相依圖對照（10/20） | 不會：沒有經過對話 | 不重跑 | — |

機器 B 那四項一次跑完：

```bash
cd ~/ChatOps4Msa-Pipeline && git pull
bash docs/experiments/2026-11-19-refiner-regression/run-on-machine-b.sh
```

機器 B 的 `application.properties` 如果還沒有 `dependency.qa.refiner.band.*`，測試會改讀 `application-template.properties` 的值（修飾開、帶寬 0.06／0.02），實際用到的值印在每份結果開頭。

## 怎樣算沒有變差

| 實驗 | 先前 | 這次要看 |
|---|---|---|
| 靜態回歸 | same 23／different 0 | 一樣 |
| 門檻掃描 | T=0.51 M=0.10 H=0.80；有把握 35.3%、有把握但錯 0、top-1 77.2% | 完全一樣（不一樣代表路由被動到了） |
| 校準 33 句 | 33/33、有把握但錯 0、edit veto 0/33 | 原表一樣；`refiner summary` 那行 **accepted+WRONG 要是 0**、**overruled a correct route 要是 0** |
| 改圖 8 情境 | 8/8 | 8/8；`refiner … ran on N of 28 turns` 看修飾有沒有插手改圖的句子（設計上不該：像改圖的句子不修飾） |
| 三組對照 | 9/23：report-only F1 0.779、rag 0.898、depweaver 0.978（P 1.000／R 0.963） | `depweaver` 那列不低於同一次跑的 `depweaver-before`；`What the refiner changed` 列出計畫不同的題目，逐題看 |

三組對照要注意：比的是同一次跑裡的兩列，不是和 9/23 的數字比。archive 過期的話這次是重新做一份，前兩組讀到的報告內容不同，和 9/23 的絕對數字不能直接比。

## 結果

### 本機（2026-11-19）

- 靜態回歸：same 23／different 0。
- 離線測試：417 個，0 失敗（15 個要金鑰的照常略過）。新增 1 個（`QuestionRefinerTest.theExperimentsReplayRoutesAsTheThreadDoes`：實驗用的路由重播和 thread 的做法一致）。
- 改圖 8 情境用替身模型跑一次確認測試框架：8/8（替身不呼叫模型、路由關閉，不算數，機器 B 的才算）。

### 機器 B

待跑。跑完的檔案：`threshold-sweep.md`、`router-calibration.txt`、`live-yas.md`、`pure-llm-baseline.md`／`.csv`。

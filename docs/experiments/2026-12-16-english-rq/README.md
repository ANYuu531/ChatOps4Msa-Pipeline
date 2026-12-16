# 2026-12-16：論文裡其餘用到中文句的實驗，改成英文句

使用者 12/16：COMPSAC 裡的實驗全部改成純英文句。IV-D 的問答已在 `../2026-12-15-english-only/` 處理；這裡是剩下的。正式程式（`src/main`）維持凍結在 85cbddc，只加測試句。

| 論文的位置 | 原本 | 改法 | 狀態 |
|---|---|---|---|
| RQ3 表 IX：對話中改圖 8 個情境（yas） | 7 個情境是中文句 | `GraphEditLiveProbeTest` 加 `YAS_EN`（`-Dprobe.live.lang=en`），每一句都是英文；本機替身模型 8/8（只驗流程） | 等機器 B |
| RQ3：路由校準 33 句 | 中英各半 | 重跑後另列英文句 | 等機器 B |
| RQ2「等級影響下游的回答」：10 個問題 × 三份存檔 × 三組 | 6 個問題是中文 | `answer-labels-en.tsv`（4 題原本就是英文、6 題翻成英文，標準查詢不變），`-Dqa.baseline.labels=` | 等機器 B |
| RQ2 規劃器通道的逐題分析 | 中英合計 418 題 | 離線重讀結果檔的英文 164 題：tool calling 錯 8（4 個同一批事實換運算子、3 個把請求套成查詢或加節點、1 個僅文件答成未觀測），prompt 版錯 4（都是真的選錯） | 已改進論文 |
| RQ2 規劃器通道的 token 數（148 題 334k 對 672k） | 中英合計 | 結果檔只有總數，分不出語言；這是成本不是理解，維持原數字 | 沒改 |
| RQ3 流量參數、名稱（Discord 實際執行） | 操作者回答的是值與名稱，不是自然語言問句 | 不屬於問句實驗 | 沒改 |

機器 B：`bash docs/experiments/2026-12-16-english-rq/run-on-machine-b.sh`

四筆新文獻 12/16 查核：CoreNLP（ACL Anthology P14-5010，pp. 55–60，DOI 相符）、*SEM 2012 shared task（S12-1035，pp. 265–274，Montréal）、Searle 1975（Syntax and Semantics vol. 3，Cole & Morgan 編，Academic Press，pp. 59–82）、Levin 1993（Univ. Chicago Press）都與來源相符。

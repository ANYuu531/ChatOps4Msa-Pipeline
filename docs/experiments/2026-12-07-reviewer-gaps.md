# 補證據清單（2026-12-07）：COMPSAC 稿五個站不穩的地方，誰做、怎麼做

12/7 檢視後的判斷：方法不用重新設計；靜態層（RQ1）與假想敵（RQ0）夠扎實；下面五項證據不足。這份是總表，每項的細節在各自的資料夾。

| # | 缺口 | 補法 | 誰做 | 狀態 |
|---|---|---|---|---|
| 1 | 問句改寫的主張站不穩（35%→77% 是 in-sample；新 60 句量不出好處） | 第三批「硬問句」90 句（口語、拼錯、中英夾雜），由獨立 agent 寫；三段實驗 | 機器 B 跑腳本 | **12/8 做完**（機器 B 結果 f2ab01a）：規劃器 51/52 對、改寫沒改變任何一句、採用 26 全對；走第二種讀法，論文改成「四道門不變差＋省呼叫」；有把握但錯在硬問句 38 句出現 4 句，126 句合計 4（上界 7.1%） |
| 2 | RQ3 流量參數實驗沒有存檔；操作者是作者本人 | 重跑 Bank of Anthos 關閉第 1 層的流程並保留存檔；找一位沒看過 repo 的同學在 Discord 回答名稱問題與做改圖情境 | **人**（機器 B＋一位同學） | 步驟見下 |
| 3 | 執行期融合只驗過一個系統 | TeaStore 部署到機器 A 叢集、跑完整 runtime 分析（runbook 已有） | **人**（機器 A／B） | `docs/teastore-runtime-runbook.md` |
| 4 | 文件層沒有量化 | 現有存檔先算（已算，只有 Bank of Anthos）；7 個系統在 Discord 各跑一次無叢集模式，存檔拿回來計分 | **人**按 7 次 Discord＋腳本 | `2026-12-07-doc-layer/` |
| 5a | 沒有和既有工具比 | Code2DFD 在 7 個系統上跑、對同一份參考邊集計分 | agent（本機） | **完成並已寫進論文 IV-C**：`2026-12-07-code2dfd-baseline/`（4 系統 0 條；3 個 Spring 系統不計方向 F1 0.81／0.95／0.40；Feign 解析缺陷可指到行） |
| 5b | 第二位標註者是 LLM | 114 條分歧邊＋對照的盲標表，找一個人判 | **人**（2 到 3 小時） | 表已好：`2026-12-07-human-annotator/` |
| — | RQ4 是清單不是實驗 | 從研究問題拿掉，表 XI 搬到討論第一小節 | 已改論文 | 完成，PDF 仍 12 頁 |

## 要人做的四件事

### A. RQ3 流量參數重跑（機器 B，約 1 小時，不需要第二個人）

照 `docs/verification-2026-08-26.md` 階段 3 與 4：

1. 先正常跑一次 Bank of Anthos（第 1 層開著），確認 7/7 且**沒有**出現 Provide values 按鈕。
2. `DEPENDENCY_EXAMPLE_REQUESTS_ENABLED=false docker compose up -d --no-deps chatops4msa`，同參數再跑；流量報告要有 `[WAIT]`，收集結束要有 Provide values。
3. 填 `account_num=1011226111`、`routing_num=883745000`、`username=testuser`、`password=bankofanthos`，看自動重跑到 7/7。若想重現 8/26 的「先填匯款人自己的帳號→6/7→重問→7/7」，第一次 account_num 填 testuser 自己的帳號。
4. **這次一定要按 Generate report**，把 `dep-reports/` 的存檔與 Discord 對話截圖複製進 `docs/experiments/archives/`，README 索引加一列。
5. 把第 1 層開回來。

### B. 非作者操作者（需要一位沒看過這些 repo 的同學，約 1 小時）

同學在 Discord 上做兩件事，作者只在旁邊記錄、不提示：

1. spring-cloud-microservice 無叢集模式：工具會問名稱（第一次約 8 到 11 個），同學依表單回答候選編號、識別字、new 或 ignore。記下：問了幾個、同學答對幾個（對照 `docs/alias-ask-design-2026-10-02.md` 的答案）、答錯的是哪種。
2. yas 的存檔 thread 上，給同學看 `2026-11-06-graph-edit/yas.md` 情境表的「操作者的話」那一欄的**意思**（不是原句），請同學用自己的話打；記錄 8 個情境各走到哪一步、工具有沒有誤判。

結果寫進 RQ3「限制」那段，把「操作者都是作者本人」改成實測數字。

### C. TeaStore 執行期（機器 A 叢集＋機器 B 工具，半天到一天）

照 `docs/teastore-runtime-runbook.md`。期望靜態 1/13 → runtime 13/13；要保留存檔。這一項補的是「融合執行期觀測只有一個系統」，是標題層級的缺口，優先度最高。

### D. 人類第二位標註者（一位同學，2 到 3 小時）

`2026-12-07-human-annotator/README.md`：給 `sheet.tsv` 與 repo checkout，不給 key。

### E. 文件層 7 次 Discord（作者自己按就好，約 1 小時）

`2026-12-07-doc-layer/README.md` 的「要補的」。

## 回來之後論文改哪裡

- 1：**已做（12/8）**，走第二種讀法：RQ2 改寫段改主張並加硬問句數字、表 IX 加硬問句列（238 題）、結論與效度同步、35%→77% 從結論拿掉；詳見 `2026-12-07-hard-holdout/README.md` 的「結果」。
- 2、B：RQ3 流量參數改成有存檔；限制段改成實測數字；效度威脅刪兩句。
- 3：RQ2 加第二個系統一段＋覆蓋率；摘要「在真實部署的 Bank of Anthos 上」改成兩個系統。
- 4、E：III-B 文件來源段或 RQ2 加一小表。
- 5a：已做——RQ1 一段「與既有工具的對照」、II-A 一句、效度威脅一句（沒加表欄，保持 12 頁）。
- 5b：IV-C「兩份參考邊集合」改寫；效度威脅刪「第二位標註者是 LLM」。

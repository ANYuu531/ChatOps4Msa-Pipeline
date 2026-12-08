# 文件層（DeepWiki）量化（2026-12-07）

## 為什麼

三個來源裡，文件層在論文裡沒有任何數字：只在「設計規則防止過的錯誤」出現過一句「文件多提了幾條不存在的邊」。審稿人會問：文件層到底畫了幾條邊、幾條只有它會畫、幾條是對的。

## 現有存檔算得出來的（`score_doc_layer.py`，結果在 `existing-archives.txt`）

Bank of Anthos 的四份存檔（2026-09，**都是慣例統一前的程式**），對作者參考邊集（13 條）：

| 存檔 | 模式 | 帶 doc 出處的邊 | 只有 doc 的 | 只有 doc 且在參考邊集 | 只有 doc 且不在 |
|---|---|---|---|---|---|
| 1790044430313（RQ2 主存檔） | runtime | 9 | 0 | 0 | 0 |
| 1790046661712（9/23 修正後靜態） | greenfield | 13 | 8 | 1 | 7 |
| 1788863698794（9/8 靜態） | greenfield | 16 | 11 | 6 | 5 |
| 1789387332698（9/14 runtime） | runtime | 19 | 9 | 0 | 9 |

「不在參考邊集」的只有 doc 的邊，逐條看是三種：

1. `→ postgresql` 泛稱節點（每份都有 2 到 5 條）：文件把「用 PostgreSQL」寫成一個元件，論文已說明不計分。
2. 去連字號的重複拼法 `accountsdb`、`ledgerdb`（9/23 那份 5 條）：9/23 的併名規則之後修掉。
3. `cloud-sql-proxy`（9/14 那份 7 條）：文件描述的是 `extras/cloudsql/` 的另一種部署變體，預設部署沒有；按參考邊集的慣例應列 variant。

只有 doc 且在參考邊集的：9/8 那份的 5 條資料庫邊（當時靜態層還讀不到 envFrom 注入的位址，文件先補上）與 `loadgenerator → frontend`（文件引的其實是 manifest）。**RQ2 主存檔裡文件層沒有任何一條獨有的邊**：全部 9 條 doc 出處都和程式碼或執行期重疊。

結論（可先寫進論文）：在 Bank of Anthos 上，文件層獨有的邊要麼是靜態層還沒修好時的暫時補位，要麼是泛稱節點與部署變體；靜態層修好後它沒有再貢獻任何參考邊集裡的邊。但這只有一個系統、而且是舊程式。

## 要補的（機器 B，走 Discord；不需要人回答問題，但要有人按）

對 RQ1 的 7 個系統各跑一次完整的無叢集模式（namespace=none），文件層會跑 DeepWiki：

```
/get dependency analysis repo=<owner/repo> namespace=none ...
```

跑完按 Generate report，把 `dep-reports/` 裡的存檔複製到 `docs/experiments/archives/`，然後：

```bash
for s in bank-of-anthos ewolff-k8s ecommerce piggymetrics teastore online-boutique robot-shop; do
  python3 docs/experiments/2026-12-07-doc-layer/score_doc_layer.py <那個系統的存檔>.json docs/generalization/truth/$s.tsv
done
```

要填進論文的表：每系統「文件層畫了幾條、幾條只有它有、其中幾條在參考邊集、幾條是泛稱節點／變體、幾條錯」。七個系統的 DeepWiki 用詞每次不同，所以每系統跑 1 次就好，寫清楚是單次。

這一步需要 7 次 Discord 操作（約 7 × 10 分鐘）加 DeepWiki 的網路。如果 DeepWiki 對某個 repo 沒有頁面，記下來，那也是結果（文件來源可用性）。

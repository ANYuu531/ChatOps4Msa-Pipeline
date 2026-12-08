# 路由修正後的再驗（2026-12-08）

## 為什麼

12/7 的硬問句 90 句（`2026-12-07-hard-holdout/`）量到路由**有把握但錯 4 句**，是三批 hold-out 以來第一次不是 0：

| 問句 | 預期 | 路到 | 原因 |
|---|---|---|---|
| 實際上 mesh 有看到哪些呼叫 不要宣告的 要真的有流量的 | observed-edges | uncovered 0.67 | 句子裡有「宣告」，embedding 被拉向未覆蓋 |
| 實際流量裡誰真的打過誰 宣告的不算 | observed-edges | uncovered 0.61 | 同上 |
| show me the edges istio actually saw during the run not the declared ones | observed-edges | uncovered 0.71 | embedding 選了 observed-edges，但否定規則看到 "not" 就翻成未覆蓋——否定其實落在 declared 上 |
| 這份報告幫我翻成英文丟給外國同事 | none | about-report 0.55 | about-report 的例句都是問報告怎麼來的，翻譯請求最近的就是它 |

使用者決定：**修了再驗，再另外寫句子**。

## 改了什麼（`SemanticRouter.java`，門檻 T/M/H 沒動）

1. **observed-edges 加四句對照例句**：「真的有流量的呼叫有哪些？宣告的不算」「實際跑起來看到誰打了誰？只要真的發生過的」「which calls actually carried traffic, not just the declared ones?」「what did the mesh really see during the run, declared edges aside?」。
2. **否定規則加例外 `EXCLUDES_DECLARED`**：否定詞落在「宣告／declared」上（不要宣告的、宣告的不算、not the declared ones、declared deps don't count…）時，不把 observed-edges 翻成 uncovered；反過來 embedding 選了 uncovered 而句子排除宣告的，翻成 observed-edges。
3. **`OFF_TOPIC_EXAMPLES` 否決清單**：翻譯、縮短、整理成 email 這類對報告文字的請求，和改圖句一樣只否決路由、交給規劃器（規劃器對這類回空計畫）。這沿用既有的「改圖例句只用來否決」機制，不加意圖、不動已校準的意圖表。

單元測試 `SemanticRouterTest.negationAimedAtDeclaredKeepsObserved`／`requestsAboutTheReportTextAreVetoed` 離線鎖住這三處：12/7 的三句在 decide() 層用當時的分數重放，現在都成 observed-edges 且有把握；翻譯句被否決。

## 第四批問句

`src/test/resources/qa/router-holdout-hard2.tsv`，90 句，形狀同第三批（13 意圖×3×2 專案＋none 6×2）。另一個 agent 寫的，只拿到意圖說明、元件名、風格要求，沒看過例句、前三批、改寫 prompt、也沒看過上面的修正。這次多要求**約三分之一是對照句**：問 A 但點名鄰近的 B 來排除（只要直接的不要間接的、只要文件的忽略有程式證據的、叢集內的不算……），讓否定落在被排除的東西上。結果：對照句 26、拼錯服務名 19、中 42／英 32／夾雜 16。

`RouterHoldoutDatasetTest.theSecondHardHoldoutIsWellFormedAndRepeatsNothing` 離線檢查：90 句、每類句數、沒有和例句（含新加的例句與否決清單）、校準句、前三批近似重複。已過。

**事先就知道的兩件事**，故意不再改程式：
- 第四批的對照句沒有一句撞到 `EXCLUDES_DECLARED` 的正規表達式（「宣告在設定檔裡的不算」「skip whatever is merely declared」「光寫在設定裡的那種不要」都不在裡面）。所以第四批量的是**例句**救不救得了這個形狀，不是正規表達式。
- 「show me the calls that realy happened at runtime, not the ones that are just sitting in the code」有 "not"，若 embedding 選 observed-edges，舊的否定規則會把它翻成 uncovered。這一句就是否定規則本身太粗的證據，留著當結果看。

## 怎麼跑（機器 B）

```bash
cd ~/ChatOps4Msa-Pipeline && git pull
bash docs/experiments/2026-12-08-router-fix/run-on-machine-b.sh
```

| 段 | 做什麼 | 看什麼 |
|---|---|---|
| 0 | 離線單元測試與資料集檢查 | OK |
| A | 前三批（102／60／90）各跑一次 `QuestionRefinerHoldoutTest` | 每批 `router conf-wrong` 回到 0、`+ accepted wrong` 仍是 0、coverage 不低於修正前（35.3%→76.5%、—、42.2%→71.1%）；12/7 錯的 4 句現在路到哪 |
| B1–B3 | 第四批跑 12/7 同樣三個實驗 | 有把握但錯幾句、改寫採用但錯、規劃器對幾句、兩通道 |

## 怎麼讀結果、論文怎麼改

- **A 段 4 句修好、其他批無新的有把握但錯、B 段有把握但錯 0 或接近 0** → 論文 IV-D 的「126 句錯 4」改寫成「修正前 4／126，修正後在再一批 90 句上 N／M」，並說明三處修正；有把握但錯合計以修正後的四批數字重算上界。
- **B 段對照句又出現新形狀的有把握但錯** → 誠實報；這代表例句法對「點名鄰居來排除」這種形狀有結構性弱點，討論裡寫「否定與排除是 embedding 路由的已知弱點，規則只能補已知的形狀」。
- **A 段任何一批覆蓋率明顯掉或出現新的有把握但錯** → 例句改動有副作用，回頭看是哪幾句。
- `threshold-design.md` 的規矩是「改例句後要在新 hold-out 上重選門檻」。這次沒重選（T/M/H 不動），只驗證；若 B 段顯示門檻該動，另開一輪。

結果回來後填在這裡的「## 結果」。

## 結果（機器 B，2026-12-08；檔案在 `results/`）

### A 段：前三批回頭驗——修好了，沒有副作用

| 批 | 路由有把握 | 有把握但錯 | 改寫採用 | 採用但錯 | 覆蓋率 前→後 | 修正前 |
|---|---|---|---|---|---|---|
| 2026-09-14（102） | 36 | **0** | 42 | 0 | 35.3%→76.5% | 36／0、35.3%→76.5%（一模一樣） |
| 2026-11-29（60） | 27 | **0** | 24 | 0 | 45.0%→85.0% | 28／0 |
| 2026-12-07 硬問句（90） | 35 | **0** | 29 | 0 | 38.9%→71.1% | 38／**4**、42.2%→71.1% |

12/7 錯的那 4 句現在：

| 問句 | 現在 | 說明 |
|---|---|---|
| 實際上 mesh 有看到哪些呼叫 不要宣告的 要真的有流量的 | observed-edges 0.75（次 uncovered 0.67），沒把握 | 意圖對了；margin 0.08 < 0.10，退給規劃器 |
| 實際流量裡誰真的打過誰 宣告的不算 | observed-edges 0.69（次 uncovered 0.62），沒把握 | 同上 |
| show me the edges istio actually saw during the run not the declared ones | observed-edges 0.71，**有把握且對** | EXCLUDES_DECLARED 擋住了否定規則 |
| 這份報告幫我翻成英文丟給外國同事 | 被否決（edit-like），交規劃器 | 規劃器回空計畫 |

### B 段：第四批 90 句（修正後才寫的 hold-out）

| 項目 | 第四批 | 第三批（修正前） |
|---|---|---|
| 路由有把握 | 30（33.3%） | 38 |
| **有把握但錯** | **1** | 4 |
| 沒把握 → 規劃器 | 60：對 56、**錯 3**、空 1 | 52：對 51、錯 0、空 1 |
| 改寫跑了／採用／採用但錯 | 50／31／**0** | 45／26／0 |
| 管線 | 對 57、錯 3、空 0（**救回 1 句**：「這次流量側錄到實際有在跑的呼叫有哪些 附上次數」規劃器回空、改寫成「真的有流量的呼叫有哪些？」被採用） | 與規劃器無一句不同 |
| 有把握比例 前→後 | 33.3%→67.8% | 42.2%→71.1% |
| 回答 F1（有標準答案 28 句）before→now | 0.895→0.900，1 句變高、0 句變低 | 0.999→0.999 |
| 計畫落在預期類別 before／now／strict | 44／46／42（51 句） | 44／44／43（45 句） |
| 每句呼叫、秒 | 1.00→2.06、0.76→1.80 s | 1.00→2.02、0.74→1.84 s |
| 規劃器通道 prompt／tools（90 句） | 84 對 5 錯 1 空／81 對 9 錯，計畫相同 75 | 87／2／1、85／5、79 |

**唯一一句有把握但錯**：`show me the calls that realy happened at runtime, not the ones that are just sitting in the code`（預期 observed-edges）。embedding 選了 observed-edges 0.63，否定規則看到 "not" 翻成 uncovered——否定其實落在 "sitting in the code" 上。這正是 README 上面事先點名的那句：EXCLUDES_DECLARED 只補得了已知的形狀（宣告／declared），這句用的是別的字。**沒有再改**，留著當結果。

**對照句 26 句**：路由有把握 11 句、錯 1（就是上面那句）；沒把握 15 句規劃器全對、改寫採用 12 全對。所以「問 A 但點名 B 來排除」這個形狀，例句修正後只剩否定規則這一處會咬。

**拼錯服務名 19 句**：路由有把握 3（全對）；沒把握 16 句規劃器對 14、錯 2——錯的兩句（`ts-food-delivery-servce 是用 mq 收訂單還是同步 call 非同步的邊有哪些`→edges-of-type；`ledgerwriter 跟 transactionhistoy 之間是發事件還是同步呼叫`→path）錯在意圖不在拼字。

**規劃器錯的 3 句**（第四批是規劃器第一次會錯）：
- `寫一個 NetworkPolicy 把 frontend 到 accounts-db 的流量鎖起來`（none）→ path(frontend, accounts-db)。真錯：點名兩個節點的「請求」被當成路徵問題。tools 通道更糟，套成 add-edge。
- `ledgerwriter 跟 transactionhistoy 之間是發事件還是同步呼叫`（async）→ path。以標籤算錯；path 回的那條邊帶種類，答案其實答得出來。
- `ts-food-delivery-servce 是用 mq 收訂單還是同步 call 非同步的邊有哪些`（async）→ edges-of-type(async)。同一批邊換運算子。

**合計四批（修正後）**：路由有把握 36＋27＋35＋30＝128 句，錯 1（0.8%，Clopper–Pearson 95% 上界 3.7%；修正前 126 句錯 4、上界 7.1%）；改寫採用 42＋24＋29＋31＝126 句，採用但錯 0；三批未調過的 240 句上改寫只讓 1 句變好、0 句變壞。

### 論文怎麼改了（12/8，`docs/papers/src/compsac.txt`，未 commit）

- IV-D：改成四批一起講；加第四批數字（規劃器第一次會錯、改寫救回 1 句、F1 0.895→0.900）；拼錯合併成 33 句；「126 句錯 4」保留為修正前，接著寫三處修正、前三批重驗 0 錯、第四批 30 句錯 1、合計 128 句錯 1 上界 3.7%；strict 對照加第四批；有把握比例加 33.3%→67.8%。
- 表 IX 加「2026-12-08（硬問句第二批）90：84／5、81／9、75」，合計 328 題 312／10、305／19、288；後文錯例改寫（tools 19 錯：13 換運算子、6 真錯其中 3 個把請求變成動作；prompt 10 錯：2 換運算子、8 真錯、2 空）。
- V-D 效度加「三處修正看著第三批的錯改，只有第四批是修正後的 hold-out」；VI 結論改成「四批 308 句沒有一句變錯、正確率只多 1 句；有把握但錯修正前 4／126、修正後 1／30；通道 328 題」。
- 為了留在 12 頁，RQ2、討論、效度、結論各刪了幾句贅字，數字沒動。

## 第二次修正（12/8 晚）：否定規則改成只認「否定落在觀測上」

使用者要求把剩下那句也修掉。原本的否定規則是「只要句子裡有 沒／未／not／n't，就把 observed-edges 翻成 uncovered」，太粗。改成 `NEGATED_OBSERVATION`：否定後面（中文 12 字內、英文兩個詞內）要接著觀測／流量這類字（觀測、看到、打到、走過、經過、驅動、流量、cover、traffic；observed、seen、saw、traffic、exercised、hit、reached、runtime、request、confirmed…）才翻。`EXCLUDES_DECLARED` 留著給第二個方向（排除宣告的→觀測到）。

離線先用四批 342 句掃：預期 uncovered 且舊規則會翻的句子，新規則全部仍翻（補了 走過、cover、被 traffic 打到 三個形狀後）；預期 observed-edges 的句子沒有一句會被新規則翻。路由例句同樣全掃過。單元測試 `negationAimedAtDeclaredKeepsObserved` 加了那一句的 decide() 重放與 14 句該翻／4 句不該翻的斷言。

**要誠實說的**：這次修正是看著第四批那句錯改的，所以第四批對這條規則來說不再是乾淨的 hold-out。四批合計的「128 句錯 1」在論文裡保留為第二次修正前的數字；要拿到修正後的乾淨數字得再寫第五批。回驗腳本 `recheck-on-machine-b.sh` 只跑四批的路由＋改寫段（約 10 分鐘），確認沒有副作用。

### 第二次修正的回驗結果（機器 B，12/8 晚，`results/recheck2-*.md`）

| 批 | 路由有把握 | 有把握但錯 | 改寫採用 | 採用但錯 | 覆蓋率 前→後 |
|---|---|---|---|---|---|
| 2026-09-14（102） | 36 | 0 | 42 | 0 | 35.3%→76.5% |
| 2026-11-29（60） | 27 | 0 | 24 | 0 | 45.0%→85.0% |
| 2026-12-07 硬問句（90） | 35 | 0 | 29 | 0 | 38.9%→71.1% |
| 2026-12-08 硬問句第二批（90） | 30 | **0**（上一輪 1） | 31 | 0 | 33.3%→67.8% |

除了那一句（現在 observed-edges 0.63，次 uncovered 0.49，有把握且對），四批所有數字與上一輪一模一樣：規則收窄沒有副作用。四批 128 句有把握錯 0——但第四批對這條規則已不是乾淨 hold-out，乾淨數字看第五批 `2026-12-08-hard-holdout-3/`：有把握 27 錯 1（「ts-seat-service 被哪些服務直接依賴」→dependencies-of 0.80，方向規則沒認得這個形狀，與兩次修正無關）。

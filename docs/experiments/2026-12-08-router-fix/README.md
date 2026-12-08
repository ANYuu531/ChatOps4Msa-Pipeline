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

# COMPSAC 只報英文句（2026-12-15）

## 為什麼

COMPSAC 論文的問答實驗只放英文句的結果，中文句先不管。

## 1. 現有結果只算英文（本機，不重跑）

`english_only.py` → `english-only.md`。論文 IV-D 的每個數字都從機器 B 已經跑好的逐句檔重算，每一列同時算全部句子（要和論文一致）與英文句。全部句子那列都已對上論文。

英文只剩大約一半的句數。撐不住的是錯誤率上限：兩批校準集的英文共 81 句，路由有把握 34 句、錯 0，但 r\* = 10% 時上界是 14.7%，證明不了（`selective_risk.py --lang en`）。0 錯時至少要有約 52 句路由有把握的英文校準句。

## 2. 補英文校準句（要機器 B）

`src/test/resources/qa/router-holdout-calib-en.tsv`：另一個 agent 盲寫，寫法和 11/29 那批相同。

- agent 只拿到問題種類（每種一句說明）和三個專案的元件名稱，沒有讀任何檔案。
- 每個專案每種圖意圖寫 3 句，另加 6 句圖回答不了的（none），共 135 句。
- `RouterHoldoutDatasetTest` 查出 8 句和路由例句或舊題組相同或幾乎相同，例如「What does ledgerwriter call?」。這 8 句整句刪掉、不改寫，記在檔頭。
- 剩 127 句。照英文校準句大約 42% 有把握估算，約 53 句會由路由直接回答，加上原本的 34 句約 87 句。

`run-on-machine-b.sh` 的步驟：

1. 編譯。確認 CoreNLP 英文模型已經在 target/classes 裡，沒有就停下。
2. 跑離線測試，包含檢查新題組有沒有和舊句子重複。
3. 跑新的英文校準集。
4. 用現行程式（英文方向判定用 CoreNLP）重跑 9/14、11/29、hard、hard2、hard3。
5. 只用英文句算錯誤率上限：
   - 校準集：9/14 和 11/29 的英文，加上新的英文校準集。
   - 測試集：hard3 的英文。

結果放在 `results/`：

| 檔案 | 內容 |
|---|---|
| `selective-risk-en-r10.md` | 主要結果，r\* = 10% |
| `selective-risk-en-r05.md` | r\* = 5% |
| `selective-risk-en-old-only-r10.md` | 對照：不加新句子 |
| `selective-risk-all-r10.md` | 對照：中英全部，論文原本的算法 |

這批句子是在看過舊結果之後才寫的。不過它是校準集，用途是重新選門檻、算上限，不拿來修規則；跑完之後，若為了它的錯去改例句或規則，它就只能當開發集用。

## 機器 B 結果（12/15，ac327ab）

**新的英文校準集 127 句**：路由有把握 60 句、錯 2 句（3.3%）。沒把握的 67 句，管線全部答對（規劃器對 66、錯 1；改寫採用 43、採用但錯 0）。方向判定用到 CoreNLP 的有 11 句。

有把握但錯的 2 句，都是把「沒有流量」讀成「有流量」，正確意圖是 uncovered，路由給 observed-edges：
- Which dependencies had zero traffic in the run?（0.683，次高 0.527）
- What dependencies remain untested after the traffic run?（0.759，次高 0.519）

這和 hard 批看到的弱點是同一類（否定的觀測）。這批是校準集，所以不針對這 2 句改例句或規則。

**只算英文的錯誤率上限**（校準集：9/14、11/29 的英文加新的英文校準集，共 208 句）：

| 門檻 | 校準集直接回答 | 錯 | 上界（11 格 Bonferroni） | hard3 英文 |
|---|---|---|---|---|
| θ = 0（現行 0.51/0.10/0.80） | 94（45.2%） | 2 | **9.6%** | 8 句、錯 0 |
| θ = −0.02（0.49/0.08/0.78） | 113（54.3%） | 3 | 9.5% | 11 句、錯 1 |

- r\* = 10%：兩格的上界都低於 10%。照「覆蓋率最大」的規則，選出的是 θ = −0.02。Bonferroni 讓 11 格的上界同時成立，所以「現行門檻的錯誤率 ≤ 9.6%」本身也是有效的保證，不必改門檻。
- r\* = 5%：證明不了任何門檻。
- 對照組：
  - 不加新句子（只有 81 句）：r\* = 10% 證明不了。
  - 中英全部：162 句、63 句直接回答、錯 0，上界 8.2%，和論文原本的數字相同。
  - 用現行程式重跑後，hard3 全部語言直接回答 27 句、錯 0。原本錯的那句已被方向判定修掉，但 hard3 在那時已轉成開發集。

## 12/15：不窮舉的三個改進方向

剩下的錯集中在「意思相反的一對意圖」選反。方向與範圍已經由句法分析處理，還沒處理的是否定。依序試了三個現成技術。

### 1. 否定由句法結構判斷，不列觀測詞（做了，已接進路由）

原本用正規表示式判斷「否定落在觀測上」：否定詞後面兩個詞以內出現觀測詞。「zero traffic」「untested」不在式子裡，每漏一種就要再加一條。

第一版改成「否定詞掛在觀測詞上」，但觀測詞仍是一份清單（traffic、hit、tested…），「untested」是看到錯之後把 test 加進清單才接住的，還是窮舉。

定案的版本（`ObservationPolarity`）不列觀測詞。路由已經把問句放在「有觀測到／沒觀測到」這一對意圖之間，只需要知道是哪一種否定，這由結構決定：

- **否定謂語 → 沒觀測到**
  - 否定副詞（not、never…）掛在動詞、形容詞或分詞上：never saw、weren't covered。
  - 數量否定（no、zero、without…）掛在名詞上：no traffic、zero requests。
  - 本身帶否定意思的詞：lack、failed to、missing。
  - 字首 un-／non- 的形容詞或分詞：untested、unprobed。
- **否定的是被排除的東西 → 有觀測到**
  - 否定副詞掛在名詞片語上：…, not the declared ones。
  - 帶 just／only／merely：not just declared。
  - 落在「宣告」類的詞上：observed, not declared。
- 雙重否定（not untested）互相抵銷，不判定。

否定詞是封閉的一小類（*SEM 2012 shared task 的詞表），寫在程式裡。唯一還要列的內容詞是「宣告」類幾個字和 lack／fail／miss（`src/main/resources/qa/lexicon/polarity.tsv`）。中文與混合問句照舊用原本兩條式子。

離線重播（`polarity/score_polarity.py`）：

| | 問這一對意圖的 66 句英文：沒觀測到讀對／有觀測到讀對／讀錯 | 路由有把握的 358 句英文：錯 |
|---|---|---|
| 原本的正規表示式 | 25／1／0 | 19 |
| 第一版：有觀測詞清單（`polarity-replay-list.md`） | 27／1／0 | 17 |
| 定案：不列觀測詞（`polarity-replay.md`） | 27／2／0 | 17 |

- 拿掉清單沒有變差，也沒有一句被改錯；清單沒有帶來任何好處，所以連同第一版的程式一起刪掉。
- 單元測試另寫 18 句沒看過的句子，包含清單不可能有的字（unprobed、unvisited、lit up），全部讀對。
- 英文校準集的 2 句錯促成了這次修改，這批從此只能當開發集。乾淨的數字要再盲寫一批。

### 2. 交叉編碼器（NLI）再檢查一次（試了，不採用）

`nli/nli_gate.py`：路由有把握的英文句，用現成的 NLI 模型做零樣本分類，和路由不同意就不直接回答。

| 模型 | 有把握 358 句裡錯 17 句，擋下幾句 | 誤擋對的 | 每次 |
|---|---|---|---|
| cross-encoder/nli-deberta-v3-small | 6 | 105 | 137 ms |
| MoritzLaurer/deberta-v3-base-zeroshot-v2.0 | 3 | 63 | 607 ms |

擋下的少、誤擋的多；同一種句型（what services is X called by?）四句裡還有一句沒擋。剩下的錯多半也不是相反意圖選反，而是要系統做事的請求（write a NetworkPolicy…）和拼錯字。不採用。

### 3. 共形預測取代三個門檻（程式寫好，要機器 B）

`conformal/conformal_router.py`：用校準集算一個分數切點，預測集合剛好剩一個意圖才直接回答。需要每句對所有意圖的分數，逐句檔原本只存前兩名，所以實驗程式加了 `router_scores` 欄，要機器 B 重跑（走快取）。

它保證的是「正確意圖在集合裡」的機率，不是「直接回答時的錯誤率」，後者仍由錯誤率上限負責。

`run-polarity-on-machine-b.sh`：用現行程式重跑六批（結果在 `results-polarity/`）、重算英文上限、跑共形預測對照。

## 12/15：分辨問句和指令（`SpeechAct`，已接進路由與規劃器）

「restart everything that calls frontend」「write a NetworkPolicy so only A can reach B」點到真的服務和關係，路由和規劃器都當成查詢回答（12/9 測試集這類請求 20 句錯 17）。差別不在主題，在語句行為：這是要系統做事，不是要資訊（Searle 1975 的 directive）。

兩步都從 CoreNLP 的句法結構讀：

1. **是不是在要求對方做事**（句型，不看動詞）
   - 祈使句：主要動詞是原形、沒有主詞、沒有助動詞。
   - 間接請求：can／could／would you…。
   - 句子裡有疑問子句（…: which services call it?）就是問句，不算。
   - 句首動詞被標成名詞時的兩個補救：前面加 please 重新分析（scale X to 3 replicas）；句首單數名詞後面直接接帶冠詞或數字的名詞片語，只可能是動詞（reboot every pod…）。
2. **要的是資訊還是操作**
   - 操作的動詞是開放的（restart、scale、write、patch…），不列。
   - 只列封閉的一邊：把資訊交給對方的動詞（tell、show、list、find、draw…，依 Levin 1993 的 communication／perception／give-get／image creation 幾類手寫，約 70 個），以及系統自己能畫能改的東西（graph、diagram、edge…）。
   - 要求做事、動詞不在這一類、對象也不是圖 → 指令。

判成指令之後：路由不直接回答、不改寫；規劃器照樣被問，但計畫只留改圖的操作（所以對話改圖不受影響）；沒有改圖操作就回覆「做不了」。詞表在 `src/main/resources/qa/lexicon/speech-act.tsv`。只處理英文。

離線結果（`speech-act/score_speech_act.py` → `speech-act/speech-act-replay.md`，1,009 句英文的讀法在 `speech-act-readings.tsv`）：

| | |
|---|---|
| 標準答案是「回答不了」的 113 句 | 讀成指令 67 句；其餘 46 句是問句（how do I scale…、天氣、費用），不是指令 |
| 正常查詢 896 句 | 讀成指令 0 句（show／list／give me 等 108 句讀成要資訊） |
| 路由有把握但錯（358 句） | 19 → 15 |
| 最後答錯（1,018 句，機器 B 舊結果重播） | 100 → 58；由錯變對 42 句，由對變錯 0 句 |

- 單元測試另寫 23 句沒看過的句子，指令的動詞都是任何清單裡沒有的（reboot、drain、throttle、quarantine、provision…），含 4 句對圖下的指令不被擋。
- 開發過程看著能力測試與 12/9 測試集的指令句調過三次（which 被當關係代名詞、blast radius 被當動詞、node 撞名），這些數字是開發集的數字。
- 沒處理的：用陳述句提的要求（I need a Helm values file for X）；問句形式的非圖問題（how do I scale X?）本來就不是指令。

## 12/15：新盲寫的英文句，分成開發集與封存的測試集

程式凍結在 67b56cb（否定與指令判斷之後）才寫。另一個 agent 只拿到訊息種類和三個專案的元件名稱，沒有讀任何檔案：每個專案每種圖意圖 4 句，另加 8 句要系統做事的請求（note=request）和 4 句圖回答不了的問題（note=question），共 192 句，原樣放進來。

- 依專案和種類交替分成兩半，各 96 句。
- `RouterHoldoutDatasetTest` 查出和路由例句或舊句子相同或幾乎相同的句子，由腳本整句刪掉、不改寫：開發集刪 12 句剩 84 句，測試集刪 3 句剩 93 句。
- **開發集** `router-en-dev.tsv`（`-Dqa.holdout=en-dev`）：可以看、可以據此再修。
- **測試集** `router-en-test.tsv`（`-Dqa.holdout=en-test`）：**封存**。系統還會改的時候不看句子、不跑。定案後跑一次，跑完不再改程式。

`run-polarity-on-machine-b.sh` 每次都跑開發集；加參數 `test` 才跑測試集。計分用 `score_en.py`（依種類列出路由直接回答幾句、錯幾句、最後錯幾句，再列出每一句錯）。

## 12/16：機器 B 結果與第二輪修正

機器 B 跑完（4e8f65f，`results-polarity/`）：

| 句子 | 句數 | 路由直接回答 | 錯 | 上界 | 整條流程最後錯 |
|---|---|---|---|---|---|
| 開發集 en-dev（跑之前沒人看過） | 84 | 38 | 0 | 7.6% | 4 |
| 英文校準 208 句（看過、修過，開發集數字） | 208 | 94 | 0 | 3.1% | – |

- 六批舊題的英文句，路由直接回答的都是 0 錯。
- 共形預測（`results-polarity/conformal-router.md`）比現行門檻差：直接回答的變少、還多錯 3 到 5 句，不採用。

開發集錯的 4 句與修法（都不加詞表）：

| 句子 | 原因 | 修法 |
|---|---|---|
| balancereader direct dependencies | 加 please 重新分析時，服務名被讀成動詞，整句當成指令，規劃器答對的結果被丟掉 | 動詞是補救規則猜出來的、而句首是圖上的元件名稱 → 不是指令（`SpeechAct.isCommand(question, mentioned)`） |
| Deploy ts-order-service to the staging namespace. | 指令判對，規劃器回 add-edge，指令保留改圖計畫 → 進改圖對話 | 指令的改圖計畫，兩端都要是有名字的東西：圖上的元件，或句子裡不帶冠詞的名稱（connect payment to stripe）。the staging namespace、a readiness probe 帶冠詞，是描述不是名稱（`SpeechAct.namesEnds`） |
| Could you add a readiness probe to shipping? | 同上 | 同上 |
| links only the README talks about | 規劃器沒給答案；改寫選對意圖但寫成中文，被語言檢查擋掉 | 改寫提示詞把語言規則獨立成一條：不管例句是什麼語言，用問句的語言寫 |

- 舊題 1,018 句英文重播：指令的讀法沒有一句改變。
- 現有的英文改圖說法（add orders -> ordersdb、remove Stripe API -> orders、add a line to postgres）都保留。
- 已知會誤擋：不講 edge／line、又用冠詞描述新元件的改圖指令（link orders to the payments gateway）會回「做不了」；講 add an edge from … 就不受影響。
- 已知擋不到：指令的對象不帶冠詞又不在圖上（deploy X to staging）仍會被當成改圖。
- 改寫提示詞變了，機器 B 的改寫全部是新的呼叫，舊題的改寫結果可能跟著變；所以第二輪六批舊題也要重看。
- 第二輪之後開發集已用過；下一次是封存的測試集，只跑一次。

### 第二輪一起跑的對照：embedding 換成 text-embedding-3-large

沒試過的一項。系統用 `text-embedding-3-small`；腳本第 6 步用 `-Dqa.embedding-model=text-embedding-3-large`（只在實驗程式裡覆寫，正式設定不動）重跑英文校準 127 句和開發集 84 句，門檻不變。`embedding/compare_embedding.py` 列兩種讀法：照現行門檻路由直接回答幾句、錯幾句；以及不靠門檻的比較（第一名意圖對不對、依分數排序在第一句錯之前能答幾句、錯誤率 5% 以內能答幾句），因為兩個模型的分數尺度不同。結果在 `results-round2/embedding-compare.md`。要換模型就得重新校準門檻、六批全部重跑，所以先看這份對照值不值得。

## 12/16：第二輪結果與第三輪修正

第二輪（652b3d0，`results-round2/`）：開發集 84 句路由直接回答 38 句 0 錯；整條流程錯 4 → 3。三個修法只有一個生效。

| 修法 | 結果 |
|---|---|
| 服務名不當動詞 | 生效：balancereader direct dependencies 答對 |
| 指令的改圖要有名字的兩端 | 沒生效：兩句指令仍被當成改圖。逐句檔沒印規劃器的計畫內容，推測計畫是「一端留空」或「把已存在的服務當新節點加」，這兩種形狀第二輪的規則都放行 |
| 改寫提示詞加語言規則 | 反效果：那一句仍寫成中文，另多一句寫成中文；舊題 3 句改寫結果變動，其中英文校準句多 1 句採用但錯（If I change the shipping API, what upstream services could break? → which services use shipping API?） |

第三輪修正：

- **改寫提示詞改回原樣**（改寫回到快取，舊題不再變動）。改成在程式裡處理：改寫換了語言時，只拿和問句同語言的例句再問一次（`QuestionRefiner.refine`、`SemanticRouter.shortlist(…, keep)`）；還是換語言就照舊丟掉。只影響原本就被語言檢查擋掉的句子。
- **指令的改圖計畫要把話講完**（`SpeechAct.namesEnds`）：加線要兩端都給、都是有名字的東西；加節點要是不帶冠詞、圖上還沒有的名稱。「add a line to postgres」這種只給一端的說法，因為講了 line（加進圖的名詞），本來就不算指令，照舊進改圖對話。
- 逐句檔多兩欄 `planner_raw_plan`、`speech_act`，下次不用猜。
- 舊題 1,093 句英文重播：指令的讀法沒有一句改變。

### embedding 對照（`results-round2/embedding-compare.md`）

| | 句數 | 路由直接回答 | 錯 | 第一名意圖對 | 第一句錯之前能答 | 錯誤率 5% 內能答 |
|---|---|---|---|---|---|---|
| 英文校準，small | 127 | 60 | 0 | 96/109 | 31 | 65 |
| 英文校準，large | 127 | 57 | 0 | 100/109 | 43 | 69 |
| 開發集，small | 84 | 38 | 0 | 56/66 | 12 | 32 |
| 開發集，large | 84 | 42 | 0 | 52/66 | 14 | 40 |

- 第一名意圖：兩批方向相反（校準句 large 多 4 句、開發集少 4 句）。
- 不靠門檻的兩欄：兩批都是 large 較好；重新校準門檻後，路由直接回答的比例估計可從 45% 到 50% 上下，錯誤數不變。
- **12/16 決定維持 small**：好處是省呼叫不是變準（直接回答的部分已是 0 錯）；差距 2 到 12 句、樣本小；換了要重新校準門檻，六批與 IV-D 其他實驗（能力測試、方向測試、改寫對照、判定稽核）都要重跑。論文把這張表當對照，換大模型留作後續工作。

## 12/16：第三輪結果、封存測試集擴充、凍結

第三輪（85cbddc，`results-round3/`）：

- 開發集 84 句：路由直接回答 38 句 0 錯（上界 7.6%）；整條流程 4 → 3 → 0 錯。看著這 84 句改了三輪，是開發集數字。
- 六批舊題的英文句：沒有一句變差；改寫提示詞改回後，第二輪多出的「採用但錯」消失；同語言例句重問救回 3 句改寫，都對。剩 2 句「沒給答案」（問報告哪些部分是 LLM 寫的；服務名打錯字 balancereder），不修。

封存測試集擴充（還沒跑過，所以可以加）：

- 原本 93 句，路由大約直接回答 42 句：全對上界約 6.9%，錯 1 句就到約 10.8%，撐不住「低於 10%」。
- 另一個 agent 照同一份說明再盲寫 144 句（每個專案每種圖意圖 3 句、6 句請求、3 句圖回答不了的問題），全部放進測試集、沒有人讀過。
- 腳本刪掉和測試集原有句子完全相同的 3 句，以及 `RouterHoldoutDatasetTest` 查出和路由例句或舊句子幾乎相同的 19 句，不改寫。**測試集現在 215 句。**

**程式凍結在 85cbddc**（共用句法分析的快取試過、重播不變，但為了讓兩次測試的程式完全相同，沒有放進來）。

### 測試集跑了兩段

- 擴充的 122 句還沒 push，機器 B 就先用 85cbddc 跑了原本的 93 句（`results-test/`）：路由直接回答 26 句 0 錯（上界 10.9%）；整條流程 3 句沒給答案，都是正常問句被指令判斷擋下（Suppose X starts failing; give me…、call chain from X to Y、Could you lay out the start order…）。
- 擴充是看到這個結果之前就決定、寫好的（理由在上面：93 句太少）；新加的 122 句到現在沒有人讀過、沒跑過，程式也沒有改。所以照原計畫補跑，報 215 句的結果，並在論文裡寫明是分兩段跑的、前 93 句單獨的數字是多少。
- 機器 B：`RESULTS=results-test2 bash docs/experiments/2026-12-15-english-only/run-polarity-on-machine-b.sh test`（前 93 句走快取）。
- 之後不再改程式。那 3 句誤擋寫成已知限制。

## 12/16：封存測試集 215 句的結果（`results-test2/`，程式 85cbddc，跑完不再改程式）

前 93 句和第一段的結果逐句相同（0 句變動）。

| | 句數 | 錯 | 單邊 95% 上界 |
|---|---|---|---|
| 路由直接回答 | 73（34%） | 2 | 8.4% |
| 改寫後採用 | 87 | 0 | 3.4% |
| 整條流程 | 215 | 7（2 句答錯、5 句沒給答案） | 6.0% |

| 分段 | 句數 | 路由直接回答 | 錯 | 整條流程沒答對 |
|---|---|---|---|---|
| 前 93 句 | 93 | 26 | 0 | 3 |
| 新加 122 句 | 122 | 47 | 2 | 4 |

- 交給後面的 142 句：規劃器對 135、錯 2、沒給 5；改寫採用 87 句全對；最後這 142 句對 137、沒給答案 5、答錯 0。
- **路由答錯的 2 句**（都是程式的缺陷，不修）：
  - 「everything X needs alive before it starts, direct or not」：範圍判斷只看到 direct、沒看到 or not，把啟動所需（全部層）改成只看一層，startup-needs 變成 dependencies-of。
  - 「What edges did we observe at runtime?」：向量把它放到 uncovered（0.864，observed-edges 0.622）。句子裡沒有否定，否定判斷回 UNKNOWN，所以沒有糾正。
- **沒給答案的 5 句**：全是正常問句被指令判斷擋下，規劃器 5 句都答對（Suppose X starts failing; give me…／call chain from X to Y／Could you lay out…／Could you work out…／Can you point out…）。175 句正常問句誤擋 5 句（2.9%）。
- **指令判斷的另一面**：26 句要系統做事的請求，22 句判成指令，沒有一句被當成查詢回答；其中 4 句規劃器本來會給查詢計畫（會答錯），被擋下。所以在這批句子上指令判斷擋掉 4 句錯、誤擋 5 句對的；差別是誤擋回的是「做不了」，不是錯的答案。
- 14 句圖回答不了的問題：全部沒有被誤答。
- 英文校準 208 句的數字不變（94 句 0 錯）。

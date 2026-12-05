# 圖查詢規劃：prompt JSON 與原生 tool calling 並存（2026-12-05）

## 改了什麼

- `dependency.qa.planner-mode=prompt|tools`（預設 `prompt`，行為與 12/1 以前完全相同）。
- `prompt`：system prompt 寫「只准輸出 JSON 陣列」，回覆從第一個 `[` 切到最後一個 `]`，交給 `GraphQuery.parse` 驗證。
- `tools`：同一份 system prompt，只把輸出規則那兩行換成「以呼叫工具回答」；`GraphQueryPlanner.toolDefinitions(graph)` 把 19 個運算子各做成一個工具（strict JSON Schema：節點參數是這張圖 id 的 enum、`edges-of-type` 是四種邊型、改圖三個運算子收使用者原拼法），`LLMService.callAPIWithTools` 送 `tools` + `tool_choice: auto` + `parallel_tool_calls`，`queriesFromToolCalls` 把 `tool_calls` 轉回 `{"op","args"}` 再走同一個 `GraphQuery.parse`。
- 兩版都進同一條驗證與執行，差別只在模型把計畫交出來的通道。路由、修飾、判定都沒動。
- 節點超過 200 個時工具不列 enum（strict schema 有 enum 總數上限），只靠事後驗證，和 prompt 版一樣。目前最大的圖 train-ticket 是 99 個。

## 怎麼量

`PlannerModeComparisonTest`（`-Dqa.planner-modes=true -Dqa.archives=…`）對每一題各打一次 prompt 版、一次 tools 版，記計畫、判定、秒數、token。題目：answer-labels 20 題（有標準查詢，看 exact）、9/14 hold-out 68 句、11/29 fresh hold-out 60 句（看意圖對不對）。只量規劃器本身，不經路由，所以題數比正式線多。接續問句需要 thread，不在這裡。

機器 B 跑 `run-on-machine-b.sh`，結果寫到本目錄 `planner-modes-r1.md`（第一輪）、`planner-modes-r2-failed.md`（第二輪，API 全拒）、`planner-modes-r3.md`（第三輪）。

## 怎麼決定

Summary 表的 `exact/correct` 不少於 prompt 版、`wrong` 不多於 prompt 版，就把 `application-template.properties` 的預設改成 `tools`，並把 refiner 第九輪的題庫再跑一次（`docs/experiments/2026-11-19-refiner-regression/run-on-machine-b.sh`）確認接續 20/20、scoped 4/4 不變。否則留 `prompt`，tools 版留著當論文的對照。

## 單元測試（不打 API）

`GraphQueryPlannerToolsTest`：旗標解析、兩版 prompt 只差輸出規則、工具定義涵蓋所有運算子且 strict、tool_calls 轉計畫（含順序、驗證掉假節點、改名的參數、沒呼叫改讀文字、超過上限截斷）。

## 結果（機器 B，2026-12-05，gpt-4.1-mini，148 題各兩次）

| 題組 | n | prompt 對／錯 | tools 對／錯 | 兩版計畫相同 |
|---|---|---|---|---|
| labelled | 20 | 20／0 | 20／0 | 20 |
| hold-out 9/14 | 68 | 61／3 | 59／8 | 55 |
| hold-out fresh | 60 | 60／0 | 54／6 | 50 |
| 全部 | 148 | 141／3 | 133／14 | 125 |

**決定：預設留 `prompt`，tools 版留著當對照。** 錯 14 對 3，差在同一種題：

- **不該答的題，tools 版硬叫了工具**（8 題）：天氣、翻譯報告、ledgerwriter 用什麼語言、p99 延遲、誰寫的、JWT 多久換、要開幾個 replica、ts-seat-service 的框架。prompt 版全部輸出 `[]`，tools 版叫了 db-users、dependencies-of、edges-of-type、startup-needs 等不相干的工具。提示寫了「該輸出 [] 時不要呼叫工具」，模型照樣呼叫：有工具在手就想用，這是 tool calling 的已知傾向。
- **問報告本身的題**（3 題：資料來源、靜態還是跑叢集、哪些是 LLM 寫的）：prompt 版 `[]`，tools 版叫了 mentioned-only、subgraph、uncovered。正式線上這類題由路由的 about-report 意圖接住，不到規劃器；單量規劃器時就露出來。
- **同結果、不同運算子**（2 題）：async → edges-of-type(async)、externals → edges-of-type(external)。查到的邊一樣，計分依意圖標籤算錯；要寫進論文時說明。
- tools 版修對 2 題：「edges no request has touched」mentioned-only → uncovered、「docs alone rather than code」unobserved-edges → mentioned-only。
- 另 6 題兩版都對但運算子不同：unobserved-edges ↔ uncovered 互換 5 題，db-users 多帶兩個 dependents-of 1 題。
- 8 題 tools 版沒呼叫工具改以文字回答，照 prompt 版讀法解析。

**成本**：prompt token 661k 對 334k，約兩倍。19 個工具的 schema 把節點 id 的 enum 重複放了多次（train-ticket 56 個 id），每題都算進 prompt。秒數 0.85 對 0.77。

**第一輪結果檔**：`planner-modes-r1.md`。

## 第二輪：加 no-query 工具（2026-12-06）

第一輪輸在「不該答的題硬叫工具」。改三件事，prompt 版完全不動：

- 工具清單多一個 `no-query`，沒有參數，描述列出第一輪錯的那幾類（閒聊、報告本身、效能數字、程式碼、授權、設定值、歸屬、常識），要模型「只有它、不跟別的一起叫」。
- `tool_choice` 由 `auto` 改 `required`：每一題都一定是工具呼叫，不會再有「改用文字回答」的 8 題。
- 讀回來時只要出現 `no-query`，整個計畫就是空的，就算旁邊還有別的呼叫；寧可不答。
- `path` 的兩個節點參數用 `$defs` 共用一份 enum。strict schema 的 `$defs` 只能在一個工具內共用，所以只省這一份；token 大約仍是 prompt 版的兩倍，這是「一個運算子一個工具」的結構成本。
- tools 版 prompt 的輸出規則改成「該輸出 [] 時呼叫 no-query」。

同一個腳本、同樣 148 題。

**第二輪跑的結果：tools 臂 148 次呼叫全部被 API 拒絕**（failed calls 148、token 0、計畫全空），結果檔 `planner-modes-r2-failed.md`。當時結果檔沒印錯誤訊息，只能從「每一題都失敗、prompt 臂正常」推斷是請求本身被拒，也就是 tools 的 schema 不合法；最可能是 `path` 工具用 `$ref` 又在旁邊放 `description`（strict schema 不接受 `$ref` 帶其他關鍵字）。這次學到的：對照實驗的結果檔一定要把失敗的呼叫與錯誤訊息印出來，否則「全錯」和「全失敗」在表上長得一樣。

## 第三輪：同第二輪，拿掉 `$defs`（2026-12-06）

- `path` 回到兩份 enum，整個工具清單不再有 `$defs`／`$ref`（單元測試檢查）。省那一份 enum 不值得再冒一次全拒的風險。
- 結果檔新增「Failed calls」一節，列出每一種錯誤訊息與中了幾題；腳本看到有失敗會把那一節印到螢幕。
- 其餘與第二輪相同：no-query 工具、`tool_choice: required`、no-query 出現即空計畫。

結果寫 `planner-modes-r3.md`。看 tools 的 wrong 有沒有降回 3 以下、第一輪修對的 2 題有沒有保住、Failed calls 一節不存在。

## 第三輪結果（機器 B，2026-12-06，gpt-4.1-mini，148 題各兩次）

| 題組 | n | prompt 對／錯 | tools 對／錯 | 兩版計畫相同 |
|---|---|---|---|---|
| labelled | 20 | 20／0 | 20／0 | 20 |
| hold-out 9/14 | 68 | 61／3 | 60／4 | 59 |
| hold-out fresh | 60 | 60／0 | 59／1 | 55 |
| 全部 | 148 | 141／3 | 139／5 | 134 |

沒有失敗的呼叫。no-query 被叫了 19 次，第一輪錯的 8 題不該答的題全部變成空計畫；「validation dropped 19」是計數器把 no-query 的呼叫算成被丟掉的參數，不是真的丟掉東西。

**依意圖標籤計分，tools 少對 2 題、多錯 2 題；逐題看，tools 的 5 個錯全部是「同一批事實、不同運算子」，prompt 的 3 個錯是真的錯。**

- tools 的 5 個「錯」：async → edges-of-type(async) 3 題、externals → edges-of-type(external) 1 題、db-users → dependents-of(accounts-db)＋dependents-of(ledger-db) 1 題。`GraphQueryEngine` 裡 async 是「目標是佇列或型別 async 的邊」、edges-of-type(async) 是「型別 async 的邊」；externals 是「目標是外部主機的邊」、edges-of-type(external) 是「型別 external 的邊」；兩組在這兩張圖上是同一批邊。問「哪些服務連到 accounts-db 或 ledger-db」，dependents-of 這兩個 db 正好就是答案。計分依意圖標籤，所以算錯。
- prompt 的 3 個錯：「缺流量佐證」「no request has touched」答 mentioned-only（應為 uncovered／unobserved）、「docs alone rather than code」答 unobserved-edges（應為 mentioned-only）。tools 三題都對。
- 另 5 題兩版都對、運算子不同（unobserved-edges ↔ uncovered 4 題、subgraph 種子順序 1 題）。

**成本**：prompt token 672k 對 334k，約兩倍；每題 0.81 秒對 0.69 秒。

**決定：預設留 `prompt`，tools 版留著當論文對照。** 理由：兩版在這 148 題上實質同等（tools 修對 3 題、沒有真的錯），但 token 兩倍，而 RQ2 所有數字都是 prompt 版量的；換預設要再跑一次 11/19 的回歸才能確認接續 20/20 與 scoped 4/4，換到的只是「API 幫忙擋 id」這個結構上的好處。論文可以寫：原生 tool calling 與 prompt JSON 在 148 題上實質同等，tool calling 需要 no-query 工具才不會把不該答的題硬答，且 prompt token 兩倍。

第二輪的教訓另記：對照實驗結果檔一定要印失敗的呼叫。

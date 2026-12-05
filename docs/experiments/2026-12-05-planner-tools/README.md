# 圖查詢規劃：prompt JSON 與原生 tool calling 並存（2026-12-05）

## 改了什麼

- `dependency.qa.planner-mode=prompt|tools`（預設 `prompt`，行為與 12/1 以前完全相同）。
- `prompt`：system prompt 寫「只准輸出 JSON 陣列」，回覆從第一個 `[` 切到最後一個 `]`，交給 `GraphQuery.parse` 驗證。
- `tools`：同一份 system prompt，只把輸出規則那兩行換成「以呼叫工具回答」；`GraphQueryPlanner.toolDefinitions(graph)` 把 19 個運算子各做成一個工具（strict JSON Schema：節點參數是這張圖 id 的 enum、`edges-of-type` 是四種邊型、改圖三個運算子收使用者原拼法），`LLMService.callAPIWithTools` 送 `tools` + `tool_choice: auto` + `parallel_tool_calls`，`queriesFromToolCalls` 把 `tool_calls` 轉回 `{"op","args"}` 再走同一個 `GraphQuery.parse`。
- 兩版都進同一條驗證與執行，差別只在模型把計畫交出來的通道。路由、修飾、判定都沒動。
- 節點超過 200 個時工具不列 enum（strict schema 有 enum 總數上限），只靠事後驗證，和 prompt 版一樣。目前最大的圖 train-ticket 是 99 個。

## 怎麼量

`PlannerModeComparisonTest`（`-Dqa.planner-modes=true -Dqa.archives=…`）對每一題各打一次 prompt 版、一次 tools 版，記計畫、判定、秒數、token。題目：answer-labels 20 題（有標準查詢，看 exact）、9/14 hold-out 68 句、11/29 fresh hold-out 60 句（看意圖對不對）。只量規劃器本身，不經路由，所以題數比正式線多。接續問句需要 thread，不在這裡。

機器 B 跑 `run-on-machine-b.sh`，結果寫到本目錄 `planner-modes.md`。

## 怎麼決定

Summary 表的 `exact/correct` 不少於 prompt 版、`wrong` 不多於 prompt 版，就把 `application-template.properties` 的預設改成 `tools`，並把 refiner 第九輪的題庫再跑一次（`docs/experiments/2026-11-19-refiner-regression/run-on-machine-b.sh`）確認接續 20/20、scoped 4/4 不變。否則留 `prompt`，tools 版留著當論文的對照。

## 單元測試（不打 API）

`GraphQueryPlannerToolsTest`：旗標解析、兩版 prompt 只差輸出規則、工具定義涵蓋所有運算子且 strict、tool_calls 轉計畫（含順序、驗證掉假節點、改名的參數、沒呼叫改讀文字、超過上限截斷）。

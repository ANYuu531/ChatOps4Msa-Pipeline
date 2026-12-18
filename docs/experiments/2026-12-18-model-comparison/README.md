# 不同聊天模型的對照（2026-12-18 起）

要回答的問題：為什麼用現在這個模型（`gpt-4.1-mini`）。做法是同一版程式、同一份題目，只換聊天模型。embedding 模型（`text-embedding-3-small`）、門檻、提示詞都不動。靜態抽取不呼叫 LLM，不在比較範圍。

模型清單還沒定：先在機器 B 列出這把 key 能用的模型，再從裡面挑（現行的、同代較小的、同代較大的、較新一代的各一個）。

```bash
KEY=$(grep '^openai.api.key=' src/main/resources/application.properties | cut -d= -f2)
curl -s https://api.openai.com/v1/models -H "Authorization: Bearer $KEY" \
  | python3 -c "import sys,json; print('\n'.join(sorted(m['id'] for m in json.load(sys.stdin)['data'])))"
```

有些模型不接受 `temperature=0`。程式遇到這種拒絕會改成不帶這個參數重送，並在結果摘要與啟動後的 log 註明；這種模型是在預設溫度下跑的，比較時要另外標示。

## 一、問句回答（全自動）

封存的英文測試集 215 句，每個模型各跑一次，都從空的聊天快取開始，所以每個模型的呼叫數和 token 用量都量得到。

```bash
bash docs/experiments/2026-12-18-model-comparison/run-qa-on-machine-b.sh gpt-4.1-mini <模型2> <模型3> …
```

產出：`results/<模型>/en-test-{summary,per-question,scores}`，以及並排的 `qa-models.md`（路由直接回答、改寫採用與其中的錯、規劃器的錯、整條流程的錯與上界、呼叫數與 token）。

讀法：
- 「路由直接回答」不經過聊天模型，每一列都相同；不同的話表示 embedding 或程式變了，那次結果不能用。
- 現行模型這次是重新呼叫的，數字可能和 12/16 那次（`../2026-12-15-english-only/results-test2/`：73 錯 2、87 錯 0、整條流程 7）差一兩句；論文報的仍是 12/16 那次，這裡的差距本身就是同一模型重跑的變動幅度。
- 測試集沒有因為這次對照被讀過或拿來改程式。

## 二、流量腳本（Bank of Anthos，要人在 Discord 操作）

先用現行模型跑完，確認 12/18 的修正（`92ccaee`）之後成功率是多少，再換模型；否則修正和模型兩個變因分不開。

換模型不用重編：

```bash
MODEL=<模型> docker compose up -d chatops4msa      # 不給 MODEL 就是 application.properties 裡的
docker logs chatops4msa 2>&1 | grep "chat model"    # 確認實際用的模型
```

每一次執行：
1. Bank of Anthos 的 pod 全部重啟（Istio 的計數器是累計的，不歸零會把上一次的邊算進來）。
2. `/get dependency analysis`，第 1 層開著（正式設定）。
3. 被問到值就回答。**留空送出表示「沒有這個值」**，不會再問；暫時不想答的不要留空送出。
4. 到 7/7 或連續兩輪沒有進展就停，不按 Generate report。

每個模型 5 次，記在下表（一次一列）：

| 模型 | 次 | 第一輪 | 被問的值（依序） | 回答幾次 | 「Changed before sending」拿掉了什麼 | 最後 | 停住的原因 |
|---|---|---|---|---|---|---|---|
| | | | | | | | |

要報的數字：每個模型到 7/7 的次數／5、操作者平均回答幾次。5 次只能看出大的差別（例如 5/5 對 1/5），差一次不能下結論。

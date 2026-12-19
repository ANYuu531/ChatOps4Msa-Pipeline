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
| gpt-4.1-mini | 1 | 1/5（只有入口探測；腳本 0 步，全部等值） | username、password、account_num、amount、uuid | 1 | （附件沒讀到） | 7/7、資料層 5/5 | 補值後一輪就到 7/7 |
| gpt-4.1-mini | 2 | 1/5（同上） | username、password、account_num、contact_account_num、contact_label | 1（答案檔：前三個有值，後兩個留空） | （附件沒讀到） | 7/7、資料層 5/5 | 補值後一輪就到 7/7 |
| gpt-4.1-mini | 3 | 1/5（同上） | 同第 2 次 | 1（同第 2 次） | （附件沒讀到） | 7/7、資料層 5/5 | 補值後一輪就到 7/7 |
| gpt-4.1-mini | 4 | 1/5（同上） | 同第 2 次 | 1（同第 2 次） | （附件沒讀到） | 7/7、資料層 5/5 | 補值後一輪就到 7/7 |
| gpt-4.1-mini | 5 | 1/5（同上） | 第一批 username、password、account_num、amount、uuid；第二批 contact_account_num、contact_label | 2（第一批五個都有值；第二批兩個留空） | （附件沒讀到） | 7/7、資料層 5/5 | 第一批補值後 5/7（轉帳請求還在等第二批的值）；第二批留空後到 7/7 |
| gpt-4.1-2025-04-14 | 1 | 1/5（同上） | 第一批 username、password、account_num（它指「登入者自己的帳號」）；第二批 recipient_account_num | 2（第一批三個都有值；第二批留空） | （附件沒讀到） | 7/7、資料層 5/5 | 第一批後 6/7（差 ledgerwriter→balancereader）；第二批留空後到 7/7 |
| gpt-4.1-2025-04-14 | 2 | 1/5（同上） | username、password、account_num | 1（三個都有值） | （附件沒讀到） | 7/7、資料層 5/5 | 補值後一輪就到 7/7。按 Provide values 時 bot 約兩分鐘沒回應（Discord 顯示未及時回應、沒有「Got it」那則回覆），之後自己續跑，只跑了一輪補充 |
| gpt-4.1-2025-04-14 | 3 | 1/5（同上） | username、password、account_num（自己的帳號）、external_account_num、external_routing_num | 1（前三個有值，後兩個留空） | （附件沒讀到） | 7/7、資料層 5/5 | 補值後一輪就到 7/7 |
| gpt-4.1-2025-04-14 | 4 | 1/5（同上） | 第一批 username、password、account_num（自己的帳號）、recipient_account_num；第三輪又問 contact_account_num、contact_label | 2（第一批前三個有值、recipient_account_num 留空；第二批兩個留空） | （附件沒讀到） | **6/7**、資料層 5/5 | 沒到：補充輪一 6/7（差 ledgerwriter→balancereader），之後三輪都停在 6/7（第二輪照送、第三輪被擋著等 contact 兩個值、第四輪留空後照送）。收款帳號被問成 `recipient_account_num`／`contact_account_num`，答案檔只有 `account_num`，所以三個收款欄位都是留空；真的操作者答得出來，這一次沒到不能全算在模型上 |
| gpt-4.1-2025-04-14 | 5 | 1/5（同上） | 同第 3 次 | 1（同第 3 次） | （附件沒讀到） | 7/7、資料層 5/5 | 補值後一輪就到 7/7 |
| gpt-6-luna | 1 | 1/5（同上） | 第一批 username、password、recipient_account_num；第二批 own_account_num、external_account_num、external_routing_num | 2（第一批只有帳號密碼有值；其餘四個都留空） | （附件沒讀到） | **5/7**、資料層 5/5 | **不列入比較**：兩輪補充都停在 5/7（差 frontend→ledgerwriter、ledgerwriter→balancereader）。它唯一問的收款帳號叫 `recipient_account_num`，答案檔沒有這個名字，轉帳從頭到尾沒有收款帳號可用。量到的是答案檔認不認得變數名，不是模型。跑到這裡先停，`gpt-6-luna` 其餘四次等答案檔修好再跑 |

`gpt-4.1-mini` 小計：5 次都到 7/7；操作者回答 1、1、1、1、2 次。

`gpt-4.1-2025-04-14` 小計：5 次有 4 次到 7/7（第 4 次停在 6/7，見該列）；操作者回答 2、1、1、2、1 次。

從 `gpt-4.1` 第 2 次起，bot 對按鈕和 `!exp` 訊息偶爾晚一到兩分鐘才回應（Discord 顯示「未及時回應」），之後自己接著做；原因要看機器 B 的 log，不影響量到的涵蓋率。

第 2 次起是 `659612e`、答案檔作答、機器 B 的腳本重啟 pod。

第 1 次的備註（12/18 17:42 送出，程式 `0d0f819`，pod 剛重啟）：

- 第一輪的分母是 5、資料層 3/3，補值後那一輪變成 7、5/5。第一輪少掉的是跟 `userservice`、`contacts` 有關的邊，原因還沒查。
- `amount`、`uuid` 不需要問人也問了。
- 14:33 那一次不算：容器 hosts 沒有 `bankofanthos.local`（transport error 1）、pod 也沒重啟。

## 流量實驗不用人顧的跑法（2026-12-18 加）

每次執行原本要人在機器 B 重啟 pod、在 Discord 表單貼密碼，換模型還要重建容器。改成機器 B 設定一次：

```bash
git pull
mkdir -p experiment
cat > experiment/operator-answers.properties <<'ANS'
username=testuser
password=（自己填）
account_num=1033623433
amount=10.00
uuid=tx-${time}
ANS
EXPERIMENT_DIR=/experiment docker compose up -d --build chatops4msa
nohup bash docs/experiments/2026-12-18-model-comparison/traffic-driver.sh > experiment/driver.out 2>&1 &
```

- **答案檔**（`experiment/operator-answers.properties`，在 `.gitignore` 裡，不會 commit）代替操作者：bot 照樣問、照樣在頻道列出問了什麼；按「Provide values」時不開表單，檔案裡有的鍵用檔案的值，沒有的鍵當作留空（＝沒有這個值）。所以每一次的操作者行為完全一樣。`amount`、`uuid` 也放：留空會被當成「沒有這個值」，轉帳請求少了金額就走不到 `ledgerwriter`；真的操作者被問到也會隨手填一個，第 1 次就是這樣填的。`${time}` 會換成作答當下的時間，每次的交易編號才不重複。這兩個值其實不該問人，被問了幾次照樣記在表裡。
- **`traffic-driver.sh`** 聽 Discord 上的 `!exp <編號> restart`／`!exp <編號> model <模型名>`，在機器 B 重啟 pod、換模型；`!exp status` 讓 bot 回覆它的狀態檔。
- 進入點的 hosts 改寫在 `docker-compose.yaml` 的 `extra_hosts`，重建容器不會掉。

這些是在第 1 次之後加的（第 1 次是 `0d0f819`、人工填表）。改動不碰腳本產生，只是把人工步驟換掉；第 1 次要不要在新版重跑，由使用者決定。

### 答案檔改成看問題內容作答（2026-12-19 加）

上面十一次用的答案檔只認變數名，而變數名是模型自己取的：`gpt-4.1-mini` 每次把收款帳號叫 `account_num`，`gpt-4.1` 有時把 `account_num` 當成登入者自己的帳號、收款帳號另叫 `recipient_account_num` 或 `contact_account_num`，`gpt-6-luna` 只問了 `recipient_account_num`。答案檔不認得的名字被當成「沒有這個值」，`gpt-4.1` 第 4 次（6/7）與 `gpt-6-luna` 第 1 次（5/7）都是這樣少了收款帳號。真的操作者看到問題就答得出來，所以那兩次量到的是答案檔，不是模型。

答案檔多一種寫法：`正規表示式 => 值`，比對的是「變數名＋問題文字」（不分大小寫），規則先比、照檔案順序，都不符合才比名字。機器 B 的答案檔在原本五行前面加兩行：

```
(?=.*account)(?=.*(own|logged-in|belonging to \{\{username)) => 1011226111
(?=.*account)(?=.*(recipient|contact|another|different|receive|pay)) => 1033623433
```

這兩條規則是看過上面十一次實際被問的句子之後寫的，等於事後替操作者補上判斷力；寫論文時要照實說明。因為操作者的行為變了，**上面十一次不列入比較，三個模型在新版上各重跑五次**（紀錄在下一節）。

要報的數字：每個模型到 7/7 的次數／5、操作者平均回答幾次。5 次只能看出大的差別（例如 5/5 對 1/5），差一次不能下結論。

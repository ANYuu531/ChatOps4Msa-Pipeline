# 硬問句第三批（第五批 hold-out，2026-12-08 晚）

## 為什麼

12/8 的第二次路由修正（否定規則收窄成 `NEGATED_OBSERVATION`，只認「否定落在觀測／流量上」）是看著第四批那一句錯改的，第四批對這條規則不再是乾淨的 hold-out。使用者決定再寫第五批。

## 問句集

`src/test/resources/qa/router-holdout-hard3.tsv`，90 句，形狀同前兩批硬問句（13 意圖×3×2 專案＋none 6×2）。另一個 agent 盲寫：只拿到意圖說明、元件名、風格要求；沒看過例句、前四批、改寫 prompt、兩次修正。這次的要求：

- 約三分之一對照句，**否定落在被排除的東西上，否定詞各不相同**（不算、不要、別給我、排除、扣掉、從沒、未曾、not、no need、without、excluding、skip、minus、apart from、other than、leave out…），否定的對象也輪流換（宣告側、真流量側、間接、方向、叢集內外）。結果 28 句。
- 拼錯服務名 22 句。
- `none` 12 句中 **7 句點名真實服務**（寫 NetworkPolicy 只允許 frontend 打 userservice、重啟 ledgerwriter、把 ts-order-service 調到三個 replica…）——第四批規劃器錯的那句就是這種「點名服務的請求」。
- 中 44／英 30／夾雜 16。

寫完換過兩句（和前幾批太像，`RouterHoldoutDatasetTest.theThirdHardHoldoutIsWellFormedAndRepeatsNothing` 抓到，請同一個 agent 改）。

**事先就看到、故意不改的**：兩句觀測到的對照句把「沒流量」放在被排除的那半句（「只要服務網格真的看到有封包的那些呼叫 寫在設定檔裡但沒流量的別給我」「…設定檔裡寫的但沒走過的不要」）。`NEGATED_OBSERVATION` 看到「沒流量」「沒走過」就會翻成未覆蓋——如果 embedding 先選了觀測到，這兩句會錯。這是規則「否定落在觀測上」的邊界：否定確實落在流量上，但那半句是被排除的。另外一句未覆蓋（"which declared deps got zero actual traffic"）沒有否定詞，靠向量。

## 怎麼跑（機器 B）

```bash
cd ~/ChatOps4Msa-Pipeline && git pull
bash docs/experiments/2026-12-08-hard-holdout-3/run-on-machine-b.sh
```

三段同 12/7（改寫管線、前後回答、規劃器通道），`-Dqa.holdout=hard3`，約 40–50 分鐘。

## 怎麼讀

- 有把握但錯：第二次修正後的乾淨數字。0 → 論文「修正後 1／30」改成「修正後兩批 0／(30＋N)」；>0 → 看是不是上面那兩句（規則邊界）還是新形狀。
- 點名服務的 7 句 none：規劃器會不會又把請求當成路徑／加線——第四批出現的新弱點有沒有重現。
- 改寫：採用但錯仍要是 0；規劃器在這批錯幾句、改寫救回幾句。

結果回來後填在這裡的「## 結果」。

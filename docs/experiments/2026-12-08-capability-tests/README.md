# 按能力的系統化測試（CheckList-style，2026-12-08）

## 為什麼

一批批寫硬問句，每批偶然撞到一個新形狀，只能知道「有這種錯」，不知道「這類問句錯多少」。CheckList（Ribeiro et al., ACL 2020）按能力寫模板、大量填值，量每種能力的失敗率，並用 INV（擾動後答案不該變）與 DIR（擾動後答案該變成另一個）成對檢查。

## 模板與句子

- `templates.tsv`：156 個模板，由一個 agent 盲寫（只看到 13 種問法的一行說明與能力清單，沒看過路由例句、前幾批 hold-out、改寫 prompt、規則）。8 種能力：

| 能力 | 測什麼 | 模板 |
|---|---|---|
| negation-observed | 否定落在觀測／流量上 → 未覆蓋；去掉否定 → 觀測到（DIR 成對） | 18 |
| exclusion | 問 A、點名 B 只為排除，否定落在被排除的部分；8 組鄰近問法，否定詞各不相同 | 24 |
| direction | 上游與下游、被動句、插副詞（「被哪些服務直接依賴」）（DIR 成對） | 18 |
| transitivity | 一跳與整條鏈（DIR 成對） | 18 |
| typo | 同一句、服務名拼錯（INV 成對） | 18 |
| request-naming-service | 點名服務的指令（重啟、擴充、寫 NetworkPolicy、翻譯報告）→ none | 18 |
| goal-first | 同一句、前面加目的（INV 成對） | 18 |
| language | 同一句中、英、夾雜（INV 成對） | 24 |

  MFT 40、INV 60（26 組）、DIR 56（28 組）。
- `generate.py`（固定種子）把 `{X}`／`{Y}`／`{X~}`（拼錯的 X）填成兩個專案的服務名，有服務名的模板每專案填 2 次，同組成員用同一組服務名。遮罩後與路由例句、改圖／離題例句、前五批 hold-out 太像（bigram Jaccard ≥ 0.8）的整組丟掉，共 18 組（例如「X 依賴哪些服務」「is there a path from X to Y」）。產出 `src/test/resources/qa/router-capability.tsv`，474 句，兩專案各 237。
- `RouterHoldoutDatasetTest.theCapabilityTestsAreWellFormed` 離線檢查：專案與意圖存在、每句有能力標記、INV 組意圖相同、DIR 組意圖互異、沒有和例句近似重複。

## 怎麼跑（機器 B）

```bash
cd ~/ChatOps4Msa-Pipeline && git pull
bash docs/experiments/2026-12-08-capability-tests/run-on-machine-b.sh
```

跑 `QuestionRefinerHoldoutTest -Dqa.holdout=capability`（路由＋改寫＋規劃器），再用 `score.py` 依能力出表：路由直接回答幾句、其中錯幾句（該能力上的 selective risk）、交給後面幾句、規劃器錯幾句、整條管線最後答錯的比例、INV／DIR 組有任一句錯的比例。

## 怎麼讀

- **router wrong** 依能力看：否定、排除、方向這三種預期最高（雙編碼器的已知限制）。若某能力的路由錯誤率明顯高於整體，論文寫成「這類問句應交給規劃器」，而不是再補規則。
- **failure rate** 是整條管線最後答錯的比例；若規劃器在某能力上也高（例如點名服務的請求），那是規劃器的界線。
- 這批句子是模板填出來的，分布不是使用者會問的分布；它回答「每種能力錯多少」，不取代 hold-out 的錯誤率上限。

結果回來後填在這裡的「## 結果」。

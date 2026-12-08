#!/bin/bash
# 機器 B：第三批 hold-out「硬問句」90 句（src/test/resources/qa/router-holdout-hard.tsv）。真的 OpenAI。
# 為什麼要這一批：11/29 的新 60 句上規劃器本來就全對，量不出改寫有沒有幫助。這 90 句由一個沒看過
# 路由例句、沒看過前兩批 hold-out、沒看過改寫 prompt 的 agent 寫成：口語、中英夾雜、服務名拼錯、
# 先講目的再問、句子很長或很短。看三件事：
#   1/3 QuestionRefinerHoldoutTest：路由沒把握的句子，規劃器直接處理 vs 改寫管線（同 102 句實驗的定案設定）
#   2/3 RefinerAnswerRegressionTest：加修飾前、後、strict 三手臂實際回答，以回答提到的節點集合計分，重複 3 次
#   3/3 PlannerModeComparisonTest：規劃器的兩種輸出通道（prompt JSON vs tool calling）在這 90 句上
# 用法（在 repo 根目錄）：bash docs/experiments/2026-12-07-hard-holdout/run-on-machine-b.sh
# 費用：約 90 句 ×（改寫 2 次＋回答 3×3 次＋通道 2 次）≈ 1,200 次小呼叫，40–50 分鐘。
set -u
D=docs/experiments/2026-12-07-hard-holdout
R=$D/results
A=docs/experiments/archives/824657585331372043
BOA_RUNTIME=$A-1790044430313.json
TT=$A-1788873374309.json
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/hard-holdout.XXXX")
command -v mvn >/dev/null || { echo "找不到 mvn"; exit 1; }
[ -f src/main/resources/application.properties ] || { echo "缺 src/main/resources/application.properties"; exit 1; }
for f in "$BOA_RUNTIME" "$TT"; do [ -f "$f" ] || { echo "缺 archive：$f（先 git pull）"; exit 1; }; done
[ -f src/test/resources/qa/router-holdout-hard.tsv ] || { echo "缺 router-holdout-hard.tsv（先 git pull）"; exit 1; }
mkdir -p "$KEEP" "$R"
[ -f target/qa-calibration/embeddings-cache.json ] && cp target/qa-calibration/embeddings-cache.json "$KEEP/"
[ -f target/qa-calibration/chat-cache.json ] && cp target/qa-calibration/chat-cache.json "$KEEP/"
if [ -d target ] && [ ! -w target ] || find target -not -user "$(id -un)" 2>/dev/null | grep -q .; then
  echo "target/ 裡有不是你的檔案，mvn clean 會刪不掉。先執行：sudo chown -R \"\$USER\":\"\$USER\" target"; exit 1
fi
mvn -q clean compile test-compile > "$LOG/compile.log" 2>&1 || { echo "編譯失敗，log 在 $LOG/compile.log"; tail -30 "$LOG/compile.log"; exit 1; }
mkdir -p target/qa-calibration
cp "$KEEP"/*.json target/qa-calibration/ 2>/dev/null
T="-Dsurefire.failIfNoSpecifiedTests=false"
O=target/qa-calibration
H="-Dqa.holdout=hard"
keep() { if [ -f "$O/$1" ]; then cp "$O/$1" "$R/$2"; else echo "   沒有產出 $1，log 在 $3"; tail -15 "$3"; fi; }

echo "== 0/3 資料集本身（離線）：90 句、每類 6 句、none 12 句、沒有和例句或前兩批重複"
mvn -q test -Dtest=RouterHoldoutDatasetTest#theHardHoldoutIsWellFormedAndRepeatsNothing $T > "$LOG/dataset.log" 2>&1 && echo "   OK" || { echo "   資料集檢查沒過："; grep -E "nearly|same as|repeated|unknown|expected" "$LOG/dataset.log" | head; }

echo "== 1/3 路由沒把握的句子：規劃器 vs 改寫管線（定案設定：全部意圖、判定開）"
rm -f $O/refine-summary.md $O/refine-per-question.csv $O/refine-band.csv
mvn -q test -Dqa.calibrate=true $H -Dtest=QuestionRefinerHoldoutTest $T > "$LOG/refine.log" 2>&1
keep refine-summary.md refine-summary.md "$LOG/refine.log"
[ -f $O/refine-per-question.csv ] && cp $O/refine-per-question.csv "$R/"
[ -f $O/refine-band.csv ] && cp $O/refine-band.csv "$R/"

echo "== 2/3 實際回答：加修飾前、後、strict，重複 3 次"
rm -f $O/refiner-answers.md $O/refiner-answers.csv
mvn -q test -Dqa.answers=true -Dqa.answer.repeats=3 $H -Dqa.archives="$BOA_RUNTIME,$TT" -Dtest=RefinerAnswerRegressionTest $T > "$LOG/answers.log" 2>&1
keep refiner-answers.md refiner-answers.md "$LOG/answers.log"
[ -f $O/refiner-answers.csv ] && cp $O/refiner-answers.csv "$R/"

echo "== 3/3 規劃器兩種輸出通道"
mvn -q test -Dqa.planner-modes=true $H -Dqa.planner-modes.fresh=false -Dqa.archives="$BOA_RUNTIME,$TT" "-Dqa.planner-modes.out=$R/planner-modes.md" -Dtest=PlannerModeComparisonTest $T > "$LOG/planner-modes.log" 2>&1
[ -f "$R/planner-modes.md" ] || { echo "   沒有產出 planner-modes.md，log 在 $LOG/planner-modes.log"; tail -15 "$LOG/planner-modes.log"; }

cp $O/*.json "$KEEP/" 2>/dev/null
echo
echo "---- 1/3 改寫管線（看：規劃器對／錯、管線對／錯、採用、採用但錯、有把握的比例）"
[ -f "$R/refine-summary.md" ] && sed -n '1,60p' "$R/refine-summary.md"
echo
echo "---- 2/3 回答（看：68 句那次是 F1 0.943→0.989；這裡要看 before／after／strict 三列，以及沒有一句變低）"
[ -f "$R/refiner-answers.md" ] && sed -n '1,/^## Questions whose queries changed/p' "$R/refiner-answers.md" | sed '$d'; [ -f "$R/refiner-answers.md" ] && sed -n '/^### The third arm/,/^## /p' "$R/refiner-answers.md" | sed '$d'
echo
echo "---- 3/3 通道"
[ -f "$R/planner-modes.md" ] && sed -n '/^## Summary/,/^## Where/p' "$R/planner-modes.md" | sed '$d'
echo
echo "完整結果在 $R/；log：$LOG"
echo "傳回來：git add $D src/test/resources/qa/router-holdout-hard.tsv && git commit -m 'hard hold-out: machine B results' && git push"
echo "（push 不行的話，把上面「----」開始的幾段貼給我就好）"

#!/bin/bash
# 機器 B：路由修正後的再驗（2026-12-08）。真的 OpenAI。
# 12/7 的硬問句 90 句量到路由「有把握但錯」4 句（三句「真的有流量的、宣告的不算」被路到未覆蓋、
# 一句「報告翻成英文」被路到關於報告）。修了三處（SemanticRouter）：
#   ① observed-edges 加四句對照例句（「宣告的不算」「not just the declared ones」）
#   ② 否定規則加例外 EXCLUDES_DECLARED：否定落在「宣告」上時不翻成未覆蓋，反而翻成觀測到
#   ③ OFF_TOPIC_EXAMPLES：翻譯／縮短／寄 email 這類對報告文字的請求，像改圖句一樣只否決、交給規劃器
# 門檻 T/M/H 沒動。改了例句就要在沒看過的句子上再量，所以另請一個 agent 寫了第四批 90 句
# （router-holdout-hard2.tsv，約三分之一是「問 A 但點名 B 來排除」的對照句）。
# 兩段：
#   A. 回頭驗前三批（102／60／90 句）：那 4 句有沒有修好、其他句子沒有一句變成有把握但錯、覆蓋率沒掉
#   B. 第四批 90 句跑同樣三個實驗（改寫管線、前後回答、規劃器通道）
# 用法（在 repo 根目錄）：bash docs/experiments/2026-12-08-router-fix/run-on-machine-b.sh
# 費用：A 段多半是 embedding 與改寫呼叫（例句變了，改寫 prompt 跟著變，快取不會命中），B 段同 12/7，合計約 60 分鐘。
set -u
D=docs/experiments/2026-12-08-router-fix
R=$D/results
A=docs/experiments/archives/824657585331372043
BOA_RUNTIME=$A-1790044430313.json
TT=$A-1788873374309.json
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/router-fix.XXXX")
command -v mvn >/dev/null || { echo "找不到 mvn"; exit 1; }
[ -f src/main/resources/application.properties ] || { echo "缺 src/main/resources/application.properties"; exit 1; }
for f in "$BOA_RUNTIME" "$TT"; do [ -f "$f" ] || { echo "缺 archive：$f（先 git pull）"; exit 1; }; done
[ -f src/test/resources/qa/router-holdout-hard2.tsv ] || { echo "缺 router-holdout-hard2.tsv（先 git pull）"; exit 1; }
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
keep() { if [ -f "$O/$1" ]; then cp "$O/$1" "$R/$2"; else echo "   沒有產出 $1，log 在 $3"; tail -15 "$3"; fi; }

echo "== 0 離線：否定規則例外、否決清單、兩批硬問句的資料集檢查"
mvn -q test -Dtest='SemanticRouterTest,RouterHoldoutDatasetTest' $T > "$LOG/offline.log" 2>&1 && echo "   OK" || { echo "   離線測試沒過："; grep -E "FAIL|expected|nearly|repeated" "$LOG/offline.log" | head; }

echo "== A 回頭驗前三批：路由有把握／有把握但錯、改寫採用但錯（定案設定）"
for S in 0914 fresh hard; do
  H=""; [ "$S" = fresh ] && H="-Dqa.holdout=fresh"; [ "$S" = hard ] && H="-Dqa.holdout=hard"
  rm -f $O/refine-summary.md $O/refine-per-question.csv
  mvn -q test -Dqa.calibrate=true $H -Dtest=QuestionRefinerHoldoutTest $T > "$LOG/recheck-$S.log" 2>&1
  keep refine-summary.md recheck-$S.md "$LOG/recheck-$S.log"
  [ -f $O/refine-per-question.csv ] && cp $O/refine-per-question.csv "$R/recheck-$S-per-question.csv"
done

H="-Dqa.holdout=hard2"
echo "== B1 第四批：路由沒把握的句子，規劃器 vs 改寫管線"
rm -f $O/refine-summary.md $O/refine-per-question.csv $O/refine-band.csv
mvn -q test -Dqa.calibrate=true $H -Dtest=QuestionRefinerHoldoutTest $T > "$LOG/refine.log" 2>&1
keep refine-summary.md refine-summary.md "$LOG/refine.log"
[ -f $O/refine-per-question.csv ] && cp $O/refine-per-question.csv "$R/"

echo "== B2 第四批：實際回答，加修飾前、後、strict，重複 3 次"
rm -f $O/refiner-answers.md $O/refiner-answers.csv
mvn -q test -Dqa.answers=true -Dqa.answer.repeats=3 $H -Dqa.archives="$BOA_RUNTIME,$TT" -Dtest=RefinerAnswerRegressionTest $T > "$LOG/answers.log" 2>&1
keep refiner-answers.md refiner-answers.md "$LOG/answers.log"
[ -f $O/refiner-answers.csv ] && cp $O/refiner-answers.csv "$R/"

echo "== B3 第四批：規劃器兩種輸出通道"
mvn -q test -Dqa.planner-modes=true $H -Dqa.planner-modes.fresh=false -Dqa.archives="$BOA_RUNTIME,$TT" "-Dqa.planner-modes.out=$R/planner-modes.md" -Dtest=PlannerModeComparisonTest $T > "$LOG/planner-modes.log" 2>&1
[ -f "$R/planner-modes.md" ] || { echo "   沒有產出 planner-modes.md，log 在 $LOG/planner-modes.log"; tail -15 "$LOG/planner-modes.log"; }

cp $O/*.json "$KEEP/" 2>/dev/null
echo
for S in 0914 fresh hard; do
  echo "---- A $S（看 all 那一列：router conf-wrong 要是 0、+ accepted wrong 要是 0、coverage 不低於 12/7 前）"
  [ -f "$R/recheck-$S.md" ] && sed -n '/^## coverage/,/^## the deferred/p' "$R/recheck-$S.md" | sed '$d' | head -8
done
echo "---- A hard：12/7 錯的那 4 句現在路到哪"
[ -f "$R/recheck-hard-per-question.csv" ] && grep -E '不要宣告的|宣告的不算|not the declared ones|翻成英文' "$R/recheck-hard-per-question.csv" | cut -d, -f4-9
echo
echo "---- B1 第四批改寫管線"
[ -f "$R/refine-summary.md" ] && sed -n '1,60p' "$R/refine-summary.md"
echo
echo "---- B2 第四批回答"
[ -f "$R/refiner-answers.md" ] && sed -n '1,/^## Questions whose queries changed/p' "$R/refiner-answers.md" | sed '$d'
echo
echo "---- B3 第四批通道"
[ -f "$R/planner-modes.md" ] && sed -n '/^## Summary/,/^## Where/p' "$R/planner-modes.md" | sed '$d'
echo
echo "完整結果在 $R/；log：$LOG"
echo "傳回來：git add $D && git commit -m 'router fix: machine B recheck + hard hold-out 2' && git push"
echo "（push 不行的話，把上面「----」開始的幾段貼給我就好）"

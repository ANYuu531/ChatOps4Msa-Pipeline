#!/bin/bash
# 機器 B：方向與範圍判定（DirectionScope，2026-12-08）重跑。真的 OpenAI。
# 1. 測試集：新模板 446 句（router-direction-fresh.tsv；規則凍結後另一個 agent 盲寫，寫規則時沒看過）。約 30 分鐘。
# 2. 重跑舊的六批（能力測試 474、9/14 102、11/29 60、hard、hard2、hard3）：改寫與規劃器的 prompt 沒變，
#    快取應該幾乎全中，只是確認本機離線重播的數字。
# 3. 用重跑的校準集重算錯誤率上限（selective_risk.py --results）。
# 用法（在 repo 根目錄）：bash docs/experiments/2026-12-08-direction-scope/run-on-machine-b.sh
set -u
E=docs/experiments/2026-12-08-direction-scope
R=$E/results
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/direction.XXXX")
command -v mvn >/dev/null || { echo "找不到 mvn"; exit 1; }
[ -f src/main/resources/application.properties ] || { echo "缺 src/main/resources/application.properties"; exit 1; }
[ -f src/test/resources/qa/router-direction-fresh.tsv ] || { echo "缺 router-direction-fresh.tsv（先 git pull）"; exit 1; }
mkdir -p "$KEEP" "$R"
[ -f target/qa-calibration/embeddings-cache.json ] && cp target/qa-calibration/embeddings-cache.json "$KEEP/"
[ -f target/qa-calibration/chat-cache.json ] && cp target/qa-calibration/chat-cache.json "$KEEP/"
if [ -d target ] && [ ! -w target ] || find target -not -user "$(id -un)" 2>/dev/null | grep -q .; then
  echo "target/ 裡有不是你的檔案，先執行：sudo chown -R \"\$USER\":\"\$USER\" target"; exit 1
fi
mvn -q clean compile test-compile > "$LOG/compile.log" 2>&1 || { echo "編譯失敗，log 在 $LOG/compile.log"; tail -30 "$LOG/compile.log"; exit 1; }
mkdir -p target/qa-calibration; cp "$KEEP"/*.json target/qa-calibration/ 2>/dev/null
T="-Dsurefire.failIfNoSpecifiedTests=false"; O=target/qa-calibration

echo "== 0 離線：判定規則、路由、改寫、資料集"
mvn -q test -Dtest='DirectionScopeTest,SemanticRouterTest,QuestionRefinerTest,RouterHoldoutDatasetTest' $T > "$LOG/offline.log" 2>&1 && echo "   OK" || { echo "   離線測試沒過："; grep -E "FAIL|expected" "$LOG/offline.log" | head; }

run() {  # $1 = -Dqa.holdout 值（空 = 9/14），$2 = 輸出名
  local H=""; [ -n "$1" ] && H="-Dqa.holdout=$1"
  rm -f $O/refine-summary.md $O/refine-per-question.csv
  mvn -q test -Dqa.calibrate=true $H -Dtest=QuestionRefinerHoldoutTest $T > "$LOG/$2.log" 2>&1
  if [ -f $O/refine-per-question.csv ]; then cp $O/refine-summary.md "$R/$2-summary.md"; cp $O/refine-per-question.csv "$R/$2-per-question.csv"; echo "   $2 OK"
  else echo "   $2 沒有產出，log 在 $LOG/$2.log"; tail -15 "$LOG/$2.log"; fi
  cp $O/*.json "$KEEP/" 2>/dev/null
}

echo "== 1 測試集：新模板 446 句"
run direction direction
[ -f "$R/direction-per-question.csv" ] && python3 docs/experiments/2026-12-08-capability-tests/score.py "$R/direction-per-question.csv" > "$R/direction-scores.md"

echo "== 2 重跑舊的六批（應該幾乎全走快取）"
run capability recheck-capability
run "" recheck-0914
run fresh recheck-fresh
run hard recheck-hard
run hard2 recheck-hard2
run hard3 recheck-hard3
[ -f "$R/recheck-capability-per-question.csv" ] && python3 docs/experiments/2026-12-08-capability-tests/score.py "$R/recheck-capability-per-question.csv" > "$R/recheck-capability-scores.md"

echo "== 3 錯誤率上限（校準集 162 句，r* = 10%）"
python3 docs/experiments/2026-12-08-selective-risk/selective_risk.py --calibration clean --rstar 0.10 --results "$R" > "$R/selective-risk-r10.md" 2>&1 && head -12 "$R/selective-risk-r10.md"

echo
echo "---- 測試集依能力"
[ -f "$R/direction-scores.md" ] && sed -n '1,8p' "$R/direction-scores.md"
echo
echo "完整結果在 $R/；log：$LOG"
echo "傳回來：git add $E && git commit -m 'direction-scope: machine B results' && git push"

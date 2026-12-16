#!/bin/bash
# 機器 B：規劃器兩種輸出通道的 token 數，只算英文題。
# 和 12/5 第三輪同一組題目（有標準查詢的 20 題＋9/14 hold-out 68 句＋11/29 hold-out 60 句，共 148 題），
# 加 -Dqa.planner-modes.lang=en 只留英文的 72 題；兩種通道各打一次。正式程式沒有改。
# 用法（在 repo 根目錄）：bash docs/experiments/2026-12-16-english-rq/run-tokens-on-machine-b.sh [archive1.json,archive2.json]
#   不給：到 dep-reports/ 找最新的 bank-of-anthos 與 train-ticket 各一份（和 12/5 一樣）。
# 費用：72 題 × 2 次小呼叫，約 3 分鐘。
set -u
D=docs/experiments/2026-12-16-english-rq
ARCHIVES=${1:-}
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/planner-tokens.XXXX")
command -v mvn >/dev/null || { echo "找不到 mvn"; exit 1; }
[ -f src/main/resources/application.properties ] || { echo "缺 src/main/resources/application.properties"; exit 1; }
mkdir -p "$KEEP"
[ -f target/qa-calibration/embeddings-cache.json ] && cp target/qa-calibration/embeddings-cache.json "$KEEP/"
mvn -q clean compile test-compile > "$LOG/compile.log" 2>&1 || { echo "編譯失敗，log 在 $LOG/compile.log"; tail -30 "$LOG/compile.log"; exit 1; }
mkdir -p target/qa-calibration; cp "$KEEP"/*.json target/qa-calibration/ 2>/dev/null

if [ -z "$ARCHIVES" ] && [ -d dep-reports ]; then
  A=$(grep -l "bank-of-anthos" dep-reports/*.json 2>/dev/null | xargs ls -t 2>/dev/null | head -1)
  B=$(grep -l "train-ticket" dep-reports/*.json 2>/dev/null | xargs ls -t 2>/dev/null | head -1)
  ARCHIVES=$(printf "%s\n%s\n" "$A" "$B" | grep -v '^$' | paste -sd, -)
fi
[ -n "$ARCHIVES" ] || { echo "dep-reports/ 裡沒有 bank-of-anthos／train-ticket 的 archive；請給參數"; exit 1; }
echo "archives：$ARCHIVES"

mvn -q test -Dqa.planner-modes=true -Dqa.planner-modes.lang=en "-Dqa.archives=$ARCHIVES" "-Dqa.planner-modes.out=$D/planner-modes-en.md" \
  -Dtest=PlannerModeComparisonTest -Dsurefire.failIfNoSpecifiedTests=false > "$LOG/planner-modes.log" 2>&1
[ -f "$D/planner-modes-en.md" ] || { echo "沒有產出，log 在 $LOG/planner-modes.log"; tail -20 "$LOG/planner-modes.log"; exit 1; }
cp target/qa-calibration/embeddings-cache.json "$KEEP/" 2>/dev/null

echo
sed -n '/^## Summary/,/^## Where/p' "$D/planner-modes-en.md" | sed '$d'
grep "^Tokens" "$D/planner-modes-en.md"
if grep -q "^## Failed calls" "$D/planner-modes-en.md"; then echo "---- 有呼叫失敗："; sed -n '/^## Failed calls/,/^## Where/p' "$D/planner-modes-en.md" | sed '$d'; fi
echo
echo "完整結果在 $D/planner-modes-en.md；log：$LOG"
echo "傳回來：git add $D && git commit -m 'english rq: planner channel tokens, English questions' && git push"

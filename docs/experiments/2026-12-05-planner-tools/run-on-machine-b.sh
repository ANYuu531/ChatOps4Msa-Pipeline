#!/bin/bash
# 機器 B：圖查詢規劃的兩個輸出通道對照，第三輪（no-query 工具、tool_choice required；第一輪結果在 planner-modes-r1.md，第二輪 API 全部拒絕在 planner-modes-r2-failed.md）。真的 OpenAI。
#   prompt = 「只准輸出 JSON 陣列」再從回覆切出來（12/1 以前所有實驗跑的版本）
#   tools  = 原生 tool calling：一個運算子一個工具＋no-query、節點 id 當 enum、tool_choice required、從 tool_calls 讀回來
# 同一個模型、同一份 system prompt（只差輸出規則那兩行）、同樣的 hints、temperature 0。
# 題目：answer-labels（有標準查詢）＋ 9/14 hold-out ＋ 11/29 fresh hold-out，bank-of-anthos 與 train-ticket 各一份 archive。
# 用法（在 repo 根目錄）：bash docs/experiments/2026-12-05-planner-tools/run-on-machine-b.sh [archive1.json,archive2.json]
#   不給：到 dep-reports/ 找最新的 bank-of-anthos 與 train-ticket 各一份。
# 費用：約 (20 + 68 + 60) 題 × 2 次小呼叫；約 5 分鐘。
set -u
D=docs/experiments/2026-12-05-planner-tools
ARCHIVES=${1:-}
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/planner-modes.XXXX")
command -v mvn >/dev/null || { echo "找不到 mvn"; exit 1; }
[ -f src/main/resources/application.properties ] || { echo "缺 src/main/resources/application.properties"; exit 1; }

mkdir -p "$KEEP"
[ -f target/qa-calibration/embeddings-cache.json ] && cp target/qa-calibration/embeddings-cache.json "$KEEP/"
if [ -d target ] && [ ! -w target ] || find target -not -user "$(id -un)" 2>/dev/null | grep -q .; then
  echo "target/ 裡有不是你的檔案，mvn clean 會刪不掉。先執行：sudo chown -R \"\$USER\":\"\$USER\" target"; exit 1
fi
mvn -q clean compile test-compile > "$LOG/compile.log" 2>&1 || { echo "編譯失敗，log 在 $LOG/compile.log"; tail -30 "$LOG/compile.log"; exit 1; }
mkdir -p target/qa-calibration
cp "$KEEP"/*.json target/qa-calibration/ 2>/dev/null

if [ -z "$ARCHIVES" ] && [ -d dep-reports ]; then
  A=$(grep -l "bank-of-anthos" dep-reports/*.json 2>/dev/null | xargs ls -t 2>/dev/null | head -1)
  B=$(grep -l "train-ticket" dep-reports/*.json 2>/dev/null | xargs ls -t 2>/dev/null | head -1)
  ARCHIVES=$(printf "%s\n%s\n" "$A" "$B" | grep -v '^$' | paste -sd, -)
fi
[ -n "$ARCHIVES" ] || { echo "dep-reports/ 裡沒有 bank-of-anthos／train-ticket 的 archive；請給參數"; exit 1; }
echo "archives：$ARCHIVES"

mvn -q test -Dqa.planner-modes=true "-Dqa.archives=$ARCHIVES" "-Dqa.planner-modes.out=$D/planner-modes-r3.md" \
  -Dtest=PlannerModeComparisonTest -Dsurefire.failIfNoSpecifiedTests=false > "$LOG/planner-modes.log" 2>&1
[ -f "$D/planner-modes-r3.md" ] || { echo "沒有產出，log 在 $LOG/planner-modes.log"; tail -20 "$LOG/planner-modes.log"; exit 1; }
cp target/qa-calibration/embeddings-cache.json "$KEEP/" 2>/dev/null

echo
echo "---- 摘要（第一輪：prompt 141 對 3 錯、tools 133 對 14 錯；看 tools 的 wrong 有沒有降到 3 以下）"
sed -n '/^## Summary/,/^## Where/p' "$D/planner-modes-r3.md" | sed '$d'
echo
if grep -q "^## Failed calls" "$D/planner-modes-r3.md"; then echo "---- 有呼叫失敗！錯誤訊息："; sed -n '/^## Failed calls/,/^## Where/p' "$D/planner-modes-r3.md" | sed '$d'; echo; fi
echo "---- 兩版計畫不同的題目"
sed -n '/^## Where the two arms differ/,/^## Every question/p' "$D/planner-modes-r3.md" | sed '$d'
echo
echo "完整結果在 $D/planner-modes-r3.md；log：$LOG"
echo "傳回來：git add $D && git commit -m 'planner modes: machine B comparison, round three (no-query, plain schemas)' && git push"

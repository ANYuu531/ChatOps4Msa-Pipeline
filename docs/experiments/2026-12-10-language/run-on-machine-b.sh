#!/bin/bash
# 機器 B：中英平行測試集（2026-12-10）。真的 OpenAI。規則凍結在 00ecc97，這批句子寫規則時沒看過。
# 1. native：中文照寫、英文照寫（728 句），比較同一題中英兩版。
# 2. to-en：中文句先請模型翻成英文再走同一套流程（英文句不動，走快取）。
# 3. to-fr：中英兩版都先翻成法文。判定規則看不懂法文，只剩路由、改寫、規劃器。
#    一致性分析要用：同一題原文、英譯、法譯的答案是否相同，不同的是不是比較常錯（score_pipeline.py）。
# 用法（repo 根目錄）：bash docs/experiments/2026-12-10-language/run-on-machine-b.sh [nofr]   （nofr＝不跑法文）
set -u
E=docs/experiments/2026-12-10-language
R=$E/results
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/language.XXXX")
command -v mvn >/dev/null || { echo "找不到 mvn"; exit 1; }
[ -f src/main/resources/application.properties ] || { echo "缺 src/main/resources/application.properties"; exit 1; }
[ -f src/test/resources/qa/router-direction-parallel.tsv ] || { echo "缺 router-direction-parallel.tsv（先 git pull）"; exit 1; }
mkdir -p "$KEEP" "$R"
[ -f target/qa-calibration/embeddings-cache.json ] && cp target/qa-calibration/embeddings-cache.json "$KEEP/"
[ -f target/qa-calibration/chat-cache.json ] && cp target/qa-calibration/chat-cache.json "$KEEP/"
if [ -d target ] && [ ! -w target ] || find target -not -user "$(id -un)" 2>/dev/null | grep -q .; then
  echo "target/ 裡有不是你的檔案，先執行：sudo chown -R \"\$USER\":\"\$USER\" target"; exit 1
fi
mvn -q clean compile test-compile > "$LOG/compile.log" 2>&1 || { echo "編譯失敗，log 在 $LOG/compile.log"; tail -30 "$LOG/compile.log"; exit 1; }
mkdir -p target/qa-calibration; cp "$KEEP"/*.json target/qa-calibration/ 2>/dev/null
T="-Dsurefire.failIfNoSpecifiedTests=false"; O=target/qa-calibration

echo "== 0 離線：判定規則與資料集"
mvn -q test -Dtest='DirectionScopeTest,RouterHoldoutDatasetTest' $T > "$LOG/offline.log" 2>&1 && echo "   OK" || { echo "   離線測試沒過："; grep -E "FAIL|expected" "$LOG/offline.log" | head; }

run() {  # $1 = -Dqa.translate 值（空 = 不翻），$2 = 輸出名
  local X=""; [ -n "$1" ] && X="-Dqa.translate=$1"
  rm -f $O/refine-summary.md $O/refine-per-question.csv
  mvn -q test -Dqa.calibrate=true -Dqa.holdout=parallel $X -Dtest=QuestionRefinerHoldoutTest $T > "$LOG/$2.log" 2>&1
  if [ -f $O/refine-per-question.csv ]; then cp $O/refine-summary.md "$R/$2-summary.md"; cp $O/refine-per-question.csv "$R/$2-per-question.csv"; echo "   $2 OK"
  else echo "   $2 沒有產出，log 在 $LOG/$2.log"; tail -15 "$LOG/$2.log"; fi
  cp $O/*.json "$KEEP/" 2>/dev/null
}

echo "== 1 native（約 50 分鐘）"; run "" native
echo "== 2 to-en（中文句先翻成英文）"; run en to-en
ARMS="native=$R/native-per-question.csv to-en=$R/to-en-per-question.csv"
if [ "${1:-}" != "nofr" ]; then echo "== 3 to-fr（全部先翻成法文）"; run fr to-fr; ARMS="$ARMS to-fr=$R/to-fr-per-question.csv"; fi

python3 $E/score_pipeline.py $ARMS > "$R/scores.md" 2>&1 && grep -A12 "Consistency" "$R/scores.md" | head -40
echo
echo "完整結果在 $R/；log：$LOG"
echo "傳回來：git add $E && git commit -m 'language: machine B results' && git push"

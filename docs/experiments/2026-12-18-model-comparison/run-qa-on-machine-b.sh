#!/bin/bash
# 機器 B：同一份封存測試集（英文 215 句）換不同的聊天模型各跑一次（2026-12-18）。
# 老師的問題：為什麼選現在這個模型。只換回答用的模型；embedding、門檻、程式都不動，
# 所以「路由直接回答」那一欄每個模型都一樣，會變的是改寫、規劃器和整條流程。
# 每個模型都用空的聊天快取重新呼叫（現行模型也是），這樣每個模型的 token 用量才量得到、也站在同一個起點。
# 論文裡現行模型的數字仍然是 12/16 那一次（results-test2）；這裡的是對照。
# 用法（在 repo 根目錄）：bash docs/experiments/2026-12-18-model-comparison/run-qa-on-machine-b.sh gpt-4.1-mini gpt-4.1-nano gpt-4.1
set -u
[ $# -ge 1 ] || { echo "用法：$0 <模型> [<模型> …]"; exit 1; }
D=docs/experiments/2026-12-18-model-comparison
E=docs/experiments/2026-12-15-english-only
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/models.XXXX")
O=target/qa-calibration
command -v mvn >/dev/null || { echo "找不到 mvn"; exit 1; }
[ -f src/main/resources/application.properties ] || { echo "缺 src/main/resources/application.properties"; exit 1; }
[ -f src/test/resources/qa/router-en-test.tsv ] || { echo "缺 router-en-test.tsv（先 git pull）"; exit 1; }
mkdir -p "$KEEP"
[ -f $O/embeddings-cache.json ] && cp $O/embeddings-cache.json "$KEEP/"
[ -f $O/chat-cache.json ] && cp $O/chat-cache.json "$KEEP/"
if [ -d target ] && [ ! -w target ] || find target -not -user "$(id -un)" 2>/dev/null | grep -q .; then
  echo "target/ 裡有不是你的檔案，先執行：sudo chown -R \"\$USER\":\"\$USER\" target"; exit 1
fi
mvn -q clean compile test-compile > "$LOG/compile.log" 2>&1 || { echo "編譯失敗，log 在 $LOG/compile.log"; tail -30 "$LOG/compile.log"; exit 1; }
[ -f target/classes/edu/stanford/nlp/models/parser/nndep/english_UD.gz ] || { echo "target/classes 裡沒有 CoreNLP 英文模型；先看 $LOG/compile.log"; exit 1; }
mkdir -p $O; cp "$KEEP/embeddings-cache.json" $O/ 2>/dev/null

for M in "$@"; do
  R="$D/results/$M"; mkdir -p "$R"
  echo "== $M（215 句，全部是新的呼叫）"
  # 這個模型自己的聊天快取：第一次是空的；中途斷掉重跑同一個模型會接著用。
  rm -f $O/chat-cache.json; [ -f "$R/chat-cache.json" ] && cp "$R/chat-cache.json" $O/chat-cache.json
  rm -f $O/refine-summary.md $O/refine-per-question.csv
  mvn -q test -Dqa.calibrate=true -Dqa.holdout=en-test -Dqa.chat-model="$M" -Dtest=QuestionRefinerHoldoutTest \
    -Dsurefire.failIfNoSpecifiedTests=false > "$LOG/$M.log" 2>&1
  [ -f $O/chat-cache.json ] && cp $O/chat-cache.json "$R/chat-cache.json"
  cp $O/embeddings-cache.json "$KEEP/" 2>/dev/null
  if [ -f $O/refine-per-question.csv ]; then
    cp $O/refine-summary.md "$R/en-test-summary.md"; cp $O/refine-per-question.csv "$R/en-test-per-question.csv"
    python3 $E/score_en.py "$R/en-test-per-question.csv" > "$R/en-test-scores.md"
    grep -m1 "chat model" "$R/en-test-summary.md"; grep -m1 "chat usage" "$R/en-test-summary.md"
    grep -c "chat call failed" "$LOG/$M.log" | sed 's/^/   呼叫失敗次數：/'
  else
    echo "   沒有產出，log 在 $LOG/$M.log"; tail -15 "$LOG/$M.log"
  fi
done
# 原本的聊天快取放回去，其他實驗的快取不受影響。
rm -f $O/chat-cache.json; [ -f "$KEEP/chat-cache.json" ] && cp "$KEEP/chat-cache.json" $O/chat-cache.json

python3 $D/compare_models.py $D/results > $D/qa-models.md 2>&1; cat $D/qa-models.md
echo
echo "結果在 $D/results/<模型>/ 與 $D/qa-models.md；log：$LOG"
echo "傳回來：git add $D && git commit -m 'model comparison: QA on the sealed English set' && git push"

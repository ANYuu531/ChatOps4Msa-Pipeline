#!/bin/bash
# 機器 B：補英文校準句（2026-12-15）。真的 OpenAI。
# COMPSAC 只報英文句。原本兩批校準集的英文只有 81 句、路由有把握 34 句（0 錯），r* = 10% 證明不了（上界 14.7%）。
# 1. 新的英文校準集（router-holdout-calib-en.tsv；另一個 agent 盲寫，只拿到問題種類與元件名稱，同 11/29 那批的寫法）。
# 2. 用現行程式（英文以 CoreNLP 判方向）重跑 9/14、11/29、hard、hard2、hard3：prompt 沒變，應該大多走快取，
#    讓校準集與測試集都是同一版系統的結果。
# 3. 只用英文句重算錯誤率上限：校準＝9/14＋11/29 的英文＋新的英文校準集，測試＝hard3 的英文。
# 用法（在 repo 根目錄）：bash docs/experiments/2026-12-15-english-only/run-on-machine-b.sh
# 第一次跑會下載 CoreNLP 的模型包（約 470 MB），建置時只抽出兩個英文模型檔。
set -u
E=docs/experiments/2026-12-15-english-only
R=$E/results
SR=docs/experiments/2026-12-08-selective-risk/selective_risk.py
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/english.XXXX")
command -v mvn >/dev/null || { echo "找不到 mvn"; exit 1; }
[ -f src/main/resources/application.properties ] || { echo "缺 src/main/resources/application.properties"; exit 1; }
[ -f src/test/resources/qa/router-holdout-calib-en.tsv ] || { echo "缺 router-holdout-calib-en.tsv（先 git pull）"; exit 1; }
mkdir -p "$KEEP" "$R"
[ -f target/qa-calibration/embeddings-cache.json ] && cp target/qa-calibration/embeddings-cache.json "$KEEP/"
[ -f target/qa-calibration/chat-cache.json ] && cp target/qa-calibration/chat-cache.json "$KEEP/"
if [ -d target ] && [ ! -w target ] || find target -not -user "$(id -un)" 2>/dev/null | grep -q .; then
  echo "target/ 裡有不是你的檔案，先執行：sudo chown -R \"\$USER\":\"\$USER\" target"; exit 1
fi
mvn -q clean compile test-compile > "$LOG/compile.log" 2>&1 || { echo "編譯失敗，log 在 $LOG/compile.log"; tail -30 "$LOG/compile.log"; exit 1; }
[ -f target/classes/edu/stanford/nlp/models/parser/nndep/english_UD.gz ] || { echo "target/classes 裡沒有 CoreNLP 英文模型，英文會退回規則；先看 $LOG/compile.log"; exit 1; }
mkdir -p target/qa-calibration; cp "$KEEP"/*.json target/qa-calibration/ 2>/dev/null
T="-Dsurefire.failIfNoSpecifiedTests=false"; O=target/qa-calibration

echo "== 0 離線：方向判定、路由、改寫、資料集（含新校準集沒有和舊句子重複）"
mvn -q test -Dtest='DirectionScopeTest,DirectionLexiconTest,SemanticRouterTest,QuestionRefinerTest,RouterHoldoutDatasetTest' $T > "$LOG/offline.log" 2>&1 \
  && echo "   OK" || { echo "   離線測試沒過（先修好再跑，不然結果不能用）："; grep -E "FAIL|expected|same as|nearly|not English|names no" "$LOG/offline.log" | head -20; exit 1; }

run() {  # $1 = -Dqa.holdout 值（空 = 9/14），$2 = 輸出名
  local H=""; [ -n "$1" ] && H="-Dqa.holdout=$1"
  rm -f $O/refine-summary.md $O/refine-per-question.csv
  mvn -q test -Dqa.calibrate=true $H -Dtest=QuestionRefinerHoldoutTest $T > "$LOG/$2.log" 2>&1
  if [ -f $O/refine-per-question.csv ]; then cp $O/refine-summary.md "$R/$2-summary.md"; cp $O/refine-per-question.csv "$R/$2-per-question.csv"; echo "   $2 OK"
  else echo "   $2 沒有產出，log 在 $LOG/$2.log"; tail -15 "$LOG/$2.log"; fi
  cp $O/*.json "$KEEP/" 2>/dev/null
}

echo "== 1 新的英文校準集（約 135 句，約 15 分鐘）"
run calib-en recheck-calib-en
if [ -f "$R/recheck-calib-en-per-question.csv" ]; then
  n=$(grep -c "parse:" "$R/recheck-calib-en-per-question.csv")
  echo "   方向判定用到 CoreNLP 的句子：$n（0 表示英文退回了規則，結果要重跑）"
fi

echo "== 2 用現行程式重跑舊的五批（應該大多走快取）"
run "" recheck-0914
run fresh recheck-fresh
run hard recheck-hard
run hard2 recheck-hard2
run hard3 recheck-hard3

echo "== 3 只用英文句的錯誤率上限"
for r in 0.10 0.05; do
  python3 $SR --calibration clean --rstar $r --lang en --with-calib-en --results "$R" > "$R/selective-risk-en-r${r#0.}.md" 2>&1
done
# 對照：不加新句子（只有 9/14、11/29 的英文）、以及中英全部（論文原本的算法）
python3 $SR --calibration clean --rstar 0.10 --lang en --results "$R" > "$R/selective-risk-en-old-only-r10.md" 2>&1
python3 $SR --calibration clean --rstar 0.10 --results "$R" > "$R/selective-risk-all-r10.md" 2>&1
sed -n '/Today/,/calibration, pooled/p' "$R/selective-risk-en-r10.md"
echo
sed -n '/Guaranteed/,$p' "$R/selective-risk-en-r10.md"

echo
echo "完整結果在 $R/；log：$LOG"
echo "傳回來：git add $E && git commit -m 'english calibration: machine B results' && git push"

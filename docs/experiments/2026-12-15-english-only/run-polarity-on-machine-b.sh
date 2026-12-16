#!/bin/bash
# 機器 B：否定改由句法分析判斷之後重跑（2026-12-15 第二次）。真的 OpenAI，但 prompt 沒變，應該幾乎全走快取。
# 1. 用現行程式（英文的「有沒有觀測到」改由 CoreNLP 讀否定範圍，ObservationPolarity）重跑六批，
#    結果另存 results-polarity/，逐句檔多兩欄：polarity、router_scores（每個意圖的分數）。
# 2. 只用英文句重算錯誤率上限。注意：新的英文校準集那 2 句錯促成了這次修改，這批的數字從此是開發集的數字。
# 3. 共形預測（conformal prediction）對照現行門檻：conformal/conformal_router.py。
# 4. 新盲寫的英文句（12/15，程式凍結在 67b56cb 之後才寫）：開發的那一半 en-dev 每次都跑。
#    封存的測試那一半 en-test 只在加參數 test 時才跑：系統定案後跑一次，跑完不再改程式。
# 用法（在 repo 根目錄）：bash docs/experiments/2026-12-15-english-only/run-polarity-on-machine-b.sh [test]
# 12/16 第二輪（指令三處修正＋改寫提示詞加語言規則，改寫全部是新的呼叫）：
#    RESULTS=results-round2 LARGE=1 bash docs/experiments/2026-12-15-english-only/run-polarity-on-machine-b.sh
# 12/16 第三輪（改寫提示詞改回原樣，所以改寫走快取；LARGE=1 才跑大 embedding 的對照，這輪不用）：
#    RESULTS=results-round3 bash docs/experiments/2026-12-15-english-only/run-polarity-on-machine-b.sh
set -u
E=docs/experiments/2026-12-15-english-only
R=$E/${RESULTS:-results-polarity}   # 12/16 第二輪：RESULTS=results-round2
mkdir -p "$R"
SR=docs/experiments/2026-12-08-selective-risk/selective_risk.py
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/english.XXXX")
command -v mvn >/dev/null || { echo "找不到 mvn"; exit 1; }
[ -f src/main/resources/application.properties ] || { echo "缺 src/main/resources/application.properties"; exit 1; }
[ -f src/test/resources/qa/router-en-dev.tsv ] || { echo "缺 router-en-dev.tsv（先 git pull）"; exit 1; }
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
mvn -q test -Dtest='DirectionScopeTest,DirectionLexiconTest,ObservationPolarityTest,SpeechActTest,SemanticRouterTest,QuestionRefinerTest,RouterHoldoutDatasetTest' $T > "$LOG/offline.log" 2>&1 \
  && echo "   OK" || { echo "   離線測試沒過（先修好再跑，不然結果不能用）："; grep -E "FAIL|expected|same as|nearly|not English|names no" "$LOG/offline.log" | head -20; exit 1; }

run() {  # $1 = -Dqa.holdout 值（空 = 9/14），$2 = 輸出名，$3 = 另外的 -D 參數（可省）
  local H=""; [ -n "$1" ] && H="-Dqa.holdout=$1"; H="$H ${3:-}"
  rm -f $O/refine-summary.md $O/refine-per-question.csv
  mvn -q test -Dqa.calibrate=true $H -Dtest=QuestionRefinerHoldoutTest $T > "$LOG/$2.log" 2>&1
  if [ -f $O/refine-per-question.csv ]; then cp $O/refine-summary.md "$R/$2-summary.md"; cp $O/refine-per-question.csv "$R/$2-per-question.csv"; echo "   $2 OK"
  else echo "   $2 沒有產出，log 在 $LOG/$2.log"; tail -15 "$LOG/$2.log"; fi
  cp $O/*.json "$KEEP/" 2>/dev/null
}

echo "== 1 用現行程式重跑六批（應該幾乎全走快取）"
run calib-en recheck-calib-en
run "" recheck-0914
run fresh recheck-fresh
run hard recheck-hard
run hard2 recheck-hard2
run hard3 recheck-hard3
if [ -f "$R/recheck-calib-en-per-question.csv" ]; then
  head -1 "$R/recheck-calib-en-per-question.csv" | grep -q router_scores || echo "   逐句檔沒有 router_scores 欄：程式不是最新的，先 git pull"
  echo "   句法分析讀到否定落在觀測上的句子：$(grep -c 'UNOBSERVED (parse' "$R/recheck-calib-en-per-question.csv")"
fi

echo "== 2 只用英文句的錯誤率上限"
for r in 0.10 0.05; do
  python3 $SR --calibration clean --rstar $r --lang en --with-calib-en --results "$R" > "$R/selective-risk-en-r${r#0.}.md" 2>&1
done
# 對照：不加新句子（只有 9/14、11/29 的英文）、以及中英全部（論文原本的算法）
python3 $SR --calibration clean --rstar 0.10 --lang en --results "$R" > "$R/selective-risk-en-old-only-r10.md" 2>&1
python3 $SR --calibration clean --rstar 0.10 --results "$R" > "$R/selective-risk-all-r10.md" 2>&1
sed -n '/Today/,/calibration, pooled/p' "$R/selective-risk-en-r10.md"
echo
sed -n '/Guaranteed/,$p' "$R/selective-risk-en-r10.md"


echo "== 3 共形預測對照現行門檻"
python3 $E/conformal/conformal_router.py "$R" > "$R/conformal-router.md" 2>&1; sed -n '1,12p' "$R/conformal-router.md"

echo "== 4 新盲寫的英文句：開發的那一半（約 95 句，新的呼叫，約 10 分鐘）"
run en-dev en-dev
[ -f "$R/en-dev-per-question.csv" ] && python3 $E/score_en.py "$R/en-dev-per-question.csv" > "$R/en-dev-scores.md" && sed -n '/^| kind/,/^Router alone/p' "$R/en-dev-scores.md"
if [ "${1:-}" = "test" ]; then
  echo "== 5 封存的測試那一半（只跑這一次；跑完不再改程式）"
  run en-test en-test
  [ -f "$R/en-test-per-question.csv" ] && python3 $E/score_en.py "$R/en-test-per-question.csv" > "$R/en-test-scores.md" && sed -n '/^| kind/,/^Router alone/p' "$R/en-test-scores.md"
else
  echo "== 5 封存的測試那一半：這次不跑（定案後再加參數 test）"
fi

if [ "${LARGE:-}" = "1" ]; then
echo "== 6 對照：embedding 換成 text-embedding-3-large（英文校準 127 句＋開發集；門檻不變，全部是新的呼叫）"
BIG="-Dqa.embedding-model=text-embedding-3-large"
run calib-en large-calib-en "$BIG"
run en-dev large-en-dev "$BIG"
fi
if [ "${LARGE:-}" = "1" ] && [ -f "$R/large-en-dev-per-question.csv" ] && [ -f "$R/large-calib-en-per-question.csv" ]; then
  python3 $E/embedding/compare_embedding.py "$R" > "$R/embedding-compare.md" 2>&1; cat "$R/embedding-compare.md"
fi

echo
echo "完整結果在 $R/；log：$LOG"
echo "傳回來：git add $E && git commit -m 'english: machine B results (${RESULTS:-results-polarity})' && git push"

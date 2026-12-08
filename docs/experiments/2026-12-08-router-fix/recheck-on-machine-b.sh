#!/bin/bash
# 機器 B：第二次修正後的回驗（2026-12-08 晚）。真的 OpenAI，只跑路由＋改寫那一段，約 10 分鐘。
# 第四批剩的那句有把握但錯（"not the ones that are just sitting in the code"）是否定規則太粗：看到 not 就把
# 「觀測到」翻成「未覆蓋」。改成 NEGATED_OBSERVATION：否定後面幾個字內要有觀測／流量這類字才翻。
# 四批 342 句離線掃過，沒有一句未覆蓋會漏翻、沒有一句觀測到會多翻；這裡用真 embedding 確認四批都還是 0 錯。
# 用法（在 repo 根目錄）：bash docs/experiments/2026-12-08-router-fix/recheck-on-machine-b.sh
set -u
D=docs/experiments/2026-12-08-router-fix
R=$D/results
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/recheck2.XXXX")
command -v mvn >/dev/null || { echo "找不到 mvn"; exit 1; }
[ -f src/main/resources/application.properties ] || { echo "缺 src/main/resources/application.properties"; exit 1; }
grep -q NEGATED_OBSERVATION src/main/java/ntou/soselab/chatops4msa/Service/DependencyAnalysis/Qa/SemanticRouter.java || { echo "程式還是舊的（先 git pull）"; exit 1; }
mkdir -p "$KEEP" "$R"
[ -f target/qa-calibration/embeddings-cache.json ] && cp target/qa-calibration/embeddings-cache.json "$KEEP/"
[ -f target/qa-calibration/chat-cache.json ] && cp target/qa-calibration/chat-cache.json "$KEEP/"
mvn -q clean compile test-compile > "$LOG/compile.log" 2>&1 || { echo "編譯失敗，log 在 $LOG/compile.log"; tail -30 "$LOG/compile.log"; exit 1; }
mkdir -p target/qa-calibration; cp "$KEEP"/*.json target/qa-calibration/ 2>/dev/null
T="-Dsurefire.failIfNoSpecifiedTests=false"; O=target/qa-calibration
mvn -q test -Dtest='SemanticRouterTest,RouterHoldoutDatasetTest' $T > "$LOG/offline.log" 2>&1 && echo "== 0 離線 OK" || { echo "== 0 離線測試沒過："; grep -E "FAIL|expected" "$LOG/offline.log" | head; }
for S in 0914 fresh hard hard2; do
  H=""; [ "$S" != 0914 ] && H="-Dqa.holdout=$S"
  echo "== $S"
  rm -f $O/refine-summary.md $O/refine-per-question.csv
  mvn -q test -Dqa.calibrate=true $H -Dtest=QuestionRefinerHoldoutTest $T > "$LOG/recheck2-$S.log" 2>&1
  if [ -f $O/refine-summary.md ]; then cp $O/refine-summary.md "$R/recheck2-$S.md"; cp $O/refine-per-question.csv "$R/recheck2-$S-per-question.csv"; else echo "   沒有產出，log 在 $LOG/recheck2-$S.log"; tail -15 "$LOG/recheck2-$S.log"; fi
done
cp $O/*.json "$KEEP/" 2>/dev/null
echo
for S in 0914 fresh hard hard2; do
  echo "---- $S（all 那一列：router conf-wrong、+ accepted wrong 都要是 0；coverage 不低於上一輪）"
  [ -f "$R/recheck2-$S.md" ] && grep -E '^\| (group|all) ' "$R/recheck2-$S.md" | head -2
done
echo "---- hard2 那一句現在路到哪"
[ -f "$R/recheck2-hard2-per-question.csv" ] && grep -F 'sitting in the code' "$R/recheck2-hard2-per-question.csv" | cut -d, -f4-9
echo
echo "完整結果在 $R/；log：$LOG"
echo "傳回來：git add $D && git commit -m 'router fix 2: machine B recheck on all four batches' && git push"

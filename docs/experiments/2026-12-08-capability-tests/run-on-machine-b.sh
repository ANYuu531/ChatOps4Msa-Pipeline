#!/bin/bash
# 機器 B：按能力的系統化測試（CheckList-style，2026-12-08）。真的 OpenAI，約 30–40 分鐘。
# 474 句由 templates.tsv（另一個 agent 盲寫：只看到意圖說明與能力清單）填服務名產生，8 種能力：
# 否定落在觀測上、排除型（否定落在被排除的部分）、方向、一跳與整條鏈、拼錯、點名服務的請求、先講目的、語言。
# 跑路由＋改寫＋規劃器（QuestionRefinerHoldoutTest），再由 score.py 依能力算失敗率與 INV／DIR 組的失敗率。
# 用法（在 repo 根目錄）：bash docs/experiments/2026-12-08-capability-tests/run-on-machine-b.sh
set -u
D=docs/experiments/2026-12-08-capability-tests
R=$D/results
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/capability.XXXX")
command -v mvn >/dev/null || { echo "找不到 mvn"; exit 1; }
[ -f src/main/resources/application.properties ] || { echo "缺 src/main/resources/application.properties"; exit 1; }
[ -f src/test/resources/qa/router-capability.tsv ] || { echo "缺 router-capability.tsv（先 git pull）"; exit 1; }
mkdir -p "$KEEP" "$R"
[ -f target/qa-calibration/embeddings-cache.json ] && cp target/qa-calibration/embeddings-cache.json "$KEEP/"
[ -f target/qa-calibration/chat-cache.json ] && cp target/qa-calibration/chat-cache.json "$KEEP/"
if [ -d target ] && [ ! -w target ] || find target -not -user "$(id -un)" 2>/dev/null | grep -q .; then
  echo "target/ 裡有不是你的檔案，先執行：sudo chown -R \"\$USER\":\"\$USER\" target"; exit 1
fi
mvn -q clean compile test-compile > "$LOG/compile.log" 2>&1 || { echo "編譯失敗，log 在 $LOG/compile.log"; tail -30 "$LOG/compile.log"; exit 1; }
mkdir -p target/qa-calibration; cp "$KEEP"/*.json target/qa-calibration/ 2>/dev/null
T="-Dsurefire.failIfNoSpecifiedTests=false"; O=target/qa-calibration
mvn -q test -Dtest='RouterHoldoutDatasetTest#theCapabilityTestsAreWellFormed' $T > "$LOG/dataset.log" 2>&1 && echo "== 0 資料集 OK" || { echo "== 0 資料集檢查沒過："; grep -E "same as|nearly|group|unknown" "$LOG/dataset.log" | head; }
echo "== 1 路由＋改寫＋規劃器（474 句）"
rm -f $O/refine-summary.md $O/refine-per-question.csv
mvn -q test -Dqa.calibrate=true -Dqa.holdout=capability -Dtest=QuestionRefinerHoldoutTest $T > "$LOG/refine.log" 2>&1
if [ -f $O/refine-summary.md ]; then cp $O/refine-summary.md $O/refine-per-question.csv "$R/"; else echo "   沒有產出，log 在 $LOG/refine.log"; tail -15 "$LOG/refine.log"; fi
cp $O/*.json "$KEEP/" 2>/dev/null
[ -f "$R/refine-per-question.csv" ] && python3 $D/score.py "$R/refine-per-question.csv" > "$R/capability-scores.md"
echo
echo "---- 依能力（看 router wrong：路由有把握卻錯；failure rate：整條管線的最後答案錯）"
[ -f "$R/capability-scores.md" ] && sed -n '1,12p' "$R/capability-scores.md"
echo
echo "完整結果在 $R/；log：$LOG"
echo "傳回來：git add $D && git commit -m 'capability tests: machine B results' && git push"

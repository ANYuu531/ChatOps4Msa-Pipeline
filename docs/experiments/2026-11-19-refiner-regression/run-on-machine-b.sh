#!/bin/bash
# 機器 B：加了問句修飾（11/12）之後，把先前會經過對話回答路徑的實驗重做一次，確認沒有變差。真的 OpenAI。
#   1/4 路由門檻掃描（102 句）       — 路由本身沒動，數字應該和 11/10 完全一樣
#   2/4 路由校準 33 句               — 原本的表＋這 33 句經過問句修飾／第二意見之後的結果（這 33 句沒拿來調過修飾）
#   3/4 改圖 8 情境（yas）           — 走 thread 的正式回答路徑，問句修飾開著；每一輪有沒有動到修飾都記在逐字稿
#   4/4 純 LLM／RAG／DepWeaver 對照 — DepWeaver 多一列「加修飾前」，同一次跑、同一個模型，逐題列出計畫有沒有變
# 用法（在 repo 根目錄）：bash docs/experiments/2026-11-19-refiner-regression/run-on-machine-b.sh [dep-reports/<bank-of-anthos 的 archive>.json]
#   不給 archive：先找 dep-reports/ 裡最新一份 bank-of-anthos 的；找不到就重新 clone、跑靜態分析、現做一份（greenfield）。
# 設定：機器上的 application.properties 沒寫的 dependency.qa.* 會用 application-template.properties 的值
#   （問句修飾開、帶寬 0.06／0.02），所以不用先改 properties；實際用到的值會印在每份結果的開頭。
# 需要：mvn、git、src/main/resources/application.properties（有額度的 openai.api.key、openai.api.model）。
# 費用：約 10 題 × 4 次 chat（其中報告全文那一組最長）＋ 8 情境約 30 輪＋ 33 句裡沒把握／剛好過門檻的各 1–2 次小呼叫。約 10–15 分鐘。
set -u
D=docs/experiments/2026-11-19-refiner-regression
ARCHIVE=${1:-}
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/refiner-regression.XXXX")
command -v mvn >/dev/null || { echo "找不到 mvn"; exit 1; }
[ -f src/main/resources/application.properties ] || { echo "缺 src/main/resources/application.properties"; exit 1; }

# 快取在 target/ 下，mvn clean 會刪掉：先收起來，編譯完再放回去。
mkdir -p "$KEEP"
[ -f target/qa-calibration/embeddings-cache.json ] && cp target/qa-calibration/embeddings-cache.json "$KEEP/"
[ -f target/qa-calibration/chat-cache.json ] && cp target/qa-calibration/chat-cache.json "$KEEP/"
if [ -d target ] && [ ! -w target ] || find target -not -user "$(id -un)" 2>/dev/null | grep -q .; then
  echo "target/ 裡有不是你的檔案（通常是之前用 sudo 或 docker 跑過），mvn clean 會刪不掉。先執行："
  echo "  sudo chown -R \"\$USER\":\"\$USER\" target"
  exit 1
fi
mvn -q clean compile test-compile > "$LOG/compile.log" 2>&1 || { echo "編譯失敗，log 在 $LOG/compile.log"; tail -30 "$LOG/compile.log"; exit 1; }
mkdir -p target/qa-calibration
cp "$KEEP"/*.json target/qa-calibration/ 2>/dev/null
T="-Dsurefire.failIfNoSpecifiedTests=false"

echo "== 1/4 路由門檻掃描（102 句；有快取的話不花錢）"
mvn -q test -Dqa.calibrate=true -Dtest=SemanticRouterThresholdSweepTest $T > "$LOG/sweep.log" 2>&1
if [ -f target/qa-calibration/summary.md ]; then
  cp target/qa-calibration/summary.md "$D/threshold-sweep.md"
else
  echo "   沒有產出，log 在 $LOG/sweep.log"; tail -15 "$LOG/sweep.log"
fi

echo "== 2/4 路由校準 33 句＋經過問句修飾之後"
mvn -q test -Dqa.calibrate=true -Dtest=SemanticRouterCalibrationTest $T > "$LOG/calibration.log" 2>&1
grep -E "^question|ok$|WRONG|unsure|veto|^accuracy|^refiner" "$LOG/calibration.log" > "$D/router-calibration.txt"
[ -s "$D/router-calibration.txt" ] || { echo "   沒有產出，log 在 $LOG/calibration.log"; tail -15 "$LOG/calibration.log"; }

echo "== 3/4 改圖 8 情境（clone yas、跑靜態分析、逐句對話，約 3–5 分鐘）"
rm -f "$D/live-yas.md"
mvn -q test -Dtest=GraphEditLiveProbeTest $T \
  -Dprobe.live.repo=nashtech-garage/yas -Dprobe.live.out="$D/live-yas.md" > "$LOG/live.log" 2>&1
[ -f "$D/live-yas.md" ] || { echo "   沒有產出，log 在 $LOG/live.log"; tail -15 "$LOG/live.log"; }

echo "== 4/4 純 LLM／RAG／DepWeaver（加修飾前、後）"
if [ -z "$ARCHIVE" ] && [ -d dep-reports ]; then
  ARCHIVE=$(grep -l "bank-of-anthos" dep-reports/*.json 2>/dev/null | xargs ls -t 2>/dev/null | head -1)
fi
if [ -n "$ARCHIVE" ] && [ -f "$ARCHIVE" ]; then
  echo "   archive：$ARCHIVE"
  SRC="-Dqa.archive=$ARCHIVE"
else
  echo "   dep-reports/ 裡沒有 bank-of-anthos 的 archive：重新 clone 現做一份（第一組讀到的報告是分析摘要，不是 bot 寫的敘述報告）"
  SRC="-Dqa.archive.repo=GoogleCloudPlatform/bank-of-anthos"
fi
rm -f target/qa-calibration/pure-llm-baseline.md
mvn -q test -Dqa.baseline=true "$SRC" -Dtest=PureLlmBaselineTest $T > "$LOG/baseline.log" 2>&1
if [ -f target/qa-calibration/pure-llm-baseline.md ]; then
  cp target/qa-calibration/pure-llm-baseline.md target/qa-calibration/pure-llm-baseline.csv "$D/"
else
  echo "   沒有產出，log 在 $LOG/baseline.log"; tail -15 "$LOG/baseline.log"
fi

cp target/qa-calibration/*.json "$KEEP/" 2>/dev/null
echo
echo "---- 1/4 門檻掃描：目前門檻那一列（11/10：coverage 35.3%、confident-wrong 0、top-1 77.2%）"
[ -f "$D/threshold-sweep.md" ] && { grep -E "^## Current thresholds" "$D/threshold-sweep.md"; grep -E "^\| all " "$D/threshold-sweep.md" | head -1; grep -E "^\*\*T=" "$D/threshold-sweep.md" | head -1; }
echo
echo "---- 2/4 校準 33 句（11/10：accuracy 33/33、confident+WRONG 0、edit veto 0/33）"
grep -E "^edit veto|^accuracy|^refiner" "$D/router-calibration.txt"
echo
echo "---- 3/4 改圖 8 情境（11/10：8/8）"
[ -f "$D/live-yas.md" ] && { sed -n '3,/passed$/p' "$D/live-yas.md"; grep -E "^refiner " "$D/live-yas.md"; }
echo
echo "---- 4/4 對照（9/23：report-only F1 0.779、rag 0.898、depweaver 0.978）"
[ -f "$D/pure-llm-baseline.md" ] && { sed -n '/^| arm /,/^$/p' "$D/pure-llm-baseline.md"; sed -n '/^## What the refiner changed/,/^## Every question/p' "$D/pure-llm-baseline.md" | sed '$d'; }
echo
echo "完整結果在 $D/；log：$LOG"
echo "傳回來：git add $D && git commit -m 'refiner regression: machine B re-run of the earlier QA experiments' && git push"
echo "（push 不行的話，把上面「----」開始的四段貼給我就好）"

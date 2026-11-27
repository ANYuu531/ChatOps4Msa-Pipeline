#!/bin/bash
# 機器 B：重做實驗的第二輪——補第一輪沒涵蓋的三件事。真的 OpenAI。archive 都在 repo 的 docs/experiments/archives/。
#   1/3 top-k 消融（9/21 那份 Bank of Anthos archive、15 題）   — 撈段落不經過問句修飾，數字應該和 9/21 一樣
#   2/3 純 LLM／RAG／DepWeaver 對照的另外兩輪                    — 9/21（修正前的靜態 archive）、9/22（執行期 archive）；第一輪只重做了 9/23
#   3/3 沒把握的問句，加修飾前、後各回答一次                      — 102 句裡 Bank of Anthos＋train-ticket 的 68 句，修飾有插手的才回答；
#                                                                  用查詢結果的節點集合評分，並記「問句→查詢」這一步的呼叫次數與秒數
# 用法（在 repo 根目錄）：bash docs/experiments/2026-11-19-refiner-regression/run-round-two.sh
# 費用：2/3 約 20 題 × 3–4 次 chat；3/3 約 45 題 ×（修飾 1–2 次＋planner 1 次＋回答 1–2 次）。合計約 250–300 次 chat，15–25 分鐘。
#   3/3 的 chat 不用快取（要量真的秒數），重跑會重新花錢。
set -u
D=docs/experiments/2026-11-19-refiner-regression
A=docs/experiments/archives/824657585331372043
BOA_0921=$A-1788872505120.json      # Bank of Anthos greenfield，9/21 對照與 top-k 消融用的那份
BOA_RUNTIME=$A-1790044430313.json   # Bank of Anthos runtime，9/22 對照用的那份
TT=$A-1788873374309.json            # train-ticket greenfield
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/refiner-round-two.XXXX")
command -v mvn >/dev/null || { echo "找不到 mvn"; exit 1; }
[ -f src/main/resources/application.properties ] || { echo "缺 src/main/resources/application.properties"; exit 1; }
for f in "$BOA_0921" "$BOA_RUNTIME" "$TT"; do [ -f "$f" ] || { echo "缺 archive：$f（先 git pull）"; exit 1; }; done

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
O=target/qa-calibration

echo "== 1/3 top-k 消融"
rm -f $O/topk-ablation.csv
mvn -q test -Dqa.archive="$BOA_0921" -Dtest=ChunkRetrieverTopKAblationTest $T > "$LOG/topk.log" 2>&1
if [ -f $O/topk-ablation.csv ]; then cp $O/topk-ablation.csv $O/topk-ablation.md "$D/"; else echo "   沒有產出，log 在 $LOG/topk.log"; tail -15 "$LOG/topk.log"; fi

baseline() { # $1 archive  $2 輸出檔名後綴
  rm -f $O/pure-llm-baseline.md
  mvn -q test -Dqa.baseline=true -Dqa.archive="$1" -Dtest=PureLlmBaselineTest $T > "$LOG/baseline-$2.log" 2>&1
  if [ -f $O/pure-llm-baseline.md ]; then
    cp $O/pure-llm-baseline.md "$D/pure-llm-baseline-$2.md"; cp $O/pure-llm-baseline.csv "$D/pure-llm-baseline-$2.csv"
  else
    echo "   沒有產出，log 在 $LOG/baseline-$2.log"; tail -15 "$LOG/baseline-$2.log"
  fi
}
echo "== 2/3 三組對照：9/21 的 archive"
baseline "$BOA_0921" 0921-greenfield
echo "== 2/3 三組對照：9/22 的執行期 archive"
baseline "$BOA_RUNTIME" 0922-runtime

echo "== 3/3 沒把握的問句，加修飾前、後各回答一次（最久的一段）"
rm -f $O/refiner-answers.md
mvn -q test -Dqa.answers=true -Dqa.archives="$BOA_RUNTIME,$TT" -Dtest=RefinerAnswerRegressionTest $T > "$LOG/answers.log" 2>&1
if [ -f $O/refiner-answers.md ]; then cp $O/refiner-answers.md $O/refiner-answers.csv "$D/"; else echo "   沒有產出，log 在 $LOG/answers.log"; tail -15 "$LOG/answers.log"; fi

cp $O/*.json "$KEEP/" 2>/dev/null
echo
echo "---- 1/3 top-k 消融：和 9/21 的 csv 比（一樣就印 IDENTICAL；不一樣印出不同的列）"
[ -f "$D/topk-ablation.csv" ] && { diff "$D/topk-ablation.csv" docs/experiments/2026-09-21/topk-ablation.csv > "$LOG/topk.diff" && echo IDENTICAL || head -20 "$LOG/topk.diff"; }
echo
for s in 0921-greenfield 0922-runtime; do
  echo "---- 2/3 三組對照 $s"
  [ -f "$D/pure-llm-baseline-$s.md" ] && { sed -n '/^| arm /,/^$/p' "$D/pure-llm-baseline-$s.md"; sed -n '/^## What the refiner changed/,/^## Every question/p' "$D/pure-llm-baseline-$s.md" | sed '$d'; }
  echo
done
echo "---- 3/3 加修飾前、後的回答"
[ -f "$D/refiner-answers.md" ] && cat "$D/refiner-answers.md"
echo
echo "完整結果在 $D/；log：$LOG"
echo "傳回來：git add $D && git commit -m 'refiner regression: machine B round two' && git push"
echo "（push 不行的話，把上面「----」開始的四段貼給我就好）"

#!/bin/bash
# 機器 B：第五輪——回頭檢查找到六件事、修完之後整套重跑。真的 OpenAI。
# 這一輪的程式（2026-11-30）：
#   - 節點偵測：短 id 的鬆拼法不再在更長的 id 裡面算命中（ts-travel-service 不會因為 ts-travel-plan-service 被抓進來）；遮名照同一批位置
#   - 接續問句：有上一句、路由有把握、查詢不帶節點（整個系統的清單）→ 上一句帶節點的查詢再跑一次放旁邊（QuestionRouting.scopeOf）
#   - 第二意見已移除
#   - 實驗：新 60 句與原 68 句查詢不同的句子每邊回答 3 次（-Dqa.answer.repeats=3），報範圍；沒碰到的句子報「有把握但錯」；
#          scoped 接續問句要兩個查詢都跑才算對，4 則回覆印出來讀
#   1/7 門檻掃描 102 句（遮名改了，看數字有沒有動）
#   2/7 校準 33 句
#   3/7 新 60 句（router-holdout-fresh.tsv）加修飾前、後，重複 3 次
#   4/7 原 68 句，重複 3 次
#   5/7 接續問句 20 句＋獨立問句放第二句
#   6/7 三組對照：train-ticket（含 hold-out）、9/22 執行期
#   7/8 改圖 8 情境（yas）
#   8/8 問句修飾自己的 102 句實驗（sock-shop 34 句只有這裡量得到；user/user-db 這類 id 也有包含關係）
# 用法（在 repo 根目錄）：bash docs/experiments/2026-11-19-refiner-regression/run-round-five.sh
# 費用：約 1400 次 chat，70–90 分鐘。
set -u
D=docs/experiments/2026-11-19-refiner-regression
R=$D/round-five
A=docs/experiments/archives/824657585331372043
BOA_RUNTIME=$A-1790044430313.json
BOA_0923=$A-1790046661712.json
TT=$A-1788873374309.json
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/refiner-round-five.XXXX")
command -v mvn >/dev/null || { echo "找不到 mvn"; exit 1; }
[ -f src/main/resources/application.properties ] || { echo "缺 src/main/resources/application.properties"; exit 1; }
for f in "$BOA_RUNTIME" "$BOA_0923" "$TT"; do [ -f "$f" ] || { echo "缺 archive：$f（先 git pull）"; exit 1; }; done
mkdir -p "$KEEP" "$R"
[ -f target/qa-calibration/embeddings-cache.json ] && cp target/qa-calibration/embeddings-cache.json "$KEEP/"
[ -f target/qa-calibration/chat-cache.json ] && cp target/qa-calibration/chat-cache.json "$KEEP/"
if [ -d target ] && [ ! -w target ] || find target -not -user "$(id -un)" 2>/dev/null | grep -q .; then
  echo "target/ 裡有不是你的檔案，mvn clean 會刪不掉。先執行：sudo chown -R \"\$USER\":\"\$USER\" target"; exit 1
fi
mvn -q clean compile test-compile > "$LOG/compile.log" 2>&1 || { echo "編譯失敗，log 在 $LOG/compile.log"; tail -30 "$LOG/compile.log"; exit 1; }
mkdir -p target/qa-calibration
cp "$KEEP"/*.json target/qa-calibration/ 2>/dev/null
T="-Dsurefire.failIfNoSpecifiedTests=false"
O=target/qa-calibration
keep() { # $1 產出檔（在 $O 下）  $2 存成的檔名  $3 log
  if [ -f "$O/$1" ]; then cp "$O/$1" "$R/$2"; else echo "   沒有產出 $1，log 在 $3"; tail -15 "$3"; fi
}
answers() { # $1 輸出檔名後綴  $2 其他參數
  rm -f $O/refiner-answers.md $O/refiner-answers.csv
  mvn -q test -Dqa.answers=true -Dqa.answer.repeats=3 -Dqa.archives="$BOA_RUNTIME,$TT" -Dtest=RefinerAnswerRegressionTest $T ${2:-} > "$LOG/answers-$1.log" 2>&1
  keep refiner-answers.md "refiner-answers-$1.md" "$LOG/answers-$1.log"
  [ -f $O/refiner-answers.csv ] && cp $O/refiner-answers.csv "$R/refiner-answers-$1.csv"
}
baseline() { # $1 archive  $2 輸出檔名後綴
  rm -f $O/pure-llm-baseline.md
  mvn -q test -Dqa.baseline=true -Dqa.baseline.holdout=true -Dqa.archive="$1" -Dtest=PureLlmBaselineTest $T > "$LOG/baseline-$2.log" 2>&1
  keep pure-llm-baseline.md "pure-llm-baseline-$2.md" "$LOG/baseline-$2.log"
  [ -f $O/pure-llm-baseline.csv ] && cp $O/pure-llm-baseline.csv "$R/pure-llm-baseline-$2.csv"
}

echo "== 1/8 門檻掃描 102 句"
rm -f $O/summary.md
mvn -q test -Dqa.calibrate=true -Dtest=SemanticRouterThresholdSweepTest $T > "$LOG/sweep.log" 2>&1
keep summary.md threshold-sweep.md "$LOG/sweep.log"

echo "== 2/8 校準 33 句"
mvn -q test -Dqa.calibrate=true -Dtest=SemanticRouterCalibrationTest $T > "$LOG/calibration.log" 2>&1
grep -E "^question|ok$|WRONG|unsure|veto|^accuracy|^refiner" "$LOG/calibration.log" > "$R/router-calibration.txt"
[ -s "$R/router-calibration.txt" ] || { echo "   沒有產出，log 在 $LOG/calibration.log"; tail -15 "$LOG/calibration.log"; }

echo "== 3/8 新 60 句：加修飾前、後，重複 3 次"
answers fresh -Dqa.holdout=fresh

echo "== 4/8 原 68 句，重複 3 次"
answers holdout

echo "== 5/8 接續問句＋獨立問句放第二句"
rm -f $O/follow-ups.md
mvn -q test -Dqa.followups=true -Dqa.archives="$BOA_RUNTIME,$TT" -Dtest=FollowUpQuestionTest $T > "$LOG/followups.log" 2>&1
keep follow-ups.md follow-ups.md "$LOG/followups.log"
[ -f $O/follow-ups.csv ] && cp $O/follow-ups.csv "$R/"

echo "== 6/8 三組對照：train-ticket、9/22 執行期"
baseline "$TT" train-ticket
baseline "$BOA_RUNTIME" 0922-runtime

echo "== 7/8 改圖 8 情境（clone yas、跑靜態分析、逐句對話）"
rm -f "$R/live-yas.md"
mvn -q test -Dtest=GraphEditLiveProbeTest $T \
  -Dprobe.live.repo=nashtech-garage/yas -Dprobe.live.out="$R/live-yas.md" > "$LOG/live.log" 2>&1
[ -f "$R/live-yas.md" ] || { echo "   沒有產出，log 在 $LOG/live.log"; tail -15 "$LOG/live.log"; }

echo "== 8/8 問句修飾的 102 句（正式設定）"
rm -f $O/refine-summary.md
mvn -q test -Dqa.calibrate=true -Dtest=QuestionRefinerHoldoutTest $T > "$LOG/refine.log" 2>&1
keep refine-summary.md refine-summary.md "$LOG/refine.log"
[ -f $O/refine-per-question.csv ] && cp $O/refine-per-question.csv "$R/"

cp $O/*.json "$KEEP/" 2>/dev/null
echo
echo "---- 1/8 門檻掃描（和 11/10 比：diff $D/threshold-sweep.md $R/threshold-sweep.md）"
[ -f "$R/threshold-sweep.md" ] && { diff -q "$D/threshold-sweep.md" "$R/threshold-sweep.md" && echo "   和上一份逐字相同" || diff "$D/threshold-sweep.md" "$R/threshold-sweep.md" | head -40; }
echo
echo "---- 2/8 校準 33 句"
[ -s "$R/router-calibration.txt" ] && grep -E "^edit veto|^accuracy|^refiner|WRONG" "$R/router-calibration.txt"
echo
echo "---- 3/8 新 60 句"
[ -f "$R/refiner-answers-fresh.md" ] && sed -n '1,/^## Questions whose queries changed/p' "$R/refiner-answers-fresh.md" | sed '$d'
echo
echo "---- 4/8 原 68 句"
[ -f "$R/refiner-answers-holdout.md" ] && sed -n '1,/^## Questions whose queries changed/p' "$R/refiner-answers-holdout.md" | sed '$d'
echo
echo "---- 5/8 接續問句"
[ -f "$R/follow-ups.md" ] && sed -n '1,/^## Every follow-up/p' "$R/follow-ups.md" | sed '$d'
echo
for s in train-ticket 0922-runtime; do
  echo "---- 6/8 三組對照 $s"
  [ -f "$R/pure-llm-baseline-$s.md" ] && { sed -n '/^| arm /,/^$/p' "$R/pure-llm-baseline-$s.md"; grep -E "the queries that were run differ|the refiner had a say on" "$R/pure-llm-baseline-$s.md"; }
  echo
done
echo "---- 7/8 改圖 8 情境"
[ -f "$R/live-yas.md" ] && { sed -n '3,/passed$/p' "$R/live-yas.md"; grep -E "^refiner " "$R/live-yas.md"; }
echo "---- 8/8 問句修飾的 102 句（和 ../2026-11-12-question-refiner/refine-summary-k5-all-judge.md 比：採用但錯、管線對／錯／none）"
[ -f "$R/refine-summary.md" ] && sed -n '/^## Part 1 — the deferred rows/,/^### Why/p' "$R/refine-summary.md" | head -14
echo
echo "完整結果在 $R/；log：$LOG"
echo "傳回來：git add $D && git commit -m 'refiner regression: machine B round five' && git push"
echo "（push 不行的話，把上面「----」開始的幾段貼給我就好）"

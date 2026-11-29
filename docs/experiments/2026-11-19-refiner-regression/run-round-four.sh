#!/bin/bash
# 機器 B：第四輪——定案的流程整套跑一次，加上先前沒量過的三件事。真的 OpenAI。
# 這一輪的程式（2026-11-29）：
#   - thread 第二句起不經過修飾（接續問句被單獨改寫會答錯）
#   - 第二意見：預設照設定跑（範本是 0.06/0.02）。要看關掉的結果：SECOND_OPINION=off bash …/run-round-four.sh（結果另存 round-four-no-second-opinion/）
#   - 「這句交給誰」改成 bot 和實驗共用同一段程式（QuestionRouting.decide），不再是測試裡另寫一份
#   - 長清單：16–30 筆回覆仍要全列、30 筆以上才只給例子；附檔裡重複的清單只寫一次
#   - 三組對照多一列「depweaver, reply only」：不含附檔，只評模型自己寫的回覆
#   1/6 沒用過的句子（router-holdout-fresh.tsv，60 句，不是做修飾的人寫的）：加修飾前、後各回答一次 —— 修飾在沒看過的句子上的成績
#   2/6 接續問句 20 句（多 4 句「看似完整」的）＋「獨立問句放在第二句」：planner 看到無關的上一句會不會被帶偏
#   3/6 長清單的回答（修改前、後）
#   4/6 加修飾前、後的回答（原 hold-out 68 句）
#   5/6 三組對照：9/22 執行期、train-ticket（各加 hold-out 句子）
#   6/6 改圖 8 情境（yas）——路由的程式搬過位置，確認改圖沒被影響
# 用法（在 repo 根目錄）：bash docs/experiments/2026-11-19-refiner-regression/run-round-four.sh
# 費用：約 1000 次 chat，50–70 分鐘。
set -u
D=docs/experiments/2026-11-19-refiner-regression
R=$D/round-four
[ "${SECOND_OPINION:-}" = off ] && R=$D/round-four-no-second-opinion
A=docs/experiments/archives/824657585331372043
BOA_RUNTIME=$A-1790044430313.json
BOA_0923=$A-1790046661712.json
TT=$A-1788873374309.json
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/refiner-round-four.XXXX")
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
# SECOND_OPINION=off：帶寬 0＝第二意見關掉；-D 蓋過 application.properties 與範本裡的值。
[ "${SECOND_OPINION:-}" = off ] && T="$T -Ddependency.qa.refiner.band.score=0 -Ddependency.qa.refiner.band.lead=0"
O=target/qa-calibration
keep() { # $1 產出檔（在 $O 下）  $2 存成的檔名  $3 log
  if [ -f "$O/$1" ]; then cp "$O/$1" "$R/$2"; else echo "   沒有產出 $1，log 在 $3"; tail -15 "$3"; fi
}
answers() { # $1 輸出檔名後綴  $2 其他參數
  rm -f $O/refiner-answers.md $O/refiner-answers.csv
  mvn -q test -Dqa.answers=true -Dqa.archives="$BOA_RUNTIME,$TT" -Dtest=RefinerAnswerRegressionTest $T ${2:-} > "$LOG/answers-$1.log" 2>&1
  keep refiner-answers.md "refiner-answers-$1.md" "$LOG/answers-$1.log"
  [ -f $O/refiner-answers.csv ] && cp $O/refiner-answers.csv "$R/refiner-answers-$1.csv"
}
baseline() { # $1 archive  $2 輸出檔名後綴
  rm -f $O/pure-llm-baseline.md
  mvn -q test -Dqa.baseline=true -Dqa.baseline.holdout=true -Dqa.archive="$1" -Dtest=PureLlmBaselineTest $T > "$LOG/baseline-$2.log" 2>&1
  keep pure-llm-baseline.md "pure-llm-baseline-$2.md" "$LOG/baseline-$2.log"
  [ -f $O/pure-llm-baseline.csv ] && cp $O/pure-llm-baseline.csv "$R/pure-llm-baseline-$2.csv"
}

echo "== 1/6 沒用過的 60 句：加修飾前、後"
answers fresh -Dqa.holdout=fresh

echo "== 2/6 接續問句＋獨立問句放在第二句"
rm -f $O/follow-ups.md
mvn -q test -Dqa.followups=true -Dqa.archives="$BOA_RUNTIME,$TT" -Dtest=FollowUpQuestionTest $T > "$LOG/followups.log" 2>&1
keep follow-ups.md follow-ups.md "$LOG/followups.log"
[ -f $O/follow-ups.csv ] && cp $O/follow-ups.csv "$R/"

echo "== 3/6 長清單的回答"
rm -f $O/long-list-answers.md
mvn -q test -Dqa.longlist=true -Dqa.archives="$BOA_RUNTIME,$BOA_0923,$TT" -Dtest=LongListAnswerTest $T > "$LOG/longlist.log" 2>&1
keep long-list-answers.md long-list-answers.md "$LOG/longlist.log"
[ -f $O/long-list-answers.csv ] && cp $O/long-list-answers.csv "$R/"

echo "== 4/6 加修飾前、後的回答（原 68 句）"
answers holdout

echo "== 5/6 三組對照：9/22 執行期、train-ticket"
baseline "$BOA_RUNTIME" 0922-runtime
baseline "$TT" train-ticket

echo "== 6/6 改圖 8 情境（clone yas、跑靜態分析、逐句對話）"
rm -f "$R/live-yas.md"
mvn -q test -Dtest=GraphEditLiveProbeTest $T \
  -Dprobe.live.repo=nashtech-garage/yas -Dprobe.live.out="$R/live-yas.md" > "$LOG/live.log" 2>&1
[ -f "$R/live-yas.md" ] || { echo "   沒有產出，log 在 $LOG/live.log"; tail -15 "$LOG/live.log"; }

cp $O/*.json "$KEEP/" 2>/dev/null
echo
echo "---- 1/6 沒用過的 60 句"
[ -f "$R/refiner-answers-fresh.md" ] && cat "$R/refiner-answers-fresh.md"
echo
echo "---- 2/6 接續問句"
[ -f "$R/follow-ups.md" ] && sed -n '1,/^## Every follow-up/p' "$R/follow-ups.md" | sed '$d'
echo
echo "---- 3/6 長清單的回答"
[ -f "$R/long-list-answers.md" ] && sed -n '1,/^## Every reply/p' "$R/long-list-answers.md" | sed '$d'
echo
echo "---- 4/6 加修飾前、後的回答（原 68 句）"
[ -f "$R/refiner-answers-holdout.md" ] && sed -n '1,/^## Questions whose queries changed/p' "$R/refiner-answers-holdout.md" | sed '$d'
echo
for s in 0922-runtime train-ticket; do
  echo "---- 5/6 三組對照 $s"
  [ -f "$R/pure-llm-baseline-$s.md" ] && { sed -n '/^| arm /,/^$/p' "$R/pure-llm-baseline-$s.md"; grep -E "the queries that were run differ|the refiner had a say on" "$R/pure-llm-baseline-$s.md"; }
  echo
done
echo "---- 6/6 改圖 8 情境"
[ -f "$R/live-yas.md" ] && { sed -n '3,/passed$/p' "$R/live-yas.md"; grep -E "^refiner " "$R/live-yas.md"; }
echo
echo "完整結果在 $R/；log：$LOG"
echo "傳回來：git add $D && git commit -m 'refiner regression: machine B round four' && git push"
echo "（push 不行的話，把上面「----」開始的幾段貼給我就好）"

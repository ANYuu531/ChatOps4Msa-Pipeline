#!/bin/bash
# 機器 B：第三輪補跑——第三輪結果出來後修了兩件事，只重跑受影響的兩段。真的 OpenAI。
#   修 1：接續問句（thread 的第二句）被修飾單獨改寫後採用、答錯 1 句 → 意思判定現在看得到上一句
#   修 2：評分把附檔裡的字（附檔檔名、引擎輸出的 compose 服務名）算成模型編的名字 → 圖外名字只算模型自己寫的回覆
#   1/2 接續問句 16 句：新舊兩種判定並排，另加控制組（本來就獨立的 hold-out 句子接在一句無關的問題後面，改寫還會不會被採用）
#   2/2 三組對照：9/23 與 train-ticket（＋hold-out）——第三輪「圖上沒有的名字」不是 0 的兩份
# 第一句的 prompt 沒有變（離線測試確認逐字相同），所以第三輪其餘各段不必重跑。
# 用法（在 repo 根目錄）：bash docs/experiments/2026-11-19-refiner-regression/run-round-three-b.sh
# 費用：約 400 次 chat，20–30 分鐘。
set -u
D=docs/experiments/2026-11-19-refiner-regression
R=$D/round-three-b
A=docs/experiments/archives/824657585331372043
BOA_RUNTIME=$A-1790044430313.json
BOA_0923=$A-1790046661712.json
TT=$A-1788873374309.json
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/refiner-round-three-b.XXXX")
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

echo "== 1/2 接續問句＋控制組"
rm -f $O/follow-ups.md
mvn -q test -Dqa.followups=true -Dqa.archives="$BOA_RUNTIME,$TT" -Dtest=FollowUpQuestionTest $T > "$LOG/followups.log" 2>&1
if [ -f $O/follow-ups.md ]; then cp $O/follow-ups.md $O/follow-ups.csv "$R/"; else echo "   沒有產出，log 在 $LOG/followups.log"; tail -15 "$LOG/followups.log"; fi

baseline() { # $1 archive  $2 輸出檔名後綴  $3 true＝加進 hold-out 的句子
  rm -f $O/pure-llm-baseline.md
  mvn -q test -Dqa.baseline=true -Dqa.baseline.holdout="${3:-false}" -Dqa.archive="$1" -Dtest=PureLlmBaselineTest $T > "$LOG/baseline-$2.log" 2>&1
  if [ -f $O/pure-llm-baseline.md ]; then
    cp $O/pure-llm-baseline.md "$R/pure-llm-baseline-$2.md"; cp $O/pure-llm-baseline.csv "$R/pure-llm-baseline-$2.csv"
  else echo "   沒有產出，log 在 $LOG/baseline-$2.log"; tail -15 "$LOG/baseline-$2.log"; fi
}
echo "== 2/2 三組對照：9/23、train-ticket（＋hold-out）"
baseline "$BOA_0923" 0923-greenfield
baseline "$TT" train-ticket true

cp $O/*.json "$KEEP/" 2>/dev/null
echo
echo "---- 1/2 接續問句"
[ -f "$R/follow-ups.md" ] && cat "$R/follow-ups.md"
echo
for s in 0923-greenfield train-ticket; do
  echo "---- 2/2 三組對照 $s"
  [ -f "$R/pure-llm-baseline-$s.md" ] && { sed -n '/^| arm /,/^$/p' "$R/pure-llm-baseline-$s.md"; grep -E "the queries that were run differ|the refiner had a say on" "$R/pure-llm-baseline-$s.md"; }
  echo
done
echo "完整結果在 $R/；log：$LOG"
echo "傳回來：git add $D && git commit -m 'refiner regression: machine B round three, re-run of two parts' && git push"
echo "（push 不行的話，把上面「----」開始的幾段貼給我就好）"

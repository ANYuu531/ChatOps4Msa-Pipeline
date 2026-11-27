#!/bin/bash
# 機器 B：第三輪——修完兩輪找到的問題之後，全部重跑一次。真的 OpenAI。archive 都在 repo 的 docs/experiments/archives/。
# 這一輪改了什麼（程式）：
#   - 查詢結果超過 15 筆時，完整清單由程式附成檔案（query-results.md），模型只寫筆數、共同點、最多十個例子
#   - 評分程式的字表補上三個被誤算成服務名的英文片語（service-to-database、runtime-observed、third-party）
#   - top-k 改成一次取 5 組問句向量，報 recall 的範圍，不再和單次的 9/21 逐字比
#   - 三組對照可加進 9/14 hold-out 的句子（-Dqa.baseline.holdout=true）：原本 10 題只有 2 題碰得到修飾
#   - 新增接續問句 16 句（src/test/resources/qa/follow-ups.tsv）：thread 的第二句，例如「那 contacts 呢？」
#   1/6 top-k：5 組新取的問句向量＋快取那組，各自的 recall 曲線、選到的 k、recall 不再上升的 k
#   2/6 長清單的回答：查詢結果超過 15 筆的 hold-out 問句，修改前、後各回答一次（只隔離回答這一步，不經過路由）
#   3/6 三組對照 ×4 份 archive（9/21、9/22 執行期、9/23、train-ticket）；9/22 執行期與 train-ticket 另加 hold-out 句子（16＋19 句，分開一張表）
#   4/6 加修飾前、後的回答（68 句，同第二輪）
#   5/6 改圖 8 情境（yas）——回答路徑的程式有動，確認改圖沒被影響
#   6/6 接續問句：路由、修飾各自只看第二句會怎樣；planner 看得到上一句會怎樣；「都不是」之後跳過 planner 會丟掉幾句
# 用法（在 repo 根目錄）：bash docs/experiments/2026-11-19-refiner-regression/run-round-three.sh
# 費用：約 700 次 chat，40–55 分鐘。2/6、4/6、6/6 的 chat 不用快取，重跑會重新花錢。
set -u
D=docs/experiments/2026-11-19-refiner-regression
R=$D/round-three
A=docs/experiments/archives/824657585331372043
BOA_0921=$A-1788872505120.json      # Bank of Anthos greenfield，9/21
BOA_RUNTIME=$A-1790044430313.json   # Bank of Anthos runtime，9/22
BOA_0923=$A-1790046661712.json      # Bank of Anthos greenfield，9/23（修正後）
TT=$A-1788873374309.json            # train-ticket greenfield
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/refiner-round-three.XXXX")
command -v mvn >/dev/null || { echo "找不到 mvn"; exit 1; }
[ -f src/main/resources/application.properties ] || { echo "缺 src/main/resources/application.properties"; exit 1; }
for f in "$BOA_0921" "$BOA_RUNTIME" "$BOA_0923" "$TT"; do [ -f "$f" ] || { echo "缺 archive：$f（先 git pull）"; exit 1; }; done

# 快取在 target/ 下，mvn clean 會刪掉：先收起來，編譯完再放回去。
mkdir -p "$KEEP" "$R"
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
keep() { # $1 產出檔（在 $O 下）  $2 存成的檔名  $3 log
  if [ -f "$O/$1" ]; then cp "$O/$1" "$R/$2"; else echo "   沒有產出 $1，log 在 $3"; tail -15 "$3"; fi
}

echo "== 1/6 top-k：5 組新取的問句向量"
rm -f $O/topk-drift.md
mvn -q test -Dqa.topk.drift=true -Dqa.topk.fresh=5 -Dqa.archive="$BOA_0921" -Dtest=TopKDriftProbeTest $T > "$LOG/topk.log" 2>&1
keep topk-drift.md topk-vector-sets.md "$LOG/topk.log"

echo "== 2/6 長清單的回答（修改前、後）"
rm -f $O/long-list-answers.md
mvn -q test -Dqa.longlist=true -Dqa.archives="$BOA_RUNTIME,$BOA_0923,$TT" -Dtest=LongListAnswerTest $T > "$LOG/longlist.log" 2>&1
keep long-list-answers.md long-list-answers.md "$LOG/longlist.log"
[ -f $O/long-list-answers.csv ] && cp $O/long-list-answers.csv "$R/"

baseline() { # $1 archive  $2 輸出檔名後綴  $3 true＝加進 hold-out 的句子
  rm -f $O/pure-llm-baseline.md
  mvn -q test -Dqa.baseline=true -Dqa.baseline.holdout="${3:-false}" -Dqa.archive="$1" -Dtest=PureLlmBaselineTest $T > "$LOG/baseline-$2.log" 2>&1
  keep pure-llm-baseline.md "pure-llm-baseline-$2.md" "$LOG/baseline-$2.log"
  [ -f $O/pure-llm-baseline.csv ] && cp $O/pure-llm-baseline.csv "$R/pure-llm-baseline-$2.csv"
}
echo "== 3/6 三組對照：9/21、9/22 執行期（＋hold-out）、9/23、train-ticket（＋hold-out）"
baseline "$BOA_0921" 0921-greenfield
baseline "$BOA_RUNTIME" 0922-runtime true
baseline "$BOA_0923" 0923-greenfield
baseline "$TT" train-ticket true

echo "== 4/6 加修飾前、後的回答（最久的一段）"
rm -f $O/refiner-answers.md
mvn -q test -Dqa.answers=true -Dqa.archives="$BOA_RUNTIME,$TT" -Dtest=RefinerAnswerRegressionTest $T > "$LOG/answers.log" 2>&1
keep refiner-answers.md refiner-answers.md "$LOG/answers.log"
[ -f $O/refiner-answers.csv ] && cp $O/refiner-answers.csv "$R/"

echo "== 5/6 改圖 8 情境（clone yas、跑靜態分析、逐句對話）"
rm -f "$R/live-yas.md"
mvn -q test -Dtest=GraphEditLiveProbeTest $T \
  -Dprobe.live.repo=nashtech-garage/yas -Dprobe.live.out="$R/live-yas.md" > "$LOG/live.log" 2>&1
[ -f "$R/live-yas.md" ] || { echo "   沒有產出，log 在 $LOG/live.log"; tail -15 "$LOG/live.log"; }

echo "== 6/6 接續問句"
rm -f $O/follow-ups.md
mvn -q test -Dqa.followups=true -Dqa.archives="$BOA_RUNTIME,$TT" -Dtest=FollowUpQuestionTest $T > "$LOG/followups.log" 2>&1
keep follow-ups.md follow-ups.md "$LOG/followups.log"
[ -f $O/follow-ups.csv ] && cp $O/follow-ups.csv "$R/"

cp $O/*.json "$KEEP/" 2>/dev/null
echo
echo "---- 1/6 top-k：各組向量的曲線"
[ -f "$R/topk-vector-sets.md" ] && sed -n '/^## 1\. /,/^## 2\. /p' "$R/topk-vector-sets.md" | sed '$d'
echo
echo "---- 2/6 長清單的回答"
[ -f "$R/long-list-answers.md" ] && sed -n '1,/^## Every reply/p' "$R/long-list-answers.md" | sed '$d'
echo
for s in 0921-greenfield 0922-runtime 0923-greenfield train-ticket; do
  echo "---- 3/6 三組對照 $s"
  [ -f "$R/pure-llm-baseline-$s.md" ] && { sed -n '/^| arm /,/^$/p' "$R/pure-llm-baseline-$s.md"; grep -E "the queries that were run differ|the refiner had a say on" "$R/pure-llm-baseline-$s.md"; }
  echo
done
echo "---- 4/6 加修飾前、後的回答"
[ -f "$R/refiner-answers.md" ] && cat "$R/refiner-answers.md"
echo
echo "---- 5/6 改圖 8 情境"
[ -f "$R/live-yas.md" ] && { sed -n '3,/passed$/p' "$R/live-yas.md"; grep -E "^refiner " "$R/live-yas.md"; }
echo
echo "---- 6/6 接續問句"
[ -f "$R/follow-ups.md" ] && cat "$R/follow-ups.md"
echo
echo "完整結果在 $R/；log：$LOG"
echo "傳回來：git add $D && git commit -m 'refiner regression: machine B round three' && git push"
echo "（push 不行的話，把上面「----」開始的幾段貼給我就好）"

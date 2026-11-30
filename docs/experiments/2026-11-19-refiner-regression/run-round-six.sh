#!/bin/bash
# 機器 B：第六輪——第五輪結果逼出的四件事，只重跑會變的三段。真的 OpenAI。
# 這一輪的程式（2026-11-30，第五輪之後）：
#   - 接續問句：只有字面指回上一句的（句首那／and／or、句尾呢、這些那些、what about、沒點名服務的代名詞）才不給修飾；
#     獨立問句排第二句當第一句處理（QuestionRouting.refersBack）
#   - 帶上一句查詢：planner 的計畫也帶（QuestionRouting.withScope），不只路由有把握時
#   - 回答端：帶了查詢時多一段範圍說明（ReportQaService.scopeNote）
#   - 報告：about-report 的空計畫不再算「錯」（routeVerdict）
#   - 第三條手臂：planner 單獨、strict JSON schema（RefinerAnswerRegressionTest，-Dqa.strict 預設開；約多 100 次呼叫）
#   1/3 新 60 句（router-holdout-fresh.tsv）加修飾前、後、strict，回答重複 3 次
#   2/3 原 68 句，同上
#   3/3 接續問句 20 句＋獨立問句放第二句（新規則）
# 門檻掃描、33 句校準、三組對照、yas、102 句修飾實驗這次不跑：改的都在第二句起的路徑和報告，第一句的路由與修飾一字未動。
# 用法（在 repo 根目錄）：bash docs/experiments/2026-11-19-refiner-regression/run-round-six.sh
# 費用：約 600 次 chat，30–40 分鐘。
set -u
D=docs/experiments/2026-11-19-refiner-regression
R=$D/round-six
A=docs/experiments/archives/824657585331372043
BOA_RUNTIME=$A-1790044430313.json
BOA_0923=$A-1790046661712.json
TT=$A-1788873374309.json
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/refiner-round-six.XXXX")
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

echo "== 1/3 新 60 句：加修飾前、後、strict，重複 3 次"
answers fresh -Dqa.holdout=fresh

echo "== 2/3 原 68 句，重複 3 次"
answers holdout

echo "== 3/3 接續問句＋獨立問句放第二句"
rm -f $O/follow-ups.md
mvn -q test -Dqa.followups=true -Dqa.archives="$BOA_RUNTIME,$TT" -Dtest=FollowUpQuestionTest $T > "$LOG/followups.log" 2>&1
keep follow-ups.md follow-ups.md "$LOG/followups.log"
[ -f $O/follow-ups.csv ] && cp $O/follow-ups.csv "$R/"

cp $O/*.json "$KEEP/" 2>/dev/null
echo
echo "---- 1/3 新 60 句"
[ -f "$R/refiner-answers-fresh.md" ] && sed -n '1,/^## Questions whose queries changed/p' "$R/refiner-answers-fresh.md" | sed '$d'; sed -n '/^### The third arm/,/^## /p' "$R/refiner-answers-fresh.md" | sed '$d'
echo
echo "---- 2/3 原 68 句"
[ -f "$R/refiner-answers-holdout.md" ] && sed -n '1,/^## Questions whose queries changed/p' "$R/refiner-answers-holdout.md" | sed '$d'; sed -n '/^### The third arm/,/^## /p' "$R/refiner-answers-holdout.md" | sed '$d'
echo
echo "---- 3/3 接續問句"
[ -f "$R/follow-ups.md" ] && sed -n '1,/^## Every follow-up/p' "$R/follow-ups.md" | sed '$d'
echo
echo "完整結果在 $R/；log：$LOG"
echo "傳回來：git add $D && git commit -m 'refiner regression: machine B round six' && git push"
echo "（push 不行的話，把上面「----」開始的幾段貼給我就好）"

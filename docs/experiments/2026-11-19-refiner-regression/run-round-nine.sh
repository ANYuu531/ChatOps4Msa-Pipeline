#!/bin/bash
# 機器 B：第九輪（可選）——只重跑接續問句那一段。真的 OpenAI。
# 第八輪（2026-12-01）：交集由程式算之後 4 則 scoped 回覆 4 則都在範圍內、沒有放進範圍外的服務。
# 剩下的是措辭：規則寫「照那段的字講」，模型把英文標題「Scope of this follow-up (computed by code):」
# 照抄進中文問句的回覆，兩則中文問句答成中英夾雜。這一輪的程式只改規則一句：用問句的語言、自己的話、不抄標題。
# 要看的只有 4 則回覆的語言與開頭；計畫那幾張表應和第六到八輪逐字相同。
# 用法（在 repo 根目錄）：bash docs/experiments/2026-11-19-refiner-regression/run-round-nine.sh
# 費用：約 280 次 chat，10–15 分鐘。
set -u
D=docs/experiments/2026-11-19-refiner-regression
R=$D/round-nine
A=docs/experiments/archives/824657585331372043
BOA_RUNTIME=$A-1790044430313.json
BOA_0923=$A-1790046661712.json
TT=$A-1788873374309.json
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/refiner-round-nine.XXXX")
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

echo "== 1/1 接續問句＋獨立問句放第二句（4 則 scoped 回覆要讀）"
rm -f $O/follow-ups.md
mvn -q test -Dqa.followups=true -Dqa.archives="$BOA_RUNTIME,$TT" -Dtest=FollowUpQuestionTest $T > "$LOG/followups.log" 2>&1
keep follow-ups.md follow-ups.md "$LOG/followups.log"
[ -f $O/follow-ups.csv ] && cp $O/follow-ups.csv "$R/"

cp $O/*.json "$KEEP/" 2>/dev/null
echo
echo "---- 接續問句"
[ -f "$R/follow-ups.md" ] && sed -n '1,/^## Every follow-up/p' "$R/follow-ups.md" | sed '$d'
echo "（4 則回覆在 $R/follow-ups.md 的「Scoped follow-ups」一節；每則要用問句的語言、不抄「Scope of this follow-up」標題）"
echo
echo "完整結果在 $R/；log：$LOG"
echo "傳回來：git add $D && git commit -m 'refiner regression: machine B round nine' && git push"
echo "（push 不行的話，把上面「----」開始的幾段貼給我就好）"

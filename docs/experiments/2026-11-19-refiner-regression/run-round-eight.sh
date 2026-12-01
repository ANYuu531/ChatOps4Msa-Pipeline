#!/bin/bash
# 機器 B：第八輪——只重跑接續問句那一段。真的 OpenAI。
# 第七輪（2026-12-01）：範圍說明改成規則區的一條規則，4 則 scoped 回覆 2 則乾淨、1 則仍列整個系統
# （ts-preserve-service→訊息佇列）、1 則把不在範圍的 balancereader 說成在範圍裡（ledgerwriter→資料庫）。
# 這一輪的程式：交集不再交給模型。GraphQueryEngine.scopeBlock 用程式算「上一句列出的那幾個節點」和
# 「全系統清單」的交集，寫成 GRAPH FACTS 第一段「Scope of this follow-up (computed by code)」；
# 規則只剩「照那段講」。計畫那幾張表應和第六、七輪逐字相同。
# 用法（在 repo 根目錄）：bash docs/experiments/2026-11-19-refiner-regression/run-round-eight.sh
# 費用：約 280 次 chat，10–15 分鐘。
set -u
D=docs/experiments/2026-11-19-refiner-regression
R=$D/round-eight
A=docs/experiments/archives/824657585331372043
BOA_RUNTIME=$A-1790044430313.json
BOA_0923=$A-1790046661712.json
TT=$A-1788873374309.json
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/refiner-round-eight.XXXX")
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
echo "（4 則回覆在 $R/follow-ups.md 的「Scoped follow-ups」一節；每則要照「the scope block, by code」那行講）"
echo
echo "完整結果在 $R/；log：$LOG"
echo "傳回來：git add $D && git commit -m 'refiner regression: machine B round eight' && git push"
echo "（push 不行的話，把上面「----」開始的幾段貼給我就好）"

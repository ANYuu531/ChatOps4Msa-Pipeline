#!/bin/bash
# 機器 B：論文裡還用中文句的兩個實驗，改用英文句重跑（正式程式沒有改，只換測試句）。
#   1 在對話中改圖的 8 個情境（yas），每一句都是英文        → live-yas-en.md
#   2 路由校準 33 句裡的英文句                              → router-calibration.txt（全部）＋ router-calibration-en.txt
#   3 「等級影響下游的回答」：Bank of Anthos 三份存檔 × 10 個英文問題 × 三組 → baseline-{before,after,runtime}.{md,csv}
# 用法（在 repo 根目錄）：bash docs/experiments/2026-12-16-english-rq/run-on-machine-b.sh
# 需要：mvn、git、src/main/resources/application.properties（有額度的 openai.api.key）。
set -u
D=docs/experiments/2026-12-16-english-rq
A=docs/experiments/archives
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/english-rq.XXXX")
T="-Dsurefire.failIfNoSpecifiedTests=false"; O=target/qa-calibration
command -v mvn >/dev/null || { echo "找不到 mvn"; exit 1; }
[ -f src/main/resources/application.properties ] || { echo "缺 src/main/resources/application.properties"; exit 1; }
[ -f src/test/resources/qa/answer-labels-en.tsv ] || { echo "缺 answer-labels-en.tsv（先 git pull）"; exit 1; }
mkdir -p "$KEEP"
[ -f $O/embeddings-cache.json ] && cp $O/embeddings-cache.json "$KEEP/"
[ -f $O/chat-cache.json ] && cp $O/chat-cache.json "$KEEP/"
mvn -q clean compile test-compile > "$LOG/compile.log" 2>&1 || { echo "編譯失敗，log 在 $LOG/compile.log"; tail -30 "$LOG/compile.log"; exit 1; }
mkdir -p $O; cp "$KEEP"/*.json $O/ 2>/dev/null

echo "== 1/3 改圖八個情境，英文句（clone yas、跑靜態分析、逐句對話，約 3–5 分鐘）"
mvn -q test -Dtest=GraphEditLiveProbeTest $T -Dprobe.live.repo=nashtech-garage/yas -Dprobe.live.lang=en \
  -Dprobe.live.out="$D/live-yas-en.md" > "$LOG/live.log" 2>&1
if [ -f "$D/live-yas-en.md" ]; then sed -n '3,/passed$/p' "$D/live-yas-en.md"; else echo "   沒有產出，log 在 $LOG/live.log"; tail -30 "$LOG/live.log"; fi

echo "== 2/3 路由校準（33 句，另列英文句）"
mvn -q test -Dqa.calibrate=true -Dtest=SemanticRouterCalibrationTest $T > "$LOG/calibration.log" 2>&1
grep -E "^question|ok$|WRONG|unsure|veto|^accuracy" "$LOG/calibration.log" > "$D/router-calibration.txt"
python3 - "$D/router-calibration.txt" > "$D/router-calibration-en.txt" <<'PY'
import re, sys
rows = [l.rstrip('\n') for l in open(sys.argv[1], encoding='utf-8')]
end = next(k for k, l in enumerate(rows) if l.startswith('edit veto'))   # only the table: the refiner's lines come after it
en = [l for l in rows[1:end] if not re.search(r'[\u4e00-\u9fff]', l)]
print('\n'.join(en))
print(f"English sentences: {len(en)}; correct {sum('WRONG' not in l for l in en)}; confident {sum('unsure' not in l and 'WRONG' not in l for l in en)}; unsure {sum('unsure' in l for l in en)}; edit veto {sum('edit veto' in l for l in en)}")
PY
tail -1 "$D/router-calibration-en.txt"; grep -E "^edit veto|^accuracy" "$D/router-calibration.txt"

echo "== 3/3 三份存檔 × 10 個英文問題 × 三組（每份約 2 分鐘）"
base() {  # $1 = 存檔的時間戳，$2 = 輸出名
  rm -f $O/pure-llm-baseline.md $O/pure-llm-baseline.csv
  mvn -q test -Dqa.baseline=true -Dqa.archive="$A/824657585331372043-$1.json" -Dqa.baseline.labels=/qa/answer-labels-en.tsv \
    -Dtest=PureLlmBaselineTest $T > "$LOG/$2.log" 2>&1
  if [ -f $O/pure-llm-baseline.md ]; then cp $O/pure-llm-baseline.md "$D/$2.md"; cp $O/pure-llm-baseline.csv "$D/$2.csv"; echo "   $2 OK"; sed -n '/^| arm/,/^$/p' "$D/$2.md"
  else echo "   $2 沒有產出，log 在 $LOG/$2.log"; tail -15 "$LOG/$2.log"; fi
}
base 1788872505120 baseline-before    # 修正前：圖漏了 transactionhistory → ledger-db
base 1790046661712 baseline-after     # 修正後：有使用證據、未量測
base 1790044430313 baseline-runtime   # 執行期：量測到
cp $O/*.json "$KEEP/" 2>/dev/null

echo
echo "結果在 $D/；log：$LOG"
echo "傳回來：git add $D && git commit -m 'english rq: machine B results' && git push"

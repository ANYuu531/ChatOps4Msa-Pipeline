#!/bin/bash
# 機器 B：第二輪的 top-k 消融有 4 列和 9/21 不同（向量、混合排序的 k=2 與 k=16）。查原因是不是問句向量的浮動。
#   1. 同樣 15 個問句現在重新取向量 3 次，看向量、段落排序、整張表會不會隨呼叫而變
#   2. 列出 k=2、k=16 截斷點上，分數差距小於浮動幅度的問句
#   3. 找出「把向量排序裡相鄰兩個段落對調」之後整張表會變回 9/21 的組合
# 只呼叫 embedding（15 句 × 3 次），不呼叫 chat；約 1 分鐘。
# 用法（在 repo 根目錄）：bash docs/experiments/2026-11-19-refiner-regression/run-topk-drift.sh
set -u
D=docs/experiments/2026-11-19-refiner-regression
O=target/qa-calibration
KEEP="$HOME/.depweaver-qa-cache"
LOG=$(mktemp -d "${TMPDIR:-/tmp}/topk-drift.XXXX")
command -v mvn >/dev/null || { echo "找不到 mvn"; exit 1; }
[ -f src/main/resources/application.properties ] || { echo "缺 src/main/resources/application.properties"; exit 1; }

# 快取在 target/ 下，mvn clean 會刪掉：先收起來，編譯完再放回去（快取裡的問句向量就是 11/27 那次用的）。
mkdir -p "$KEEP"
[ -f $O/embeddings-cache.json ] && cp $O/embeddings-cache.json "$KEEP/"
[ -f $O/chat-cache.json ] && cp $O/chat-cache.json "$KEEP/"
mvn -q clean compile test-compile > "$LOG/compile.log" 2>&1 || { echo "編譯失敗，log 在 $LOG/compile.log"; tail -30 "$LOG/compile.log"; exit 1; }
mkdir -p $O
cp "$KEEP"/*.json $O/ 2>/dev/null
[ -f $O/embeddings-cache.json ] || echo "注意：沒有 embedding 快取，11/27 用的問句向量已經不在，只能比這次新取的三組"

mvn -q test -Dqa.topk.drift=true -Dtest=TopKDriftProbeTest -Dsurefire.failIfNoSpecifiedTests=false \
  -Dqa.archive=docs/experiments/archives/824657585331372043-1788872505120.json > "$LOG/drift.log" 2>&1
if [ -f $O/topk-drift.md ]; then
  cp $O/topk-drift.md "$D/"
  cat "$D/topk-drift.md"
else
  echo "沒有產出，log 在 $LOG/drift.log"; tail -20 "$LOG/drift.log"
fi
echo
echo "傳回來：git add $D && git commit -m 'refiner regression: why four top-k rows moved' && git push"
echo "（push 不行的話，把上面整段貼給我就好）"

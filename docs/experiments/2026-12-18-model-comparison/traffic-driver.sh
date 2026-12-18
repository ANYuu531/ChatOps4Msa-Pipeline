#!/usr/bin/env bash
# 流量實驗的機器 B 端：放著跑，聽 Discord 上「!exp …」訊號做事。
#
# 在 repo 根目錄：
#   mkdir -p experiment && nano experiment/operator-answers.properties   # 一次；內容見 README
#   EXPERIMENT_DIR=/experiment docker compose up -d --build chatops4msa   # 一次
#   nohup bash docs/experiments/2026-12-18-model-comparison/traffic-driver.sh > experiment/driver.out 2>&1 &
#
# Discord 上（#一般，不用 @bot）：
#   !exp <編號> restart            重啟被分析系統的 pod（Istio 計數器歸零），等全部起來
#   !exp <編號> model <模型名>     換聊天模型（重建 bot 容器），再重啟 pod
#   !exp status                    只看狀態（bot 回覆 experiment/status.txt 最後幾行）
# 編號每次不同；做過的編號不會再做。停止：kill 這支腳本。
set -u
cd "$(dirname "$0")/../../.."
NS=${NS:-bank-of-anthos}
export KUBECONFIG=${KUBECONFIG:-$PWD/kube/config}
export EXPERIMENT_DIR=/experiment
DIR=experiment
STATUS=$DIR/status.txt
DONE=$DIR/done-ids.txt
MODEL_FILE=$DIR/current-model.txt
mkdir -p "$DIR"; touch "$DONE" "$STATUS"
[ -f "$MODEL_FILE" ] || echo "" > "$MODEL_FILE"

say() { echo "$(date '+%m-%d %H:%M:%S') $*" | tee -a "$STATUS"; }

restart_pods() {
  local id=$1
  say "#$id restarting pods in $NS"
  if ! kubectl -n "$NS" rollout restart deployment >/dev/null 2>>"$DIR/driver.err"; then
    say "#$id FAILED: kubectl rollout restart (see experiment/driver.err)"; return 1
  fi
  if ! kubectl -n "$NS" rollout status deployment --timeout=420s >/dev/null 2>>"$DIR/driver.err"; then
    say "#$id FAILED: pods did not become ready in 7 minutes"; return 1
  fi
  # 舊的 pod 要真的消失，否則它的計數器還在
  for _ in $(seq 1 40); do
    kubectl -n "$NS" get pods --no-headers 2>/dev/null | grep -qv "Running" || break
    sleep 3
  done
  local n bad
  n=$(kubectl -n "$NS" get pods --no-headers | wc -l | tr -d ' ')
  bad=$(kubectl -n "$NS" get pods --no-headers | grep -cv "Running" || true)
  say "#$id READY: $n pods, $bad not Running, model=$(cat "$MODEL_FILE" | sed 's/^$/(default)/')"
}

switch_model() {
  local id=$1 model=$2
  say "#$id switching chat model to $model"
  echo "$model" > "$MODEL_FILE"
  if ! MODEL="$model" docker compose up -d chatops4msa >/dev/null 2>>"$DIR/driver.err"; then
    say "#$id FAILED: docker compose up (see experiment/driver.err)"; return 1
  fi
  for _ in $(seq 1 60); do
    docker logs chatops4msa 2>&1 | grep -q "Started ChatOps4MsaApplication" && break
    sleep 3
  done
  say "#$id bot says: $(docker logs chatops4msa 2>&1 | grep -m1 'chat model' || echo 'no chat model line (bot not started?)')"
  restart_pods "$id"
}

say "driver started (namespace $NS)"
while true; do
  # 容器重建後 log 會從頭開始，所以每次看最近的 log，用編號擋重複
  docker logs --since 3m chatops4msa 2>&1 | grep -o '\[EXPERIMENT\] .*' | sed 's/^\[EXPERIMENT\] //' | while read -r id cmd arg; do
    [ -n "${cmd:-}" ] || continue                       # "status" 之類沒有編號的，不做事
    grep -qxF "$id" "$DONE" && continue
    echo "$id" >> "$DONE"
    case "$cmd" in
      restart) restart_pods "$id" ;;
      model)   [ -n "${arg:-}" ] && switch_model "$id" "$arg" || say "#$id model: no name given" ;;
      *)       say "#$id unknown command: $cmd" ;;
    esac
  done
  sleep 5
done

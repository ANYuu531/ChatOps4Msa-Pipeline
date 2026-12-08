#!/bin/sh
# Runs Code2DFD (tuhh-softsec/code2DFD, main @ c65b4a0) once per system and copies the
# raw output into raw/<name>/. The tool is run as a subprocess from OUTSIDE its own
# directory (cwd = external-tools/runs/<name>) with a venv built from its requirements.txt
# (+ ruamel.yaml, six — imported by the code but missing from requirements.txt).
# Code2DFD checks out / restores HEAD on the repository it is pointed at, so it is
# pointed at a local `git clone` of each evaluation checkout, never at the checkout itself.
set -eu
BASE=/Users/lianyu/Documents/depweaver-eval/external-tools
EXP=$(cd "$(dirname "$0")" && pwd)
PY=$BASE/venv/bin/python
TOOL=$BASE/code2DFD/code2DFD.py
printf "name\trepo_dir\trepo_commit\tseconds\texit\n" > "$EXP/timings.tsv"
while read -r name repo; do
  [ -z "$name" ] && continue
  [ -d "$BASE/analysed_repositories/$repo" ] || git clone -q "/Users/lianyu/Documents/depweaver-eval/repos/$repo" "$BASE/analysed_repositories/$repo"
  "$BASE/runs/make_ini.sh" "$name" "$repo"
  rm -rf "$BASE/runs/$name"; mkdir -p "$BASE/runs/$name"
  start=$(date +%s)
  set +e
  (cd "$BASE/runs/$name" && "$PY" "$TOOL" --config_path "$BASE/runs/$name.ini" > "$BASE/runs/$name/stdout.txt" 2>&1)
  rc=$?
  set -e
  secs=$(( $(date +%s) - start ))
  commit=$(git -C "$BASE/analysed_repositories/$repo" rev-parse HEAD)
  printf "%s\t%s\t%s\t%s\t%s\n" "$name" "$repo" "$commit" "$secs" "$rc" >> "$EXP/timings.tsv"
  rm -rf "$EXP/raw/$name"; mkdir -p "$EXP/raw/$name"
  cp "$BASE/runs/$name/stdout.txt" "$EXP/raw/$name/"
  cp "$BASE/runs/$name.ini" "$EXP/raw/$name/config.ini"
  find "$BASE/runs/$name/code2DFD_output" -type f -not -path '*/logs/*' -exec cp {} "$EXP/raw/$name/" \;
  find "$BASE/runs/$name/code2DFD_output/logs" -type f -exec cp {} "$EXP/raw/$name/code2DFD.log" \;
  echo "$name done in ${secs}s (exit $rc)"
done <<SYSTEMS
bank-of-anthos bank-of-anthos
ewolff-k8s microservice-kubernetes
ecommerce ecommerce-microservice-backend-app
piggymetrics piggymetrics
teastore TeaStore
online-boutique microservices-demo
robot-shop robot-shop
SYSTEMS

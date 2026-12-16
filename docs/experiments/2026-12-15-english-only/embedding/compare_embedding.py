#!/usr/bin/env python3
"""
text-embedding-3-small (the system) against text-embedding-3-large, on the English calibration sentences (127) and the
development half (84). Reads the per-question files of one results folder:
  recheck-calib-en / en-dev            -> small
  large-calib-en / large-en-dev        -> large

Two readings, because the cosines of the two models are on different scales and the thresholds were set for small:
  1. at today's thresholds: how many the router answers alone, how many of those wrong;
  2. free of thresholds: is the top intent the right one, and - ranking the sentences by the top score - how many the
     router could answer before its first wrong one, and before its error rate passes 5%.
A message whose right answer is "none" counts as wrong whenever the router answers it.

Usage:  python3 compare_embedding.py <results folder>
"""
import csv, os, sys

R = sys.argv[1]
SETS = [('calib-en', 'recheck-calib-en', 'large-calib-en'), ('en-dev', 'en-dev', 'large-en-dev')]


def rows(name):
    return [r for r in csv.DictReader(open(os.path.join(R, name + '-per-question.csv'), encoding='utf-8')) if r['lang'] == 'en']


def right(r):
    return r['router_intent'] in r['expected'].split('|')


def line(label, rs):
    n = len(rs)
    alone = [r for r in rs if r['router_confident'] == 'true']
    wrong = sum(not right(r) for r in alone)
    graph = [r for r in rs if r['expected'] != 'none']
    top1 = sum(right(r) for r in graph)
    ranked = sorted(rs, key=lambda r: -float(r['router_score']))
    first = next((i for i, r in enumerate(ranked) if not right(r)), n)
    best5, bad = 0, 0
    for i, r in enumerate(ranked, 1):
        bad += not right(r)
        if bad / i <= 0.05: best5 = i
    final = sum(r['pipeline_outcome'] != 'correct' and not (r['router_confident'] == 'true' and right(r)) for r in rs)
    return f"| {label} | {n} | {len(alone)} ({len(alone) / n:.0%}) | {wrong} | {top1}/{len(graph)} | {first} | {best5} | {final} |"


print("# Embedding model: small (the system) against large\n")
print("| set, model | n | answers alone today | of those wrong | top intent right (graph questions) | answered before the first wrong | answered at <= 5% wrong | final wrong |")
print("|---|---|---|---|---|---|---|---|")
for label, small, large in SETS:
    print(line(label + ", small", rows(small)))
    print(line(label + ", large", rows(large)))
print("\nThresholds are the ones set for small (0.51 / 0.10 / 0.80) in both rows; the two ranking columns do not depend on them.")

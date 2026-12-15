#!/usr/bin/env python3
"""
One blind English set as machine B ran it: how many the router answered alone and got wrong, how many the whole
pipeline got wrong, by kind of message; then every wrong answer.

Usage:  python3 score_en.py <per-question.csv> > <name>-scores.md
"""
import csv, math, sys


def cp_upper(k, n, delta=0.05):
    if n == 0 or k >= n: return 1.0
    lo, hi = k / n, 1.0
    for _ in range(80):
        mid = (lo + hi) / 2
        tail = sum(math.comb(n, j) * mid ** j * (1 - mid) ** (n - j) for j in range(k + 1))
        lo, hi = (mid, hi) if tail >= delta else (lo, mid)
    return lo


rows = list(csv.DictReader(open(sys.argv[1], encoding='utf-8')))
kind = lambda r: ('none: ' + (r['note'] or 'question')) if r['expected'] == 'none' else r['expected']
right = lambda r: (r['router_intent'] in r['expected'].split('|')) if r['router_confident'] == 'true' else r['pipeline_outcome'] == 'correct'
print(f'# {sys.argv[1]}\n')
print('| kind | n | router answered alone | of those wrong | final wrong |')
print('|---|---|---|---|---|')
groups = {}
for r in rows: groups.setdefault(kind(r), []).append(r)
for k, rs in list(groups.items()) + [('all', rows)]:
    conf = [r for r in rs if r['router_confident'] == 'true']
    cw = sum(1 for r in conf if not right(r))
    print(f'| {k} | {len(rs)} | {len(conf)} | {cw} | {sum(1 for r in rs if not right(r))} |')
conf = [r for r in rows if r['router_confident'] == 'true']
cw = sum(1 for r in conf if not right(r)); fw = sum(1 for r in rows if not right(r))
print(f'\nRouter alone: {cw}/{len(conf)} wrong, one-sided 95% upper bound {cp_upper(cw, len(conf)):.1%}. '
      f'Whole pipeline: {fw}/{len(rows)} wrong ({fw / max(len(rows), 1):.1%}), upper bound {cp_upper(fw, len(rows)):.1%}.\n')
print('## Wrong answers\n')
for r in rows:
    if right(r): continue
    how = f"router {r['router_intent']} {r['router_score']}" if r['router_confident'] == 'true' else f"pipeline {r['pipeline_outcome'] or 'none'} (planner {r['planner_intents'] or '[]'}, rewrite {r['rewrite_outcome'] or '-'})"
    print(f"- expected {r['expected']} <- {how} | {r['question']}")

#!/usr/bin/env python3
"""
Score the capability tests per capability (CheckList-style) from QuestionRefinerHoldoutTest's per-question CSV.

For each row the system's answer is the router's intent when the router was confident, otherwise the pipeline's
outcome (accepted rewording, else planner). Reported per capability and test type:
  - rows; router answered alone; router wrong (the selective risk of the router on this capability)
  - system failure rate: rows whose final answer is not the expected intent
  - group failure rate (INV / DIR): group instances with at least one failing member
Usage: python3 score.py [results/refine-per-question.csv]
"""
import csv, os, sys
from collections import defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
path = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, 'results', 'refine-per-question.csv')
rows = list(csv.DictReader(open(path, encoding='utf-8')))


def fields(note):
    return dict(kv.split('=', 1) for kv in note.split(';') if '=' in kv)


stats = defaultdict(lambda: defaultdict(int))
groups = defaultdict(list)
fails = defaultdict(list)
for r in rows:
    f = fields(r['note'])
    cap, test = f.get('cap', '?'), f.get('test', '?')
    exp = r['expected'].split('|')
    confident = r['router_confident'] == 'true'
    ok = (r['router_intent'] in exp) if confident else (r['pipeline_outcome'] == 'correct')
    for key in (cap, 'ALL'):
        s = stats[key]
        s['n'] += 1
        s['answered'] += confident
        s['router_wrong'] += confident and r['router_intent'] not in exp
        s['fail'] += not ok
        s['deferred'] += not confident
        s['planner_wrong'] += (not confident) and r['planner_outcome'] != 'correct'
    if test != 'MFT':
        groups[(cap, test, f.get('group'))].append(ok)
    if not ok:
        how = f"router {r['router_intent']} {r['router_score']}" if confident else f"pipeline {r['pipeline_outcome']} (planner {r['planner_intents'] or '[]'}, rewrite {r['rewrite_outcome']})"
        fails[cap].append(f"{r['expected']} ← {how} | {r['question']}")

print('| capability | rows | router answered | router wrong | deferred | planner wrong | system failures | failure rate | INV groups failing | DIR groups failing |')
print('|---|---|---|---|---|---|---|---|---|---|')
for cap in sorted(k for k in stats if k != 'ALL') + ['ALL']:
    s = stats[cap]
    inv = [all(v) for (c, t, _), v in groups.items() if (c == cap or cap == 'ALL') and t == 'INV']
    dr = [all(v) for (c, t, _), v in groups.items() if (c == cap or cap == 'ALL') and t == 'DIR']
    g = lambda xs: f'{sum(1 for x in xs if not x)}/{len(xs)}' if xs else '–'
    print(f"| {cap} | {s['n']} | {s['answered']} | {s['router_wrong']} | {s['deferred']} | {s['planner_wrong']} | {s['fail']} | {s['fail']/s['n']:.1%} | {g(inv)} | {g(dr)} |")
print()
for cap in sorted(fails):
    print(f'### {cap}: {len(fails[cap])} failures')
    for line in fails[cap]: print('- ' + line)
    print()

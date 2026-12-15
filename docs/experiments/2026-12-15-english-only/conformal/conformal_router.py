#!/usr/bin/env python3
"""
The router's "confident" rule against split conformal prediction, on the English questions.

Today the router answers alone when  s1 >= H  or  (s1 >= T and s1 - s2 >= M). Conformal prediction (LAC: Sadinle,
Lei & Wasserman, JASA 2019; Angelopoulos & Bates 2023) replaces the three hand-set numbers with one calibrated cut:
  nonconformity of a calibration question = 1 - (cosine of its true intent),
  qhat = the ceil((n + 1)(1 - alpha)) / n quantile of those,
  prediction set of a new question = every intent whose cosine >= 1 - qhat.
With probability >= 1 - alpha the true intent is in the set (for exchangeable questions). The router would answer
alone exactly when the set has one intent, and hand the question on when it has none or several.

What the guarantee is and is not: it bounds how often the true intent is missing from the set, over all questions;
it does not bound the error among the singleton sets, which is what the selective-risk bound
(../../2026-12-08-selective-risk) does. So this script reports both, for alpha in a few values, next to today's rule.

Input: the per-question files with the router_scores column (QuestionRefinerHoldoutTest since 2026-12-15); the
scores are the raw cosines, so the set is turned by the same two parse-based rules the router applies (direction /
scope and observed / not observed are already in router_intent: a singleton answers with router_intent).
Calibration: the English questions of 2026-09-14, 2026-11-29 and the 2026-12-15 English set that the graph can
answer (a "none" question has no true intent to score). Test: the English questions of hard3; the rest are listed.

Usage:  python3 conformal_router.py <results-dir> > conformal-router.md
"""
import csv, math, os, sys

SETS = [('0914', 'calibration'), ('fresh', 'calibration'), ('calib-en', 'calibration'),
        ('hard', 'development'), ('hard2', 'development'), ('hard3', 'test')]


def load(path):
    out = []
    for r in csv.DictReader(open(path, encoding='utf-8')):
        if r['lang'] != 'en' or not r.get('router_scores'): continue
        scores = {k: float(v) for k, v in (kv.split('=') for kv in r['router_scores'].split(';'))}
        expected = [e for e in r['expected'].split('|') if e]
        out.append({'scores': scores, 'expected': expected, 'intent': r['router_intent'],
                    'confident': r['router_confident'] == 'true', 'question': r['question'],
                    'answerable': r['refinable'] != 'false' or r['router_confident'] == 'true'})
    return out


def qhat(cal, alpha):
    s = sorted(1 - max(r['scores'].get(e, 0.0) for e in r['expected']) for r in cal)
    k = math.ceil((len(s) + 1) * (1 - alpha))
    return s[min(k, len(s)) - 1], len(s)


def line(rows, pick):
    ans = [r for r in rows if pick(r)]
    wrong = sum(1 for r in ans if r['intent'] not in r['expected'])
    return f'{len(ans)}/{len(rows)} ({len(ans) / max(len(rows), 1):.0%}), wrong {wrong}'


def main():
    d = sys.argv[1]
    data = {}
    for name, role in SETS:
        p = os.path.join(d, f'recheck-{name}-per-question.csv')
        if os.path.exists(p): data[name] = load(p)
    if not any(data.values()):
        print('no per-question file with a router_scores column in ' + d); return
    cal = [r for n, role in SETS if role == 'calibration' for r in data.get(n, []) if 'none' not in r['expected']]
    print('# Conformal prediction sets for the router (English questions)\n')
    print(f'calibration: {len(cal)} English questions with a true intent\n')
    print('| rule | cut on the cosine | true intent in the set (calibration) | answers alone: calibration | development | test (hard3) |')
    print('|---|---|---|---|---|---|')
    groups = {role: [r for n, ro in SETS if ro == role for r in data.get(n, [])] for role in ('calibration', 'development', 'test')}
    print('| today (T/M/H) | 0.51 / 0.10 / 0.80 | – | ' + ' | '.join(line(groups[g], lambda r: r['confident']) for g in ('calibration', 'development', 'test')) + ' |')
    for alpha in (0.20, 0.10, 0.05):
        q, n = qhat(cal, alpha)
        cut = 1 - q
        sets = lambda r: [k for k, v in r['scores'].items() if v >= cut]
        covered = sum(1 for r in cal if any(e in sets(r) for e in r['expected']))
        single = lambda r: r['answerable'] and len(sets(r)) == 1
        print(f'| conformal, alpha = {alpha:.2f} | {cut:.3f} | {covered}/{n} ({covered / n:.0%}) | '
              + ' | '.join(line(groups[g], single) for g in ('calibration', 'development', 'test')) + ' |')
    print('\nSet sizes at alpha = 0.10 (calibration): ', end='')
    q, _ = qhat(cal, 0.10)
    sizes = {}
    for r in groups['calibration']:
        k = len([1 for v in r['scores'].values() if v >= 1 - q]); sizes[k] = sizes.get(k, 0) + 1
    print(', '.join(f'{k} intents: {v}' for k, v in sorted(sizes.items())))


if __name__ == '__main__':
    main()

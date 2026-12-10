#!/usr/bin/env python3
"""
Offline score of the DirectionScope reading (rules only, no model) per language, from
target/qa-calibration/direction-readings-parallel.tsv (DirectionScopeReplayTest#readings).
For the four family intents: direction / scope each right, wrong or silent (no reading: the router's or the
planner's choice stands). Paired: a zh/en pair (same item, same fill) counts toward McNemar's exact test.
Usage: python3 score_readings.py <readings.tsv>
"""
import csv, sys, collections
from math import comb

DIR = {'dependencies-of': 'DOWN', 'startup-needs': 'DOWN', 'dependents-of': 'UP', 'impact-of': 'UP'}
SCOPE = {'dependencies-of': 'ONE_HOP', 'dependents-of': 'ONE_HOP', 'startup-needs': 'TRANSITIVE', 'impact-of': 'TRANSITIVE'}


def note(n):
    return dict(kv.split('=', 1) for kv in n.split(';') if '=' in kv)


def mcnemar(b, c):  # exact two-sided
    n = b + c
    if n == 0: return 1.0
    k = min(b, c)
    return min(1.0, 2 * sum(comb(n, i) for i in range(k + 1)) / 2 ** n)


def grade(r, axis):
    exp = (DIR if axis == 'direction' else SCOPE)[r['expected']]
    got = r[axis]
    return 'silent' if got == 'UNKNOWN' else ('right' if got == exp else 'wrong')


def main(path):
    rows = list(csv.DictReader(open(path, encoding='utf-8'), delimiter='\t'))
    for r in rows: r.update(note(r['note']))
    fam = [r for r in rows if r['expected'] in DIR]
    print(f'# DirectionScope reading by language ({len(rows)} sentences, {len(fam)} expect one of the four)\n')
    print('| capability | lang | n | direction right / wrong / silent | scope right / wrong / silent | both axes right |')
    print('|---|---|---|---|---|---|')
    for cap in ['direction', 'scope', 'direction-scope', 'all']:
        for lang in ['zh', 'en']:
            sel = [r for r in fam if r['lang'] == lang and (cap == 'all' or r['cap'] == cap)]
            if not sel: continue
            d = collections.Counter(grade(r, 'direction') for r in sel)
            s = collections.Counter(grade(r, 'scope') for r in sel)
            both = sum(grade(r, 'direction') == 'right' and grade(r, 'scope') == 'right' for r in sel)
            print(f"| {cap} | {lang} | {len(sel)} | {d['right']} / {d['wrong']} / {d['silent']} | {s['right']} / {s['wrong']} / {s['silent']} | {both} |")
    # paired: the axis the capability tests (direction for direction, scope for scope, both for direction-scope)
    print('\n## Paired (same item, same services): the tested axis read right')
    print('| capability | pairs | both right | zh only | en only | neither | McNemar p |')
    print('|---|---|---|---|---|---|---|')
    by = collections.defaultdict(dict)
    for r in fam: by[(r['inst'], r['item'])][r['lang']] = r

    def ok(r):
        if r['cap'] == 'direction': return grade(r, 'direction') == 'right'
        if r['cap'] == 'scope': return grade(r, 'scope') == 'right'
        return grade(r, 'direction') == 'right' and grade(r, 'scope') == 'right'
    for cap in ['direction', 'scope', 'direction-scope', 'all']:
        c = collections.Counter()
        for (inst, item), p in by.items():
            if 'zh' not in p or 'en' not in p: continue
            if cap != 'all' and p['zh']['cap'] != cap: continue
            c[(ok(p['zh']), ok(p['en']))] += 1
        n = sum(c.values())
        if n: print(f"| {cap} | {n} | {c[(True, True)]} | {c[(True, False)]} | {c[(False, True)]} | {c[(False, False)]} | {mcnemar(c[(True, False)], c[(False, True)]):.3f} |")
    print('\n## Wrong readings (the reading contradicts the label)')
    for r in fam:
        if 'wrong' in (grade(r, 'direction'), grade(r, 'scope')):
            print(f"- [{r['lang']}] {r['item']} {r['expected']} | {r['question']} | {r['direction']}/{r['scope']} ({r['why']})")
    print('\n## Silent on the tested axis')
    for r in fam:
        ax = ['direction'] if r['cap'] == 'direction' else ['scope'] if r['cap'] == 'scope' else ['direction', 'scope']
        if any(grade(r, a) == 'silent' for a in ax):
            print(f"- [{r['lang']}] {r['item']} {r['expected']} | {r['question']} | {r['direction']}/{r['scope']} ({r['why']})")
    near = [r for r in rows if r['expected'] not in DIR]
    print(f"\n## near-miss: {sum(r['direction'] != 'UNKNOWN' or r['scope'] != 'UNKNOWN' for r in near)}/{len(near)} carry a reading "
          "(harmless unless the router or planner already picked one of the four)")


if __name__ == '__main__':
    main(sys.argv[1])

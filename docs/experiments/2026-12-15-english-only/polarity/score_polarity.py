#!/usr/bin/env python3
"""
Replays machine B's router decisions on the English questions with the observed / not-observed check read from the
dependency parse (ObservationPolarity) instead of the regular expression. Nothing is re-run: the router's intent
comes from the per-question files (already after the regular expression), the parse reading from
polarity-readings.tsv (ObservationPolarityReplayTest, -Dqa.polarity=true).

New rule: parse says UNOBSERVED and the router chose observed-edges -> uncovered; parse says OBSERVED (only the
declared ones are negated) and the router chose uncovered -> observed-edges; otherwise the router's choice stands.

Usage:  python3 score_polarity.py > polarity-replay.md
"""
import csv, os

HERE = os.path.dirname(os.path.abspath(__file__))
EXP = os.path.abspath(os.path.join(HERE, '..', '..'))
SETS = [('0914', '2026-12-15-english-only/results/recheck-0914-per-question.csv'),
        ('fresh', '2026-12-15-english-only/results/recheck-fresh-per-question.csv'),
        ('calib-en', '2026-12-15-english-only/results/recheck-calib-en-per-question.csv'),
        ('hard', '2026-12-15-english-only/results/recheck-hard-per-question.csv'),
        ('hard2', '2026-12-15-english-only/results/recheck-hard2-per-question.csv'),
        ('hard3', '2026-12-15-english-only/results/recheck-hard3-per-question.csv'),
        ('capability', '2026-12-08-direction-scope/results/recheck-capability-per-question.csv'),
        ('direction', '2026-12-08-direction-scope/results/direction-per-question.csv'),
        ('parallel', '2026-12-10-language/results/native-per-question.csv')]

parse = {}
for r in csv.DictReader(open(os.path.join(HERE, 'polarity-readings.tsv'), encoding='utf-8'), delimiter='\t'):
    parse[(r['set'], r['question'])] = r['parse']


def turned(intent, reading):
    if reading.startswith('UNOBSERVED') and intent == 'observed-edges': return 'uncovered'
    if reading.startswith('OBSERVED') and intent == 'uncovered': return 'observed-edges'
    return intent


print('# Observed / not observed read from the parse: replay on the English questions\n')
print('| set | English questions | router confident | wrong before | wrong after | changed |')
print('|---|---|---|---|---|---|')
changes, total = [], [0, 0, 0, 0]
for name, path in SETS:
    rows = [r for r in csv.DictReader(open(os.path.join(EXP, path), encoding='utf-8')) if r['lang'] == 'en']
    conf = [r for r in rows if r['router_confident'] == 'true']
    wb = wa = ch = 0
    for r in conf:
        exp = r['expected'].split('|')
        new = turned(r['router_intent'], parse.get((name, r['question']), 'UNKNOWN'))
        wb += r['router_intent'] not in exp
        wa += new not in exp
        if new != r['router_intent']:
            ch += 1
            changes.append(f"- {name}: {r['router_intent']} -> {new} ({'right' if new in exp else 'WRONG'}, expected {r['expected']}) | {r['question']} | {parse.get((name, r['question']))}")
    for i, v in enumerate((len(rows), len(conf), wb, wa)): total[i] += v
    print(f'| {name} | {len(rows)} | {len(conf)} | {wb} | {wa} | {ch} |')
print(f'| all | {total[0]} | {total[1]} | {total[2]} | {total[3]} | {len(changes)} |')
print('\n## Changed routes\n')
print('\n'.join(changes) or '(none)')

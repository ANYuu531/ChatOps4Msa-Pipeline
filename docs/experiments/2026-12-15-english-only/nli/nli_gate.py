#!/usr/bin/env python3
"""
Would a cross-encoder (NLI) check on the router's confident routes catch the wrong ones?

Bi-encoder embeddings do not read negation or word order; cross-encoders read both sentences together and do much
better on exactly those cases (NevIR, EACL 2024). Here an off-the-shelf NLI model, used zero-shot (Yin et al., EMNLP
2019: premise = the question, hypothesis = "This question asks <what the intent means>"), is asked which intent a
confidently routed English question means. Gate: the router keeps its answer only when the NLI model agrees;
otherwise the question goes to the rewriter and planner as if the router had not been confident.

Offline on machine B's per-question files (router decision after the parse-based negation check of
../polarity). Nothing is sent anywhere: the model is downloaded once and runs locally.

Usage:  python3 nli_gate.py <model> [all|siblings] > nli-<name>.md
"""
import csv, os, sys, time
from transformers import pipeline

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '..', 'polarity'))
EXP = os.path.abspath(os.path.join(HERE, '..', '..'))

MEANS = {
    'dependencies-of': 'which services the named service itself calls or depends on directly',
    'dependents-of': 'which other services call or depend on the named service',
    'impact-of': 'everything that would be affected, directly or indirectly, if the named service failed or changed',
    'startup-needs': 'everything the named service needs, directly or indirectly, before it can start',
    'path': 'the chain of calls between two named services',
    'deploy-order': 'the order in which to deploy or start the whole system',
    'db-users': 'which services use a database',
    'externals': 'which hosts outside the cluster the system talks to',
    'async': 'which services communicate through queues, brokers or events',
    'observed-edges': 'which dependencies were actually seen in runtime traffic',
    'uncovered': 'which declared dependencies got no runtime traffic',
    'mentioned-only': 'which dependencies appear only in the documentation and not in the code',
    'undeployed': 'which components are not deployed or not running',
}
SIBLINGS = {  # the intents an intent is confused with: opposite direction, wider scope, opposite polarity
    'dependencies-of': ['dependents-of', 'startup-needs'], 'dependents-of': ['dependencies-of', 'impact-of'],
    'impact-of': ['dependents-of', 'startup-needs'], 'startup-needs': ['dependencies-of', 'impact-of'],
    'observed-edges': ['uncovered'], 'uncovered': ['observed-edges', 'mentioned-only'],
    'mentioned-only': ['uncovered'],
}
SETS = [('0914', '2026-12-15-english-only/results/recheck-0914-per-question.csv', 'calibration'),
        ('fresh', '2026-12-15-english-only/results/recheck-fresh-per-question.csv', 'calibration'),
        ('calib-en', '2026-12-15-english-only/results/recheck-calib-en-per-question.csv', 'calibration'),
        ('hard', '2026-12-15-english-only/results/recheck-hard-per-question.csv', 'development'),
        ('hard2', '2026-12-15-english-only/results/recheck-hard2-per-question.csv', 'development'),
        ('hard3', '2026-12-15-english-only/results/recheck-hard3-per-question.csv', 'development'),
        ('capability', '2026-12-08-direction-scope/results/recheck-capability-per-question.csv', 'development'),
        ('direction', '2026-12-08-direction-scope/results/direction-per-question.csv', 'development'),
        ('parallel', '2026-12-10-language/results/native-per-question.csv', 'development')]


def main():
    model = sys.argv[1]
    mode = sys.argv[2] if len(sys.argv) > 2 else 'siblings'
    parse = {}
    for r in csv.DictReader(open(os.path.join(HERE, '..', 'polarity', 'polarity-readings.tsv'), encoding='utf-8'), delimiter='\t'):
        parse[(r['set'], r['question'])] = r['parse']
    nli = pipeline('zero-shot-classification', model=model, device=-1)
    print(f'# NLI gate on the router\'s confident English routes\n\nmodel `{model}`, candidates: {mode}\n')
    print('| set | confident | wrong | gate keeps | wrong kept | right sent on | wrong caught |')
    print('|---|---|---|---|---|---|---|')
    tot = [0] * 6
    lines, t0, n = [], time.time(), 0
    for name, path, role in SETS:
        rows = [r for r in csv.DictReader(open(os.path.join(EXP, path), encoding='utf-8')) if r['lang'] == 'en' and r['router_confident'] == 'true']
        c = [0] * 6
        for r in rows:
            intent = r['router_intent']
            reading = parse.get((name, r['question']), 'UNKNOWN')
            if reading.startswith('UNOBSERVED') and intent == 'observed-edges': intent = 'uncovered'
            if reading.startswith('OBSERVED') and intent == 'uncovered': intent = 'observed-edges'
            right = intent in r['expected'].split('|')
            cands = list(MEANS) if mode == 'all' else [intent] + SIBLINGS.get(intent, [])
            if intent not in MEANS or len(cands) == 1:
                keep, top = True, intent
            else:
                out = nli(r['question'], [MEANS[k] for k in cands], hypothesis_template='This question asks {}.', multi_label=False)
                n += 1
                top = cands[[MEANS[k] for k in cands].index(out['labels'][0])]
                keep = top == intent
            c[0] += 1; c[1] += not right; c[2] += keep; c[3] += keep and not right; c[4] += (not keep) and right; c[5] += (not keep) and not right
            if not keep or not right:
                lines.append(f"- {name}: router {intent} ({'right' if right else 'WRONG'}, expected {r['expected']}), NLI {top} -> {'kept' if keep else 'sent on'} | {r['question']}")
        for i in range(6): tot[i] += c[i]
        print(f'| {name} ({role}) | ' + ' | '.join(map(str, c)) + ' |')
    print('| all | ' + ' | '.join(map(str, tot)) + ' |')
    print(f'\n{n} NLI calls, {(time.time() - t0) / max(n, 1) * 1000:.0f} ms each on CPU.\n\n## Wrong routes and routes the gate sent on\n')
    print('\n'.join(lines))


if __name__ == '__main__':
    main()

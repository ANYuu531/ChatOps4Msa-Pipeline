#!/usr/bin/env python3
"""
The sealed English test set under each chat model, side by side.

Usage:  python3 compare_models.py <results dir with one folder per model> > qa-models.md
Each folder holds en-test-per-question.csv and en-test-summary.md as machine B wrote them.
"""
import csv, math, os, re, sys


def cp_upper(k, n, delta=0.05):
    if n == 0 or k >= n: return 1.0
    lo, hi = k / n, 1.0
    for _ in range(80):
        mid = (lo + hi) / 2
        tail = sum(math.comb(n, j) * mid ** j * (1 - mid) ** (n - j) for j in range(k + 1))
        lo, hi = (mid, hi) if tail >= delta else (lo, mid)
    return lo


def right(r):
    if r['router_confident'] == 'true': return r['router_intent'] in r['expected'].split('|')
    return r['pipeline_outcome'] == 'correct'


root = sys.argv[1]
print('# Chat model comparison: sealed English test set\n')
print('Same questions, same embeddings, same thresholds, same build; only the chat model differs. '
      'The router column does not use the chat model, so it is the same in every row.\n')
print('| model | n | router alone (wrong) | rewrite accepted (wrong) | planner wrong, of those it answered | '
      'pipeline wrong | upper bound | new calls | prompt tokens | of them cached | completion tokens | of them reasoning | s per call |')
print('|---|---|---|---|---|---|---|---|---|---|---|---|---|')
wrong_by_model = {}
for model in sorted(os.listdir(root)):
    path = os.path.join(root, model, 'en-test-per-question.csv')
    if not os.path.isfile(path): continue
    rows = list(csv.DictReader(open(path, encoding='utf-8')))
    conf = [r for r in rows if r['router_confident'] == 'true']
    cw = sum(1 for r in conf if not right(r))
    acc = [r for r in rows if r['rewrite_outcome'].startswith('accepted')]
    aw = sum(1 for r in acc if r['rewrite_outcome'] != 'accepted-correct')
    planned = [r for r in rows if r['router_confident'] != 'true' and r['planner_outcome']]
    pw = sum(1 for r in planned if r['planner_outcome'] == 'wrong')
    fw = [r for r in rows if not right(r)]
    wrong_by_model[model] = {r['question'] for r in fw}
    usage = ('?', '?', '?')
    extra = ('?', '?', '?')
    summary = os.path.join(root, model, 'en-test-summary.md')
    if os.path.isfile(summary):
        m = re.search(r'(\d+) new calls, (\d+) prompt tokens, (\d+) completion tokens', open(summary, encoding='utf-8').read())
        if m: usage = m.groups()
        text = open(summary, encoding='utf-8').read()
        m = re.search(r'\((\d+) of the prompt tokens cached, (\d+) of the completion tokens reasoning\), (\d+) ms in calls', text)
        if m and int(usage[0]): extra = (m.group(1), m.group(2), f'{int(m.group(3)) / 1000 / int(usage[0]):.1f}')
    print(f'| {model} | {len(rows)} | {len(conf)} ({cw}) | {len(acc)} ({aw}) | {pw}/{len(planned)} | '
          f'{len(fw)} | {cp_upper(len(fw), len(rows)):.1%} | {usage[0]} | {usage[1]} | {extra[0]} | {usage[2]} | {extra[1]} | {extra[2]} |')

models = list(wrong_by_model)
if len(models) > 1:
    print('\n## Questions the pipeline got wrong, by model\n')
    every = sorted(set().union(*wrong_by_model.values()))
    print('| question | ' + ' | '.join(models) + ' |')
    print('|---|' + '---|' * len(models))
    for q in every:
        print(f'| {q} | ' + ' | '.join('wrong' if q in wrong_by_model[m] else '' for m in models) + ' |')

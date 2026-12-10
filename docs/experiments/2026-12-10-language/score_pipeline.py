#!/usr/bin/env python3
"""
Score the parallel set per language and per arm, from QuestionRefinerHoldoutTest's per-question CSVs (machine B).
Arms: native (zh as written, en as written), to-en (zh translated to English by the model, en kept),
to-fr (both translated to French). Final answer as in ../2026-12-08-capability-tests/score.py: the router's intent
when confident, else the pipeline's outcome. Paired comparisons use McNemar's exact test on the same item and fill.
With two or more arms: consistency of the answer across versions, and what it would do as a gate on the router.
Usage: python3 score_pipeline.py native=results/native-per-question.csv [to-en=...] [to-fr=...]
"""
import csv, sys, collections
from math import comb

FAMILY = {'dependencies-of', 'dependents-of', 'startup-needs', 'impact-of'}


def fields(n):
    return dict(kv.split('=', 1) for kv in n.split(';') if '=' in kv)


def mcnemar(b, c):
    n = b + c
    return 1.0 if n == 0 else min(1.0, 2 * sum(comb(n, i) for i in range(min(b, c) + 1)) / 2 ** n)


def answer(r, conf):
    """The intent(s) the system answers with: the router's when confident, else an accepted rewording's route, else the planner's."""
    if conf: return r['router_intent']
    if r['rewrite_outcome'].startswith('accepted') and r['rewrite_route']: return r['rewrite_route'].split()[0]
    return '|'.join(sorted(i for i in r['planner_intents'].split('|') if i)) or '(none)'


def consistency(data):
    """
    Do the versions of one question (as written, translated to English, translated to French) get the same answer, and
    is a question whose versions disagree more often wrong? If so, disagreement can be a gate: the router answers
    alone only when the versions agree (Amplayo et al. 2018 translations as context; Qin et al. 2023 voting across
    languages; the EU courts compare language versions). Scored on the answer of the question as written.
    """
    n = data['native']
    for lang in ('zh', 'en'):
        arms = ['native'] + [a for a in ('to-en', 'to-fr') if a in data and not (a == 'to-en' and lang == 'en')]
        if len(arms) < 2: continue
        print(f'## Consistency across versions — {lang} questions ({" / ".join(arms)})\n')
        print('| versions | rows | wrong (as written) | wrong rate |')
        print('|---|---|---|---|')
        groups = collections.defaultdict(list)
        gate = collections.Counter()
        for k, r in n.items():
            if k[2] != lang: continue
            vs = [data[a].get(k) for a in arms]
            if any(v is None for v in vs): continue
            agree = len({v['answer'] for v in vs}) == 1
            groups['agree' if agree else 'disagree'].append(r)
            if r['conf']:
                gate[('kept' if agree else 'deferred', 'right' if not r['rwrong'] else 'wrong')] += 1
        for g in ('agree', 'disagree'):
            rows = groups[g]
            w = sum(not r['ok'] for r in rows)
            print(f"| {g} | {len(rows)} | {w} | {w / len(rows):.1%} |" if rows else f"| {g} | 0 | – | – |")
        print()
        print('As a gate on the router (confident rows only): versions disagree → not answered alone, the planner decides.\n')
        print('| | router right | router wrong |')
        print('|---|---|---|')
        print(f"| kept (versions agree) | {gate[('kept', 'right')]} | {gate[('kept', 'wrong')]} |")
        print(f"| deferred (versions disagree) | {gate[('deferred', 'right')]} | {gate[('deferred', 'wrong')]} |")
        print()
        print('Disagreeing rows (answer per version):\n')
        for r in groups['disagree']:
            k = next(k for k, v in n.items() if v is r)
            print(f"- [{r['cap']}] {r['expected']} {'✓' if r['ok'] else '✗'} | {r['q']} | " +
                  ' / '.join(f"{a}: {data[a][k]['answer']}" for a in arms))
        print()


def load(path):
    out = {}
    for r in csv.DictReader(open(path, encoding='utf-8')):
        f = fields(r['note'])
        exp = r['expected'].split('|')
        conf = r['router_confident'] == 'true'
        out[(f['inst'], f['item'], f['lang'])] = dict(
            cap=f['cap'], lang=f['lang'], q=r['question'], orig=f.get('orig', r['question']), conf=conf,
            rwrong=conf and r['router_intent'] not in exp,
            pwrong=(not conf) and r['planner_outcome'] != 'correct',
            ok=(r['router_intent'] in exp) if conf else r['pipeline_outcome'] == 'correct',
            answer=answer(r, conf),
            how=(f"router {r['router_intent']}" if conf else f"pipeline {r['pipeline_outcome']} planner {r['planner_intents'] or '[]'}"),
            expected=r['expected'])
    return out


def table(name, rows):
    print(f'## {name}\n')
    print('| capability | lang | n | router confident | of which wrong | planner wrong | final wrong |')
    print('|---|---|---|---|---|---|---|')
    for cap in ['direction', 'scope', 'direction-scope', 'near-miss', 'ALL', 'ALL but near-miss']:
        for lang in ['zh', 'en']:
            sel = [r for r in rows.values() if r['lang'] == lang and (cap == r['cap'] or cap == 'ALL' or (cap == 'ALL but near-miss' and r['cap'] != 'near-miss'))]
            if not sel: continue
            print(f"| {cap} | {lang} | {len(sel)} | {sum(r['conf'] for r in sel)} | {sum(r['rwrong'] for r in sel)} | "
                  f"{sum(r['pwrong'] for r in sel)} | {sum(not r['ok'] for r in sel)} |")
    print()


def paired(title, a, b, la, lb, label_a, label_b):
    print(f'### {title}\n')
    print(f'| capability | pairs | both right | only {label_a} | only {label_b} | both wrong | McNemar p |')
    print('|---|---|---|---|---|---|---|')
    for cap in ['direction', 'scope', 'direction-scope', 'near-miss', 'ALL']:
        c = collections.Counter()
        for (inst, item, lang), ra in a.items():
            if lang != la: continue
            rb = b.get((inst, item, lb))
            if rb is None or (cap != 'ALL' and ra['cap'] != cap): continue
            c[(ra['ok'], rb['ok'])] += 1
        n = sum(c.values())
        if n: print(f"| {cap} | {n} | {c[(True, True)]} | {c[(True, False)]} | {c[(False, True)]} | {c[(False, False)]} | {mcnemar(c[(True, False)], c[(False, True)]):.3f} |")
    print()


def main(args):
    arms = dict(a.split('=', 1) for a in args)
    data = {k: load(v) for k, v in arms.items()}
    for k, rows in data.items(): table(k, rows)
    n = data.get('native')
    if n:
        paired('native: zh vs en (same item, same services)', n, n, 'zh', 'en', 'zh', 'en')
    if n and 'to-en' in data:
        paired('zh question: as written vs translated to English first', n, data['to-en'], 'zh', 'zh', 'as written', 'translated')
        paired('translated to English vs written in English', data['to-en'], n, 'zh', 'en', 'translated', 'native en')
        flips = [(n[k], data['to-en'][k]) for k in n if k[2] == 'zh' and k in data['to-en'] and n[k]['ok'] != data['to-en'][k]['ok']]
        print('### rows that change when the zh question is translated first\n')
        for a, b in flips:
            print(f"- {'fixed' if b['ok'] else 'broken'} [{a['expected']}] {a['q']} → {b['q']} | {a['how']} → {b['how']}")
        print()
    if n and 'to-fr' in data:
        paired('zh question: as written vs translated to French first', n, data['to-fr'], 'zh', 'zh', 'as written', 'French')
        paired('en question: as written vs translated to French first', n, data['to-fr'], 'en', 'en', 'as written', 'French')
    if n and len(data) > 1:
        consistency(data)
    for k, rows in data.items():
        bad = [r for r in rows.values() if not r['ok']]
        print(f'### {k}: {len(bad)} wrong\n')
        for r in sorted(bad, key=lambda r: (r['cap'], r['lang'])):
            print(f"- [{r['cap']} {r['lang']}] {r['expected']} ← {r['how']} | {r['q']}")
        print()


if __name__ == '__main__':
    main(sys.argv[1:])

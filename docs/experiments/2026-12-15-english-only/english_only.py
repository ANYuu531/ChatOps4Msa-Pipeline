#!/usr/bin/env python3
"""
Every question-answering number of COMPSAC section IV-D (RQ2), recomputed on the English questions only.

Nothing is re-run: each number is read from the per-question files machine B already wrote. For each claim the
script prints the paper's number computed over all questions (so it can be checked against the paper) and the
same number over the English questions. A question is English when the result file says lang=en, or, for files
without that column, when it has no Han character. Mixed questions (Chinese with English terms) count as Chinese.

Usage:  python3 english_only.py > english-only.md
"""
import csv, math, os, re, sys

HERE = os.path.dirname(os.path.abspath(__file__))
EXP = os.path.abspath(os.path.join(HERE, '..'))
HAN = re.compile(r'[一-鿿]')


def rows(path):
    return list(csv.DictReader(open(os.path.join(EXP, path), encoding='utf-8')))


def english(r):
    if r.get('lang'): return r['lang'] == 'en'
    return not HAN.search(r['question'])


def both(rs):
    return [('all', rs), ('en', [r for r in rs if english(r)])]


def cp_upper(k, n, delta=0.05):
    if n == 0 or k >= n: return 1.0
    lo, hi = k / n, 1.0
    for _ in range(80):
        mid = (lo + hi) / 2
        tail = sum(math.comb(n, j) * mid ** j * (1 - mid) ** (n - j) for j in range(k + 1))
        lo, hi = (mid, hi) if tail >= delta else (lo, mid)
    return lo


def ok(intent, expected):
    return intent in expected.split('|')


def pipeline_row(rs):
    """router confident / wrong; deferred: planner right / wrong / empty, rewrite accepted / accepted-wrong, pipeline right."""
    conf = [r for r in rs if r['router_confident'] == 'true']
    cw = sum(1 for r in conf if not ok(r['router_intent'], r['expected']))
    un = [r for r in rs if r['router_confident'] != 'true']
    c = lambda col, v: sum(1 for r in un if r[col] == v)
    acc = sum(1 for r in un if r['rewrite_outcome'].startswith('accepted'))
    return (f"{len(rs)} | {len(conf)} | {cw} | {cp_upper(cw, len(conf)):.1%} | {len(un)} | {c('planner_outcome', 'correct')}／{c('planner_outcome', 'wrong')}／{c('planner_outcome', 'none')}"
            f" | {acc}／{c('rewrite_outcome', 'accepted-wrong')} | {c('pipeline_outcome', 'correct')}")


HEAD = '| set | lang | n | router confident | confident wrong | 95% bound | deferred | planner right／wrong／empty | rewrite accepted／wrong | pipeline right |\n|---|---|---|---|---|---|---|---|---|---|'


def section(title):
    print(f'\n## {title}\n')


def rounds():
    section('1. Rewriting, five designs on the 102 hold-out questions (2026-11-19)')
    print('Round four (judge, first prompt) was overwritten by round five; the other four are on disk.\n')
    print(HEAD)
    for name, f in [('round 1: nearest 3 intents', '2026-11-12-question-refiner/refine-per-question-k3-nearest.csv'),
                    ('round 2: nearest 5 intents', '2026-11-12-question-refiner/refine-per-question-k5-nearest.csv'),
                    ('round 3: all intents + language guard', '2026-11-12-question-refiner/refine-per-question-k5-all.csv'),
                    ('round 5: judge "can B\'s answer answer A" (final)', '2026-11-12-question-refiner/refine-per-question-k5-all-judge.csv')]:
        for lang, rs in both(rows(f)):
            print(f'| {name} | {lang} | {pipeline_row(rs)} |')


def answers():
    section('2. Answers before and after rewriting (round five, 2026-11-30)')
    print('Only the questions the refiner touched. plan = the plan lands in the expected intent; F1 over the questions with a gold answer.\n')
    print('| set | lang | touched | plan right before → now | plan wrong before → now | scored | F1 before → now | F1 lower |')
    print('|---|---|---|---|---|---|---|---|')
    for name, f in [('68 (2026-09-14, two archives)', '2026-11-19-refiner-regression/round-five/refiner-answers-holdout.csv'),
                    ('60 (2026-11-29)', '2026-11-19-refiner-regression/round-five/refiner-answers-fresh.csv')]:
        for lang, rs in both(rows(f)):
            pb = sum(1 for r in rs if r['plan_before'] == 'correct'); pn = sum(1 for r in rs if r['plan_now'] == 'correct')
            wb = sum(1 for r in rs if r['plan_before'] == 'wrong'); wn = sum(1 for r in rs if r['plan_now'] == 'wrong')
            sc = [r for r in rs if r['f1_before'] and r['f1_now']]
            fb = sum(float(r['f1_before']) for r in sc) / max(1, len(sc)); fn = sum(float(r['f1_now']) for r in sc) / max(1, len(sc))
            low = sum(1 for r in sc if float(r['f1_now']) < float(r['f1_before']) - 1e-9)
            print(f'| {name} | {lang} | {len(rs)} | {pb} → {pn} | {wb} → {wn} | {len(sc)} | {fb:.3f} → {fn:.3f} | {low} |')


def hard():
    section('3. Three batches of hard questions (each as first run, router as of that day)')
    print(HEAD)
    for name, f in [('hard 1 (2026-12-07)', '2026-12-07-hard-holdout/results/refine-per-question.csv'),
                    ('hard 2 (2026-12-08)', '2026-12-08-router-fix/results/refine-per-question.csv'),
                    ('hard 3 (2026-12-08, test)', '2026-12-08-hard-holdout-3/results/refine-per-question.csv')]:
        for lang, rs in both(rows(f)):
            print(f'| {name} | {lang} | {pipeline_row(rs)} |')


def calibration():
    section('4. Router error bound (current router, 2026-12-08 second fix)')
    print('Calibration = 2026-09-14 + 2026-11-29; test = hard 3. Run `../2026-12-08-selective-risk/selective_risk.py --lang en` for the threshold search.\n')
    print(HEAD)
    cal = {'all': [], 'en': []}
    for name, f in [('2026-09-14 (calibration)', '2026-12-08-router-fix/results/recheck2-0914-per-question.csv'),
                    ('2026-11-29 (calibration)', '2026-12-08-router-fix/results/recheck2-fresh-per-question.csv'),
                    ('hard 3 (test)', '2026-12-08-hard-holdout-3/results/refine-per-question.csv')]:
        for lang, rs in both(rows(f)):
            print(f'| {name} | {lang} | {pipeline_row(rs)} |')
            if 'calibration' in name: cal[lang] += rs
    for lang in ('all', 'en'):
        print(f'| calibration pooled | {lang} | {pipeline_row(cal[lang])} |')


def capability():
    section('5. Capability tests (CheckList, 474 sentences, 2026-12-08)')
    f = rows('2026-12-08-capability-tests/results/refine-per-question.csv')
    g = rows('2026-12-08-direction-scope/results/recheck-capability-per-question.csv')
    print(HEAD)
    for lang, rs in both(f):
        print(f'| frozen router, before direction rules | {lang} | {pipeline_row(rs)} |')
    for lang, rs in both(g):
        print(f'| after direction rules (development) | {lang} | {pipeline_row(rs)} |')
    print()
    for lang, rs in both(f):
        conf = [r for r in rs if r['router_confident'] == 'true']
        tpl = lambda r: re.search(r'tpl=(\w+)', r['note']).group(1)
        cap = lambda r: re.search(r'cap=([\w-]+)', r['note']).group(1)
        bad = {tpl(r) for r in conf if not ok(r['router_intent'], r['expected'])}
        print(f'- {lang}: router-confident wrong come from {len(bad)} templates')
        groups = {'robust (language, goal first, typo)': ('language', 'goal-first', 'typo'),
                  'opposite meaning (direction, exclusion, negation, one hop, chain)': ('direction', 'exclusion', 'negation-observed', 'transitivity')}
        for gname, caps in groups.items():
            ts = {tpl(r) for r in conf if cap(r) in caps}
            tb = {tpl(r) for r in conf if cap(r) in caps and not ok(r['router_intent'], r['expected'])}
            print(f'  - {gname}: confident templates {len(ts)}, with an error {len(tb)}')
        un = [r for r in rs if r['router_confident'] != 'true']
        acc = [r for r in un if r['rewrite_outcome'].startswith('accepted')]
        broke = sum(1 for r in acc if r['rewrite_outcome'] == 'accepted-wrong' and r['planner_outcome'] == 'correct')
        saved = sum(1 for r in acc if r['rewrite_outcome'] == 'accepted-correct' and r['planner_outcome'] != 'correct')
        print(f'  - rewrite accepted {len(acc)}, wrong {sum(1 for r in acc if r["rewrite_outcome"] == "accepted-wrong")}; turned a right planner answer wrong {broke}; saved a wrong planner answer {saved}')
        final = lambda rr: sum(1 for r in rr if (r['router_confident'] == 'true' and not ok(r['router_intent'], r['expected']))
                               or (r['router_confident'] != 'true' and r['pipeline_outcome'] != 'correct'))
        gl = [r for r in g if english(r)] if lang == 'en' else g
        print(f'  - final wrong: frozen {final(rs)} → after direction rules {final(gl)}')


def direction():
    section('6. Direction and scope test set (116 blind templates, frozen rules 00ecc97, machine B 2026-12-09)')
    rs, seen = [], set()
    for r in rows('2026-12-08-direction-scope/results/direction-per-question.csv'):
        key = (r['project'], r['question'])
        if key in seen: continue
        seen.add(key); rs.append(r)
    cap = lambda r: re.search(r'cap=([\w-]+)', r['note']).group(1)
    tpl = lambda r: re.search(r'tpl=(\w+)', r['note']).group(1)
    final_ok = lambda r: ok(r['router_intent'], r['expected']) if r['router_confident'] == 'true' else r['pipeline_outcome'] == 'correct'
    print('| lang | n (after dropping repeats) | router confident | wrong | 95% bound | three classes: final wrong / n | judgment turned a right planner answer wrong | requests: wrong / n |')
    print('|---|---|---|---|---|---|---|---|')
    for lang, rr in both(rs):
        conf = [r for r in rr if r['router_confident'] == 'true']
        cw = [r for r in conf if not ok(r['router_intent'], r['expected'])]
        three = [r for r in rr if cap(r) in ('direction', 'scope', 'direction-scope')]
        fw = sum(1 for r in three if not final_ok(r))
        flipped = 0
        for r in rr:
            if r['router_confident'] == 'true' or r['rewrite_outcome'].startswith('accepted'): continue
            raw = [i for i in r['planner_raw_intents'].split('|') if i]
            now = [i for i in r['planner_intents'].split('|') if i]
            if raw and now and raw != now and any(ok(i, r['expected']) for i in raw) and r['planner_outcome'] != 'correct': flipped += 1
        nm = [r for r in rr if cap(r) == 'near-miss']
        print(f'| {lang} | {len(rr)} | {len(conf)} | {len(cw)} ({len({tpl(r) for r in cw})} templates) | {cp_upper(len(cw), len(conf)):.1%} | {fw} / {len(three)} | {flipped} | {sum(1 for r in nm if not final_ok(r))} / {len(nm)} |')


def strict():
    section('7. Strict JSON schema planner (round six, 2026-12-01), questions the refiner touched')
    print('The 52 questions the router answered alone have no per-question strict column (summary only), so only the touched questions split by language.\n')
    print('| lang | touched | strict plan right | current plan right |')
    print('|---|---|---|---|')
    rs = rows('2026-11-19-refiner-regression/round-six/refiner-answers-holdout.csv') + rows('2026-11-19-refiner-regression/round-six/refiner-answers-fresh.csv')
    for lang, rr in both(rs):
        print(f"| {lang} | {len(rr)} | {sum(1 for r in rr if r['plan_strict'] == 'correct')} | {sum(1 for r in rr if r['plan_now'] == 'correct')} |")


def judge():
    section('8. The "can B answer A" judge against a person (2026-12-01)')
    lines = [l for l in open(os.path.join(EXP, '2026-11-12-question-refiner/judge-audit.tsv'), encoding='utf-8') if not l.startswith('#') and l.strip()]
    rs = list(csv.DictReader(lines, delimiter='\t'))
    print('| lang | judged | agrees with the person |')
    print('|---|---|---|')
    for lang, rr in both(rs):
        agree = lambda r: (r['judge'] == 'same') == (r['human'] == 'same')   # the judge says same / drifts, the person same / different
        print(f"| {lang} | {len(rr)} | {sum(1 for r in rr if agree(r))} |")


def channel():
    section('9. Planner output channel: prompt JSON vs tool calling (Table VIII)')
    print('right = exact / correct / intent; wrong = an operator of another intent; empty plans are neither.\n')
    print('| set | lang | n | prompt right／wrong | tools right／wrong | same plan |')
    print('|---|---|---|---|---|---|')
    def every(path, sets):
        out, on = [], False
        for line in open(os.path.join(EXP, path), encoding='utf-8'):
            if line.startswith('## '): on = line.startswith('## Every question'); continue
            c = [x.strip() for x in line.strip().strip('|').split('|')]
            if on and len(c) >= 7 and c[0] in sets:
                out.append({'set': c[0], 'question': c[1], 'prompt': c[3], 'tools': c[4], 'pv': c[5], 'tv': c[6]})
        return out
    groups = [('labelled 20', every('2026-12-05-planner-tools/planner-modes-r3.md', {'labelled'})),
              ('hold-out 2026-09-14', every('2026-12-05-planner-tools/planner-modes-r3.md', {'holdout-0914'})),
              ('hold-out 2026-11-29', every('2026-12-05-planner-tools/planner-modes-r3.md', {'holdout-fresh'})),
              ('hard, three batches', every('2026-12-07-hard-holdout/results/planner-modes.md', {'holdout-hard'})
               + every('2026-12-08-router-fix/results/planner-modes.md', {'holdout-hard2'})
               + every('2026-12-08-hard-holdout-3/results/planner-modes.md', {'holdout-hard3'}))]
    total = {'all': [], 'en': []}
    right = lambda v: v in ('exact', 'correct', 'intent')
    for name, rs in groups:
        for lang, rr in both(rs):
            total[lang] += rr
            print(f"| {name} | {lang} | {len(rr)} | {sum(right(r['pv']) for r in rr)}／{sum(r['pv'] == 'wrong' for r in rr)} | "
                  f"{sum(right(r['tv']) for r in rr)}／{sum(r['tv'] == 'wrong' for r in rr)} | {sum(r['prompt'] == r['tools'] for r in rr)} |")
    for lang in ('all', 'en'):
        rr = total[lang]
        print(f"| total | {lang} | {len(rr)} | {sum(right(r['pv']) for r in rr)}／{sum(r['pv'] == 'wrong' for r in rr)} | "
              f"{sum(right(r['tv']) for r in rr)}／{sum(r['tv'] == 'wrong' for r in rr)} | {sum(r['prompt'] == r['tools'] for r in rr)} |")


if __name__ == '__main__':
    print('# COMPSAC IV-D on English questions only\n')
    print('Generated by `english_only.py` from the machine B result files; nothing re-run. Each row gives all questions (to check against the paper) and the English ones.')
    for f in (rounds, answers, hard, calibration, capability, direction, strict, judge, channel):
        f()

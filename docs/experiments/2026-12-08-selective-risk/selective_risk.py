#!/usr/bin/env python3
"""
Selective-classification view of the semantic router (Geifman & El-Yaniv, NeurIPS 2017).

The router answers alone when it is confident and defers to the planner otherwise: a classifier with a
reject option. Instead of chasing zero confident-wrong routes sentence by sentence, this script
  1. replays the router's decision under a one-parameter family of confidence thresholds,
  2. draws the risk-coverage curve on each hold-out batch, and
  3. runs a guaranteed-risk threshold selection (the bound of Geifman & El-Yaniv, over a fixed grid with Bonferroni) on a calibration set to pick the
     threshold whose selective risk is at most r* with probability at least 1 - delta, then checks it on
     a test batch nobody looked at while designing the router.

Confidence function. The router is confident when  s1 >= H  or  (s1 >= T and s1 - s2 >= M)  (s1, s2: best and
runner-up intent scores; T/M/H = 0.51/0.10/0.80). Its signed slack
        kappa = max(s1 - H, min(s1 - T, (s1 - s2) - M))
is >= 0 exactly when the router is confident today; accepting  kappa >= theta  moves all three cut-offs by theta.
Rows the router never answers (edit-like / off-topic veto, a needed node not named) get kappa = -inf.

Input: the per-question CSVs written by QuestionRefinerHoldoutTest under the current router (2026-12-08,
after both fixes). Usage:  python3 selective_risk.py [--rstar 0.05] [--delta 0.05]
"""
import argparse, csv, math, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
T, M, H = 0.51, 0.10, 0.80
BATCHES = [  # name, csv, role
    ('2026-09-14 (102)', 'docs/experiments/2026-12-08-router-fix/results/recheck2-0914-per-question.csv', 'calibration'),
    ('2026-11-29 (60)', 'docs/experiments/2026-12-08-router-fix/results/recheck2-fresh-per-question.csv', 'calibration'),
    ('2026-12-07 hard (90)', 'docs/experiments/2026-12-08-router-fix/results/recheck2-hard-per-question.csv', 'calibration'),
    ('2026-12-08 hard2 (90)', 'docs/experiments/2026-12-08-router-fix/results/recheck2-hard2-per-question.csv', 'calibration'),
    ('2026-12-08 hard3 (90)', 'docs/experiments/2026-12-08-hard-holdout-3/results/refine-per-question.csv', 'test'),
]


def runner_score(text):
    try:
        return float(text.strip().split()[-1])
    except (ValueError, IndexError):
        return 0.0


LANG = None  # --lang en|zh: keep only that language's questions (the CSV's lang column; mixed questions are zh)


def load(path):
    out = []
    for r in csv.DictReader(open(os.path.join(ROOT, path), encoding='utf-8')):
        if LANG and r.get('lang') != LANG: continue
        s1 = float(r['router_score'] or 0)
        s2 = runner_score(r['router_runner_up'] or '')
        confident = r['router_confident'] == 'true'
        forced = (not confident) and r['refinable'] == 'false'
        kappa = -math.inf if forced else max(s1 - H, min(s1 - T, (s1 - s2) - M))
        # the CSV rounds scores to 3 places; keep today's decision exact at theta = 0
        if confident and kappa < 0: kappa = 0.0
        if not confident and kappa >= 0 and not forced: kappa = -1e-9
        ok = r['router_intent'] in r['expected'].split('|')
        out.append((kappa, ok, r['question']))
    return out


def cp_upper(k, n, delta):
    """One-sided Clopper-Pearson upper bound B*(k/n, delta, n): the largest b with P(Binom(n,b) <= k) >= delta."""
    if n == 0: return 1.0
    if k >= n: return 1.0
    lo, hi = k / n, 1.0
    for _ in range(80):
        mid = (lo + hi) / 2
        tail = sum(math.comb(n, j) * mid ** j * (1 - mid) ** (n - j) for j in range(k + 1))
        if tail >= delta: lo = mid
        else: hi = mid
    return lo


def at(rows, theta):
    acc = [ok for kappa, ok, _ in rows if kappa >= theta]
    return len(acc), sum(1 for ok in acc if not ok)


GRID = [round(0.10 - 0.02 * i, 2) for i in range(11)]   # +0.10 ... -0.10, fixed before looking at any data


def guaranteed(rows, rstar, delta):
    """
    Pick the threshold with the largest coverage among a fixed grid whose one-sided Clopper-Pearson bound on
    the selective risk, at delta / |grid| (Bonferroni), is below r*. With probability >= 1 - delta every bound
    on the grid holds at once, so the chosen threshold's selective risk is <= r* (for data exchangeable with
    the calibration set). Geifman & El-Yaniv's binary search (SGR) assumes the bound grows with coverage;
    with zero errors near today's thresholds it does not (fewer accepted -> wider bound), so the search
    overshoots — the fixed grid avoids that.
    """
    best = None
    for theta in GRID:
        n, e = at(rows, theta)
        b = cp_upper(e, n, delta / len(GRID))
        if b < rstar and (best is None or n > best[1]):
            best = (theta, n, e, b)
    return best


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--rstar', type=float, default=0.05)
    ap.add_argument('--delta', type=float, default=0.05)
    ap.add_argument('--results', default=None,
                    help='a directory with recheck-{0914,fresh,hard,hard2,hard3}-per-question.csv (a later re-run, e.g. '
                         'docs/experiments/2026-12-08-direction-scope/results) to use instead of the 12/8 files')
    ap.add_argument('--calibration', choices=['clean', 'all'], default='clean',
                    help='clean = 2026-09-14 + 2026-11-29 (neither was used to write the 12/8 examples or rules); '
                         'all = also the two hard batches whose errors the 12/8 fixes were made on')
    ap.add_argument('--lang', choices=['en', 'zh'], default=None, help='only the questions in this language')
    ap.add_argument('--with-calib-en', action='store_true',
                    help='add the English calibration set written on 2026-12-15 (router-holdout-calib-en.tsv) to the calibration '
                         'set; read from <results>/recheck-calib-en-per-question.csv, or the 2026-12-15 results without --results')
    a = ap.parse_args()
    global LANG
    LANG = a.lang
    if a.results:
        keys = ['0914', 'fresh', 'hard', 'hard2', 'hard3']
        for i, (name, path, role) in enumerate(BATCHES):
            BATCHES[i] = (name, os.path.join(a.results, f'recheck-{keys[i]}-per-question.csv'), role)
    if a.with_calib_en:
        path = os.path.join(a.results, 'recheck-calib-en-per-question.csv') if a.results \
            else 'docs/experiments/2026-12-15-english-only/results/recheck-calib-en-per-question.csv'
        BATCHES.insert(2, ('2026-12-15 English (calib-en)', path, 'calibration'))
    data = {name: load(path) for name, path, _ in BATCHES}
    if a.calibration == 'clean':
        for i, (name, path, role) in enumerate(BATCHES):
            if 'hard (' in name or 'hard2' in name: BATCHES[i] = (name, path, 'development')
    cal = [r for name, _, role in BATCHES if role == 'calibration' for r in data[name]]
    test = [r for name, _, role in BATCHES if role == 'test' for r in data[name]]

    print('## Today\'s thresholds (theta = 0)\n')
    print('| batch | n | answered by the router | coverage | wrong | selective risk | 95% upper bound |')
    print('|---|---|---|---|---|---|---|')
    print(f'calibration = {a.calibration}: ' + ', '.join(f'{n} [{r}]' for n, _, r in BATCHES) + '\n')
    for name, _, role in BATCHES + [('calibration, pooled', None, None), ('all five', None, None)]:
        rows = data.get(name) or (cal if name.startswith('calibration') else [r for nm, _, _ in BATCHES for r in data[nm]])
        n, e = at(rows, 0.0)
        print(f'| {name} | {len(rows)} | {n} | {n/len(rows):.1%} | {e} | {e/max(n,1):.1%} | {cp_upper(e, n, 0.05):.1%} |')

    print('\n## Risk-coverage curve (pooled calibration / test)\n')
    print('| theta | T/M/H | cal coverage | cal wrong | cal risk | test coverage | test wrong | test risk |')
    print('|---|---|---|---|---|---|---|---|')
    for theta in [0.15, 0.10, 0.08, 0.06, 0.04, 0.02, 0.0, -0.02, -0.04, -0.06, -0.08, -0.10]:
        cn, ce = at(cal, theta); tn, te = at(test, theta)
        print(f'| {theta:+.2f} | {T+theta:.2f}/{M+theta:.2f}/{H+theta:.2f} | {cn/len(cal):.1%} | {ce} | {ce/max(cn,1):.1%} | {tn/len(test):.1%} | {te} | {te/max(tn,1):.1%} |')

    print(f'\n## Guaranteed risk on the calibration set (r* = {a.rstar:.0%}, delta = {a.delta}, grid of {len(GRID)}, Bonferroni)\n')
    best = guaranteed(cal, a.rstar, a.delta)
    if best is None:
        print('no threshold on the grid reaches the target risk with this much calibration data')
        return
    theta, n, e, b = best
    tn, te = at(test, theta)
    print(f'- chosen theta = {theta:+.4f}  (T/M/H = {T+theta:.3f}/{M+theta:.3f}/{H+theta:.3f})')
    print(f'- calibration: answered {n}/{len(cal)} ({n/len(cal):.1%}), wrong {e}, risk {e/max(n,1):.1%}, guaranteed bound {b:.1%}')
    print(f'- test (hard3): answered {tn}/{len(test)} ({tn/len(test):.1%}), wrong {te}, risk {te/max(tn,1):.1%}, 95% upper bound {cp_upper(te, tn, 0.05):.1%}')
    n0, e0 = at(cal, 0.0)
    print(f'- today\'s thresholds on the calibration set: bound {cp_upper(e0, n0, a.delta):.1%} (no search, single test)')


if __name__ == '__main__':
    main()

import csv, sys, collections
# Direction reading, English sentences: rules frozen before 12/11, rules now, CoreNLP parser structure.
# Usage: python3 score_depparse.py compare-plain.tsv rules-before-12-11 [-v]
DIR = {'dependencies-of': 'DOWN', 'startup-needs': 'DOWN', 'dependents-of': 'UP', 'impact-of': 'UP'}
rows = list(csv.DictReader(open(sys.argv[1], encoding='utf-8'), delimiter='\t', quoting=csv.QUOTE_NONE))
before = {}
if len(sys.argv) > 2:
    import glob, os
    for f in glob.glob(sys.argv[2] + '/direction-readings-*.tsv'):
        s = os.path.basename(f)[len('direction-readings-'):-4]
        for r in csv.DictReader(open(f, encoding='utf-8'), delimiter='\t', quoting=csv.QUOTE_NONE):
            before[(s, r['question'], r['note'])] = r['direction']
def g(exp, got): return 'silent' if got == 'UNKNOWN' else ('right' if got == DIR[exp] else 'wrong')
groups = collections.defaultdict(list)
for r in rows:
    r['old_dir'] = before.get((r['set'], r['question'], r['note']), 'UNKNOWN')
    groups[r['set']].append(r)
    groups['ALL'].append(r)
    if r['set'] != 'parallel': groups['not parallel'].append(r)
cols = ['old_dir', 'rules_dir', 'parse_dir'] + (['both_dir'] if 'both_dir' in rows[0] else [])
print('| set | n | rules before 12/11 | rules now | parser |' + (' parser, rules as backup |' if 'both_dir' in rows[0] else ''))
print('|---|---|---|---|---|' + ('---|' if 'both_dir' in rows[0] else ''))
for k, rs in groups.items():
    cells = []
    for col in cols:
        c = collections.Counter(g(r['expected'], r[col]) for r in rs)
        cells.append(f"{c['right']} / {c['wrong']} / {c['silent']}")
    print(f'| {k} | {len(rs)} | ' + ' | '.join(cells) + ' |')
if '-v' in sys.argv:
    for kind in ['parse wrong', 'rules wrong', 'parse right rules not', 'rules right parse not']:
        print('\n##', kind)
        for r in rows:
            a, b = g(r['expected'], r['rules_dir']), g(r['expected'], r['parse_dir'])
            ok = {'parse wrong': b == 'wrong', 'rules wrong': a == 'wrong',
                  'parse right rules not': b == 'right' and a != 'right', 'rules right parse not': a == 'right' and b != 'right'}[kind]
            if ok: print(f"{r['set']}\t{r['expected']}\tR={r['rules_dir']}\tP={r['parse_dir']}\t{r['question']}\t[{r['parse_why']}]")

#!/usr/bin/env python3
"""
Fill the fresh direction/scope templates (templates-fresh.tsv, written blind by a separate agent after the
DirectionScope rules were written; CheckList-style) with service names and write
src/test/resources/qa/router-direction-fresh.tsv in the hold-out format (project, question, expected, note).
Same procedure as ../2026-12-08-capability-tests/generate.py; near-duplicates are also checked against the
capability tests.

- Each template is filled for both projects; a template with {X}/{Y} gets FILLS different fillers per project.
- Members of an INV / DIR group get the same fillers, so the pair differs only where the template differs.
- {X~} is {X} misspelled deterministically (one of: drop a letter, swap two letters, hyphen -> space).
- A filled sentence whose masked form (names -> X / Y, as production masks them) nearly duplicates a router
  example, an edit / off-topic phrasing or an earlier hold-out sentence (bigram Jaccard >= 0.8, the rule of
  RouterHoldoutDatasetTest) is dropped together with its whole group instance, and listed.
Deterministic: python3 generate.py  (seed fixed).
"""
import csv, os, random, re, glob

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, '..', '..', '..'))
OUT = os.path.join(ROOT, 'src/test/resources/qa/router-direction-fresh.tsv')
SEED, FILLS = 20261209, 2
NODES = {
    'bank-of-anthos': ['frontend', 'userservice', 'contacts', 'ledgerwriter', 'balancereader', 'transactionhistory',
                       'accounts-db', 'ledger-db'],
    'train-ticket': ['ts-order-service', 'ts-travel-service', 'ts-preserve-service', 'ts-seat-service', 'ts-auth-service',
                     'ts-user-service', 'ts-route-service', 'ts-price-service', 'ts-station-service', 'ts-basic-service',
                     'ts-payment-service', 'ts-food-service', 'ts-cancel-service', 'ts-config-service',
                     'ts-gateway-service', 'ts-notification-service', 'ts-ui-dashboard', 'ts-inside-payment-service'],
}


def normalize(t):
    return re.sub(r'[^\w]', '', t.lower()).replace('_', '')


def bigrams(s):
    return {s[i:i + 2] for i in range(len(s) - 1)} or {s}


def jaccard(a, b):
    x, y = bigrams(normalize(a)), bigrams(normalize(b))
    return len(x & y) / max(1, len(x | y))


def known_sentences():
    src = open(os.path.join(ROOT, 'src/main/java/ntou/soselab/chatops4msa/Service/DependencyAnalysis/Qa/SemanticRouter.java'),
               encoding='utf-8').read()
    start = src.index('public static final List<Intent> INTENTS')
    end = src.index('static final Pattern NEGATED_OBSERVATION')
    block = re.sub(r'//[^\n]*', '', src[start:end])
    names = set(re.findall(r'new Intent\("([^"]+)"', block))
    out = [s for s in re.findall(r'"((?:[^"\\]|\\.)*)"', block) if s not in names and not re.fullmatch(r'[a-z-]+', s)]
    for f in glob.glob(os.path.join(ROOT, 'src/test/resources/qa/router-holdout*.tsv')) + [os.path.join(ROOT, 'src/test/resources/qa/router-capability.tsv')]:
        for r in csv.reader((l for l in open(f, encoding='utf-8') if not l.startswith('#')), delimiter='\t'):
            if r and r[0] != 'project' and len(r) > 1: out.append(r[1])
    return out


def misspell(name, rnd):
    if '-' in name and rnd.random() < 0.25: return name.replace('-', ' ', 1)
    core = [i for i, c in enumerate(name) if c.isalpha() and 0 < i < len(name) - 1 and name[i - 1] != '-' and name[i + 1] != '-']
    i = rnd.choice(core)
    if rnd.random() < 0.5: return name[:i] + name[i + 1:]
    return name[:i] + name[i + 1] + name[i] + name[i + 2:]


def main():
    rnd = random.Random(SEED)
    tpl = [r for r in csv.reader((l for l in open(os.path.join(HERE, 'templates-fresh.tsv'), encoding='utf-8') if not l.startswith('#')), delimiter='\t')][1:]
    units = {}   # one unit = an MFT template, or one INV/DIR group
    for r in tpl:
        key = r[0] if r[2] == 'MFT' else r[3]
        units.setdefault(key, []).append(r)
    known = known_sentences()
    rows, dropped = [], []
    for project, nodes in NODES.items():
        for key, members in units.items():
            needs = any('{X' in m[6] or '{Y}' in m[6] for m in members)
            for k in range(FILLS if needs else 1):
                x, y = rnd.sample(nodes, 2)
                xt = misspell(x, rnd)
                inst, masked = [], []
                for m in members:
                    q = m[6].replace('{X~}', xt).replace('{X}', x).replace('{Y}', y)
                    mk = m[6].replace('{X~}', 'X').replace('{X}', 'X').replace('{Y}', 'Y')
                    inst.append((m, q)); masked.append(mk)
                hit = next(((q, e) for (_, q), mk in zip(inst, masked) for e in known
                            if normalize(mk) == normalize(e) or jaccard(mk, e) >= 0.8), None)
                if hit:
                    dropped.append((project, key, hit[0], hit[1])); continue
                gid = f'{project[:2]}-{key}-{k + 1}'
                for m, q in inst:
                    rows.append([project, q, m[5], f'cap={m[1]};test={m[2]};group={gid if m[2] != "MFT" else "-"};tpl={m[0]};lang={m[4]}'])
    # The two fills of a template draw their services independently, so a template without {Y} or a
    # misspelling could come out twice word for word (24 sentences in the 446 machine B ran on
    # 2026-12-09). Dropped here, after drawing, so every other sentence is unchanged.
    seen, unique = set(), []
    for r in rows:
        if (r[0], r[1]) in seen: continue
        seen.add((r[0], r[1])); unique.append(r)
    repeated = len(rows) - len(unique)
    rows = unique
    with open(OUT, 'w', encoding='utf-8', newline='') as f:
        f.write('# Fresh direction/scope tests (2026-12-08), generated by docs/experiments/2026-12-08-direction-scope/generate.py\n')
        f.write('# from templates written blind by a separate agent after the DirectionScope rules were frozen; the test set for them.\n')
        f.write('# note: cap = capability, test = MFT|DIR, group = instance shared by DIR members, tpl = template id. Run with -Dqa.holdout=direction.\n')
        w = csv.writer(f, delimiter='\t', lineterminator='\n')
        w.writerow(['project', 'question', 'expected', 'note'])
        w.writerows(rows)
    print(f'{len(rows)} sentences from {len(tpl)} templates; dropped {len(dropped)} instances as near-duplicates, {repeated} repeated sentences')
    for d in dropped: print('  dropped', d[0], d[1], '|', d[2], '~', d[3])


if __name__ == '__main__':
    main()

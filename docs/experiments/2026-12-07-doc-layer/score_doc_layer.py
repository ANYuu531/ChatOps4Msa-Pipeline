#!/usr/bin/env python3
"""文件層（DeepWiki）在一份分析存檔裡貢獻了什麼：每條帶 doc 出處的邊，是只有文件說、還是程式碼／執行期也有；
對得上參考邊集嗎。用法：python3 score_doc_layer.py <archive.json> [truth.tsv]
參考邊集格式同 docs/generalization/truth/*.tsv（variant 類不計）。沒有參考邊集時只列不計分。"""
import json, sys
from collections import Counter

def load_truth(path):
    truth, variant = set(), set()
    for l in open(path, encoding='utf-8'):
        if l.startswith('#') or not l.strip(): continue
        c = l.rstrip('\n').split('\t')
        if len(c) < 3: continue
        (variant if c[2] == 'variant' else truth).add((c[0], c[1]))
    return truth, variant

def main():
    arch = json.load(open(sys.argv[1], encoding='utf-8'))
    truth, variant = load_truth(sys.argv[2]) if len(sys.argv) > 2 else (None, set())
    edges = arch['graph']['edges']
    doc = [e for e in edges if 'doc' in (e.get('provenance') or [])]
    only = [e for e in doc if (e.get('provenance') or []) == ['doc']]
    print(f"# {arch.get('repoName')} ({arch.get('mode')}), {len(edges)} edges")
    print(f"doc provenance on {len(doc)} edges; doc-only {len(only)}; doc overlapping code/runtime {len(doc)-len(only)}")
    c = Counter(e['confidence'] for e in only)
    print('doc-only by confidence:', dict(c))
    if truth is not None:
        covered = [e for e in doc if (e['source'], e['target']) in truth]
        print(f"truth edges {len(truth)}; doc layer names {len(covered)} of them ({len(covered)}/{len(truth)})")
        t_only = [e for e in only if (e['source'], e['target']) in truth]
        v_only = [e for e in only if (e['source'], e['target']) in variant]
        n_only = [e for e in only if (e['source'], e['target']) not in truth and (e['source'], e['target']) not in variant]
        print(f"doc-only: in truth {len(t_only)}, variant {len(v_only)}, not in truth {len(n_only)}")
        # a doc-only edge that is not in the truth is the doc layer's own contribution — right or wrong
        print('\n## doc-only edges')
        for e in only:
            k = (e['source'], e['target'])
            st = 'TRUE' if k in truth else 'variant' if k in variant else 'NOT-IN-TRUTH'
            print(f"- {e['source']} -> {e['target']}  [{e['confidence']}]  {st}  {str(e.get('evidence'))[:110]}")
    else:
        print('\n## doc-only edges (no truth given)')
        for e in only:
            print(f"- {e['source']} -> {e['target']}  [{e['confidence']}]  {str(e.get('evidence'))[:110]}")

if __name__ == '__main__':
    main()

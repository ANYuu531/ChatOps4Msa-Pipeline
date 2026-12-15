#!/usr/bin/env python3
"""
Replays machine B's results on the English questions with commands told apart from questions (SpeechAct).
Nothing is re-run: router, rewrite and planner outcomes come from the per-question files; the reading of each
question from speech-act-readings.tsv (ObservationPolarityReplayTest, -Dqa.polarity=true).

A message read as a COMMAND is not answered by the router, not reworded, and its plan keeps only graph edits; none of
the planner's plans in these files is an edit, so a command ends with no graph answer: right when the expected
answer is "none", wrong otherwise.

Usage:  python3 score_speech_act.py > speech-act-replay.md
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
act = {(r['set'], r['question']): r['act'] for r in csv.DictReader(open(os.path.join(HERE, 'speech-act-readings.tsv'), encoding='utf-8'), delimiter='\t')}


def final_right(r):
    if r['router_confident'] == 'true': return r['router_intent'] in r['expected'].split('|')
    return r['pipeline_outcome'] == 'correct'


print('# Commands told apart from questions: replay on the English questions\n')
print('| set | English questions | expected "none" | read as command | of those expected "none" | router confident wrong: before → after | final wrong: before → after |')
print('|---|---|---|---|---|---|---|')
tot, lines = [0] * 8, []
for name, path in SETS:
    rows = [r for r in csv.DictReader(open(os.path.join(EXP, path), encoding='utf-8')) if r['lang'] == 'en']
    c = [len(rows), 0, 0, 0, 0, 0, 0, 0]
    for r in rows:
        none = r['expected'] == 'none'
        cmd = act.get((name, r['question']), '').startswith('COMMAND')
        conf_wrong = r['router_confident'] == 'true' and r['router_intent'] not in r['expected'].split('|')
        before = final_right(r)
        after = none if cmd else before
        c[1] += none; c[2] += cmd; c[3] += cmd and none
        c[4] += conf_wrong; c[5] += conf_wrong and not cmd
        c[6] += not before; c[7] += not after
        if cmd and before != after:
            lines.append(f"- {name}: {'wrong -> right' if after else 'RIGHT -> WRONG'} (expected {r['expected']}) | {r['question']} | {act[(name, r['question'])]}")
    for i in range(8): tot[i] += c[i]
    print(f'| {name} | {c[0]} | {c[1]} | {c[2]} | {c[3]} | {c[4]} → {c[5]} | {c[6]} → {c[7]} |')
print(f'| all | {tot[0]} | {tot[1]} | {tot[2]} | {tot[3]} | {tot[4]} → {tot[5]} | {tot[6]} → {tot[7]} |')
print('\n## Answers that change\n')
print('\n'.join(lines) or '(none)')

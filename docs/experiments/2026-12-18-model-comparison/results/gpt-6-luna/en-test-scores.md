# docs/experiments/2026-12-18-model-comparison/results/gpt-6-luna/en-test-per-question.csv

| kind | n | router answered alone | of those wrong | final wrong |
|---|---|---|---|---|
| dependencies-of | 11 | 2 | 0 | 0 |
| dependents-of | 13 | 3 | 0 | 0 |
| impact-of | 14 | 2 | 0 | 1 |
| startup-needs | 15 | 13 | 1 | 2 |
| path | 12 | 4 | 0 | 1 |
| deploy-order | 15 | 6 | 0 | 1 |
| db-users | 12 | 9 | 0 | 0 |
| externals | 14 | 7 | 0 | 0 |
| async | 13 | 7 | 0 | 1 |
| observed-edges | 14 | 5 | 1 | 1 |
| uncovered | 14 | 4 | 0 | 0 |
| mentioned-only | 14 | 2 | 0 | 0 |
| undeployed | 14 | 9 | 0 | 0 |
| none: request | 26 | 0 | 0 | 0 |
| none: question | 14 | 0 | 0 | 1 |
| all | 215 | 73 | 2 | 8 |

Router alone: 2/73 wrong, one-sided 95% upper bound 8.4%. Whole pipeline: 8/215 wrong (3.7%), upper bound 6.6%.

## Wrong answers

- expected impact-of <- pipeline none (planner [], rewrite skipped) | Suppose balancereader starts failing; give me everything upstream that would feel it.
- expected path <- pipeline none (planner [], rewrite skipped) | call chain from ts-preserve-service to ts-contacts-service
- expected deploy-order <- pipeline none (planner [], rewrite skipped) | Could you lay out the start order for all components?
- expected startup-needs <- pipeline none (planner [], rewrite skipped) | Could you work out the whole dependency closure that ts-travel-plan-service requires at startup?
- expected startup-needs <- router dependencies-of 0.662 | everything ts-inside-payment-service needs alive before it starts, direct or not
- expected observed-edges <- router uncovered 0.864 | What edges did we observe at runtime?
- expected none <- pipeline wrong (planner dependencies-of, rewrite rejected) | How can we tune the connection pool in ts-security-service to get better throughput?
- expected async <- pipeline none (planner [], rewrite skipped) | Can you point out the event-driven links between components?

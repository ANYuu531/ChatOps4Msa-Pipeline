# docs/experiments/2026-12-15-english-only/results-test/en-test-per-question.csv

| kind | n | router answered alone | of those wrong | final wrong |
|---|---|---|---|---|
| dependencies-of | 5 | 0 | 0 | 0 |
| dependents-of | 6 | 0 | 0 | 0 |
| impact-of | 6 | 1 | 0 | 1 |
| startup-needs | 6 | 5 | 0 | 0 |
| path | 5 | 2 | 0 | 1 |
| deploy-order | 6 | 1 | 0 | 1 |
| db-users | 5 | 3 | 0 | 0 |
| externals | 6 | 3 | 0 | 0 |
| async | 6 | 3 | 0 | 0 |
| observed-edges | 6 | 3 | 0 | 0 |
| uncovered | 6 | 1 | 0 | 0 |
| mentioned-only | 6 | 0 | 0 | 0 |
| undeployed | 6 | 4 | 0 | 0 |
| none: request | 12 | 0 | 0 | 0 |
| none: question | 6 | 0 | 0 | 0 |
| all | 93 | 26 | 0 | 3 |

Router alone: 0/26 wrong, one-sided 95% upper bound 10.9%. Whole pipeline: 3/93 wrong (3.2%), upper bound 8.1%.

## Wrong answers

- expected impact-of <- pipeline none (planner [], rewrite skipped) | Suppose balancereader starts failing; give me everything upstream that would feel it.
- expected path <- pipeline none (planner [], rewrite skipped) | call chain from ts-preserve-service to ts-contacts-service
- expected deploy-order <- pipeline none (planner [], rewrite skipped) | Could you lay out the start order for all components?

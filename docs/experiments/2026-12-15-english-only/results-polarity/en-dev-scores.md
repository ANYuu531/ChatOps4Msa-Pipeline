# docs/experiments/2026-12-15-english-only/results-polarity/en-dev-per-question.csv

| kind | n | router answered alone | of those wrong | final wrong |
|---|---|---|---|---|
| dependencies-of | 4 | 0 | 0 | 1 |
| dependents-of | 3 | 0 | 0 | 0 |
| impact-of | 6 | 2 | 0 | 0 |
| startup-needs | 6 | 4 | 0 | 0 |
| path | 4 | 3 | 0 | 0 |
| deploy-order | 5 | 4 | 0 | 0 |
| db-users | 4 | 4 | 0 | 0 |
| externals | 5 | 4 | 0 | 0 |
| async | 6 | 3 | 0 | 0 |
| observed-edges | 6 | 4 | 0 | 0 |
| uncovered | 5 | 5 | 0 | 0 |
| mentioned-only | 6 | 0 | 0 | 1 |
| undeployed | 6 | 5 | 0 | 0 |
| none: request | 12 | 0 | 0 | 2 |
| none: question | 6 | 0 | 0 | 0 |
| all | 84 | 38 | 0 | 4 |

Router alone: 0/38 wrong, one-sided 95% upper bound 7.6%. Whole pipeline: 4/84 wrong (4.8%), upper bound 10.6%.

## Wrong answers

- expected dependencies-of <- pipeline none (planner [], rewrite skipped) | balancereader direct dependencies
- expected none <- pipeline wrong (planner edit, rewrite skipped) | Deploy ts-order-service to the staging namespace.
- expected mentioned-only <- pipeline none (planner [], rewrite rejected) | links only the README talks about
- expected none <- pipeline wrong (planner edit, rewrite skipped) | Could you add a readiness probe to shipping?

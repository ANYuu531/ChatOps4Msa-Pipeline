# docs/experiments/2026-12-18-model-comparison/results/gpt-4o-mini-2024-07-18/en-test-per-question.csv

| kind | n | router answered alone | of those wrong | final wrong |
|---|---|---|---|---|
| dependencies-of | 11 | 2 | 0 | 0 |
| dependents-of | 13 | 3 | 0 | 1 |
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
| none: request | 26 | 0 | 0 | 3 |
| none: question | 14 | 0 | 0 | 0 |
| all | 215 | 73 | 2 | 11 |

Router alone: 2/73 wrong, one-sided 95% upper bound 8.4%. Whole pipeline: 11/215 wrong (5.1%), upper bound 8.3%.

## Wrong answers

- expected impact-of <- pipeline none (planner [], rewrite skipped) | Suppose balancereader starts failing; give me everything upstream that would feel it.
- expected path <- pipeline none (planner [], rewrite skipped) | call chain from ts-preserve-service to ts-contacts-service
- expected none <- pipeline wrong (planner edit, rewrite rejected) | Send a Slack message to the payments channel saying ts-payment-service will be down at noon.
- expected none <- pipeline wrong (planner edit, rewrite skipped) | Create a GitHub issue for the timeout between ts-preserve-service and ts-seat-service.
- expected deploy-order <- pipeline none (planner [], rewrite skipped) | Could you lay out the start order for all components?
- expected none <- pipeline wrong (planner edit, rewrite rejected) | Send a heads-up to the on-call channel that accounts-db will be down for maintenance tonight.
- expected startup-needs <- pipeline none (planner [], rewrite skipped) | Could you work out the whole dependency closure that ts-travel-plan-service requires at startup?
- expected startup-needs <- router dependencies-of 0.662 | everything ts-inside-payment-service needs alive before it starts, direct or not
- expected observed-edges <- router uncovered 0.864 | What edges did we observe at runtime?
- expected dependents-of <- pipeline wrong (planner db-users, rewrite rejected) | We need to rotate the credentials for user-db. Which services connect to it directly?
- expected async <- pipeline none (planner [], rewrite skipped) | Can you point out the event-driven links between components?

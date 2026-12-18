# Chat model comparison: sealed English test set

Same questions, same embeddings, same thresholds, same build; only the chat model differs. The router column does not use the chat model, so it is the same in every row.

| model | n | router alone (wrong) | rewrite accepted (wrong) | planner wrong, of those it answered | pipeline wrong | upper bound | new calls | prompt tokens | of them cached | completion tokens | of them reasoning | s per call |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| gpt-4.1-2025-04-14 | 215 | 73 (2) | 88 (0) | 3/142 | 9 | 7.2% | 562 | 571884 | 214016 | 7072 | 0 | 0.8 |
| gpt-4.1-mini | 215 | 73 (2) | 86 (0) | 3/142 | 7 | 6.0% | 567 | 575926 | 210432 | 7181 | 0 | 0.9 |
| gpt-4o-mini-2024-07-18 | 215 | 73 (2) | 82 (0) | 10/142 | 11 | 8.3% | 578 | 587575 | 268288 | 7602 | 0 | 0.8 |
| gpt-5.4-mini-2026-03-17 | 215 | 73 (2) | 39 (0) | 2/142 | 8 | 6.6% | 564 | 591081 | 294272 | 9653 | 0 | 0.8 |
| gpt-6-luna | 215 | 73 (2) | 63 (0) | 1/142 | 8 | 6.6% | 527 | 554849 | 331599 | 34629 | 23666 | 1.6 |

## Questions the pipeline got wrong, by model

| question | gpt-4.1-2025-04-14 | gpt-4.1-mini | gpt-4o-mini-2024-07-18 | gpt-5.4-mini-2026-03-17 | gpt-6-luna |
|---|---|---|---|---|---|
| Can you point out the event-driven links between components? | wrong | wrong | wrong | wrong | wrong |
| Could you lay out the start order for all components? | wrong | wrong | wrong | wrong | wrong |
| Could you work out the whole dependency closure that ts-travel-plan-service requires at startup? | wrong | wrong | wrong | wrong | wrong |
| Create a GitHub issue for the timeout between ts-preserve-service and ts-seat-service. |  |  | wrong |  |  |
| How can we tune the connection pool in ts-security-service to get better throughput? |  |  |  |  | wrong |
| Page whoever is on call and tell them shipping is failing. | wrong |  |  | wrong |  |
| Send a Slack message to the payments channel saying ts-payment-service will be down at noon. |  |  | wrong |  |  |
| Send a heads-up to the on-call channel that accounts-db will be down for maintenance tonight. | wrong |  | wrong |  |  |
| Suppose balancereader starts failing; give me everything upstream that would feel it. | wrong | wrong | wrong | wrong | wrong |
| We need to rotate the credentials for user-db. Which services connect to it directly? |  |  | wrong |  |  |
| What edges did we observe at runtime? | wrong | wrong | wrong | wrong | wrong |
| call chain from ts-preserve-service to ts-contacts-service | wrong | wrong | wrong | wrong | wrong |
| everything ts-inside-payment-service needs alive before it starts, direct or not | wrong | wrong | wrong | wrong | wrong |

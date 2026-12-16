# The planner under prompt and under tools

Same model (`gpt-4.1-mini`), same system prompt but for the output rule, same hints, temperature 0; 1 run(s) per question per arm. **prompt** = "output only a JSON array", cut out of the reply (every experiment up to 2026-12-01). **tools** = native tool calling: one tool per operator plus no-query, node ids as enums, tool_choice required, read from `tool_calls`. Both plans go through `GraphQuery.parse`, capped at 3.

Archives:
- `dep-reports/824657585331372043-1790046661712.json`: GoogleCloudPlatform/bank-of-anthos, 14 nodes, 19 edges, 20 tools (ids enumerated: true)
- `dep-reports/824657585331372043-1788873374309.json`: FudanSELab/train-ticket, 56 nodes, 66 edges, 20 tools (ids enumerated: true)

Verdicts: `exact` = the plan contains the labelled gold query; `intent` = an operator of the expected intent (labelled set), `correct` = same for the hold-outs; `none` = empty plan where one was expected (or where `none` was expected: counted as correct); `wrong` = an operator of another intent.

## Summary

| set | n | arm | exact/correct | intent | none | wrong | same plan as the other arm | mean s | failed calls |
|---|---|---|---|---|---|---|---|---|---|
| labelled | 8 | prompt | 8 | 0 | 0 | 0 | 8 | 1.18 | 0 |
| labelled | 8 | tools | 8 | 0 | 0 | 0 | 8 | 1.03 | 0 |
| holdout-0914 | 34 | prompt | 30 | 0 | 2 | 2 | 28 | 0.82 | 0 |
| holdout-0914 | 34 | tools | 29 | 0 | 2 | 3 | 28 | 0.97 | 0 |
| holdout-fresh | 30 | prompt | 30 | 0 | 0 | 0 | 28 | 0.80 | 0 |
| holdout-fresh | 30 | tools | 30 | 0 | 0 | 0 | 28 | 0.94 | 0 |
| all | 72 | prompt | 68 | 0 | 2 | 2 | 64 | 0.85 | 0 |
| all | 72 | tools | 67 | 0 | 2 | 3 | 64 | 0.97 | 0 |

Tokens — prompt arm: 72 calls, 157566 prompt + 994 completion; tools arm: 72 calls, 322050 prompt + 1013 completion.

Tools arm: 9 question(s) answered with the no-query tool (tool_choice required; round two).

Tools arm: 0 question(s) answered in text instead of calling (read as prompt mode would); 9 question(s) where a call named something validation dropped.

## Where the two arms differ

| set | question | prompt | tools | prompt verdict | tools verdict |
|---|---|---|---|---|---|
| holdout-0914 | which services open connections to accounts-db or ledger-db? | [db-users()] | [dependents-of(accounts-db), dependents-of(ledger-db)] | correct | wrong |
| holdout-0914 | do any services talk through a queue instead of HTTP? | [async()] | [edges-of-type(async)] | correct | wrong |
| holdout-fresh | Which declared dependencies never got exercised by any request during the traffic run? | [unobserved-edges()] | [uncovered()] | correct | correct |
| holdout-0914 | give me the edges no request has touched yet | [mentioned-only()] | [uncovered()] | wrong | correct |
| holdout-0914 | which calls go out to hosts outside the mesh? | [externals()] | [edges-of-type(external)] | correct | wrong |
| holdout-0914 | are any dependencies based on docs alone rather than code? | [unobserved-edges()] | [mentioned-only()] | wrong | correct |
| holdout-0914 | can you crop the dependency graph to the payment flow? | [subgraph(ts-payment-service, ts-inside-payment-service)] | [subgraph(ts-inside-payment-service, ts-payment-service)] | correct | correct |
| holdout-fresh | Where are the coverage gaps, i.e. dependencies that are declared but saw zero traffic? | [unobserved-edges()] | [uncovered()] | correct | correct |

## Every question

| set | question | expected | prompt | tools | prompt verdict | tools verdict | s prompt | s tools |
|---|---|---|---|---|---|---|---|---|
| labelled | Which services call ledgerwriter? | dependents-of(ledgerwriter) | [dependents-of(ledgerwriter)] | [dependents-of(ledgerwriter)] | exact | exact | 1.82 | 1.17 |
| labelled | What has to be running before frontend can serve a request? | startup-needs(frontend) | [startup-needs(frontend)] | [startup-needs(frontend)] | exact | exact | 1.47 | 1.05 |
| labelled | Which dependencies were never confirmed by runtime traffic? | unobserved-edges() | [unobserved-edges()] | [unobserved-edges()] | exact | exact | 1.63 | 0.94 |
| labelled | List every external host this system talks to. | externals() | [externals()] | [externals()] | exact | exact | 0.82 | 0.96 |
| holdout-0914 | list everything frontend sends requests to | dependencies-of | [dependencies-of(frontend)] | [dependencies-of(frontend)] | correct | correct | 1.11 | 0.67 |
| holdout-0914 | name the services that send requests into userservice | dependents-of | [dependents-of(userservice)] | [dependents-of(userservice)] | correct | correct | 0.84 | 0.98 |
| holdout-0914 | if ledger-db went offline, which services would feel it? | impact-of | [impact-of(ledger-db)] | [impact-of(ledger-db)] | correct | correct | 1.12 | 0.99 |
| holdout-0914 | before starting transactionhistory, what needs to be healthy? | startup-needs | [startup-needs(transactionhistory)] | [startup-needs(transactionhistory)] | correct | correct | 0.88 | 0.77 |
| holdout-0914 | trace the hops between contacts and accounts-db | path | [path(contacts, accounts-db)] | [path(contacts, accounts-db)] | correct | correct | 0.76 | 0.85 |
| holdout-0914 | which dependencies are still waiting for a request to cross them? | uncovered | [unobserved-edges()] | [unobserved-edges()] | correct | correct | 0.67 | 0.66 |
| holdout-0914 | show the edges backed by live mesh telemetry | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.64 | 0.82 |
| holdout-0914 | which services open connections to accounts-db or ledger-db? | db-users | [db-users()] | [dependents-of(accounts-db), dependents-of(ledger-db)] | correct | wrong | 0.64 | 1.10 |
| holdout-0914 | give me a rollout sequence that respects the dependencies | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.80 | 0.77 |
| holdout-0914 | are there services the graph knows about that have no running deployment? | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.85 | 0.76 |
| holdout-0914 | does anything leave the cluster to reach an internet host? | externals | [externals()] | [externals()] | correct | correct | 0.86 | 0.76 |
| holdout-0914 | do any services talk through a queue instead of HTTP? | async | [async()] | [edges-of-type(async)] | correct | wrong | 0.71 | 0.63 |
| holdout-0914 | which edges come only from the documentation layer? | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.95 | 0.78 |
| holdout-0914 | what caveats should I keep in mind when reading this report? | about-report | [] | [] | none | none | 0.60 | 1.10 |
| holdout-0914 | what programming language is ledgerwriter written in? | none | [] | [] | correct | correct | 0.68 | 1.28 |
| holdout-0914 | can you translate the report into Japanese? | none | [] | [] | correct | correct | 0.51 | 1.50 |
| holdout-0914 | render ledgerwriter together with everything one hop away as a small graph | subgraph | [subgraph(ledgerwriter)] | [subgraph(ledgerwriter)] | correct | correct | 0.84 | 0.75 |
| holdout-fresh | Looking at frontend on its own, what does it reach out to directly when handling requests? | dependencies-of | [dependencies-of(frontend)] | [dependencies-of(frontend)] | correct | correct | 1.01 | 0.84 |
| holdout-fresh | I'm about to change the contacts API contract, so which services are its direct consumers? | dependents-of | [dependents-of(contacts)] | [dependents-of(contacts)] | correct | correct | 0.92 | 0.88 |
| holdout-fresh | If userservice falls over during the release, what's the full blast radius across the system? | impact-of | [impact-of(userservice)] | [impact-of(userservice)] | correct | correct | 0.69 | 0.86 |
| holdout-fresh | What has to be up and healthy already before balancereader will boot cleanly? | startup-needs | [startup-needs(balancereader)] | [startup-needs(balancereader)] | correct | correct | 0.77 | 0.96 |
| holdout-fresh | Trace the route for me from userservice down to accounts-db, hop by hop | path | [path(userservice, accounts-db)] | [path(userservice, accounts-db)] | correct | correct | 0.72 | 1.14 |
| holdout-fresh | Rebuilding the whole environment from scratch tomorrow, what sequence should I bring everything up in? | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.77 | 0.76 |
| holdout-fresh | Give me a rundown of the services that hold a database connection, and which database each one talks to | db-users | [db-users()] | [db-users()] | correct | correct | 0.67 | 1.11 |
| holdout-fresh | Does anything in this system phone out to third-party hosts beyond the cluster boundary? List them | externals | [externals()] | [externals()] | correct | correct | 0.89 | 0.94 |
| holdout-fresh | Is there any messaging going on between services here, like a broker, topics or event streams? | async | [async()] | [async()] | correct | correct | 0.77 | 0.61 |
| holdout-fresh | Out of all the edges in the graph, which ones did you actually witness in live traffic? | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.82 | 0.75 |
| holdout-fresh | Which declared dependencies never got exercised by any request during the traffic run? | uncovered | [unobserved-edges()] | [uncovered()] | correct | correct | 0.87 | 0.62 |
| holdout-fresh | Are there dependencies that the README claims exist but nothing in the code backs up? | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 1.03 | 0.68 |
| holdout-fresh | Anything that shows up in the repo or the graph but isn't actually running in the cluster right now? | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.80 | 0.64 |
| holdout-fresh | How often should the JWT signing key that userservice uses be rotated? | none | [] | [] | correct | correct | 0.76 | 0.84 |
| holdout-fresh | Roughly what does it cost per month to run accounts-db on a managed cloud database? | none | [] | [] | correct | correct | 0.39 | 1.80 |
| labelled | Which services call ts-seat-service? | dependents-of(ts-seat-service) | [dependents-of(ts-seat-service)] | [dependents-of(ts-seat-service)] | exact | exact | 0.94 | 0.83 |
| labelled | What must be running before ts-preserve-service works? | startup-needs(ts-preserve-service) | [startup-needs(ts-preserve-service)] | [startup-needs(ts-preserve-service)] | exact | exact | 0.86 | 1.18 |
| labelled | Which dependencies have no runtime evidence? | unobserved-edges() | [unobserved-edges()] | [unobserved-edges()] | exact | exact | 0.91 | 0.76 |
| labelled | List the deployment order the dependencies imply. | deploy-order() | [deploy-order()] | [deploy-order()] | exact | exact | 0.99 | 1.32 |
| holdout-0914 | what are the outgoing calls of ts-travel-service? | dependencies-of | [dependencies-of(ts-travel-service)] | [dependencies-of(ts-travel-service)] | correct | correct | 0.98 | 1.14 |
| holdout-0914 | which services end up calling ts-order-service? | dependents-of | [dependents-of(ts-order-service)] | [dependents-of(ts-order-service)] | correct | correct | 0.90 | 1.40 |
| holdout-0914 | how far does a failure in ts-seat-service propagate? | impact-of | [impact-of(ts-seat-service)] | [impact-of(ts-seat-service)] | correct | correct | 0.93 | 1.04 |
| holdout-0914 | for ts-rebook-service to come up cleanly, which services must already be up? | startup-needs | [startup-needs(ts-rebook-service)] | [startup-needs(ts-rebook-service)] | correct | correct | 1.10 | 1.03 |
| holdout-0914 | what chain of calls leads from ts-preserve-service to ts-price-service? | path | [path(ts-preserve-service, ts-price-service)] | [path(ts-preserve-service, ts-price-service)] | correct | correct | 0.99 | 1.07 |
| holdout-0914 | give me the edges no request has touched yet | uncovered | [mentioned-only()] | [uncovered()] | wrong | correct | 0.98 | 1.78 |
| holdout-0914 | which of the arrows are solid, i.e. verified at runtime? | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.75 | 0.73 |
| holdout-0914 | where does data get persisted, and by which services? | db-users | [db-users()] | [db-users()] | correct | correct | 0.83 | 0.91 |
| holdout-0914 | what's a safe bring-up sequence for all the services? | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 0.79 | 1.04 |
| holdout-0914 | which components exist in the repo but were never deployed? | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.78 | 1.02 |
| holdout-0914 | which calls go out to hosts outside the mesh? | externals | [externals()] | [edges-of-type(external)] | correct | wrong | 0.71 | 0.86 |
| holdout-0914 | which services emit or listen for events? | async | [async()] | [async()] | correct | correct | 0.95 | 0.90 |
| holdout-0914 | are any dependencies based on docs alone rather than code? | mentioned-only | [unobserved-edges()] | [mentioned-only()] | wrong | correct | 0.71 | 1.04 |
| holdout-0914 | which parts of this report were written by the LLM and which by code? | about-report | [] | [] | none | none | 0.60 | 0.94 |
| holdout-0914 | what license is this project released under? | none | [] | [] | correct | correct | 0.66 | 0.73 |
| holdout-0914 | show me a diagram of just ts-preserve-service, ts-seat-service and ts-order-service | subgraph | [subgraph(ts-preserve-service, ts-seat-service, ts-order-service)] | [subgraph(ts-preserve-service, ts-seat-service, ts-order-service)] | correct | correct | 0.90 | 0.95 |
| holdout-0914 | can you crop the dependency graph to the payment flow? | subgraph | [subgraph(ts-payment-service, ts-inside-payment-service)] | [subgraph(ts-inside-payment-service, ts-payment-service)] | correct | correct | 0.87 | 1.25 |
| holdout-fresh | List the downstream services that ts-travel-plan-service talks to first-hand, not counting anything further down the chain | dependencies-of | [dependencies-of(ts-travel-plan-service)] | [dependencies-of(ts-travel-plan-service)] | correct | correct | 1.02 | 0.80 |
| holdout-fresh | Whose code breaks immediately if I rename an endpoint on ts-price-service, meaning only its direct upstream clients? | dependents-of | [dependents-of(ts-price-service)] | [dependents-of(ts-price-service)] | correct | correct | 0.85 | 1.18 |
| holdout-fresh | Suppose ts-auth-service is out for an hour, what ends up broken further up the chain, including indirectly? | impact-of | [impact-of(ts-auth-service)] | [impact-of(ts-auth-service)] | correct | correct | 0.82 | 0.87 |
| holdout-fresh | Which prerequisites need to be running first so that ts-cancel-service can come up without crash-looping? | startup-needs | [startup-needs(ts-cancel-service)] | [startup-needs(ts-cancel-service)] | correct | correct | 0.78 | 1.00 |
| holdout-fresh | Is there a chain of calls linking ts-food-service to ts-station-service, and if so what are the hops? | path | [path(ts-food-service, ts-station-service)] | [path(ts-food-service, ts-station-service)] | correct | correct | 0.98 | 0.91 |
| holdout-fresh | What's a safe rollout ordering for the entire stack so nothing starts before the things it needs? | deploy-order | [deploy-order()] | [deploy-order()] | correct | correct | 1.10 | 0.72 |
| holdout-fresh | Which of the services are stateful in the sense that they read from or write to a database? | db-users | [db-users()] | [db-users()] | correct | correct | 1.00 | 1.57 |
| holdout-fresh | What outbound destinations outside our cluster does this system depend on? | externals | [externals()] | [externals()] | correct | correct | 0.74 | 0.91 |
| holdout-fresh | Show me the asynchronous links in this system, meaning who publishes to a queue and who consumes from it | async | [async()] | [async()] | correct | correct | 0.85 | 0.75 |
| holdout-fresh | Which service-to-service calls are confirmed by runtime telemetry rather than inferred statically? | observed-edges | [observed-edges()] | [observed-edges()] | correct | correct | 0.70 | 0.75 |
| holdout-fresh | Where are the coverage gaps, i.e. dependencies that are declared but saw zero traffic? | uncovered | [unobserved-edges()] | [uncovered()] | correct | correct | 0.65 | 1.01 |
| holdout-fresh | List the links whose only source is the documentation, with no trace of them in the source code | mentioned-only | [mentioned-only()] | [mentioned-only()] | correct | correct | 0.70 | 0.96 |
| holdout-fresh | Which components are defined in the codebase yet have no workload live in the cluster? | undeployed | [undeployed()] | [undeployed()] | correct | correct | 0.84 | 1.13 |
| holdout-fresh | How many replicas should ts-notification-service run to handle peak holiday load? | none | [] | [] | correct | correct | 0.57 | 1.30 |
| holdout-fresh | What's the weather forecast for Taipei this weekend? | none | [] | [] | correct | correct | 0.57 | 1.03 |

# Why four top-k rows moved since 2026-09-21

- archive: `docs/experiments/archives/824657585331372043-1788872505120.json`, 80 chunks (their vectors are stored in the archive and do not change)
- question vectors: `text-embedding-3-small`; `cache` = what target/qa-calibration/embeddings-cache.json holds; `fresh-N` = a new API call made in this run
- 9/21 table: `docs/experiments/2026-09-21/topk-ablation.csv`

## 1. The same questions embedded again

| vectors | EMBEDDING rows unlike 9/21 (k) | RRF rows unlike 9/21 (k) | EMBEDDING k=2 | EMBEDDING k=16 | RRF k=2 | RRF k=16 |
|---|---|---|---|---|---|---|
| cache | [2, 16] | [2, 16] | 0.494 / 1409.533 | 0.769 / 13284.200 | 0.478 / 1289.000 | 0.796 / 14514.933 |
| fresh-1 | [2, 12, 16, 20, 28, 32] | [2, 12, 16, 28, 32] | 0.494 / 1406.333 | 0.769 / 13308.333 | 0.478 / 1285.800 | 0.796 / 14514.933 |
| fresh-2 | [] | [] | 0.494 / 1520.000 | 0.780 / 13190.400 | 0.478 / 1399.467 | 0.807 / 14421.133 |
| fresh-3 | [] | [] | 0.494 / 1520.000 | 0.780 / 13190.400 | 0.478 / 1399.467 | 0.807 / 14421.133 |
| fresh-4 | [2, 12, 16] | [2, 12, 16] | 0.494 / 1409.533 | 0.769 / 13252.067 | 0.478 / 1289.000 | 0.796 / 14482.800 |
| fresh-5 | [2, 12, 16] | [2, 12, 16] | 0.494 / 1409.533 | 0.769 / 13284.200 | 0.478 / 1289.000 | 0.796 / 14514.933 |
| 9/21 | — | — | 0.494 / 1520.000 | 0.780 / 13190.400 | 0.478 / 1399.467 | 0.807 / 14421.133 |

Cells are recall / average context characters.

Across the 6 vector sets: 15 of 15 questions got a vector that is not bit-identical from one set to another; lowest cosine between two vectors of the same question 0.996316; largest change in a question–passage score 0.013407; the embedding ranking of the passages changed for 12 questions.

## 1b. The curve across the vector sets

| vectors | k chosen by rule v3 (RRF) | RRF recall stops rising at k | RRF recall there | EMBEDDING recall stops rising at k | EMBEDDING recall there |
|---|---|---|---|---|---|
| cache | 16 | 28 | 0.917 | 28 | 0.895 |
| fresh-1 | 16 | 28 | 0.917 | 28 | 0.895 |
| fresh-2 | 16 | 28 | 0.917 | 28 | 0.895 |
| fresh-3 | 16 | 28 | 0.917 | 28 | 0.895 |
| fresh-4 | 16 | 28 | 0.917 | 28 | 0.895 |
| fresh-5 | 16 | 28 | 0.917 | 28 | 0.895 |

Recall at each k, lowest – highest over the 6 vector sets (9/21's value in brackets):

| k | EMBEDDING | RRF |
|---|---|---|
| 2 | 0.494 – 0.494 (0.494) | 0.478 – 0.478 (0.478) |
| 4 | 0.591 – 0.591 (0.591) | 0.544 – 0.544 (0.544) |
| 6 | 0.619 – 0.619 (0.619) | 0.556 – 0.556 (0.556) |
| 8 | 0.638 – 0.638 (0.638) | 0.605 – 0.605 (0.605) |
| 10 | 0.683 – 0.683 (0.683) | 0.627 – 0.627 (0.627) |
| 12 | 0.736 – 0.736 (0.736) | 0.702 – 0.702 (0.702) |
| 16 | 0.769 – 0.780 (0.780) | 0.796 – 0.807 (0.807) |
| 20 | 0.838 – 0.838 (0.838) | 0.818 – 0.818 (0.818) |
| 24 | 0.873 – 0.873 (0.873) | 0.884 – 0.884 (0.884) |
| 28 | 0.895 – 0.895 (0.895) | 0.917 – 0.917 (0.917) |
| 32 | 0.895 – 0.895 (0.895) | 0.917 – 0.917 (0.917) |
| 40 | 0.895 – 0.895 (0.895) | 0.917 – 0.917 (0.917) |
| 48 | 0.895 – 0.895 (0.895) | 0.917 – 0.917 (0.917) |
| 64 | 0.895 – 0.895 (0.895) | 0.917 – 0.917 (0.917) |
| 80 | 0.895 – 0.895 (0.895) | 0.917 – 0.917 (0.917) |

## 2. How close the cut-offs are (vectors: `cache`, embedding ranking)

| question | k | last passage in | score | first passage out | score | gap | relevant in / out |
|---|---|---|---|---|---|---|---|
| Which edges were declared but never observed at runtime? | 2 | #51 runtime coverage › DepWeaver · Runtime Traffic Coverage — `GoogleCloudPlatform/bank-of-anthos` | 0.45869 | #4 report › 1. Collection Status › Data-layer Edges Observed at Runtime (TCP) | 0.45723 | 0.00146 | true / false |
| 這份報告的主要限制是什麼？ | 2 | #0 report › Microservice Dependency Analysis Report | 0.26197 | #59 docs+code notes | 0.26185 | 0.00012 | false / false |
| Collection status 裡哪個來源失敗或只拿到一部分？ | 2 | #2 report › 1. Collection Status › Kubernetes and Istio Evidence Ledger | 0.29181 | #4 report › 1. Collection Status › Data-layer Edges Observed at Runtime (TCP) | 0.29123 | 0.00057 | true / true |
| 報告跟圖有沒有矛盾的地方？ | 2 | #71 code extraction › 4. Persistence - JPA/ORM markers (entities / repositories: proves DB is really used) | 0.30312 | #79 health check | 0.30303 | 0.00009 | false / false |
| 哪些服務有用到資料庫？證據是什麼？ | 2 | #32 report › 5. Infrastructure Dependencies › Infrastructure dependency: userservice -> postgresql | 0.36036 | #1 report › 1. Collection Status › DeepWiki Evidence Ledger | 0.35867 | 0.00170 | true / false |
| frontend 在叢集裡有幾個 replica？ | 2 | #73 code extraction › 6. Inventory - service directories (dir -> name: greenfield node vocabulary) | 0.32261 | #27 report › 4. Synchronous Dependency Candidates › Candidate: frontend -> transactionhistory (duplicate of above) | 0.32000 | 0.00261 | false / false |
| are there health-check or observability relations between services? | 2 | #60 docs+code notes | 0.41509 | #61 docs+code notes | 0.41336 | 0.00173 | false / false |
| transactionhistory 連的是哪個資料庫？ | 2 | #56 docs+code notes | 0.38160 | #21 report › 4. Synchronous Dependency Candidates › Candidate: frontend -> transactionhistory | 0.38100 | 0.00060 | false / false |
| ledgerwriter 什麼時候會呼叫 balancereader？ | 16 | #12 report › 2. Repository-Documented Components › Component: ledger-db | 0.29049 | #33 report › 5. Infrastructure Dependencies › Infrastructure dependency: ledgerwriter -> postgresql | 0.28886 | 0.00163 | false / false |
| Which edges were declared but never observed at runtime? | 16 | #50 report › 11. Confidence Summary › Overall Report Confidence | 0.32208 | #79 health check | 0.32126 | 0.00082 | false / false |
| 這份報告的主要限制是什麼？ | 16 | #55 docs+code notes | 0.20602 | #38 report › 9. Unresolved Candidates and Unknowns › Unresolved item: Load Generator listening port | 0.20585 | 0.00017 | false / true |
| Collection status 裡哪個來源失敗或只拿到一部分？ | 16 | #42 report › 10. Conflicts and Inconsistencies | 0.21389 | #10 report › 2. Repository-Documented Components › Component: balancereader | 0.21271 | 0.00118 | false / false |
| 報告跟圖有沒有矛盾的地方？ | 16 | #43 report › 11. Confidence Summary › Repository Inventory Confidence | 0.23153 | #62 docs+code notes | 0.22683 | 0.00471 | false / false |
| 哪些服務有用到資料庫？證據是什麼？ | 16 | #53 docs+code notes | 0.32280 | #62 docs+code notes | 0.31973 | 0.00307 | false / false |
| userservice 在系統裡負責什麼？ | 16 | #27 report › 4. Synchronous Dependency Candidates › Candidate: frontend -> transactionhistory (duplicate of above) | 0.25873 | #64 code extraction › 1. Inbound - HTTP endpoints exposed by this service | 0.25830 | 0.00043 | false / false |
| frontend 在叢集裡有幾個 replica？ | 16 | #63 code extraction › Code-Extracted Edge Ledger | 0.28123 | #16 report › 3. Components Observed in the Kubernetes Namespace | 0.28042 | 0.00081 | false / true |
| 有沒有訊息佇列或非同步通訊？ | 16 | #51 runtime coverage › DepWeaver · Runtime Traffic Coverage — `GoogleCloudPlatform/bank-of-anthos` | 0.20882 | #22 report › 4. Synchronous Dependency Candidates › Candidate: frontend -> ledgerwriter | 0.20863 | 0.00020 | false / false |
| which service calls contacts, and what is the evidence? | 16 | #37 report › 9. Unresolved Candidates and Unknowns › Unresolved item: Synchronous call methods and endpoints | 0.39430 | #27 report › 4. Synchronous Dependency Candidates › Candidate: frontend -> transactionhistory (duplicate of above) | 0.39336 | 0.00094 | false / false |
| loadgenerator 是做什麼的？會打哪些服務？ | 16 | #51 runtime coverage › DepWeaver · Runtime Traffic Coverage — `GoogleCloudPlatform/bank-of-anthos` | 0.16876 | #22 report › 4. Synchronous Dependency Candidates › Candidate: frontend -> ledgerwriter | 0.16409 | 0.00467 | false / false |
| are there health-check or observability relations between services? | 16 | #20 report › 4. Synchronous Dependency Candidates › Candidate: frontend -> balancereader | 0.34732 | #75 code extraction › 7. Resolution - env var -> host (from k8s ConfigMap / .env: resolves indirected targets) | 0.34637 | 0.00095 | false / false |
| transactionhistory 連的是哪個資料庫？ | 16 | #53 docs+code notes | 0.29361 | #4 report › 1. Collection Status › Data-layer Edges Observed at Runtime (TCP) | 0.29312 | 0.00049 | false / false |
| how confident is the runtime invocation evidence? | 16 | #60 docs+code notes | 0.42655 | #62 docs+code notes | 0.41982 | 0.00672 | false / false |
| 程式碼抽取找到哪些 HTTP 呼叫點？ | 16 | #78 code extraction › Notes | 0.27900 | #27 report › 4. Synchronous Dependency Candidates › Candidate: frontend -> transactionhistory (duplicate of above) | 0.27691 | 0.00209 | false / false |

Listed: cut-offs where the two passages are within 0.01341 of each other (the larger of the score change seen above and 0.002).

## 3. Swaps that reproduce the 9/21 table (vectors: `cache`)

EMBEDDING rows unlike 9/21 before any swap: 2. Single swaps of two neighbouring passages that bring a row back: 2.

| question | ranks swapped | passages | their scores | gap |
|---|---|---|---|---|
| 這份報告的主要限制是什麼？ | 2 ↔ 3 | #0 report › Microservice Dependency Analysis Report ↔ #59 docs+code notes | 0.26197, 0.26185 | 0.00012 |
| 這份報告的主要限制是什麼？ | 16 ↔ 17 | #55 docs+code notes ↔ #38 report › 9. Unresolved Candidates and Unknowns › Unresolved item: Load Generator listening port | 0.20602, 0.20585 | 0.00017 |

Sets of those swaps after which the whole table equals 9/21:

- 「這份報告的主要限制是什麼？」 ranks 2↔3 + 「這份報告的主要限制是什麼？」 ranks 16↔17: EMBEDDING all 15 rows equal 9/21; RRF all 15 rows equal 9/21 too

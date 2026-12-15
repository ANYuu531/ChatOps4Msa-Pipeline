# Observed / not observed read from the parse: replay on the English questions

| set | English questions | router confident | wrong before | wrong after | changed |
|---|---|---|---|---|---|
| 0914 | 51 | 19 | 0 | 0 | 0 |
| fresh | 30 | 15 | 0 | 0 | 0 |
| calib-en | 127 | 60 | 2 | 0 | 2 |
| hard | 30 | 14 | 0 | 0 | 0 |
| hard2 | 32 | 9 | 0 | 0 | 0 |
| hard3 | 30 | 8 | 0 | 0 | 0 |
| capability | 218 | 92 | 5 | 5 | 0 |
| direction | 136 | 46 | 0 | 0 | 0 |
| parallel | 364 | 95 | 12 | 12 | 0 |
| all | 1018 | 358 | 19 | 17 | 2 |

## Changed routes

- calib-en: observed-edges -> uncovered (right, expected uncovered) | Which dependencies had zero traffic in the run? | UNOBSERVED (parse: zero traffic)
- calib-en: observed-edges -> uncovered (right, expected uncovered) | What dependencies remain untested after the traffic run? | UNOBSERVED (parse: un- untested)

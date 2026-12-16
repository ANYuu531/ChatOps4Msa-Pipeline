# Conformal prediction sets for the router (English questions)

calibration: 181 English questions with a true intent

| rule | cut on the cosine | true intent in the set (calibration) | answers alone: calibration | development | test (hard3) |
|---|---|---|---|---|---|
| today (T/M/H) | 0.51 / 0.10 / 0.80 | – | 94/208 (45%), wrong 0 | 23/62 (37%), wrong 0 | 8/30 (27%), wrong 0 |
| conformal, alpha = 0.20 | 0.524 | 146/181 (81%) | 75/208 (36%), wrong 3 | 21/62 (34%), wrong 3 | 11/30 (37%), wrong 1 |
| conformal, alpha = 0.10 | 0.483 | 164/181 (91%) | 64/208 (31%), wrong 4 | 20/62 (32%), wrong 4 | 10/30 (33%), wrong 1 |
| conformal, alpha = 0.05 | 0.441 | 172/181 (95%) | 44/208 (21%), wrong 5 | 11/62 (18%), wrong 0 | 6/30 (20%), wrong 2 |

Set sizes at alpha = 0.10 (calibration): 0 intents: 24, 1 intents: 65, 2 intents: 25, 3 intents: 48, 4 intents: 25, 5 intents: 16, 6 intents: 4, 7 intents: 1

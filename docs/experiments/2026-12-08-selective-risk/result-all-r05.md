## Today's thresholds (theta = 0)

| batch | n | answered by the router | coverage | wrong | selective risk | 95% upper bound |
|---|---|---|---|---|---|---|
calibration = all: 2026-09-14 (102) [calibration], 2026-11-29 (60) [calibration], 2026-12-07 hard (90) [calibration], 2026-12-08 hard2 (90) [calibration], 2026-12-08 hard3 (90) [test]

| 2026-09-14 (102) | 102 | 36 | 35.3% | 0 | 0.0% | 8.0% |
| 2026-11-29 (60) | 60 | 27 | 45.0% | 0 | 0.0% | 10.5% |
| 2026-12-07 hard (90) | 90 | 35 | 38.9% | 0 | 0.0% | 8.2% |
| 2026-12-08 hard2 (90) | 90 | 30 | 33.3% | 0 | 0.0% | 9.5% |
| 2026-12-08 hard3 (90) | 90 | 27 | 30.0% | 1 | 3.7% | 16.4% |
| calibration, pooled | 342 | 128 | 37.4% | 0 | 0.0% | 2.3% |
| all five | 432 | 155 | 35.9% | 1 | 0.6% | 3.0% |

## Risk-coverage curve (pooled calibration / test)

| theta | T/M/H | cal coverage | cal wrong | cal risk | test coverage | test wrong | test risk |
|---|---|---|---|---|---|---|---|
| +0.15 | 0.66/0.25/0.95 | 4.4% | 0 | 0.0% | 1.1% | 0 | 0.0% |
| +0.10 | 0.61/0.20/0.90 | 12.9% | 0 | 0.0% | 8.9% | 0 | 0.0% |
| +0.08 | 0.59/0.18/0.88 | 16.7% | 0 | 0.0% | 10.0% | 0 | 0.0% |
| +0.06 | 0.57/0.16/0.86 | 19.0% | 0 | 0.0% | 14.4% | 0 | 0.0% |
| +0.04 | 0.55/0.14/0.84 | 24.6% | 0 | 0.0% | 21.1% | 0 | 0.0% |
| +0.02 | 0.53/0.12/0.82 | 31.9% | 0 | 0.0% | 26.7% | 1 | 4.2% |
| +0.00 | 0.51/0.10/0.80 | 37.4% | 0 | 0.0% | 30.0% | 1 | 3.7% |
| -0.02 | 0.49/0.08/0.78 | 43.6% | 5 | 3.4% | 35.6% | 2 | 6.2% |
| -0.04 | 0.47/0.06/0.76 | 50.0% | 12 | 7.0% | 45.6% | 5 | 12.2% |
| -0.06 | 0.45/0.04/0.74 | 58.2% | 24 | 12.1% | 57.8% | 9 | 17.3% |
| -0.08 | 0.43/0.02/0.72 | 71.3% | 41 | 16.8% | 68.9% | 16 | 25.8% |
| -0.10 | 0.41/0.00/0.70 | 86.3% | 68 | 23.1% | 81.1% | 22 | 30.1% |

## Guaranteed risk on the calibration set (r* = 5%, delta = 0.05, grid of 11, Bonferroni)

- chosen theta = +0.0000  (T/M/H = 0.510/0.100/0.800)
- calibration: answered 128/342 (37.4%), wrong 0, risk 0.0%, guaranteed bound 4.1%
- test (hard3): answered 27/90 (30.0%), wrong 1, risk 3.7%, 95% upper bound 16.4%
- today's thresholds on the calibration set: bound 2.3% (no search, single test)

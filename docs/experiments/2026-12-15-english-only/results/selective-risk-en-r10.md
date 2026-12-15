## Today's thresholds (theta = 0)

| batch | n | answered by the router | coverage | wrong | selective risk | 95% upper bound |
|---|---|---|---|---|---|---|
calibration = clean: 2026-09-14 (102) [calibration], 2026-11-29 (60) [calibration], 2026-12-15 English (calib-en) [calibration], 2026-12-07 hard (90) [development], 2026-12-08 hard2 (90) [development], 2026-12-08 hard3 (90) [test]

| 2026-09-14 (102) | 51 | 19 | 37.3% | 0 | 0.0% | 14.6% |
| 2026-11-29 (60) | 30 | 15 | 50.0% | 0 | 0.0% | 18.1% |
| 2026-12-15 English (calib-en) | 127 | 60 | 47.2% | 2 | 3.3% | 10.1% |
| 2026-12-07 hard (90) | 30 | 14 | 46.7% | 0 | 0.0% | 19.3% |
| 2026-12-08 hard2 (90) | 32 | 9 | 28.1% | 0 | 0.0% | 28.3% |
| 2026-12-08 hard3 (90) | 30 | 8 | 26.7% | 0 | 0.0% | 31.2% |
| calibration, pooled | 208 | 94 | 45.2% | 2 | 2.1% | 6.5% |
| all five | 300 | 125 | 41.7% | 2 | 1.6% | 5.0% |

## Risk-coverage curve (pooled calibration / test)

| theta | T/M/H | cal coverage | cal wrong | cal risk | test coverage | test wrong | test risk |
|---|---|---|---|---|---|---|---|
| +0.15 | 0.66/0.25/0.95 | 11.5% | 0 | 0.0% | 3.3% | 0 | 0.0% |
| +0.10 | 0.61/0.20/0.90 | 18.8% | 1 | 2.6% | 10.0% | 0 | 0.0% |
| +0.08 | 0.59/0.18/0.88 | 22.6% | 1 | 2.1% | 10.0% | 0 | 0.0% |
| +0.06 | 0.57/0.16/0.86 | 24.0% | 1 | 2.0% | 13.3% | 0 | 0.0% |
| +0.04 | 0.55/0.14/0.84 | 31.7% | 2 | 3.0% | 23.3% | 0 | 0.0% |
| +0.02 | 0.53/0.12/0.82 | 40.4% | 2 | 2.4% | 26.7% | 0 | 0.0% |
| +0.00 | 0.51/0.10/0.80 | 45.2% | 2 | 2.1% | 26.7% | 0 | 0.0% |
| -0.02 | 0.49/0.08/0.78 | 54.3% | 3 | 2.7% | 36.7% | 1 | 9.1% |
| -0.04 | 0.47/0.06/0.76 | 61.5% | 7 | 5.5% | 50.0% | 3 | 20.0% |
| -0.06 | 0.45/0.04/0.74 | 68.3% | 15 | 10.6% | 70.0% | 5 | 23.8% |
| -0.08 | 0.43/0.02/0.72 | 76.0% | 23 | 14.6% | 73.3% | 6 | 27.3% |
| -0.10 | 0.41/0.00/0.70 | 92.3% | 41 | 21.4% | 80.0% | 7 | 29.2% |

## Guaranteed risk on the calibration set (r* = 10%, delta = 0.05, grid of 11, Bonferroni)

- chosen theta = -0.0200  (T/M/H = 0.490/0.080/0.780)
- calibration: answered 113/208 (54.3%), wrong 3, risk 2.7%, guaranteed bound 9.5%
- test (hard3): answered 11/30 (36.7%), wrong 1, risk 9.1%, 95% upper bound 36.4%
- today's thresholds on the calibration set: bound 6.5% (no search, single test)

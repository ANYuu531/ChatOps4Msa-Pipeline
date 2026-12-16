## Today's thresholds (theta = 0)

| batch | n | answered by the router | coverage | wrong | selective risk | 95% upper bound |
|---|---|---|---|---|---|---|
calibration = clean: 2026-09-14 (102) [calibration], 2026-11-29 (60) [calibration], 2026-12-15 English (calib-en) [calibration], 2026-12-07 hard (90) [development], 2026-12-08 hard2 (90) [development], 2026-12-08 hard3 (90) [test]

| 2026-09-14 (102) | 51 | 19 | 37.3% | 0 | 0.0% | 14.6% |
| 2026-11-29 (60) | 30 | 15 | 50.0% | 0 | 0.0% | 18.1% |
| 2026-12-15 English (calib-en) | 127 | 60 | 47.2% | 0 | 0.0% | 4.9% |
| 2026-12-07 hard (90) | 30 | 14 | 46.7% | 0 | 0.0% | 19.3% |
| 2026-12-08 hard2 (90) | 32 | 9 | 28.1% | 0 | 0.0% | 28.3% |
| 2026-12-08 hard3 (90) | 30 | 8 | 26.7% | 0 | 0.0% | 31.2% |
| calibration, pooled | 208 | 94 | 45.2% | 0 | 0.0% | 3.1% |
| all five | 300 | 125 | 41.7% | 0 | 0.0% | 2.4% |

## Risk-coverage curve (pooled calibration / test)

| theta | T/M/H | cal coverage | cal wrong | cal risk | test coverage | test wrong | test risk |
|---|---|---|---|---|---|---|---|
| +0.15 | 0.66/0.25/0.95 | 11.5% | 0 | 0.0% | 3.3% | 0 | 0.0% |
| +0.10 | 0.61/0.20/0.90 | 18.8% | 0 | 0.0% | 10.0% | 0 | 0.0% |
| +0.08 | 0.59/0.18/0.88 | 22.6% | 0 | 0.0% | 10.0% | 0 | 0.0% |
| +0.06 | 0.57/0.16/0.86 | 24.0% | 0 | 0.0% | 13.3% | 0 | 0.0% |
| +0.04 | 0.55/0.14/0.84 | 31.7% | 0 | 0.0% | 23.3% | 0 | 0.0% |
| +0.02 | 0.53/0.12/0.82 | 40.4% | 0 | 0.0% | 26.7% | 0 | 0.0% |
| +0.00 | 0.51/0.10/0.80 | 45.2% | 0 | 0.0% | 26.7% | 0 | 0.0% |
| -0.02 | 0.49/0.08/0.78 | 54.3% | 0 | 0.0% | 33.3% | 0 | 0.0% |
| -0.04 | 0.47/0.06/0.76 | 61.5% | 4 | 3.1% | 46.7% | 2 | 14.3% |
| -0.06 | 0.45/0.04/0.74 | 68.3% | 12 | 8.5% | 63.3% | 3 | 15.8% |
| -0.08 | 0.43/0.02/0.72 | 76.0% | 20 | 12.7% | 66.7% | 4 | 20.0% |
| -0.10 | 0.41/0.00/0.70 | 92.3% | 38 | 19.8% | 73.3% | 5 | 22.7% |

## Guaranteed risk on the calibration set (r* = 10%, delta = 0.05, grid of 11, Bonferroni)

- chosen theta = -0.0400  (T/M/H = 0.470/0.060/0.760)
- calibration: answered 128/208 (61.5%), wrong 4, risk 3.1%, guaranteed bound 9.6%
- test (hard3): answered 14/30 (46.7%), wrong 2, risk 14.3%, 95% upper bound 38.5%
- today's thresholds on the calibration set: bound 3.1% (no search, single test)

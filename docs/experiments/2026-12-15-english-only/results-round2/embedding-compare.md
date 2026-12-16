# Embedding model: small (the system) against large

| set, model | n | answers alone today | of those wrong | top intent right (graph questions) | answered before the first wrong | answered at <= 5% wrong | final wrong |
|---|---|---|---|---|---|---|---|
| calib-en, small | 127 | 60 (47%) | 0 | 96/109 | 31 | 65 | 1 |
| calib-en, large | 127 | 57 (45%) | 0 | 100/109 | 43 | 69 | 1 |
| en-dev, small | 84 | 38 (45%) | 0 | 56/66 | 12 | 32 | 3 |
| en-dev, large | 84 | 42 (50%) | 0 | 52/66 | 14 | 40 | 3 |

Thresholds are the ones set for small (0.51 / 0.10 / 0.80) in both rows; the two ranking columns do not depend on them.

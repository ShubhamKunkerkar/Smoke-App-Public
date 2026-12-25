# How the craving-detection threshold was chosen


The server decides whether a sentence is a craving. The phone only reads `is_craving`. The decision is made in [similarity.py](../core/voice/src/main/python/similarity.py):

```python
THRESHOLD = 0.47  # best F1 on test_phrases_1000.csv
```

## What the score means

For each transcribed segment, `score_text()` works as follows:

1. **Negation filter.** If the text matches one of the `NEGATION_PATTERNS` regexes (for example "don't want", "quit smoking", "won't smoke", "10 days without nicotine", "skipped … cigarette"), it returns `score = 0.0`, not a craving.
2. **Embed.** It encodes the text with `all-MiniLM-L6-v2` (ONNX, 8-bit quantised, 384-dim, mean-pooled, L2-normalised).
3. **Compare.** It takes the dot product (cosine similarity) with the 80 reference embeddings in [reference_embeddings.json](../core/voice/src/main/python/reference_embeddings.json): **50 `craving`** phrases ("I need a smoke", "Just one puff", "Work is stressing me out, I need a smoke", …) and **30 `not_craving`** phrases ("I kicked the habit", "I fought off the urge", "I'm not lighting up tonight", …).
4. **Anti-craving override.** If the closest `not_craving` phrase scores at least as high as the closest `craving` phrase, it returns `score = 0.0`.
5. **Threshold.** Otherwise `score` is the best craving similarity, and `is_craving = score >= THRESHOLD`.

Steps 1 and 4 run before the threshold, so the threshold only decides cases that already look more like a craving than a non-craving.

## Test data

Two labelled CSVs, each with the columns `text,label,category` (`label` 1 = craving, 0 = not):

| File | Rows | How it was made | Craving categories | Non-craving categories |
|---|---|---|---|---|
| `test_phrases_150.csv` | 75 / 75 | Hand-written, varied wording | direct, slang, stress, habit, urge, tentative, social | hard_negative, negation, everyday |
| `test_phrases_1000.csv` | 500 / 500 | Templates: filler ("Ugh", "Bro", …) × verb ("I'm dying for", "I could go for", …) × object ("a cig", "a vape hit", …) × context ("after dinner", "to calm down", …) | want (200), lets_go (60), ask (50), stress (120), urge (70) | other_want (120), hard_negative (100), negation (130), everyday (150) |

Two categories matter most for the threshold:

- **`hard_negative`** sentences mention smoking without a craving: "My dad smokes too much", "I love smoked salmon", "Holy smokes that was close".
- **`other_want`** sentences use craving grammar for something else: "I'm dying for a nap to calm down", "I so need chocolate tonight".

These are the sentences that push the threshold up.

## The grid search (`find_threshold.py`)

1. Run every phrase in the CSV through the similarity scorer. Save `text,label,score` to `threshold_scores_<n>.csv`.
2. Try every threshold from **0.00 to 1.00 in steps of 0.01**. At each one, predict `score >= t` and compute:
   - precision = TP / (TP + FP), i.e. of the alerts, how many were real
   - recall = TP / (TP + FN), i.e. of the cravings, how many were caught
   - **F1** = 2PR / (P + R)
3. Pick the threshold with the **highest F1**. Report the **stable range**: every threshold whose F1 is within 0.02 of the best.
4. Print every false alarm and missed craving at the best threshold.

Usage: `python find_threshold.py test_phrases_1000.csv`

## Results

These numbers come from re-running the script on the current `similarity.py`, model and reference set:

| Test set | Best threshold | F1 | Precision | Recall | Stable range (F1 within 0.02 of best) |
|---|---|---|---|---|---|
| `test_phrases_1000.csv` | **0.47** | 0.857 | 0.774 | 0.960 | 0.42 – 0.63 |
| `test_phrases_150.csv` | 0.57 | 0.920 | 0.920 | 0.920 | 0.56 – 0.62 |

How F1 changes with the threshold on the 1000-phrase set:

| Threshold | 0.40 | 0.45 | **0.47** | 0.50 | 0.55 | 0.60 | 0.65 |
|---|---|---|---|---|---|---|---|
| Precision | 0.732 | 0.766 | **0.774** | 0.788 | 0.825 | 0.899 | 0.915 |
| Recall | 0.968 | 0.964 | **0.960** | 0.928 | 0.858 | 0.816 | 0.756 |
| F1 | 0.834 | 0.854 | **0.857** | 0.852 | 0.841 | 0.855 | 0.828 |

**Why 0.47.** It has the best F1 on the larger set, and it sits inside that set's wide stable range (0.42 – 0.63). It favours recall: 96% of cravings are caught. The cost is more false alarms, which the notification cooldown in `CravingNotifier` limits.

On the hand-written 150 set, 0.47 gives F1 0.882 (P 0.826, R 0.947). That is below that set's own best of 0.920, and 0.47 is outside its stable range. In practice the F1 curve is fairly flat from 0.45 to 0.60 on both sets. Moving towards **0.57 – 0.60** would cut false alarms considerably (precision 0.899 at 0.60 on the 1000 set) and lose about 14 points of recall. That is a product decision, not something the data settles.

## Where the errors are at 0.47 (1000-phrase set)

| Category | Rows | Wrong | Zeroed by negation or anti-craving | Typical error |
|---|---|---|---|---|
| want | 200 | 0 | 0 | none |
| lets_go | 60 | 3 | 1 | "go vape" scores 0.44–0.47 |
| ask | 50 | 1 | 0 | "Can I bum a vape hit" (0.44) |
| stress | 120 | 6 | 3 | "That exam was brutal, I want a drag" (0.33) |
| urge | 70 | 10 | 10 | every "lighting up" phrase lands closest to the anti-craving reference "I'm not lighting up tonight" and is zeroed |
| other_want | 120 | 45 | 19 | "Seriously I gotta have some fresh air to calm down" (0.64) |
| hard_negative | 100 | 53 | 43 | "Nicotine is really addictive" (0.74), "There's smoke coming from the grill" (0.66) |
| negation | 130 | 38 | 92 | "I'm not having a cig" (0.83): no regex covers "not having" |
| everyday | 150 | 4 | 58 | "I'm so hungry" (0.62) |

Totals: TP 480, FP 140, FN 20, TN 360.

Raising the threshold would not fix most of these errors. Better rules and reference phrases would:

- **Negation regex.** Add `not having`, `don't need`/`don't want` + noun forms, and `said no to`. This alone would remove most of the 38 negation false alarms, which score 0.6 – 0.83.
- **Anti-craving reference.** Reword "I'm not lighting up tonight" (or rely on the regex instead), so it stops absorbing genuine "lighting up" cravings.
- **More `not_craving` references** for third-person and factual statements ("My dad smokes", "Smoking is addictive", "smoke from the grill"), and for "need X to calm down" where X isn't nicotine.

After changing the rules or references, re-run the grid search on both CSVs before changing `THRESHOLD`.


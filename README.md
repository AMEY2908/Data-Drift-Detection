# DataDrift for Android

[![Android](https://github.com/AMEY2908/Data-Drift-Detection/actions/workflows/android.yml/badge.svg)](https://github.com/AMEY2908/Data-Drift-Detection/actions/workflows/android.yml) [![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

**[v1.2.0](https://github.com/AMEY2908/Data-Drift-Detection/tree/v1.2.0) · Kotlin · Jetpack Compose · Android 8.0+**

Compare a baseline CSV with a newer snapshot to find which columns changed, how far they moved and which values drove the shift. DataDrift runs the analysis on your device.

![Midnight theme: Home, Results, Feature details and History](docs/images/midnight.png)

![Vivid theme: the same four screens](docs/images/vivid.png)

[Try the sample](#try-the-sample) · [Read the metrics](#read-the-metrics) · [Validation](#validation) · [Build and test](#build-and-test)

## Try the sample

Tap **Sample** on the home screen. The sample runs separately from your import history. Open **price** to see why it received a High rating.

| Feature | Reference | Current | Expected result |
| --- | --- | --- | --- |
| price | 10 in every row | 100 in every row | High drift · W₁ = 90 |
| age | 20, 25, 30, 35 | Same ages | No drift · W₁ = 0 |
| segment | A, A, B, B | Same proportions | No drift · JS = 0 bits |

To test file selection, copy [reference.csv](samples/reference.csv) and [current.csv](samples/current.csv) to your device. Comparing the reference file with itself should flag zero features.

## Compare your own data

1. Choose the baseline under **Reference** and the newer file under **Current**. Use the swap button if needed. The reference determines column types and numerical bins.
2. Optional: open **Columns** to skip IDs or columns that exist in only one file, and to correct a detected type. Open **Profile** to save the current thresholds and column choices for this kind of data.
3. Tap **Detect drift**. You can cancel while it runs. If some columns exist in only one file, the app lists them and can compare the rest with one tap.
4. Read **What changed** for the main changes in plain words, then search or filter the ranked results. Open a feature to see why it received its rating, with valid and excluded counts. Numerical features show a histogram, cumulative curves, box plots and percentiles. Categorical features show the share of each category. Both show which ranges or categories add most to PSI. Tap a chart for exact values.
5. Open **View analytics** for the severity breakdown, the ten highest drift scores and the trend across saved runs with the same columns.
6. Tap the share button to save or share a PDF report or a CSV table.
7. Open **History** to search, rename, pin or delete past runs, or to compare two of them.

**Settings** saves your theme (System, Light or Dark, shown as Vivid and Midnight), PSI thresholds and in-app alert preferences. Threshold changes apply to future comparisons.

**Privacy and history.** The app saves a summary of each comparison on your device: file names, column names, ratings, scores and reasons. CSV contents are never saved, and history is excluded from Android backups. Up to 200 unpinned runs are kept, and pinned runs stay until you delete them. Reports and shared text contain file, column and category names with summary numbers, never rows. Check the names for sensitive information before sharing.

## Read the metrics

| Metric | Applies to | How to interpret it |
| --- | --- | --- |
| Population Stability Index (PSI) | All columns | Drives severity. Higher scores indicate larger changes in the proportions across bins or categories. |
| Wasserstein distance (W₁) | Numerical | Expresses how far the distribution moved in the column’s original units. |
| Two-sample Kolmogorov–Smirnov (KS) p-value | Numerical | A small value provides evidence against a common distribution. Ties and repeated testing affect interpretation. |
| Jensen–Shannon divergence (JS) | Categorical | Ranges from 0 bits for identical proportions to 1 bit for disjoint category sets. |

Default PSI thresholds are **Low ≥ 0.10**, **Medium ≥ 0.20** and **High ≥ 0.50**. Values below 0.10 show **Stable**. These are configurable heuristics.

A PSI above a threshold counts as drift only when a permutation test shows that random splits of the same rows rarely score as high (5% level per column). Changes in the share of missing or invalid values are tested the same way. Columns with fewer than 100 usable values are marked **Low confidence** because only large changes can be detected. With many columns, expect an occasional false alarm.

Investigate collection methods, missing values and seasonality before drawing conclusions about model performance.

<details>
<summary>Calculation details</summary>

Numerical PSI uses up to ten distinct nearest-rank reference quantile boundaries with separate bins for values below and above the reference range. Categorical PSI uses the union of observed labels. Both distributions use a probability floor of 0.0001 followed by renormalization.

The KS calculation advances both empirical distributions past tied observations together. For sample size products up to 100,000 it uses a continuous-null exact calculation. Larger comparisons use the limiting distribution.

</details>

## Validation

Every pull request builds the app and runs lint and **82 tests**. They cover the statistics, CSV parsing, database upgrades, reports and the view model, and they drive the real app through comparing, history, columns and sharing. One test needs the [UCI Bank Marketing](https://doi.org/10.24432/C5K306) data and is skipped without it.

**False alarms.** On 1,000 generated pairs of unchanged, normally distributed files, a plain PSI threshold flagged 99.7% of pairs with 50 rows and 96.0% with 100 rows. With the permutation test, DataDrift flags 5.6% and 3.2%. It still catches 99.5% of shifts of one standard deviation at 100 rows, but only 84.8% at 50 rows. The [full benchmark](validation/README.md#detection-benchmark) covers more sizes and kinds of change.

**Real data.** This check used the first and last 5,000 records from `bank-full.csv` in their original order.

| Comparison | High | Medium | Low | Stable |
| --- | ---: | ---: | ---: | ---: |
| First 5,000 vs. last 5,000 | 10 | 2 | 0 | 5 |
| First 5,000 vs. themselves | 0 | 0 | 0 | 17 |

All 17 Wasserstein or Jensen–Shannon scores agreed with independent SciPy calculations within an absolute tolerance of 1e-9. This checks numerical agreement. The dataset split has no ground-truth drift labels, so these counts cannot measure detection accuracy.

[Reproduce the comparison and review benchmarks](validation/README.md)

## CSV requirements

- Files that use semicolons or tabs are rejected with an explanation.
- Use UTF-8, comma-separated values and unique, nonempty headers. Names must match after trimming, including capitalization. Column order may differ. Quoted commas, escaped quotes and embedded newlines are supported.
- Each file must fit all limits at once — 100,000 rows, 300,000 cells, 512 columns, 4 million decoded characters and 65,536 characters per field. Rows stay in memory during analysis.
- A column is numerical if at least half of its nonblank reference values parse as finite numbers. Use a decimal point and prefix numeric identifiers with text if they represent categories.
- Blank cells and invalid numerical values are excluded from the score, and a change in their share can be flagged as drift. A column that cannot be compared shows the reason, and the other columns are still analyzed.

## Build and test

Open the repository root in Android Studio. Set Gradle JDK to **21**, install Android SDK Platform **36** and Build Tools **35.0.0**, then sync. The wrapper uses Gradle 8.13 with Android Gradle Plugin 8.10.1. Kotlin and the Compose compiler plugin use 2.2.21.

**Windows PowerShell**

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

**macOS or Linux**

```sh
bash gradlew :app:testDebugUnitTest :app:assembleDebug
```

The first test run downloads an Android image for Robolectric, so it needs an internet connection.

The `fast` build variant has release optimizations and the debug key. Select it under **Build Variants** in Android Studio to judge real speed on a phone.

The standard run skips the banking test unless `BANK_CSV_DIR` is set. See the [validation guide](validation/README.md) for setup.

## Code guide

- [Drift engine](app/src/main/java/com/datadrift/data/engine/DriftEngine.kt) — plain Kotlin calculations and column comparisons.
- [CSV reader](app/src/main/java/com/datadrift/data/util/CsvRows.kt) — parsing, input limits and header validation.
- [DriftViewModel](app/src/main/java/com/datadrift/ui/viewmodel/DriftViewModel.kt) — background analysis, alerts and saving runs.
- [History](app/src/main/java/com/datadrift/data/history) — Room database, repository, run comparison and profiles, supplied by Hilt.
- [Reports](app/src/main/java/com/datadrift/data/report) — PDF and CSV output.
- [Compose screens](app/src/main/java/com/datadrift/ui/screens) — import, results, charts, feature details and settings.

## Roadmap

- Check a chosen folder in the background and notify when a new file drifts
- Read larger files in chunks, beyond 100,000 rows
- Open Excel files and semicolon-separated CSVs
- Use a date column to show when drift started

## License

[MIT](LICENSE) © Amey Verma

## Credits

The app includes subsets of [Manrope](https://github.com/googlefonts/manrope) and [Space Grotesk](https://github.com/floriankarsten/space-grotesk) under the SIL Open Font License. See [licenses](licenses).

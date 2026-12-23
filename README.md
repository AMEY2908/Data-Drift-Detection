# DataDrift for Android

Compare two CSV files on your phone to see which columns changed and by how much. DataDrift calculates the Population Stability Index (PSI) for numerical and categorical features and a two-sample Kolmogorov–Smirnov (KS) p-value for numerical features. Analysis runs on the device.

**v1.1.2** · Kotlin · Jetpack Compose · Android 8.0+

## Try the built-in example

Tap **Run sample** on the home screen. The example holds two columns constant across the datasets and changes the third. It runs separately from your imported data history.

| Feature | Reference | Current | Expected severity |
| --- | --- | --- | --- |
| age | 20, 25, 30, 35 | Same ages | No Drift |
| segment | A, A, B, B | Same segments | No Drift |
| price | 10 in every row | 100 in every row | High |

Open **price** to inspect the metrics and excluded values. **Open Analytics Charts** shows how drift is distributed across features.

## Compare your own data

1. Choose a baseline under **Reference Dataset** and a newer snapshot under **Current Dataset**. Use **Swap files** if you selected them in reverse.
2. Tap **Detect Data Drift**. If the headers differ, check the column names listed for each file. Column order can differ.
3. Inspect flagged features and compare their distributions. A drift alert alone cannot establish a drop in model accuracy.

For a repeatable import test, copy [reference.csv](samples/reference.csv) and [current.csv](samples/current.csv) to your device. Compare the reference file with itself as a control. All three columns should show **No Drift**.

## Input and interpretation

- Use UTF-8 comma-separated files with unique, nonempty headers. Column names must match exactly after trimming. Order may differ. Quoted commas, doubled quotes and embedded newlines are supported.
- Each file is limited to 100,000 data rows, 300,000 cells, 512 columns, 4 million decoded characters and 65,536 characters per field. Rows remain in memory. Smaller samples may be necessary on memory-constrained devices.
- A column is numerical if at least half its nonblank reference values parse as finite numbers. Numeric identifiers may need a text prefix. Blank cells and unusable numeric values are excluded, with counts on the detail screen. An empty usable sample stops analysis. Imported numbers use a decimal point.
- PSI severity starts at 0.10 for Low, 0.20 for Medium and 0.50 for High. These are heuristics. Numerical PSI uses up to ten distinct nearest-rank reference quantile boundaries, with separate underflow and overflow bins. Categorical PSI uses the union of labels. Both apply a probability floor of 0.0001 and renormalize. Small or sparse samples can produce unstable scores.
- The two-sample KS statistic uses sorted arrays and a tie-aware scan. The p-value uses a continuous-null exact calculation for sample size products up to 100,000 and the limiting distribution above that. Interpret cautiously with ties, highly unequal sizes or many simultaneous tests. KS does not determine PSI severity. Drift alone cannot establish model degradation.

## Build and test

Open the repository root in Android Studio. Select JDK 21 for Gradle, install Android SDK Platform 34 and Build Tools 35.0.0, then sync the project. The wrapper uses Gradle 8.13 with Android Gradle Plugin 8.10.1. Kotlin and the Compose compiler plugin both use 2.2.21.

The v1.1.2 debug build passed 26 local unit tests covering the drift engine, CSV parsing, header checks and sample results. Run the same checks from the repository root.

Windows PowerShell

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

macOS or Linux

```sh
bash gradlew :app:testDebugUnitTest :app:assembleDebug
```

[Validation and benchmarks](validation/README.md) describe the independent Python comparison. The statistical engine and DriftResult are plain Kotlin. Android file access, the JVM CSV reader and the Compose app remain platform-specific.

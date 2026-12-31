# Validation

## DataDrift 1.2.0

Download the [UCI Bank Marketing archive](https://archive.ics.uci.edu/static/public/222/bank+marketing.zip) to Downloads. Source authors S. Moro, P. Rita and P. Cortez, [DOI 10.24432/C5K306](https://doi.org/10.24432/C5K306), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). The script converts bank-full.csv to comma-separated UTF-8 and selects the first and last 5,000 data rows. It writes only to the ignored build directory. Run from the project root in PowerShell with SciPy installed.

```powershell
python validation/bank.py "$HOME\Downloads\bank+marketing.zip"
$env:BANK_CSV_DIR = (Resolve-Path build/bank).Path
.\gradlew.bat :app:testDebugUnitTest --rerun-tasks
python validation/check_bank.py
Remove-Item Env:BANK_CSV_DIR
```

The 17 W₁ or JS values matched SciPy within absolute tolerance 1e-9. The categorical comparison squares SciPy’s base-2 Jensen–Shannon distance to obtain divergence. Comparing the baseline with itself flagged no columns. The data files are excluded from Git. Copy both generated files to Android to repeat the comparison manually.

## Earlier validation

Run from the repository root with JDK 17+, the Kotlin 1.9.22 CLI and Python 3.12 in an activated virtual environment. Python packages are only needed for reference comparisons.

```sh
python -m pip install -r validation/requirements.txt
kotlinc app/src/main/java/com/datadrift/data/engine/*.kt app/src/main/java/com/datadrift/data/model/DriftResult.kt app/src/main/java/com/datadrift/data/model/Distribution.kt validation/Probe.kt -include-runtime -d validation/probe.jar
python -m pytest -q validation
java -jar validation/probe.jar bench
```

The 25 reference cases compare the Kotlin statistic with scipy.stats.ks_2samp, small-sample p-values with its exact method, and larger-sample probabilities with scipy.stats.kstwobign.sf at the two-sample scaling. The latter checks the limiting formula rather than SciPy's finite-size correction. NumPy and pandas independently compute both PSI variants. Absolute tolerance is 1e-12 and relative tolerance is 1e-10.

The standalone JVM run passed 13 existing drift tests, 9 new engine and CSV tests and 25 Python comparisons. For 1.1.1, a clean Android debug build succeeded with Gradle 8.13 and JDK 21. All 23 local tests passed, including a sample comparison test. Device behavior remains unverified. Standalone compilation used Kotlin 1.9.22 with JUnit 4.13.2, OpenJDK 21, SciPy 1.17.0, NumPy 2.3.5 and pandas 2.2.3.

## Android 1.1.2

The clean debug build passed all 26 local tests on JDK 21 with Gradle 8.13. Added coverage for reordered columns, mismatched headers and the two bundled demo CSVs. The APK contains both demo files. A separate JVM check verified that a failed run does not request navigation, a successful run opens Results once, and a sample run keeps the upload history intact. The UI still needs device testing.

## Detection benchmark

Each cell is the share of 1,000 generated file pairs flagged at the default thresholds. "PSI only" is the rule used up to 1.2.0. "Current" adds the permutation test and missing-value check. These are synthetic, single-column files and do not measure accuracy on real data.

| Case | Rule | 30 rows | 50 | 100 | 200 | 500 | 1,000 | 5,000 |
|---|---|---:|---:|---:|---:|---:|---:|---:|
| Unchanged normal | PSI only | 99.9% | 99.7% | 96.0% | 70.4% | 4.3% | 0.0% | 0.0% |
| | Current | 3.8% | 5.6% | 3.2% | 5.7% | 4.3% | 0.0% | 0.0% |
| Unchanged categories | PSI only | 83.4% | 64.6% | 30.8% | 4.7% | 0.0% | 0.0% | 0.0% |
| | Current | 4.3% | 4.3% | 4.6% | 4.7% | 0.0% | 0.0% | 0.0% |
| Mean +1 SD | Current | 63.2% | 84.8% | 99.5% | 100.0% | 100.0% | 100.0% | 100.0% |
| Mean +0.5 SD | Current | 16.5% | 25.7% | 46.7% | 87.6% | 100.0% | 100.0% | 100.0% |
| Category 20% to 50% | Current | 36.5% | 69.5% | 95.3% | 100.0% | 100.0% | 100.0% | 100.0% |
| Blank 0% to 20% | Current | 57.5% | 89.4% | 100.0% | 100.0% | 100.0% | 100.0% | 100.0% |

```sh
kotlinc app/src/main/java/com/datadrift/data/engine/*.kt app/src/main/java/com/datadrift/data/model/DriftResult.kt app/src/main/java/com/datadrift/data/model/Distribution.kt validation/Benchmark.kt -include-runtime -d validation/benchmark.jar
java -cp validation/benchmark.jar BenchmarkKt 1000
```

The full run took about eight minutes on a cloud Linux JVM.

## Timing sample

Cloud Linux JVM, AMD EPYC 9V74, seed 123. Two uniformly distributed numerical samples with a 0.01 shift. Median of seven runs after three warmups, calling numerical PSI and KS separately including their sorts. Excludes CSV loading, UI and other features.

| Rows per sample | Median elapsed |
|---:|---:|
| 1,000 | 2.15 ms |
| 10,000 | 6.98 ms |
| 100,000 | 51.09 ms |

These timings describe one host run. Repeat on a target phone before making mobile performance claims.

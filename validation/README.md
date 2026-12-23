# Phase 1 validation

Run from the repository root with JDK 17+, the Kotlin 1.9.22 CLI and Python 3.12 in an activated virtual environment. Python packages are only needed for reference comparisons.

```sh
python -m pip install -r validation/requirements.txt
kotlinc app/src/main/java/com/datadrift/data/engine/DriftEngine.kt app/src/main/java/com/datadrift/data/model/DriftResult.kt validation/Probe.kt -include-runtime -d validation/probe.jar
python -m pytest -q validation
java -jar validation/probe.jar bench
```

The 25 reference cases compare the Kotlin statistic with scipy.stats.ks_2samp, small-sample p-values with its exact method, and larger-sample probabilities with scipy.stats.kstwobign.sf at the two-sample scaling. The latter checks the limiting formula rather than SciPy's finite-size correction. NumPy and pandas independently compute both PSI variants. Absolute tolerance is 1e-12 and relative tolerance is 1e-10.

The standalone JVM run passed 13 existing drift tests, 9 new engine and CSV tests and 25 Python comparisons. For 1.1.1, a clean Android debug build succeeded with Gradle 8.13 and JDK 21. All 23 local tests passed, including a sample comparison test. Device behavior remains unverified. Standalone compilation used Kotlin 1.9.22 with JUnit 4.13.2, OpenJDK 21, SciPy 1.17.0, NumPy 2.3.5 and pandas 2.2.3.

## Android 1.1.2

The clean debug build passed all 26 local tests on JDK 21 with Gradle 8.13. Added coverage for reordered columns, mismatched headers and the two bundled demo CSVs. The APK contains both demo files. A separate JVM check verified that a failed run does not request navigation, a successful run opens Results once, and a sample run keeps the upload history intact. The UI still needs device testing.

## Timing sample

Cloud Linux JVM, AMD EPYC 9V74, seed 123. Two uniformly distributed numerical samples with a 0.01 shift. Median of seven runs after three warmups, calling numerical PSI and KS separately including their sorts. Excludes CSV loading, UI and other features.

| Rows per sample | Median elapsed |
|---:|---:|
| 1,000 | 2.15 ms |
| 10,000 | 6.98 ms |
| 100,000 | 51.09 ms |

These timings describe one host run. Repeat on a target phone before making mobile performance claims.

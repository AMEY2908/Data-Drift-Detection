"""Independent comparison with a Kotlin probe. Run from the repository root."""
import os
import subprocess
import numpy as np
import pandas as pd
import pytest
from scipy.stats import ks_2samp, kstwobign


def psi(a, b):
    counts = pd.crosstab(np.r_[np.zeros(len(a)), np.ones(len(b))], np.r_[a, b])
    p = counts.to_numpy(dtype=float)
    p = (p / p.sum(axis=1, keepdims=True)).clip(min=1e-4)
    x, y = p / p.sum(axis=1, keepdims=True)
    return np.sum((x - y) * np.log(x / y))


def numeric_psi(a, b):
    k = min(10, len(a))
    edges = np.unique(np.sort(a)[np.ceil(np.arange(1, k + 1) * len(a) / k).astype(int) - 1])
    def labels(values):
        return np.where(np.asarray(values) < min(a), -1, np.searchsorted(edges, values))
    # Include empty overflow/underflow bins in normalization.
    hist = np.array([np.bincount(labels(v) + 1, minlength=len(edges) + 2) / len(v) for v in (a,b)])
    hist = np.maximum(1e-4, hist)
    x, y = hist / hist.sum(axis=1, keepdims=True)
    return np.sum((x-y) * np.log(x/y))


def cases():
    rng = np.random.default_rng(18)
    yield [1, 2], [3, 4]
    yield [10]*7, [100]*6
    yield [1, 1, 2], [1, 2, 2]
    yield [0, 0, 0, 1], [-100, 0, 1, 200]
    yield list(range(25)), list(range(25))
    for n, m in [(3,7), (17,31), (64,81), (401,520), (1000,1200)]:
        for shift in [0, .05, .3, 1]:
            yield rng.normal(size=n), rng.normal(size=m) + shift


@pytest.mark.parametrize("a,b", list(cases()))
def test_reference(a,b):
    payload = "|".join(",".join(map(str,v)) for v in (a,b))
    cp = os.environ.get("PROBE_CP", "validation/probe.jar")
    raw = subprocess.check_output(["java","-cp",cp,"ProbeKt"], input=payload+"\n", text=True)
    d,p,score,category = map(float, raw.split(","))
    n,m = len(a),len(b)
    small = n*m <= 100_000
    result = ks_2samp(a,b,method="exact" if small else "asymp")
    expected = result.pvalue if small else kstwobign.sf(result.statistic*np.sqrt(n*m/(n+m)))
    np.testing.assert_allclose([d,p,score,category],
                               [result.statistic,expected,numeric_psi(a,b),psi(a,b)],
                               atol=1e-12,rtol=1e-10)

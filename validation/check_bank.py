"""Compare the Android JVM test run with independent SciPy calculations."""
import csv
from collections import Counter
from pathlib import Path
from xml.etree import ElementTree
from scipy.spatial.distance import jensenshannon
from scipy.stats import wasserstein_distance

def read(name):
    with Path('build/bank',name+'.csv').open(encoding='utf8') as f:
        return list(csv.DictReader(f))

a,b=read('reference'),read('current')
xml=next(Path('app/build/test-results/testDebugUnitTest').glob('*PhaseTwoTest.xml'))
lines=ElementTree.parse(xml).findtext('system-out').splitlines()
report={}
for line in lines:
    if not line.startswith('BANK '):
        continue
    _,key,psi,rest=line.split(' ',3)
    severity,score=rest.rsplit(' ',1)
    left,right=([r[key] for r in group] for group in (a,b))
    try:
        x,y=list(map(float,left)),list(map(float,right))
    except ValueError:
        keys=sorted(set(left+right))
        p,q=Counter(left),Counter(right)
        expected=jensenshannon([p[k] for k in keys],[q[k] for k in keys],base=2)**2
    else:
        expected=wasserstein_distance(x,y)
    assert abs(expected-float(score)) < 1e-9,(key,expected,score)
    report[key]=severity
assert set(report)==set(a[0])
print(Counter(report.values()))

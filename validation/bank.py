"""Convert the UCI Bank Marketing archive to two small CSVs for local testing."""
import csv, io, sys, zipfile
from pathlib import Path
with zipfile.ZipFile(sys.argv[1]) as z, zipfile.ZipFile(io.BytesIO(z.read('bank.zip'))) as b:
    rows=list(csv.reader(io.StringIO(b.read('bank-full.csv').decode('utf8')),delimiter=';'))
assert len(rows)==45212 and len(rows[0])==17
out=Path('build/bank')
out.mkdir(parents=True,exist_ok=True)
for name,group in [('reference',rows[1:5001]),('current',rows[-5000:])]:
    with (out/(name+'.csv')).open('w',encoding='utf8',newline='') as f:
        csv.writer(f).writerows([rows[0]]+group)

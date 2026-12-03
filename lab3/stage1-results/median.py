import csv
import statistics
import sys
from collections import defaultdict

rows = defaultdict(list)
for path in sys.argv[1:]:
    with open(path) as f:
        for r in csv.DictReader(f):
            if r["phase"] == "measure":
                rows[(r["impl"], int(r["threads"]), int(r["param"]), r["query"])].append(int(r["us"]) / 1000)

print("impl,threads,param,query,runs,median_ms,min_ms,max_ms")
for k in sorted(rows):
    v = rows[k]
    print(f"{k[0]},{k[1]},{k[2]},{k[3]},{len(v)},{statistics.median(v):.1f},{min(v):.1f},{max(v):.1f}")

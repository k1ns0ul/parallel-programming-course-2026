import datetime
import os
import random
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
JAVA_DIR = os.path.join(HERE, "..", "student-java")
OUT = os.path.join(HERE, "raw")
JAVA = "/opt/homebrew/opt/openjdk@26/bin/java"

QUERIES = "1,2,6,11"
FORKS = 3
WARMUP = 4
RUNS = 7
THREADS = [1, 2, 4, 8, 10, 20]
PARAMS = [1, 2, 4, 8, 16, 32]


def jobs():
    out = []
    for f in range(1, FORKS + 1):
        out.append((f"speed-seq-1-0-f{f}.csv", ["stage1.bench.Bench", "../data", QUERIES, WARMUP, RUNS, "seq"]))
        for t in THREADS:
            for impl, p in (("pool", 0), ("pool", 1), ("fj", 1)):
                out.append((f"speed-{impl}-{t}-{p}-f{f}.csv",
                            ["stage1.bench.Bench", "../data", QUERIES, WARMUP, RUNS, impl, t, p]))
        for p in PARAMS:
            for impl in ("pool", "fj"):
                out.append((f"param-{impl}-10-{p}-f{f}.csv",
                            ["stage1.bench.Bench", "../data", "1,6", WARMUP, RUNS, impl, 10, p]))
        for q in (1, 2, 6):
            for impl, t, p in (("pool", 10, 0), ("pool", 10, 1), ("fj", 10, 1)):
                out.append((f"work-q{q}-{impl}-{t}-{p}-f{f}.csv",
                            ["stage1.bench.WorkBench", "../data", q, WARMUP, RUNS, impl, t, p,
                             os.path.join(OUT, f"timeline-q{q}-{impl}-{t}-{p}-f{f}.csv")]))
        for v in ("limit", "offer"):
            for q in (1, 6):
                out.append((f"seqbench-{v}-q{q}-f{f}.txt", ["stage1.bench.SeqBench", "../data", v, q, 9]))
    return out


def state():
    load = subprocess.run(["sysctl", "-n", "vm.loadavg"], capture_output=True, text=True).stdout.strip()
    batt = subprocess.run(["pmset", "-g", "batt"], capture_output=True, text=True).stdout.splitlines()
    return f"load {load} | {batt[1].strip() if len(batt) > 1 else ''}"


def main():
    os.makedirs(OUT, exist_ok=True)
    for name in os.listdir(OUT):
        os.remove(os.path.join(OUT, name))
    subprocess.run(["./build.sh"], cwd=JAVA_DIR, check=True, stdout=subprocess.DEVNULL)
    with open(os.path.join(OUT, "first-flights.csv"), "w") as f:
        subprocess.run([JAVA, "-cp", "out", "stage1.bench.FirstFlights", "../data", "1", "2", "6", "11"],
                       cwd=JAVA_DIR, check=True, stdout=f)
    todo = jobs()
    random.Random(42).shuffle(todo)
    with open(os.path.join(OUT, "load.log"), "a") as log:
        for i, (name, cmd) in enumerate(todo, 1):
            log.write(f"{datetime.datetime.now():%H:%M:%S} {i}/{len(todo)} {name} {state()}\n")
            log.flush()
            with open(os.path.join(OUT, name), "w") as f:
                subprocess.run([JAVA, "-Xmx2g", "-cp", "out"] + [str(x) for x in cmd], cwd=JAVA_DIR, check=True, stdout=f)
        log.write(f"{datetime.datetime.now():%H:%M:%S} done {state()}\n")
    with open(os.path.join(OUT, "done"), "w") as f:
        f.write(f"{datetime.datetime.now()}\n")


if __name__ == "__main__":
    sys.exit(main())

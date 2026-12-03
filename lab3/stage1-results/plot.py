import csv
import glob
import os
import re
import statistics
import sys
from collections import defaultdict

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt

HERE = os.path.dirname(os.path.abspath(__file__))
RAW = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "raw")
OUT = sys.argv[2] if len(sys.argv) > 2 else os.path.join(HERE, "plots")

LABELS = {("pool", 0): "пул, поровну", ("pool", 1): "пул, кусок 1", ("fj", 1): "Fork/Join, порог 1"}


def bench_medians(pattern):
    samples = defaultdict(list)
    for path in glob.glob(os.path.join(RAW, pattern)):
        with open(path) as f:
            for r in csv.DictReader(f):
                if r["phase"] == "measure":
                    samples[(r["impl"], int(r["threads"]), int(r["param"]), r["query"])].append(int(r["us"]) / 1000)
    return {k: (statistics.median(v), min(v), max(v), len(v)) for k, v in samples.items()}


def write_medians(medians, path):
    with open(path, "w") as f:
        f.write("impl,threads,param,query,runs,median_ms,min_ms,max_ms\n")
        for k in sorted(medians):
            m, lo, hi, n = medians[k]
            f.write(f"{k[0]},{k[1]},{k[2]},{k[3]},{n},{m:.1f},{lo:.1f},{hi:.1f}\n")


def speedup_plots(speed):
    queries = sorted({k[3] for k in speed}, key=lambda q: int(q[1:]))
    for query in queries:
        base = speed.get(("seq", 1, 0, query))
        if base is None:
            continue
        fig, ax = plt.subplots(figsize=(6, 4.5))
        top = 1
        for (impl, param), label in LABELS.items():
            points = sorted((k[1], base[0] / v[0]) for k, v in speed.items()
                            if k[0] == impl and k[2] == param and k[3] == query)
            if points:
                xs, ys = zip(*points)
                ax.plot(xs, ys, marker="o", label=label)
                top = max(top, max(xs))
        ax.plot([1, top], [1, top], linestyle="--", color="gray", label="идеал y = x")
        ax.set_xlabel("потоки")
        ax.set_ylabel("ускорение относительно seq")
        ax.set_title(f"{query}: ускорение, seq = {base[0]:.0f} мс")
        ax.grid(alpha=0.3)
        ax.legend()
        fig.tight_layout()
        fig.savefig(os.path.join(OUT, f"speedup-{query}.png"), dpi=130)
        plt.close(fig)


def param_plots(param):
    for query in sorted({k[3] for k in param}, key=lambda q: int(q[1:])):
        fig, ax = plt.subplots(figsize=(6, 4.5))
        for impl, label in (("pool", "пул, размер куска"), ("fj", "Fork/Join, порог")):
            points = sorted((k[2], v[0]) for k, v in param.items() if k[0] == impl and k[3] == query)
            if points:
                xs, ys = zip(*points)
                ax.plot(xs, ys, marker="o", label=label)
        ax.set_xscale("log", base=2)
        ax.set_xlabel("размер задачи (первых рейсов)")
        ax.set_ylabel("время запроса, мс")
        ax.set_title(f"{query}: время от размера задачи, 10 потоков")
        ax.grid(alpha=0.3)
        ax.legend()
        fig.tight_layout()
        fig.savefig(os.path.join(OUT, f"param-{query}.png"), dpi=130)
        plt.close(fig)


def median_fork(pattern):
    runs = []
    for path in glob.glob(os.path.join(RAW, pattern)):
        with open(path) as f:
            rows = list(csv.DictReader(f))
        if rows:
            runs.append((int(rows[0]["wall_us"]), path, rows))
    if not runs:
        return None
    runs.sort()
    return runs[len(runs) // 2]


def fastest(speed, query):
    candidates = [(v[0], impl, param) for (impl, threads, param, q), v in speed.items()
                  if threads == 10 and q == query and (impl, param) in (("pool", 1), ("fj", 1))]
    return min(candidates)[1:] if candidates else ("pool", 1)


def work_plots(speed):
    for path in glob.glob(os.path.join(RAW, "work-q*-pool-10-0-f1.csv")):
        q = re.search(r"work-q(\d+)-", path).group(1)
        query = f"Q{q}"
        impl, param = fastest(speed, query)
        versions = [("pool", 0), (impl, param)]
        fig, axes = plt.subplots(2, 2, figsize=(11, 7), sharey="row")
        for col, (v_impl, v_param) in enumerate(versions):
            picked = median_fork(f"work-q{q}-{v_impl}-10-{v_param}-f*.csv")
            if picked is None:
                continue
            wall, _, rows = picked
            names = [str(i + 1) for i in range(len(rows))]
            axes[0][col].bar(names, [int(r["busy_us"]) / 1000 for r in rows])
            axes[0][col].axhline(wall / 1000, color="red", linestyle="--", label=f"стенное время {wall / 1000:.0f} мс")
            axes[0][col].set_title(f"{LABELS[(v_impl, v_param)]}")
            axes[0][col].legend()
            axes[1][col].bar(names, [int(r["scanned"]) / 1e6 for r in rows], color="tab:orange")
            axes[1][col].set_xlabel("поток")
        axes[0][0].set_ylabel("время работы, мс")
        axes[1][0].set_ylabel("просмотрено рейсов, млн")
        fig.suptitle(f"{query}: работа каждого потока, 10 потоков (JVM с медианным временем)")
        fig.tight_layout()
        fig.savefig(os.path.join(OUT, f"work-{query}.png"), dpi=130)
        plt.close(fig)


def timeline_plots():
    for path in glob.glob(os.path.join(RAW, "timeline-q*-f1.csv")):
        name = os.path.basename(path)[len("timeline-"):-len("-f1.csv")]
        pattern = os.path.join(RAW, f"timeline-{name}-f*.csv")
        runs = []
        for candidate in glob.glob(pattern):
            with open(candidate) as f:
                rows = list(csv.DictReader(f))
            if rows:
                runs.append((max(int(r["start_us"]) + int(r["busy_us"]) for r in rows), rows))
        runs.sort(key=lambda run: run[0])
        end, rows = runs[len(runs) // 2]
        threads = sorted({r["thread"] for r in rows})
        fig, ax = plt.subplots(figsize=(10, 4.5))
        for y, thread in enumerate(threads):
            for r in rows:
                if r["thread"] == thread:
                    start = int(r["start_us"]) / 1000
                    busy = int(r["busy_us"]) / 1000
                    ax.barh(y, busy, left=start, edgecolor="black", linewidth=0.3)
                    if busy > 8:
                        ax.text(start + busy / 2, y, r["first_start"], ha="center", va="center", fontsize=7)
        ax.set_yticks(range(len(threads)), [str(i + 1) for i in range(len(threads))])
        ax.set_xlabel("мс от начала запроса")
        ax.set_ylabel("поток")
        ax.set_title(f"таймлайн задач: {name}, конец {end / 1000:.0f} мс (числа — номер первого рейса)")
        fig.tight_layout()
        fig.savefig(os.path.join(OUT, f"timeline-{name}.png"), dpi=130)
        plt.close(fig)


def main():
    os.makedirs(OUT, exist_ok=True)
    speed = bench_medians("speed-*.csv")
    param = bench_medians("param-*.csv")
    write_medians(speed, os.path.join(OUT, "medians-speed.csv"))
    write_medians(param, os.path.join(OUT, "medians-param.csv"))
    speedup_plots(speed)
    param_plots(param)
    work_plots(speed)
    timeline_plots()
    print("plots in", OUT)


if __name__ == "__main__":
    main()

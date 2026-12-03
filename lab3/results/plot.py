import csv
import glob
import os
import statistics
import sys
from collections import defaultdict

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt

HERE = os.path.dirname(os.path.abspath(__file__))
RAW = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, "raw")
OUT = sys.argv[2] if len(sys.argv) > 2 else os.path.join(HERE, "plots")

VERSIONS = {
    ("pool", 1): ("Пул, кусок 1", "#257de0", "o"),
    ("fj", 1): ("Fork/Join, порог 1", "#f47230", "s"),
    ("pool", 0): ("Пул, поровну", "#00b894", "^"),
}
PARAM_VERSIONS = {
    "pool": ("Пул, размер куска", "#257de0", "o"),
    "fj": ("Fork/Join, порог", "#f47230", "s"),
}
INK = "#333333"
GRID = "#e5e5e5"

plt.rcParams.update({
    "font.size": 11,
    "axes.edgecolor": "#999999",
    "axes.labelcolor": INK,
    "axes.titlecolor": INK,
    "xtick.color": INK,
    "ytick.color": INK,
    "axes.spines.top": False,
    "axes.spines.right": False,
    "legend.frameon": False,
})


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


def style(ax):
    ax.grid(axis="y", color=GRID, linewidth=0.8)
    ax.set_axisbelow(True)


def speedup_plots(speed):
    queries = sorted({k[3] for k in speed}, key=lambda q: int(q[1:]))
    for query in queries:
        base = speed.get(("seq", 1, 0, query))
        if base is None:
            continue
        fig, ax = plt.subplots(figsize=(8, 4.5))
        threads = sorted({k[1] for k in speed if k[0] != "seq" and k[3] == query})
        ax.plot([1, threads[-1]], [1, threads[-1]], linestyle="--", color="#9c9c9c", linewidth=1.5, label="Идеальное ускорение")
        for (impl, param), (label, color, marker) in VERSIONS.items():
            points = sorted((k[1], base[0] / v[0]) for k, v in speed.items()
                            if k[0] == impl and k[2] == param and k[3] == query)
            if points:
                xs, ys = zip(*points)
                ax.plot(xs, ys, marker=marker, markersize=7, linewidth=2, color=color, label=label)
        ax.set_xticks(threads)
        ax.set_ylim(0, threads[-1] + 1)
        ax.set_xlabel("Число потоков")
        ax.set_ylabel("Ускорение относительно seq")
        ax.set_title(f"{query}: ускорение, seq = {base[0]:.0f} мс")
        style(ax)
        ax.legend(loc="upper left")
        fig.tight_layout()
        fig.savefig(os.path.join(OUT, f"stage1-speedup-{query.lower()}.png"), dpi=150)
        plt.close(fig)


def param_plot(param):
    queries = sorted({k[3] for k in param}, key=lambda q: int(q[1:]))
    fig, axes = plt.subplots(1, len(queries), figsize=(6 * len(queries), 4.5))
    if len(queries) == 1:
        axes = [axes]
    for ax, query in zip(axes, queries):
        for impl, (label, color, marker) in PARAM_VERSIONS.items():
            points = sorted((k[2], v) for k, v in param.items() if k[0] == impl and k[3] == query)
            if not points:
                continue
            xs = [p[0] for p in points]
            med = [p[1][0] for p in points]
            low = [p[1][0] - p[1][1] for p in points]
            high = [p[1][2] - p[1][0] for p in points]
            ax.errorbar(xs, med, yerr=[low, high], marker=marker, markersize=7, linewidth=2,
                        capsize=4, color=color, label=label)
            ax.set_xticks(xs, [str(x) for x in xs])
        ax.set_xscale("log", base=2)
        ax.set_xticks([1, 2, 4, 8, 16, 32], ["1", "2", "4", "8", "16", "32"])
        ax.minorticks_off()
        ax.set_ylim(bottom=0)
        ax.set_xlabel("Размер задачи, первых рейсов (лог. шкала)")
        ax.set_ylabel("Время запроса, мс")
        ax.set_title(f"{query}, 10 потоков")
        style(ax)
        ax.legend(loc="upper left")
    fig.suptitle("Время от размера задачи: медиана и разброс min–max", color=INK)
    fig.tight_layout()
    fig.savefig(os.path.join(OUT, "stage1-threshold.png"), dpi=150)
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
    runs.sort(key=lambda run: run[0])
    return runs[len(runs) // 2]


def fastest(speed, query):
    candidates = [(v[0], impl, param) for (impl, threads, param, q), v in speed.items()
                  if threads == 10 and q == query and (impl, param) in (("pool", 1), ("fj", 1))]
    return min(candidates)[1:] if candidates else ("pool", 1)


def work_plot(speed, query):
    q = query[1:]
    versions = [(("pool", 0), "Простая версия"), (fastest(speed, query), "Самая быстрая версия")]
    fig, axes = plt.subplots(1, 2, figsize=(12, 4.5), sharey=True)
    top = 0
    for ax, (version, role) in zip(axes, versions):
        picked = median_fork(f"work-q{q}-{version[0]}-10-{version[1]}-f*.csv")
        if picked is None:
            continue
        wall, _, rows = picked
        label, color, _ = VERSIONS[version]
        names = [str(i + 1) for i in range(len(rows))]
        ax.bar(names, [int(r["busy_us"]) / 1000 for r in rows], color=color, width=0.7)
        ax.axhline(wall / 1000, color=INK, linestyle="--", linewidth=1.2)
        ax.text(-0.4, wall / 1000 * 1.02, f"время запроса {wall / 1000:.0f} мс", color=INK, va="bottom", fontsize=10)
        ax.set_title(f"{role}\n{label}")
        ax.set_xlabel("Поток")
        style(ax)
        top = max(top, wall / 1000)
    axes[0].set_ylim(0, top * 1.15)
    axes[0].set_ylabel("Время работы потока, мс")
    fig.suptitle(f"{query}: работа каждого потока, 10 потоков", color=INK)
    fig.tight_layout()
    fig.savefig(os.path.join(OUT, f"stage1-work-{query.lower()}.png"), dpi=150)
    plt.close(fig)


def main():
    os.makedirs(OUT, exist_ok=True)
    speed = bench_medians("speed-*.csv")
    param = bench_medians("param-*.csv")
    write_medians(speed, os.path.join(OUT, "medians-speed.csv"))
    write_medians(param, os.path.join(OUT, "medians-param.csv"))
    speedup_plots(speed)
    param_plot(param)
    work_plot(speed, "Q1")
    print("plots in", OUT)


if __name__ == "__main__":
    main()

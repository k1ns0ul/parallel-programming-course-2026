package stage1.bench;

import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import stage1.data.Data;
import stage1.data.Query;
import stage1.search.Result;
import stage1.search.Search;
import stage1.search.Searches;
import stage1.search.Work;

public final class WorkBench {
    public static void main(String[] args) throws Exception {
        if (args.length < 5) {
            System.err.println("usage: WorkBench <data-dir> <query> <warmup> <runs> <impl> [threads] [param] [timeline-csv]");
            System.exit(2);
        }
        Path dir = Path.of(args[0]);
        Data data = Data.load(dir);
        Expected expected = new Expected(dir);
        Query query = data.queries.get(Integer.parseInt(args[1]) - 1);
        int warmup = Integer.parseInt(args[2]);
        int runs = Integer.parseInt(args[3]);
        String impl = args[4];
        String threads = args.length > 5 ? args[5] : "1";
        String param = args.length > 6 ? args[6] : "0";
        Work.enable();
        List<Map<String, List<Work.Task>>> tasksPerRun = new ArrayList<>();
        long[] wallNanos = new long[runs];
        try (Search search = Searches.create(data, args, 4)) {
            for (int run = 0; run < warmup; run++) {
                expected.check(query, search.run(query));
            }
            for (int run = 0; run < runs; run++) {
                Work.reset();
                long startNanos = System.nanoTime();
                Result result = search.run(query);
                wallNanos[run] = System.nanoTime() - startNanos;
                expected.check(query, result);
                Map<String, List<Work.Task>> tasks = Work.snapshot();
                long routesByThreads = tasks.values().stream().flatMap(List::stream).mapToLong(Work.Task::routes).sum();
                if (routesByThreads != result.count()) {
                    throw new IllegalStateException("routes by threads " + routesByThreads + " != count " + result.count());
                }
                tasksPerRun.add(tasks);
            }
        }
        long[] sorted = wallNanos.clone();
        Arrays.sort(sorted);
        long median = sorted[runs / 2];
        int pick = 0;
        for (int run = 1; run < runs; run++) {
            if (Math.abs(wallNanos[run] - median) < Math.abs(wallNanos[pick] - median)) {
                pick = run;
            }
        }
        System.out.println("impl,threads,param,query,run,wall_us,median_wall_us,thread,tasks,routes,scanned,busy_us");
        for (Map.Entry<String, List<Work.Task>> entry : tasksPerRun.get(pick).entrySet()) {
            long routes = 0;
            long scanned = 0;
            long busyNanos = 0;
            for (Work.Task task : entry.getValue()) {
                routes += task.routes();
                busyNanos += task.busyNanos();
                for (int first = task.start(); first < task.end(); first++) {
                    scanned += Work.scanned(data, query, first);
                }
            }
            System.out.printf("%s,%s,%s,%s,%d,%d,%d,%s,%d,%d,%d,%d%n", impl, threads, param, query.name(), pick + 1,
                    wallNanos[pick] / 1_000, median / 1_000, entry.getKey(), entry.getValue().size(), routes, scanned,
                    busyNanos / 1_000);
        }
        if (args.length > 7) {
            int firstStart = data.firstFlightsStart(query);
            try (PrintWriter timeline = new PrintWriter(Files.newBufferedWriter(Path.of(args[7])))) {
                timeline.println("impl,threads,param,query,thread,first_start,first_end,routes,start_us,busy_us");
                for (Map.Entry<String, List<Work.Task>> entry : tasksPerRun.get(pick).entrySet()) {
                    for (Work.Task task : entry.getValue()) {
                        timeline.printf("%s,%s,%s,%s,%s,%d,%d,%d,%d,%d%n", impl, threads, param, query.name(), entry.getKey(),
                                task.start() - firstStart, task.end() - firstStart, task.routes(), task.startedNanos() / 1_000, task.busyNanos() / 1_000);
                    }
                }
            }
        }
    }
}

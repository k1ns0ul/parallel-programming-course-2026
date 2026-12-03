package stage1.search;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import stage1.data.Data;
import stage1.data.Query;

public final class Work {
    public record Task(int start, int end, long routes, long startedNanos, long busyNanos) {
    }

    private static volatile boolean enabled;
    private static volatile long runStartNanos;
    private static final Map<String, List<Task>> tasksByThread = new ConcurrentHashMap<>();

    private Work() {
    }

    public static void enable() {
        enabled = true;
    }

    public static void reset() {
        tasksByThread.clear();
        runStartNanos = System.nanoTime();
    }

    public static long scan(Data data, Query query, int start, int end, Top10 top) {
        if (!enabled) {
            return Routes.scan(data, query, start, end, top);
        }
        long startNanos = System.nanoTime();
        long routes = Routes.scan(data, query, start, end, top);
        long busyNanos = System.nanoTime() - startNanos;
        List<Task> tasks = tasksByThread.computeIfAbsent(Thread.currentThread().getName(), name -> new ArrayList<>());
        synchronized (tasks) {
            tasks.add(new Task(start, end, routes, startNanos - runStartNanos, busyNanos));
        }
        return routes;
    }

    public static Map<String, List<Task>> snapshot() {
        Map<String, List<Task>> copy = new TreeMap<>();
        tasksByThread.forEach((thread, tasks) -> {
            synchronized (tasks) {
                copy.put(thread, new ArrayList<>(tasks));
            }
        });
        return copy;
    }

    public static long scanned(Data data, Query query, int first) {
        var flights = data.byFrom;
        int airportB = flights.to[first];
        if (airportB == query.to()) {
            return 1;
        }
        long scanned = 1;
        int arrivalAtB = flights.arrival[first];
        int secondEnd = flights.transferEnd(airportB, arrivalAtB);
        for (int second = flights.transferStart(airportB, arrivalAtB); second < secondEnd; second++) {
            scanned++;
            int airportC = flights.to[second];
            if (airportC == query.from() || airportC == query.to()) {
                continue;
            }
            int arrivalAtC = flights.arrival[second];
            scanned += flights.transferEnd(airportC, arrivalAtC) - flights.transferStart(airportC, arrivalAtC);
        }
        return scanned;
    }
}

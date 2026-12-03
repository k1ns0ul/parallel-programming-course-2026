package stage1.explore;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import stage1.data.Flights;
import stage1.data.Index;
import stage1.data.Query;

public final class CountRoutes {
    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args.length > 0 ? args[0] : "../data");
        String mode = args.length > 1 ? args[1] : "pair";
        Flights flights = Flights.load(dir.resolve("schedule.bin"));
        long startNanos = System.nanoTime();
        Index byFrom = Index.byFrom(flights);
        long byFromDoneNanos = System.nanoTime();
        Index byPair = mode.equals("scan") ? null : Index.byPair(flights);
        long byPairDoneNanos = System.nanoTime();
        System.out.printf("index by from: %d ms, by pair: %d ms%n", (byFromDoneNanos - startNanos) / 1_000_000,
                (byPairDoneNanos - byFromDoneNanos) / 1_000_000);
        Map<String, Long> expected = new HashMap<>();
        for (String line : Files.readAllLines(dir.resolve("expected-stage1.txt"))) {
            if (line.startsWith("Q")) {
                expected.put(line.split(" ")[0], Long.parseLong(line.substring(line.indexOf("count=") + 6)));
            }
        }
        List<Query> queries = Query.read(dir.resolve("queries.txt"), flights);
        int limit = args.length > 2 ? Integer.parseInt(args[2]) : queries.size();
        int runs = args.length > 3 ? Integer.parseInt(args[3]) : 1;
        int matched = 0;
        for (Query query : queries.subList(0, limit)) {
            long count = 0;
            long[] times = new long[runs];
            for (int run = 0; run < runs; run++) {
                long runStartNanos = System.nanoTime();
                count = switch (mode) {
                    case "pair" -> withPair(flights, byFrom, byPair, query);
                    case "walk" -> withPairWalk(flights, byFrom, byPair, query);
                    default -> withScan(byFrom, query);
                };
                times[run] = (System.nanoTime() - runStartNanos) / 1_000_000;
            }
            Arrays.sort(times);
            long ms = times[runs / 2];
            boolean same = count == expected.get(query.name());
            if (same) {
                matched++;
            }
            System.out.printf("%s count=%d ms=%d %s%n", query.header(), count, ms, same ? "" : "WRONG");
        }
        System.out.printf("counts match: %d/%d%n", matched, limit);
    }

    static long withPair(Flights flights, Index byFrom, Index byPair, Query query) {
        int from = query.from(), to = query.to(), airports = flights.airportCount;
        long count = 0;
        int firstEnd = byFrom.firstAtOrAfter(from, query.lastDeparture() + 1);
        for (int first = byFrom.firstAtOrAfter(from, query.firstDeparture()); first < firstEnd; first++) {
            int airportB = byFrom.to[first];
            if (airportB == to) {
                count++;
                continue;
            }
            int arrivalAtB = byFrom.arrival[first];
            int pairBTo = airportB * airports + to;
            count += byPair.transferEnd(pairBTo, arrivalAtB) - byPair.transferStart(pairBTo, arrivalAtB);
            int secondEnd = byFrom.transferEnd(airportB, arrivalAtB);
            for (int second = byFrom.transferStart(airportB, arrivalAtB); second < secondEnd; second++) {
                int airportC = byFrom.to[second];
                if (airportC == from || airportC == to) {
                    continue;
                }
                int arrivalAtC = byFrom.arrival[second];
                int pairCTo = airportC * airports + to;
                count += byPair.transferEnd(pairCTo, arrivalAtC) - byPair.transferStart(pairCTo, arrivalAtC);
            }
        }
        return count;
    }

    static long cheapest;

    static long withPairWalk(Flights flights, Index byFrom, Index byPair, Query query) {
        int from = query.from(), to = query.to(), airports = flights.airportCount;
        long count = 0;
        long best = Long.MAX_VALUE;
        int firstEnd = byFrom.firstAtOrAfter(from, query.lastDeparture() + 1);
        for (int first = byFrom.firstAtOrAfter(from, query.firstDeparture()); first < firstEnd; first++) {
            int airportB = byFrom.to[first];
            int price1 = byFrom.price[first];
            if (airportB == to) {
                count++;
                best = Math.min(best, price1);
                continue;
            }
            int arrivalAtB = byFrom.arrival[first];
            int pairBTo = airportB * airports + to;
            int lastEnd = byPair.transferEnd(pairBTo, arrivalAtB);
            for (int last = byPair.transferStart(pairBTo, arrivalAtB); last < lastEnd; last++) {
                count++;
                best = Math.min(best, price1 + byPair.price[last]);
            }
            int secondEnd = byFrom.transferEnd(airportB, arrivalAtB);
            for (int second = byFrom.transferStart(airportB, arrivalAtB); second < secondEnd; second++) {
                int airportC = byFrom.to[second];
                if (airportC == from || airportC == to) {
                    continue;
                }
                int price2 = price1 + byFrom.price[second];
                int arrivalAtC = byFrom.arrival[second];
                int pairCTo = airportC * airports + to;
                int thirdEnd = byPair.transferEnd(pairCTo, arrivalAtC);
                for (int third = byPair.transferStart(pairCTo, arrivalAtC); third < thirdEnd; third++) {
                    count++;
                    best = Math.min(best, price2 + byPair.price[third]);
                }
            }
        }
        cheapest = best;
        return count;
    }

    static long withScan(Index byFrom, Query query) {
        int from = query.from(), to = query.to();
        long count = 0;
        int firstEnd = byFrom.firstAtOrAfter(from, query.lastDeparture() + 1);
        for (int first = byFrom.firstAtOrAfter(from, query.firstDeparture()); first < firstEnd; first++) {
            int airportB = byFrom.to[first];
            if (airportB == to) {
                count++;
                continue;
            }
            int arrivalAtB = byFrom.arrival[first];
            int secondEnd = byFrom.transferEnd(airportB, arrivalAtB);
            for (int second = byFrom.transferStart(airportB, arrivalAtB); second < secondEnd; second++) {
                int airportC = byFrom.to[second];
                if (airportC == to) {
                    count++;
                    continue;
                }
                if (airportC == from) {
                    continue;
                }
                int arrivalAtC = byFrom.arrival[second];
                int thirdEnd = byFrom.transferEnd(airportC, arrivalAtC);
                for (int third = byFrom.transferStart(airportC, arrivalAtC); third < thirdEnd; third++) {
                    if (byFrom.to[third] == to) {
                        count++;
                    }
                }
            }
        }
        return count;
    }
}

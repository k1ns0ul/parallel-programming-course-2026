package stage1.check;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import stage1.data.Flights;
import stage1.data.Query;
import stage1.data.Rules;

public final class CheckRules {
    public static void main(String[] args) throws Exception {
        tiny();
        real(Path.of(args.length > 0 ? args[0] : "../data"));
    }

    static void tiny() {
        String[] codes = {"AAA", "BBB", "CCC", "DDD", "EEE"};
        int aaa = 0, bbb = 1, ccc = 2, ddd = 3, eee = 4;
        Flights flights = new Flights(
                new int[] {1500, 1679, 1680, 1681, 1980, 1981, 2800, 1439, 2880, 1700, 1700, 1700, 1900, 1900, 2700, 2990, 2000, 1440, 2879, 1500, 1700, 1900, 1900, 2100},
                new int[] {1620, 1780, 1800, 1800, 2100, 2100, 2900, 1500, 2950, 1800, 1800, 1800, 2000, 2000, 2840, 3100, 2100, 1540, 2990, 1600, 1800, 2000, 2000, 2200},
                new int[] {aaa, bbb, bbb, bbb, bbb, bbb, aaa, aaa, aaa, ccc, bbb, bbb, aaa, ccc, aaa, bbb, bbb, aaa, aaa, aaa, ddd, ccc, ccc, eee},
                new int[] {bbb, ddd, ddd, ddd, ddd, ddd, ddd, ddd, ddd, ddd, ccc, aaa, ddd, ddd, bbb, ddd, ddd, ddd, ddd, ddd, ccc, ddd, eee, ddd},
                new int[] {100, 10, 20, 30, 40, 50, 60, 70, 80, 90, 5, 15, 25, 35, 45, 55, 65, 75, 85, 95, 6, 7, 8, 9},
                codes);
        Query query = new Query("T", "AAA", "DDD", aaa, ddd, 1);
        Object[][] cases = {
                {"direct, dep 2800 is day 1", new int[] {6}, true},
                {"direct, dep 1439 is day 0", new int[] {7}, false},
                {"direct, dep 2880 is day 2", new int[] {8}, false},
                {"direct, dep 1440 is day 1", new int[] {17}, true},
                {"direct, dep 2879 is day 1", new int[] {18}, true},
                {"first flight from BBB", new int[] {16}, false},
                {"transfer 59 min", new int[] {0, 1}, false},
                {"transfer 60 min", new int[] {0, 2}, true},
                {"transfer 61 min", new int[] {0, 3}, true},
                {"transfer 360 min", new int[] {0, 4}, true},
                {"transfer 361 min", new int[] {0, 5}, false},
                {"second flight from another airport", new int[] {0, 9}, false},
                {"last flight not to TO", new int[] {0, 10}, false},
                {"three flights AAA-BBB-CCC-DDD", new int[] {0, 10, 13}, true},
                {"three flights AAA-BBB-AAA-DDD", new int[] {0, 11, 12}, false},
                {"three flights AAA-DDD-CCC-DDD", new int[] {19, 20, 21}, false},
                {"transfer over midnight", new int[] {14, 15}, true},
                {"four flights AAA-BBB-CCC-EEE-DDD", new int[] {0, 10, 22, 23}, false},
        };
        int passed = 0;
        for (Object[] testCase : cases) {
            boolean got = Rules.valid(flights, query, (int[]) testCase[1]);
            boolean want = (Boolean) testCase[2];
            System.out.printf("  %-34s want %-5s got %-5s%s%n", testCase[0], want, got, got == want ? "" : "  WRONG");
            if (got == want) {
                passed++;
            }
        }
        System.out.printf("tiny schedule cases: %d/%d%n", passed, cases.length);
    }

    static void real(Path dir) throws Exception {
        long startNanos = System.nanoTime();
        Flights flights = Flights.load(dir.resolve("schedule.bin"));
        long loadMs = (System.nanoTime() - startNanos) / 1_000_000;
        System.out.printf("flights %d, airports %d, loaded in %d ms%n", flights.flightCount, flights.airportCount, loadMs);
        int toItself = 0;
        for (int flight = 0; flight < flights.flightCount; flight++) {
            if (flights.from[flight] == flights.to[flight]) {
                toItself++;
            }
        }
        System.out.printf("flights from an airport to itself: %d%n", toItself);
        List<Query> queries = Query.read(dir.resolve("queries.txt"), flights);
        int routes = 0, valid = 0, neighbourPairs = 0, inOrder = 0;
        Query query = null;
        int[] previous = null;
        for (String line : Files.readAllLines(dir.resolve("expected-stage1.txt"))) {
            if (line.isBlank()) {
                continue;
            }
            if (line.startsWith("Q")) {
                String header = line.substring(0, line.indexOf(" count="));
                query = queries.stream().filter(candidate -> candidate.header().equals(header)).findFirst().orElseThrow();
                previous = null;
                continue;
            }
            String[] parts = line.trim().split("\\s+");
            int[] route = Arrays.stream(parts[2].split("-")).mapToInt(Integer::parseInt).toArray();
            routes++;
            if (Rules.valid(flights, query, route) && Rules.price(flights, route) == Integer.parseInt(parts[0])
                    && Rules.minutes(flights, route) == Integer.parseInt(parts[1])) {
                valid++;
            }
            if (previous != null) {
                neighbourPairs++;
                if (Rules.compare(flights, previous, route) < 0) {
                    inOrder++;
                }
            }
            previous = route;
        }
        System.out.printf("reference routes valid, same price and minutes: %d/%d%n", valid, routes);
        System.out.printf("neighbour reference routes in our order: %d/%d%n", inOrder, neighbourPairs);
    }
}

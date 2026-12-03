package stage1.bench;

import java.nio.file.Path;
import java.util.Arrays;
import stage1.data.Data;
import stage1.data.Index;
import stage1.data.Query;
import stage1.search.Routes;
import stage1.search.Top10;

public final class SeqBench {
    public static void main(String[] args) throws Exception {
        Data data = Data.load(Path.of(args[0]));
        String variant = args[1];
        Query query = data.queries.get(Integer.parseInt(args[2]) - 1);
        int runs = args.length > 3 ? Integer.parseInt(args[3]) : 9;
        int start = data.firstFlightsStart(query);
        int end = data.firstFlightsEnd(query);
        long[] ms = new long[runs];
        long count = 0;
        for (int run = 0; run < runs; run++) {
            Top10 top = new Top10();
            long startNanos = System.nanoTime();
            count = switch (variant) {
                case "limit" -> Routes.scan(data, query, start, end, top);
                case "offer" -> scanWithoutLimit(data, query, start, end, top);
                case "inline" -> scanWithIf(data, query, start, end, top);
                default -> throw new IllegalArgumentException(variant);
            };
            ms[run] = (System.nanoTime() - startNanos) / 1_000_000;
        }
        Arrays.sort(ms);
        System.out.printf("%-6s %s count=%d median %d ms (min %d, max %d)%n", variant, query.header(), count, ms[runs / 2], ms[0], ms[runs - 1]);
    }

    static long scanWithoutLimit(Data data, Query query, int start, int end, Top10 top) {
        Index flights = data.byFrom;
        int from = query.from();
        int to = query.to();
        long count = 0;
        for (int first = start; first < end; first++) {
            int airportB = flights.to[first];
            int price1 = flights.price[first];
            int departure = flights.departure[first];
            int id1 = flights.flightId[first];
            if (airportB == to) {
                count++;
                top.offer(price1, flights.arrival[first] - departure, id1, -1, -1);
                continue;
            }
            int arrivalAtB = flights.arrival[first];
            int secondEnd = flights.transferEnd(airportB, arrivalAtB);
            for (int second = flights.transferStart(airportB, arrivalAtB); second < secondEnd; second++) {
                int airportC = flights.to[second];
                if (airportC == from) {
                    continue;
                }
                int price2 = price1 + flights.price[second];
                int id2 = flights.flightId[second];
                if (airportC == to) {
                    count++;
                    top.offer(price2, flights.arrival[second] - departure, id1, id2, -1);
                    continue;
                }
                int arrivalAtC = flights.arrival[second];
                int thirdEnd = flights.transferEnd(airportC, arrivalAtC);
                int third = Routes.nextFlightTo(flights.to, flights.transferStart(airportC, arrivalAtC), thirdEnd, to);
                for (; third < thirdEnd; third = Routes.nextFlightTo(flights.to, third + 1, thirdEnd, to)) {
                    count++;
                    top.offer(price2 + flights.price[third], flights.arrival[third] - departure, id1, id2, flights.flightId[third]);
                }
            }
        }
        return count;
    }

    static long scanWithIf(Data data, Query query, int start, int end, Top10 top) {
        Index flights = data.byFrom;
        int from = query.from();
        int to = query.to();
        long count = 0;
        for (int first = start; first < end; first++) {
            int airportB = flights.to[first];
            int price1 = flights.price[first];
            int departure = flights.departure[first];
            int id1 = flights.flightId[first];
            if (airportB == to) {
                count++;
                if (price1 <= top.priceLimit()) {
                    top.offer(price1, flights.arrival[first] - departure, id1, -1, -1);
                }
                continue;
            }
            int arrivalAtB = flights.arrival[first];
            int secondEnd = flights.transferEnd(airportB, arrivalAtB);
            for (int second = flights.transferStart(airportB, arrivalAtB); second < secondEnd; second++) {
                int airportC = flights.to[second];
                if (airportC == from) {
                    continue;
                }
                int price2 = price1 + flights.price[second];
                int id2 = flights.flightId[second];
                if (airportC == to) {
                    count++;
                    if (price2 <= top.priceLimit()) {
                        top.offer(price2, flights.arrival[second] - departure, id1, id2, -1);
                    }
                    continue;
                }
                int arrivalAtC = flights.arrival[second];
                int thirdEnd = flights.transferEnd(airportC, arrivalAtC);
                for (int third = flights.transferStart(airportC, arrivalAtC); third < thirdEnd; third++) {
                    if (flights.to[third] != to) {
                        continue;
                    }
                    count++;
                    int price3 = price2 + flights.price[third];
                    if (price3 <= top.priceLimit()) {
                        top.offer(price3, flights.arrival[third] - departure, id1, id2, flights.flightId[third]);
                    }
                }
            }
        }
        return count;
    }
}

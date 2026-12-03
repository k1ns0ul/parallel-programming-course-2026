package stage1.search;

import stage1.data.Data;
import stage1.data.Index;
import stage1.data.Query;

public final class Routes {
    private Routes() {
    }

    public static int nextFlightTo(int[] destinations, int position, int end, int airport) {
        while (position < end && destinations[position] != airport) {
            position++;
        }
        return position;
    }

    public static long scan(Data data, Query query, int start, int end, Top10 top) {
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
                int third = nextFlightTo(flights.to, flights.transferStart(airportC, arrivalAtC), thirdEnd, to);
                for (; third < thirdEnd; third = nextFlightTo(flights.to, third + 1, thirdEnd, to)) {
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

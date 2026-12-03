package stage1.data;

import java.util.Arrays;

public final class Rules {
    public static final int MINUTES_PER_DAY = 1440;
    public static final int MIN_TRANSFER = 60;
    public static final int MAX_TRANSFER = 360;

    private Rules() {
    }

    public static boolean valid(Flights flights, Query query, int[] route) {
        if (route.length < 1 || route.length > 3) {
            return false;
        }
        int first = route[0];
        if (flights.from[first] != query.from() || flights.departure[first] < query.firstDeparture()
                || flights.departure[first] > query.lastDeparture()) {
            return false;
        }
        for (int leg = 1; leg < route.length; leg++) {
            int previous = route[leg - 1];
            int next = route[leg];
            int wait = flights.departure[next] - flights.arrival[previous];
            if (flights.from[next] != flights.to[previous] || wait < MIN_TRANSFER || wait > MAX_TRANSFER) {
                return false;
            }
        }
        int last = route[route.length - 1];
        if (flights.to[last] != query.to()) {
            return false;
        }
        int[] visited = new int[route.length + 1];
        visited[0] = flights.from[first];
        for (int leg = 0; leg < route.length; leg++) {
            visited[leg + 1] = flights.to[route[leg]];
        }
        for (int i = 0; i < visited.length; i++) {
            for (int j = i + 1; j < visited.length; j++) {
                if (visited[i] == visited[j]) {
                    return false;
                }
            }
        }
        return true;
    }

    public static int price(Flights flights, int[] route) {
        int sum = 0;
        for (int flight : route) {
            sum += flights.price[flight];
        }
        return sum;
    }

    public static int minutes(Flights flights, int[] route) {
        return flights.arrival[route[route.length - 1]] - flights.departure[route[0]];
    }

    public static int compare(Flights flights, int[] routeA, int[] routeB) {
        int byPrice = Integer.compare(price(flights, routeA), price(flights, routeB));
        if (byPrice != 0) {
            return byPrice;
        }
        int byMinutes = Integer.compare(minutes(flights, routeA), minutes(flights, routeB));
        if (byMinutes != 0) {
            return byMinutes;
        }
        return Arrays.compare(routeA, routeB);
    }
}

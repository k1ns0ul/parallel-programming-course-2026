package stage1.data;

import java.util.Arrays;
import java.util.function.IntUnaryOperator;

public final class Index {
    public final int[] groupStart;
    public final int[] flightId, departure, arrival, to, price;

    private Index(Flights flights, int groupCount, IntUnaryOperator groupOf) {
        int flightCount = flights.flightCount;
        groupStart = new int[groupCount + 1];
        for (int flight = 0; flight < flightCount; flight++) {
            groupStart[groupOf.applyAsInt(flight) + 1]++;
        }
        for (int group = 0; group < groupCount; group++) {
            groupStart[group + 1] += groupStart[group];
        }
        int[] nextFree = Arrays.copyOf(groupStart, groupCount);
        long[] sortKeys = new long[flightCount];
        for (int flight = 0; flight < flightCount; flight++) {
            int group = groupOf.applyAsInt(flight);
            sortKeys[nextFree[group]++] = ((long) flights.departure[flight] << 32) | flight;
        }
        for (int group = 0; group < groupCount; group++) {
            Arrays.sort(sortKeys, groupStart[group], groupStart[group + 1]);
        }
        flightId = new int[flightCount];
        departure = new int[flightCount];
        arrival = new int[flightCount];
        to = new int[flightCount];
        price = new int[flightCount];
        for (int position = 0; position < flightCount; position++) {
            int flight = (int) sortKeys[position];
            flightId[position] = flight;
            departure[position] = flights.departure[flight];
            arrival[position] = flights.arrival[flight];
            to[position] = flights.to[flight];
            price[position] = flights.price[flight];
        }
    }

    public static Index byFrom(Flights flights) {
        return new Index(flights, flights.airportCount, flight -> flights.from[flight]);
    }

    public static Index byPair(Flights flights) {
        int airports = flights.airportCount;
        return new Index(flights, airports * airports, flight -> flights.from[flight] * airports + flights.to[flight]);
    }

    public int transferStart(int group, int arrivalTime) {
        return firstAtOrAfter(group, arrivalTime + Rules.MIN_TRANSFER);
    }

    public int transferEnd(int group, int arrivalTime) {
        return firstAtOrAfter(group, arrivalTime + Rules.MAX_TRANSFER + 1);
    }

    public int firstAtOrAfter(int group, int time) {
        int low = groupStart[group];
        int high = groupStart[group + 1];
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (departure[middle] < time) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        return low;
    }
}

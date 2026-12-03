package stage1.data;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import lab3.Schedule;

public final class Flights {
    public final int flightCount;
    public final int airportCount;
    public final int[] departure, arrival, from, to, price;
    private final String[] codes;
    private final Map<String, Integer> airportByCode = new HashMap<>();

    public Flights(int[] departure, int[] arrival, int[] from, int[] to, int[] price, String[] codes) {
        this.flightCount = departure.length;
        this.airportCount = codes.length;
        this.departure = departure;
        this.arrival = arrival;
        this.from = from;
        this.to = to;
        this.price = price;
        this.codes = codes;
        for (int airport = 0; airport < codes.length; airport++) {
            airportByCode.put(codes[airport], airport);
        }
    }

    public static Flights load(Path file) throws IOException {
        Schedule schedule = Schedule.open(file);
        int flightCount = schedule.nFlights;
        int[] departure = new int[flightCount];
        int[] arrival = new int[flightCount];
        int[] from = new int[flightCount];
        int[] to = new int[flightCount];
        int[] price = new int[flightCount];
        for (int flight = 0; flight < flightCount; flight++) {
            departure[flight] = schedule.dep(flight);
            arrival[flight] = schedule.arr(flight);
            from[flight] = schedule.from(flight);
            to[flight] = schedule.to(flight);
            price[flight] = schedule.price(flight);
        }
        String[] codes = new String[schedule.nAirports];
        for (int airport = 0; airport < codes.length; airport++) {
            codes[airport] = schedule.airportCode(airport);
        }
        return new Flights(departure, arrival, from, to, price, codes);
    }

    public int airport(String code) {
        Integer airport = airportByCode.get(code);
        if (airport == null) {
            throw new IllegalArgumentException("unknown airport " + code);
        }
        return airport;
    }

    public String code(int airport) {
        return codes[airport];
    }
}

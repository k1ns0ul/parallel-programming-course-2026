package stage1.data;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public final class Data {
    public final int airportCount;
    public final Index byFrom;
    public final List<Query> queries;

    private Data(Flights flights, List<Query> queries) {
        airportCount = flights.airportCount;
        byFrom = Index.byFrom(flights);
        this.queries = queries;
    }

    public static Data load(Path dir) throws IOException {
        Flights flights = Flights.load(dir.resolve("schedule.bin"));
        return new Data(flights, Query.read(dir.resolve("queries.txt"), flights));
    }

    public int firstFlightsStart(Query query) {
        return byFrom.firstAtOrAfter(query.from(), query.firstDeparture());
    }

    public int firstFlightsEnd(Query query) {
        return byFrom.firstAtOrAfter(query.from(), query.lastDeparture() + 1);
    }
}

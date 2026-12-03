package stage1.bench;

import java.nio.file.Path;
import stage1.data.Data;
import stage1.data.Query;
import stage1.search.Routes;
import stage1.search.Top10;
import stage1.search.Work;

public final class FirstFlights {
    public static void main(String[] args) throws Exception {
        Data data = Data.load(Path.of(args[0]));
        System.out.println("query,position,flight,to,routes,scanned");
        for (int arg = 1; arg < args.length; arg++) {
            Query query = data.queries.get(Integer.parseInt(args[arg]) - 1);
            int start = data.firstFlightsStart(query);
            int end = data.firstFlightsEnd(query);
            for (int first = start; first < end; first++) {
                long routes = Routes.scan(data, query, first, first + 1, new Top10());
                System.out.printf("%s,%d,%d,%d,%d,%d%n", query.name(), first - start, data.byFrom.flightId[first],
                        data.byFrom.to[first], routes, Work.scanned(data, query, first));
            }
        }
    }
}

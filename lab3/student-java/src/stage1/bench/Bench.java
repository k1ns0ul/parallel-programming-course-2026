package stage1.bench;

import java.nio.file.Path;
import stage1.data.Data;
import stage1.data.Query;
import stage1.search.Result;
import stage1.search.Search;
import stage1.search.Searches;

public final class Bench {
    public static void main(String[] args) throws Exception {
        if (args.length < 5) {
            System.err.println("usage: Bench <data-dir> <queries, e.g. 1,2,6,11> <warmup> <runs> <impl> [threads] [param]");
            System.exit(2);
        }
        Path dir = Path.of(args[0]);
        String[] queryNumbers = args[1].split(",");
        int warmup = Integer.parseInt(args[2]);
        int runs = Integer.parseInt(args[3]);
        String impl = args[4];
        String threads = args.length > 5 ? args[5] : "1";
        String param = args.length > 6 ? args[6] : "0";
        Data data = Data.load(dir);
        Expected expected = new Expected(dir);
        System.out.println("impl,threads,param,query,phase,run,us");
        try (Search search = Searches.create(data, args, 4)) {
            for (String number : queryNumbers) {
                Query query = data.queries.get(Integer.parseInt(number.trim()) - 1);
                for (int run = 0; run < warmup + runs; run++) {
                    long startNanos = System.nanoTime();
                    Result result = search.run(query);
                    long us = (System.nanoTime() - startNanos) / 1_000;
                    expected.check(query, result);
                    String phase = run < warmup ? "warmup" : "measure";
                    System.out.printf("%s,%s,%s,%s,%s,%d,%d%n", impl, threads, param, query.name(), phase, run + 1, us);
                }
            }
        }
    }
}

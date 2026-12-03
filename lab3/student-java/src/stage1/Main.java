package stage1;

import java.nio.file.Path;
import stage1.data.Data;
import stage1.data.Query;
import stage1.search.Result;
import stage1.search.Search;
import stage1.search.Searches;

public final class Main {
    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("usage: Main <data-dir> seq | pool <threads> <chunk> | fj <threads> <threshold>");
            System.exit(2);
        }
        Data data = Data.load(Path.of(args[0]));
        try (Search search = Searches.create(data, args, 1)) {
            StringBuilder output = new StringBuilder();
            for (Query query : data.queries) {
                long startNanos = System.nanoTime();
                Result result = search.run(query);
                long ms = (System.nanoTime() - startNanos) / 1_000_000;
                output.append(query.header()).append(" count=").append(result.count()).append(" ms=").append(ms).append('\n');
                for (int place = 0; place < result.top().size(); place++) {
                    output.append(result.top().line(place)).append('\n');
                }
            }
            System.out.print(output);
        }
    }
}

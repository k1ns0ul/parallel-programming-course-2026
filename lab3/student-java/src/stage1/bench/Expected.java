package stage1.bench;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import stage1.data.Query;
import stage1.search.Result;

final class Expected {
    private final Map<String, Long> counts = new HashMap<>();
    private final Map<String, List<String>> tops = new HashMap<>();

    Expected(Path dir) throws IOException {
        String queryName = null;
        for (String line : Files.readAllLines(dir.resolve("expected-stage1.txt"))) {
            if (line.isBlank()) {
                continue;
            }
            if (line.startsWith("Q")) {
                queryName = line.split(" ")[0];
                counts.put(queryName, Long.parseLong(line.substring(line.indexOf("count=") + 6).split(" ")[0]));
                tops.put(queryName, new ArrayList<>());
            } else {
                tops.get(queryName).add(line.trim());
            }
        }
    }

    void check(Query query, Result result) {
        String name = query.name();
        if (result.count() != counts.get(name)) {
            throw new IllegalStateException(name + ": count " + result.count() + ", expected " + counts.get(name));
        }
        List<String> expectedLines = tops.get(name);
        if (result.top().size() != expectedLines.size()) {
            throw new IllegalStateException(name + ": top size " + result.top().size());
        }
        for (int place = 0; place < expectedLines.size(); place++) {
            String line = result.top().line(place).trim();
            if (!line.equals(expectedLines.get(place))) {
                throw new IllegalStateException(name + ": top line " + (place + 1) + " is " + line);
            }
        }
    }
}

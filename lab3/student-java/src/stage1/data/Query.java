package stage1.data;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public record Query(String name, String fromCode, String toCode, int from, int to, int day) {
    public int firstDeparture() {
        return day * Rules.MINUTES_PER_DAY;
    }

    public int lastDeparture() {
        return day * Rules.MINUTES_PER_DAY + Rules.MINUTES_PER_DAY - 1;
    }

    public String header() {
        return name + " " + fromCode + " " + toCode + " " + day;
    }

    public static List<Query> read(Path file, Flights flights) throws IOException {
        List<Query> queries = new ArrayList<>();
        for (String line : Files.readAllLines(file)) {
            if (line.isBlank()) {
                continue;
            }
            String[] parts = line.trim().split("\\s+");
            String name = "Q" + (queries.size() + 1);
            queries.add(new Query(name, parts[0], parts[1], flights.airport(parts[0]), flights.airport(parts[1]), Integer.parseInt(parts[2])));
        }
        return queries;
    }
}

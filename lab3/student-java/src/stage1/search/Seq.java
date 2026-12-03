package stage1.search;

import stage1.data.Data;
import stage1.data.Query;

public final class Seq implements Search {
    private final Data data;

    public Seq(Data data) {
        this.data = data;
    }

    @Override
    public Result run(Query query) {
        Top10 top = new Top10();
        long count = Work.scan(data, query, data.firstFlightsStart(query), data.firstFlightsEnd(query), top);
        return new Result(count, top);
    }
}

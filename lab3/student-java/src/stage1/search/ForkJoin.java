package stage1.search;

import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;
import stage1.data.Data;
import stage1.data.Query;

public final class ForkJoin implements Search {
    private final Data data;
    private final int threshold;
    private final ForkJoinPool pool;

    public ForkJoin(Data data, int threads, int threshold) {
        this.data = data;
        this.threshold = Math.max(1, threshold);
        this.pool = new ForkJoinPool(threads);
    }

    @Override
    public Result run(Query query) {
        return pool.invoke(new RangeTask(query, data.firstFlightsStart(query), data.firstFlightsEnd(query)));
    }

    private final class RangeTask extends RecursiveTask<Result> {
        private final Query query;
        private final int start;
        private final int end;

        RangeTask(Query query, int start, int end) {
            this.query = query;
            this.start = start;
            this.end = end;
        }

        @Override
        protected Result compute() {
            if (end - start <= threshold) {
                Top10 top = new Top10();
                long count = Work.scan(data, query, start, end, top);
                return new Result(count, top);
            }
            int middle = (start + end) >>> 1;
            RangeTask leftTask = new RangeTask(query, start, middle);
            leftTask.fork();
            Result right = new RangeTask(query, middle, end).compute();
            Result left = leftTask.join();
            Top10 top = new Top10();
            top.addAll(left.top());
            top.addAll(right.top());
            return new Result(left.count() + right.count(), top);
        }
    }

    @Override
    public void close() {
        pool.shutdown();
    }
}

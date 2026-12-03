package stage1.search;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import stage1.data.Data;
import stage1.data.Query;

public final class Pool implements Search {
    private final Data data;
    private final int threads;
    private final int chunkSize;
    private final ExecutorService executor;

    public Pool(Data data, int threads, int chunkSize) {
        this.data = data;
        this.threads = threads;
        this.chunkSize = chunkSize;
        this.executor = Executors.newFixedThreadPool(threads);
    }

    @Override
    public Result run(Query query) {
        int start = data.firstFlightsStart(query);
        int end = data.firstFlightsEnd(query);
        int step = chunkSize > 0 ? chunkSize : Math.max(1, (end - start + threads - 1) / threads);
        List<Future<Result>> chunks = new ArrayList<>();
        for (int chunkStart = start; chunkStart < end; chunkStart += step) {
            int taskStart = chunkStart;
            int taskEnd = Math.min(end, chunkStart + step);
            chunks.add(executor.submit(() -> {
                Top10 top = new Top10();
                long count = Work.scan(data, query, taskStart, taskEnd, top);
                return new Result(count, top);
            }));
        }
        long count = 0;
        Top10 top = new Top10();
        for (Future<Result> chunk : chunks) {
            Result result = waitFor(chunk);
            count += result.count();
            top.addAll(result.top());
        }
        return new Result(count, top);
    }

    private static Result waitFor(Future<Result> chunk) {
        try {
            return chunk.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (ExecutionException e) {
            throw new IllegalStateException(e.getCause());
        }
    }

    @Override
    public void close() {
        executor.shutdown();
        try {
            executor.awaitTermination(1, TimeUnit.MINUTES);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

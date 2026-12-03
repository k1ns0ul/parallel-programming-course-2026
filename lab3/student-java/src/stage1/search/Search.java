package stage1.search;

import stage1.data.Query;

public interface Search extends AutoCloseable {
    Result run(Query query);

    @Override
    default void close() {
    }
}

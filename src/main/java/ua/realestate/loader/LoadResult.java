package ua.realestate.loader;

import java.util.List;
import java.util.Objects;

public record LoadResult(int readCount, int addedCount, List<RejectedRecord> rejected) {

    public LoadResult {
        Objects.requireNonNull(rejected, "rejected must not be null");
        rejected = List.copyOf(rejected);
    }
}

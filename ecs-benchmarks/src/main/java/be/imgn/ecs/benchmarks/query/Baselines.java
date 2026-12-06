package be.imgn.ecs.benchmarks.query;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.EnumMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/// The baselines of `QueryBenchmark`, per pattern, handed over by [QueryBaselines] when the engine is built.
@Singleton
final class Baselines {
    private final Map<Pattern, Counting[]> byPattern = new EnumMap<>(Pattern.class);

    @Inject
    Baselines() {}

    void set(Pattern pattern, Counting accessor, Counting field, Counting idiomatic) {
        byPattern.put(pattern, new Counting[] {accessor, field, idiomatic});
    }

    Counting accessor(Pattern pattern) {
        return get(pattern)[0];
    }

    Counting field(Pattern pattern) {
        return get(pattern)[1];
    }

    Counting idiomatic(Pattern pattern) {
        return get(pattern)[2];
    }

    private Counting[] get(Pattern pattern) {
        @Nullable Counting[] baselines = byPattern.get(pattern);
        if (baselines == null) {
            throw new IllegalStateException("The engine is not built");
        }
        return baselines;
    }
}

package be.imgn.ecs.benchmarks.querylookup;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import org.jspecify.annotations.Nullable;

/// The baselines of `QueryLookupBenchmark`, handed over by [LookupBaselines] when the engine is built.
@Singleton
final class Baselines {
    private @Nullable AllTables all;
    private @Nullable CountBaseline count;
    private @Nullable ContainsBaseline contains;
    private @Nullable IdiomaticBaseline idiomatic;
    private int[] components = {};

    @Inject
    Baselines() {}

    void set(
            AllTables all,
            CountBaseline count,
            ContainsBaseline contains,
            IdiomaticBaseline idiomatic,
            int... components) {
        this.components = components.clone();
        this.all = all;
        this.count = count;
        this.contains = contains;
        this.idiomatic = idiomatic;
    }

    /// The ids of the components a matching table holds.
    int[] components() {
        return components.clone();
    }

    AllTables all() {
        return built(all);
    }

    CountBaseline count() {
        return built(count);
    }

    ContainsBaseline contains() {
        return built(contains);
    }

    IdiomaticBaseline idiomatic() {
        return built(idiomatic);
    }

    private static <T> T built(@Nullable T baseline) {
        if (baseline == null) {
            throw new IllegalStateException("The engine is not built");
        }
        return baseline;
    }
}

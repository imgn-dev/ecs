package be.imgn.ecs.benchmarks.storeaccess;

import be.imgn.ecs.benchmarks.Harness;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import org.jspecify.annotations.Nullable;

/// The baselines of `StoreAccessBenchmark`, handed over by [StoreAccessBaselines] when the engine is built.
@Singleton
final class Baselines {
    private @Nullable AccessorBaseline accessor;
    private @Nullable FieldBaseline field;
    private @Nullable IdiomaticBaseline idiomatic;

    @Inject
    Baselines() {}

    void set(AccessorBaseline accessor, FieldBaseline field, IdiomaticBaseline idiomatic) {
        this.accessor = accessor;
        this.field = field;
        this.idiomatic = idiomatic;
    }

    /// Lets each baseline index the entities, once they exist.
    void index() {
        if (accessor == null || field == null || idiomatic == null) {
            throw new IllegalStateException("The engine is not built");
        }
        accessor.index();
        field.index();
        idiomatic.index();
    }

    GeneratedSystem accessor() {
        return accessor == null ? Harness.NO_SYSTEM : accessor;
    }

    GeneratedSystem field() {
        return field == null ? Harness.NO_SYSTEM : field;
    }

    GeneratedSystem idiomatic() {
        return idiomatic == null ? Harness.NO_SYSTEM : idiomatic;
    }
}

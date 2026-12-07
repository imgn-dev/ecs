package be.imgn.ecs.benchmarks;

import be.imgn.ecs.spi.LayoutUse;
import be.imgn.ecs.spi.SystemContribution;
import java.util.List;

/// A hand-written contribution of baselines.
///
/// Its host type is the contribution itself, and it declares no layout: the baselines read the components through the
/// engine's own tables, so engine build has nothing to check. Its members are the [Harness#baseline] metadata of the
/// systems it creates, interned so that listing them and creating the systems give the very same instances.
public abstract class BaselineContribution extends SystemContribution {

    /// Creates a contribution.
    protected BaselineContribution() {}

    @Override
    public final Class<?> hostType() {
        return getClass();
    }

    @Override
    public final List<LayoutUse> layouts() {
        return List.of();
    }
}

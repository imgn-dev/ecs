package be.imgn.ecs.benchmarks.querylookup;

import static be.imgn.ecs.benchmarks.Harness.baseline;

import be.imgn.ecs.benchmarks.components.Marker5;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.inject.Inject;
import be.imgn.inject.IntoSet;

/// Contributes the baselines of `QueryLookupBenchmark`, matched against the positions as the systems are, and the
/// collector of the tables the hand-written query is built from.
@IntoSet(SystemContribution.class)
final class LookupBaselines extends SystemContribution {
    private final Baselines baselines;
    private final LookupHost host;

    @Inject
    LookupBaselines(Baselines baselines, LookupHost host) {
        this.baselines = baselines;
        this.host = host;
    }

    @Override
    public GeneratedSystem[] create(EngineContext context) {
        var position = Position.class.getName();
        var positionId = context.componentId(position);
        var all = new AllTables(baseline(AllTables.class.getName(), "collect", position));
        var count = new CountBaseline(baseline(CountBaseline.class.getName(), "count", position), host, positionId);
        var contains = new ContainsBaseline(
                baseline(ContainsBaseline.class.getName(), "contains", position), host, positionId);
        var idiomatic = new IdiomaticBaseline(baseline(IdiomaticBaseline.class.getName(), "run", position));
        baselines.set(all, count, contains, idiomatic, positionId, context.componentId(Marker5.class.getName()));
        return new GeneratedSystem[] {all, count, contains, idiomatic};
    }
}

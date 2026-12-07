package be.imgn.ecs.benchmarks.entityid;

import static be.imgn.ecs.benchmarks.Harness.baseline;

import be.imgn.ecs.benchmarks.BaselineContribution;
import be.imgn.ecs.benchmarks.components.Target;
import be.imgn.ecs.benchmarks.components.TargetFields;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.MemberInfo;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.inject.Inject;
import be.imgn.inject.IntoSet;
import java.util.List;

/// Contributes the baselines of `EntityIdBenchmark`, so the engine matches its tables to them as to the generated
/// systems.
@IntoSet(SystemContribution.class)
final class EntityIdBaselines extends BaselineContribution {
    private final Baselines baselines;

    @Inject
    EntityIdBaselines(Baselines baselines) {
        this.baselines = baselines;
    }

    @Override
    public List<MemberInfo> members() {
        var target = Target.class.getName();
        return List.of(
                baseline(AccessorHost.class.getName(), "forget", target),
                baseline(FieldHost.class.getName(), "forget", TargetFields.class.getName()),
                baseline(IdiomaticBaseline.class.getName(), "run", target));
    }

    @Override
    public GeneratedSystem[] create(EngineContext context) {
        var target = Target.class.getName();
        var targetFields = TargetFields.class.getName();
        var world = context.world();
        var accessor = new AccessorBaseline(
                baseline(AccessorHost.class.getName(), "forget", target),
                new AccessorHost(),
                world,
                context.componentId(target));
        var field = new FieldBaseline(
                baseline(FieldHost.class.getName(), "forget", targetFields),
                new FieldHost(),
                world,
                context.componentId(targetFields));
        var idiomatic = new IdiomaticBaseline(
                baseline(IdiomaticBaseline.class.getName(), "run", target), world, context.componentId(target));
        baselines.set(accessor, field, idiomatic);
        return new GeneratedSystem[] {accessor, field, idiomatic};
    }
}

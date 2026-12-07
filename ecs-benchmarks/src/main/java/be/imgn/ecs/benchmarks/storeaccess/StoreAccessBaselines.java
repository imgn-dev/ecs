package be.imgn.ecs.benchmarks.storeaccess;

import static be.imgn.ecs.benchmarks.Harness.baseline;

import be.imgn.ecs.benchmarks.BaselineContribution;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.Target;
import be.imgn.ecs.benchmarks.components.TargetFields;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.MemberInfo;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.inject.Inject;
import be.imgn.inject.IntoSet;
import java.util.List;

/// Contributes the baselines of `StoreAccessBenchmark`, so the engine matches its tables to them as to the
/// generated systems.
@IntoSet(SystemContribution.class)
final class StoreAccessBaselines extends BaselineContribution {
    private final Baselines baselines;

    @Inject
    StoreAccessBaselines(Baselines baselines) {
        this.baselines = baselines;
    }

    @Override
    public List<MemberInfo> members() {
        var position = Position.class.getName();
        var target = Target.class.getName();
        var positionFields = PositionFields.class.getName();
        var targetFields = TargetFields.class.getName();
        return List.of(
                baseline(AccessorHost.class.getName(), "follow", position, target),
                baseline(FieldHost.class.getName(), "follow", positionFields, targetFields),
                baseline(IdiomaticBaseline.class.getName(), "run", position, target));
    }

    @Override
    public GeneratedSystem[] create(EngineContext context) {
        var position = Position.class.getName();
        var target = Target.class.getName();
        var positionFields = PositionFields.class.getName();
        var targetFields = TargetFields.class.getName();
        var accessor = new AccessorBaseline(
                baseline(AccessorHost.class.getName(), "follow", position, target),
                context.componentId(position),
                context.componentId(target));
        var field = new FieldBaseline(
                baseline(FieldHost.class.getName(), "follow", positionFields, targetFields),
                context.componentId(positionFields),
                context.componentId(targetFields));
        var idiomatic = new IdiomaticBaseline(
                baseline(IdiomaticBaseline.class.getName(), "run", position, target),
                context.componentId(position),
                context.componentId(target));
        baselines.set(accessor, field, idiomatic);
        return new GeneratedSystem[] {accessor, field, idiomatic};
    }
}

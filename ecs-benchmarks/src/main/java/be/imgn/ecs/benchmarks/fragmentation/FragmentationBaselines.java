package be.imgn.ecs.benchmarks.fragmentation;

import static be.imgn.ecs.benchmarks.Harness.baseline;

import be.imgn.ecs.benchmarks.BaselineContribution;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.Velocity;
import be.imgn.ecs.benchmarks.components.VelocityFields;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.MemberInfo;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.inject.Inject;
import be.imgn.inject.IntoSet;
import java.util.List;

/// Contributes the baselines of `FragmentationBenchmark`, so the engine matches its tables to them as to the
/// generated systems.
@IntoSet(SystemContribution.class)
final class FragmentationBaselines extends BaselineContribution {
    private final Baselines baselines;

    @Inject
    FragmentationBaselines(Baselines baselines) {
        this.baselines = baselines;
    }

    @Override
    public List<MemberInfo> members() {
        var position = Position.class.getName();
        var velocity = Velocity.class.getName();
        var positionFields = PositionFields.class.getName();
        var velocityFields = VelocityFields.class.getName();
        return List.of(
                baseline(AccessorHost.class.getName(), "move", position, velocity),
                baseline(FieldHost.class.getName(), "move", positionFields, velocityFields),
                baseline(IdiomaticBaseline.class.getName(), "run", position, velocity));
    }

    @Override
    public GeneratedSystem[] create(EngineContext context) {
        var position = Position.class.getName();
        var velocity = Velocity.class.getName();
        var positionFields = PositionFields.class.getName();
        var velocityFields = VelocityFields.class.getName();
        var accessor = new AccessorBaseline(
                baseline(AccessorHost.class.getName(), "move", position, velocity),
                new AccessorHost(),
                context.componentId(position),
                context.componentId(velocity));
        var field = new FieldBaseline(
                baseline(FieldHost.class.getName(), "move", positionFields, velocityFields),
                new FieldHost(),
                context.componentId(positionFields),
                context.componentId(velocityFields));
        var idiomatic = new IdiomaticBaseline(
                baseline(IdiomaticBaseline.class.getName(), "run", position, velocity),
                context.componentId(position),
                context.componentId(velocity));
        baselines.set(accessor, field, idiomatic);
        return new GeneratedSystem[] {accessor, field, idiomatic};
    }
}

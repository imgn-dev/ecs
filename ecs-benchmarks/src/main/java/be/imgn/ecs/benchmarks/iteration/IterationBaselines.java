package be.imgn.ecs.benchmarks.iteration;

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
import java.util.ArrayList;
import java.util.List;

/// Contributes the baselines of `IterationBenchmark`, so the engine matches its tables to them as to the generated
/// systems.
@IntoSet(SystemContribution.class)
final class IterationBaselines extends BaselineContribution {
    private final Baselines baselines;

    @Inject
    IterationBaselines(Baselines baselines) {
        this.baselines = baselines;
    }

    @Override
    public List<MemberInfo> members() {
        var position = Position.class.getName();
        var velocity = Velocity.class.getName();
        var positionFields = PositionFields.class.getName();
        var velocityFields = VelocityFields.class.getName();
        var members = new ArrayList<MemberInfo>(List.of(
                baseline(AccessorHost.class.getName(), "move", position, velocity),
                baseline(FieldHost.class.getName(), "move", positionFields, velocityFields),
                baseline(IdiomaticBaseline.class.getName(), "run", position, velocity)));
        for (var loop : PhasedAccessorBaselines.create(new PhasedAccessorHost(), 0, 0)) {
            members.add(loop.info());
        }
        for (var loop : PhasedFieldBaselines.create(new PhasedFieldHost(), 0, 0)) {
            members.add(loop.info());
        }
        members.add(baseline(PhasedIdiomaticBaseline.class.getName(), "run", position, velocity));
        return members;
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
        var phasedAccessor = PhasedAccessorBaselines.create(
                new PhasedAccessorHost(), context.componentId(position), context.componentId(velocity));
        var phasedField = PhasedFieldBaselines.create(
                new PhasedFieldHost(), context.componentId(positionFields), context.componentId(velocityFields));
        var phasedIdiomatic = new PhasedIdiomaticBaseline(
                baseline(PhasedIdiomaticBaseline.class.getName(), "run", position, velocity),
                context.componentId(position),
                context.componentId(velocity));
        baselines.setPhased(phasedAccessor, phasedField, phasedIdiomatic);
        var all = new ArrayList<GeneratedSystem>(List.of(accessor, field, idiomatic));
        all.addAll(List.of(phasedAccessor));
        all.addAll(List.of(phasedField));
        all.add(phasedIdiomatic);
        return all.toArray(GeneratedSystem[]::new);
    }
}

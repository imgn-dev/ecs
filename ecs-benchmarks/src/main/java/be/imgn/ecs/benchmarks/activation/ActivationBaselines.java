package be.imgn.ecs.benchmarks.activation;

import static be.imgn.ecs.benchmarks.Harness.BASELINE_GROUP;
import static be.imgn.ecs.benchmarks.Harness.intern;

import be.imgn.ecs.benchmarks.BaselineContribution;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.Velocity;
import be.imgn.ecs.benchmarks.components.VelocityFields;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.MemberInfo;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.inject.Inject;
import be.imgn.inject.IntoSet;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

/// Contributes the baselines of the milestone 5 benchmarks, so the engine matches its tables to them as to the
/// generated systems: [Baselines#ACTIVATION] loops of each kind for `ActivationBenchmark`, and one of each for
/// `SystemTickBenchmark`.
@IntoSet(SystemContribution.class)
final class ActivationBaselines extends BaselineContribution {
    private final Baselines baselines;

    @Inject
    ActivationBaselines(Baselines baselines) {
        this.baselines = baselines;
    }

    @Override
    public List<MemberInfo> members() {
        var members = new ArrayList<MemberInfo>();
        for (var i = 0; i < Baselines.ACTIVATION; i++) {
            members.add(info("accessor", i, Position.class, Velocity.class));
        }
        for (var i = 0; i < Baselines.ACTIVATION; i++) {
            members.add(info("field", i, PositionFields.class, VelocityFields.class));
        }
        for (var i = 0; i < Baselines.ACTIVATION; i++) {
            members.add(info("idiomatic", i, Position.class, Velocity.class));
        }
        members.add(info("accessor", Baselines.ACTIVATION, Position.class, Velocity.class));
        members.add(info("field", Baselines.ACTIVATION, PositionFields.class, VelocityFields.class));
        members.add(info("idiomatic", Baselines.ACTIVATION, Position.class, Velocity.class));
        return members;
    }

    @Override
    public GeneratedSystem[] create(EngineContext context) {
        var position = context.componentId(Position.class.getName());
        var velocity = context.componentId(Velocity.class.getName());
        var positionFields = context.componentId(PositionFields.class.getName());
        var velocityFields = context.componentId(VelocityFields.class.getName());
        var all = new ArrayList<GeneratedSystem>();
        IntFunction<GeneratedSystem> accessorLoop =
                i -> new Loops.Accessor(info("accessor", i, Position.class, Velocity.class), position, velocity);
        IntFunction<GeneratedSystem> fieldLoop = i -> new Loops.Field(
                info("field", i, PositionFields.class, VelocityFields.class), positionFields, velocityFields);
        IntFunction<GeneratedSystem> idiomaticLoop =
                i -> new Loops.Idiomatic(info("idiomatic", i, Position.class, Velocity.class), position, velocity);
        var accessor = new Loops.Switched(loops(accessorLoop, all));
        var field = new Loops.Switched(loops(fieldLoop, all));
        var idiomatic = new Loops.Switched(loops(idiomaticLoop, all));
        var single = new GeneratedSystem[] {
            accessorLoop.apply(Baselines.ACTIVATION),
            fieldLoop.apply(Baselines.ACTIVATION),
            idiomaticLoop.apply(Baselines.ACTIVATION)
        };
        all.addAll(List.of(single));
        baselines.set(accessor, field, idiomatic, single);
        return all.toArray(GeneratedSystem[]::new);
    }

    private static GeneratedSystem[] loops(IntFunction<GeneratedSystem> loop, List<GeneratedSystem> all) {
        var loops = new GeneratedSystem[Baselines.ACTIVATION];
        for (var i = 0; i < Baselines.ACTIVATION; i++) {
            loops[i] = loop.apply(i);
            all.add(loops[i]);
        }
        return loops;
    }

    private static SystemInfo info(String kind, int index, Class<?> position, Class<?> velocity) {
        return intern(new SystemInfo(
                ActivationBaselines.class.getName(),
                kind + index,
                index,
                BASELINE_GROUP,
                false,
                position.getName(),
                velocity.getName()));
    }
}

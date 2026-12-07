package be.imgn.ecs.benchmarks.aspectfilter;

import static be.imgn.ecs.benchmarks.Harness.BASELINE_GROUP;
import static be.imgn.ecs.benchmarks.Harness.intern;

import be.imgn.ecs.benchmarks.BaselineContribution;
import be.imgn.ecs.benchmarks.components.Burning;
import be.imgn.ecs.benchmarks.components.Enemy;
import be.imgn.ecs.benchmarks.components.Frozen;
import be.imgn.ecs.benchmarks.components.Health;
import be.imgn.ecs.benchmarks.components.HealthPoints;
import be.imgn.ecs.benchmarks.components.Poisoned;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.MemberInfo;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.inject.Inject;
import be.imgn.inject.IntoSet;
import java.util.List;

/// Contributes the baselines of `AspectFilterBenchmark`, each with `hurt`'s aspect, so the engine matches them to
/// the same tables as the generated systems.
@IntoSet(SystemContribution.class)
final class AspectFilterBaselines extends BaselineContribution {
    private final Baselines baselines;

    @Inject
    AspectFilterBaselines(Baselines baselines) {
        this.baselines = baselines;
    }

    @Override
    public List<MemberInfo> members() {
        var healthPoints = HealthPoints.class.getName();
        return List.of(
                hurt(AccessorHost.class.getName(), healthPoints),
                hurt(FieldHost.class.getName(), Health.class.getName()),
                hurt(IdiomaticBaseline.class.getName(), healthPoints));
    }

    @Override
    public GeneratedSystem[] create(EngineContext context) {
        var healthPoints = HealthPoints.class.getName();
        var health = Health.class.getName();
        var accessor = new AccessorBaseline(
                hurt(AccessorHost.class.getName(), healthPoints),
                new AccessorHost(),
                context.componentId(healthPoints));
        var field = new FieldBaseline(
                hurt(FieldHost.class.getName(), health), new FieldHost(), context.componentId(health));
        var idiomatic = new IdiomaticBaseline(
                hurt(IdiomaticBaseline.class.getName(), healthPoints), context.componentId(healthPoints));
        baselines.set(accessor, field, idiomatic);
        return new GeneratedSystem[] {accessor, field, idiomatic};
    }

    // hurt's aspect over the health component of one shape.
    private static SystemInfo hurt(String host, String health) {
        return intern(new SystemInfo(host, "hurt", 0, BASELINE_GROUP, health)
                .withAspect(
                        new String[] {health, Enemy.class.getName()},
                        new String[] {Frozen.class.getName()},
                        new String[] {Burning.class.getName(), Poisoned.class.getName()}));
    }
}

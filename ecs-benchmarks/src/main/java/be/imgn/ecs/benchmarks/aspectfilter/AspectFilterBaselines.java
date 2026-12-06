package be.imgn.ecs.benchmarks.aspectfilter;

import static be.imgn.ecs.benchmarks.Harness.baseline;

import be.imgn.ecs.benchmarks.components.Burning;
import be.imgn.ecs.benchmarks.components.Enemy;
import be.imgn.ecs.benchmarks.components.Frozen;
import be.imgn.ecs.benchmarks.components.Health;
import be.imgn.ecs.benchmarks.components.HealthPoints;
import be.imgn.ecs.benchmarks.components.Poisoned;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.inject.Inject;
import be.imgn.inject.IntoSet;

/// Contributes the baselines of `AspectFilterBenchmark`, each with `hurt`'s aspect, so the engine matches them to
/// the same tables as the generated systems.
@IntoSet(SystemContribution.class)
final class AspectFilterBaselines extends SystemContribution {
    private final Baselines baselines;

    @Inject
    AspectFilterBaselines(Baselines baselines) {
        this.baselines = baselines;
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
        return baseline(host, "hurt", health)
                .withAspect(
                        new String[] {health, Enemy.class.getName()},
                        new String[] {Frozen.class.getName()},
                        new String[] {Burning.class.getName(), Poisoned.class.getName()});
    }
}

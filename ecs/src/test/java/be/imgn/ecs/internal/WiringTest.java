package be.imgn.ecs.internal;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Engine;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.ecs.spi.ValueDescriptor;
import be.imgn.ecs.systems.Simulation;
import be.imgn.inject.Injector;
import be.imgn.inject.TypeLiteral;
import java.util.Set;
import org.junit.jupiter.api.Test;

/// The default bindings, through an injector: on the module path inject finds only the runtime's own factories, and
/// the tests contribute no component and no system.
class WiringTest {

    @Test
    void anInjectorWithNothingContributedBuildsAnEmptyEngine() {
        try (var injector = Injector.create()) {
            var engine = injector.getInstance(Engine.class);

            assertThat(injector.getInstance(new TypeLiteral<Set<ComponentDescriptor>>() {}))
                    .isEmpty();
            assertThat(injector.getInstance(new TypeLiteral<Set<SystemContribution>>() {}))
                    .isEmpty();
            assertThat(injector.getInstance(new TypeLiteral<Set<ValueDescriptor>>() {}))
                    .isEmpty();
            engine.systems(Simulation.class).tick(1);
            assertThat(engine.world().isAlive(engine.world().create())).isTrue();
        }
    }
}

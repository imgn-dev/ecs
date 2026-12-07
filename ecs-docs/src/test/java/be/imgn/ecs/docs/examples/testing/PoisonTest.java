package be.imgn.ecs.docs.examples.testing;

import static be.imgn.ecs.testing.EcsAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.testing.TestEngine;
import org.junit.jupiter.api.Test;

class PoisonTest {

    @Test
    void poisonKillsInThreeTicks() {
        try (var test = TestEngine.builder().hosts(Poison.class).build()) {
            var world = test.world();
            long rat = world.create();
            var health = world.newValue(Health.class);
            health.points(3);
            world.add(rat, health);
            world.add(rat, Poisoned.class);

            test.tick(Battle.class, 1);

            assertThat(test)
                    .entity(rat)
                    .has(Poisoned.class)
                    .component(Health.class)
                    .extracting(Health::points)
                    .isEqualTo(2);

            test.tick(Battle.class, 1);
            test.tick(Battle.class, 1);

            assertThat(test).entity(rat).isDestroyed();
            assertThat(test).hasEntitiesMatching(Aspect.with(Health.class), 0);
        }
    }
}

package be.imgn.ecs.docs.examples.testing;

import static be.imgn.ecs.testing.EcsAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.testing.TestEngine;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class TestingExamplesTest {

    @Test
    void aFailedAssertionNamesTheEntityAndWhatItLacks() {
        try (var test = TestEngine.builder().hosts(Poison.class).build()) {
            long rat = test.world().create();

            assertThatThrownBy(() -> assertThat(test).entity(rat).has(Poisoned.class))
                    .isInstanceOf(AssertionError.class)
                    .hasMessage("Expected entity 0x%016x to have [%s] but it lacks [%s]"
                            .formatted(rat, Poisoned.class.getName(), Poisoned.class.getName()));
        }
    }

    @Test
    void aHostLeftOutByTheFilterIsNeverCreated() {
        try (var test = TestEngine.builder().hosts(Poison.class).build()) {
            test.tick(Battle.class, 1);

            Assertions.assertThat(
                            test.injector().getInstance(Constructions.class).healers())
                    .isZero();
        }
    }
}

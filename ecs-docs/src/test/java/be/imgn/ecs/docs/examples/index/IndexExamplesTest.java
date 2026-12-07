package be.imgn.ecs.docs.examples.index;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.docs.Compilations;
import org.junit.jupiter.api.Test;

class IndexExamplesTest {

    @Test
    void theQuickStartMovesTheShip() {
        var position = QuickStart.run();

        assertThat(position.x()).isEqualTo(1);
        assertThat(position.y()).isEqualTo(0.5f);
    }

    @Test
    void aModuleExportingItsHostsCompilesWithTransitiveEcs() {
        var outcome = Compilations.module("index", "game", source -> source);

        assertThat(outcome.errors()).isEmpty();
        assertThat(outcome.compiled()).isTrue();
    }

    @Test
    void withoutTransitiveTheExportsLintFailsTheBuild() {
        var outcome = Compilations.module(
                "index", "game", source -> source.replace("requires transitive be.imgn.ecs;", "requires be.imgn.ecs;"));

        assertThat(outcome.compiled()).isFalse();
        assertThat(outcome.errors()).anyMatch(message -> message.contains("requires transitive"));
    }
}

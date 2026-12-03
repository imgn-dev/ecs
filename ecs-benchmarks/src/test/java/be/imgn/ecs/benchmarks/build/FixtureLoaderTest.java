package be.imgn.ecs.benchmarks.build;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import be.imgn.ecs.Engine;
import be.imgn.ecs.benchmarks.build.components.Mob;
import be.imgn.ecs.benchmarks.build.components.Position;
import be.imgn.inject.Injector;
import java.io.IOException;
import org.junit.jupiter.api.Test;

class FixtureLoaderTest {

    @Test
    void injectorSeesTheFixtureComponentsOnly() throws IOException {
        var thread = Thread.currentThread();
        var previous = thread.getContextClassLoader();
        thread.setContextClassLoader(new FixtureLoader(previous));
        try (var injector = Injector.create()) {
            thread.setContextClassLoader(previous);
            var world = injector.getInstance(Engine.class).world();

            assertThat(world.newValue(Position.class)).isNotNull();
            assertThat(world.newValue(Mob.class).speed()).isEqualTo(1);
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> world.newValue(be.imgn.ecs.benchmarks.components.Position.class));
        } finally {
            thread.setContextClassLoader(previous);
        }
    }
}

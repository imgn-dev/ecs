package be.imgn.ecs.testing;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.EngineConfig;
import java.lang.annotation.Annotation;
import java.util.Set;
import org.junit.jupiter.api.Test;

/// The builder's argument checks, which need no engine; `ecs-tests` covers the engine it builds.
class BuilderTest {

    @Test
    void bindingTheEngineConfigurationIsRejected() {
        var builder = TestEngine.builder();

        assertThatThrownBy(() -> builder.bind(EngineConfig.class, EngineConfig.defaults()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("EngineConfig is bound by the test engine");
    }

    @Test
    @SuppressWarnings("NullAway")
    void nullArgumentsAreRejected() {
        var builder = TestEngine.builder();

        assertThatThrownBy(() -> builder.bind(String.class, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> builder.bind(null, "")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> builder.config(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> builder.hosts(String.class, null)).isInstanceOf(NullPointerException.class);
        assertThatCode(() -> builder.groups(Set.<Class<? extends Annotation>>of(Deprecated.class)))
                .doesNotThrowAnyException();
    }
}

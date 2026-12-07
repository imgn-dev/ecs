package be.imgn.ecs.benchmarks.parallel;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.openjdk.jol.info.ClassLayout;

/// The hand-written parallel baselines' per-participant views are padded as the engine pads its systems: every field
/// of a view lies at least 128 bytes from the start and from the end of the instance the baselines create.
class BaselinePaddingTest {

    private static final int LINE_PAIR = 128;

    @Test
    void everyViewIsPaddedOnBothSides() {
        for (var type : List.<Class<?>>of(
                ParticleView.Padded.class,
                ForceView.Padded.class,
                PositionView.Padded.class,
                VelocityView.Padded.class,
                LoadView.Padded.class,
                ParticleFieldsView.Padded.class,
                ForceFieldsView.Padded.class,
                PositionFieldsView.Padded.class,
                VelocityFieldsView.Padded.class,
                LoadFieldsView.Padded.class)) {
            var layout = ClassLayout.parseClass(type);
            var size = layout.instanceSize();
            var hot = layout.fields().stream()
                    .filter(field -> !field.name().startsWith("unused"))
                    .toList();
            assertThat(hot).as(type.getName()).isNotEmpty();
            for (var field : hot) {
                assertThat(field.offset())
                        .as(type.getName() + "." + field.name())
                        .isGreaterThanOrEqualTo(LINE_PAIR);
                assertThat(size - field.offset() - field.size())
                        .as(type.getName() + "." + field.name() + " to the end")
                        .isGreaterThanOrEqualTo(LINE_PAIR);
            }
        }
    }
}

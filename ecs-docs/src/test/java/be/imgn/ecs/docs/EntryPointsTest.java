package be.imgn.ecs.docs;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/// Readers look for a `@System` annotation: each place where they meet systems says there is none, why, the three
/// ways to declare a system, and links to the section that shows them.
class EntryPointsTest {

    @ParameterizedTest
    @CsvSource({
        "index.md, quick-start",
        "systems.md, declaring-systems",
        "scheduling.md, groups-and-phases",
        "handles-and-activation.md, standalone-systems",
        "questions.md, where-is-system",
    })
    void saysThereIsNoSystemAnnotation(String page, String heading) {
        var section = Guide.section(page, heading);

        assertThat(section.text()).contains("@System").contains("java.lang.System");
        assertThat(section.links())
                .contains(
                        "api:be.imgn.ecs.GroupingAnnotation",
                        "api:be.imgn.ecs.PhaseAnnotation",
                        "api:be.imgn.ecs.Standalone");
        if (!"systems.md".equals(page)) {
            assertThat(section.links()).contains("systems.md#declaring-systems");
        }
    }
}

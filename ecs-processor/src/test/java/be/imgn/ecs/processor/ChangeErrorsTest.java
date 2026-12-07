package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.assertOneError;
import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.ecs.processor.ValueFixtures.with;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import org.junit.jupiter.api.Test;

class ChangeErrorsTest {

    private static final String HOST = """
            package example;

            import be.imgn.ecs.Added;
            import be.imgn.ecs.Changed;
            import be.imgn.ecs.Delta;
            import be.imgn.ecs.Query;
            import be.imgn.ecs.Read;
            import be.imgn.ecs.With;
            import be.imgn.ecs.Without;
            import org.jspecify.annotations.Nullable;

            public final class Host {
                %s
            }
            """;

    // A host with the given members; the error is expected on the first line containing the marker.
    private static void assertHostError(String message, String marker, String members) {
        var text = HOST.formatted(members);
        assertOneError(message, text, marker, with(source("example.Host", text)));
    }

    @Test
    void changedNamingAClassThatIsNotAComponent() {
        assertHostError(
                "@Changed names java.lang.String, which is not a component: annotate it @Component, or remove it",
                "@Changed",
                "@Simulation\n    @Changed(String.class)\n    void a(Position position) {}");
    }

    @Test
    void addedNamingAClassThatIsNotAComponent() {
        assertHostError(
                "@Added names java.lang.Integer, which is not a component: annotate it @Component, or remove it",
                "@Added",
                "@Simulation\n    @Added({Health.class, Integer.class})\n    void a(Position position) {}");
    }

    @Test
    void emptyChanged() {
        assertHostError(
                "An empty @Changed filters nothing: name at least one component, or remove it",
                "@Changed",
                "@Simulation\n    @Changed({})\n    void a(Position position) {}");
    }

    @Test
    void emptyAdded() {
        assertHostError(
                "An empty @Added filters nothing: name at least one component, or remove it",
                "@Added",
                "@Simulation\n    @Added({})\n    void a(Position position) {}");
    }

    @Test
    void changedNamingATag() {
        assertHostError(
                "@Changed names Enemy, a tag, which has no value that can change: use @Added(Enemy.class) to see it"
                        + " added",
                "@Changed",
                "@Simulation\n    @Changed(Enemy.class)\n    void a(Position position) {}");
    }

    @Test
    void changedOnAQueryNamingATag() {
        assertHostError(
                "@Changed names Burning, a tag, which has no value that can change",
                "@Changed",
                "@Simulation\n    void a(Position position, @Changed(Burning.class) Query burning) {}");
    }

    @Test
    void addedMayNameATag() {
        var text = HOST.formatted("@Simulation\n    @Added(Enemy.class)\n    void a(Position position) {}");
        assertThat(compile(with(source("example.Host", text)))).succeeded().hadNoWarnings();
    }

    @Test
    void changedComponentExcludedByWithout() {
        assertHostError(
                "The aspect of the system a both requires and excludes Health, so it can never match: keep one",
                "void a",
                "@Simulation\n    @Changed(Health.class)\n    @Without(Health.class)\n"
                        + "    void a(Position position) {}");
    }

    @Test
    void addedComponentExcludedByAnAspectAnnotation() {
        assertHostError(
                "The aspect of the system a both requires and excludes Frozen, so it can never match: keep one",
                "void a",
                "@Simulation\n    @Added(Frozen.class)\n    @ActiveEnemy\n    void a(Position position) {}");
    }

    @Test
    void changedComponentExcludedOnAQuery() {
        assertHostError(
                "The aspect of the Query moved both requires and excludes Position, so it can never match: keep one",
                "Query moved",
                "@Simulation\n    void a(Health health,\n            @Changed(Position.class) @Without(Position.class)"
                        + " Query moved) {}");
    }

    @Test
    void changedComponentThatIsANullableParameter() {
        assertHostError(
                "Health is listed in @Changed or @Added, which imply @With, so health is never null: remove @Nullable",
                "@Nullable Health health",
                "@Simulation\n    @Changed(Health.class)\n    void a(Position position,\n"
                        + "            @Nullable Health health) {}");
    }

    @Test
    void addedComponentThatIsANullableParameter() {
        assertHostError(
                "Health is listed in @Changed or @Added, which imply @With, so health is never null: remove @Nullable",
                "@Nullable Health health",
                "@Simulation\n    @Added(Health.class)\n    void a(Position position,\n"
                        + "            @Nullable Health health) {}");
    }

    @Test
    void changedOnAMethodThatIsNotASystem() {
        assertHostError(
                "@Changed applies to system methods and their Query parameters, and a has no group, phase or"
                        + " @Standalone annotation: add one, or remove it",
                "@Changed",
                "@Changed(Health.class)\n    void a(Position position) {}");
    }

    @Test
    void addedOnAParameterOfAMethodThatIsNotASystem() {
        assertHostError(
                "@Added applies to system methods and their Query parameters, and query is a parameter of a, which"
                        + " is not a system: remove it",
                "@Added",
                "void a(@Added(Health.class) Query query) {}");
    }

    @Test
    void changedOnAComponentParameter() {
        assertHostError(
                "@Changed applies to system methods and their Query parameters, and position is a example.Position:"
                        + " move it to the method or to a Query parameter, or remove it",
                "@Changed",
                "@Simulation\n    void a(@Changed(Position.class) Position position) {}");
    }

    @Test
    void addedOnADeltaParameter() {
        assertHostError(
                "@Added applies to system methods and their Query parameters, and delta is a float",
                "@Added",
                "@Simulation\n    void a(Position position, @Added(Health.class) @Delta float delta) {}");
    }

    @Test
    void changedProvider() {
        assertHostError(
                "provides @RenderAlpha, and a provider runs once per tick, with no entity, while alpha requires"
                        + " components and runs per entity",
                "float alpha",
                "@Simulation\n    @RenderAlpha\n    @Changed(Health.class)\n"
                        + "    float alpha() {\n        return 1;\n    }");
    }
}

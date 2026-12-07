package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.Fixtures.assertOneError;
import static be.imgn.ecs.processor.Fixtures.compile;
import static be.imgn.ecs.processor.Fixtures.source;
import static be.imgn.ecs.processor.ValueFixtures.with;
import static be.imgn.gaia.processing.testing.CompilationAssert.assertThat;

import javax.tools.JavaFileObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/// The checks on observers, each reported once, on the element at fault, and the system-only checks observers are
/// exempt from.
class ObserverErrorsTest {

    private static final String HOST = """
            package example;

            import be.imgn.ecs.Added;
            import be.imgn.ecs.After;
            import be.imgn.ecs.Before;
            import be.imgn.ecs.Changed;
            import be.imgn.ecs.Commands;
            import be.imgn.ecs.Delta;
            import be.imgn.ecs.EntityId;
            import be.imgn.ecs.Flush;
            import be.imgn.ecs.Interval;
            import be.imgn.ecs.OnAdd;
            import be.imgn.ecs.OnCreate;
            import be.imgn.ecs.OnDestroy;
            import be.imgn.ecs.OnRemove;
            import be.imgn.ecs.Query;
            import be.imgn.ecs.Read;
            import be.imgn.ecs.Standalone;
            import be.imgn.ecs.Store;
            import be.imgn.ecs.With;
            import be.imgn.ecs.Without;
            import be.imgn.ecs.World;
            import org.jspecify.annotations.Nullable;

            public final class Rules {
                %s
            }
            """;

    private static JavaFileObject host(String members) {
        return source("example.Rules", HOST.formatted(members));
    }

    private static void assertHostError(String message, String marker, String members) {
        assertOneError(message, HOST.formatted(members), marker, with(host(members)));
    }

    private static void assertCompiles(String members) {
        assertThat(compile(with(host(members)))).succeeded().hadNoWarnings();
    }

    @Test
    void twoObserverAnnotations() {
        assertHostError(
                "An observer reacts to one event, and a has @OnAdd and @OnRemove: keep one, or split a into one"
                        + " observer per event",
                "void a",
                "@OnAdd\n    @OnRemove\n    void a(@Read Health health) {}");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "@Update",
                "@PreUpdate",
                "@Standalone",
                "@Interval(1f)",
                "@Flush",
                "@Before(Rules.class)",
                "@After(Rules.class)",
                "@Before.List(@Before(Rules.class))"
            })
    void observerWithWhatMakesASystem(String annotation) {
        var name = annotation.startsWith("@Before.List") ? "@Before" : annotation.replaceAll("\\(.*", "");
        assertHostError(
                name + " applies to systems, and a is an observer, which runs when the changes it observes are"
                        + " applied, in no group: remove " + name,
                annotation,
                "@OnAdd\n    " + annotation + "\n    void a(Health health) {}");
    }

    @Test
    void observerProvidingAValue() {
        assertHostError(
                "@RenderAlpha would make a provide a value, and an observer provides none: move the provision to a"
                        + " system, or remove @RenderAlpha",
                "@RenderAlpha",
                "@OnCreate\n    @RenderAlpha\n    void a() {}");
    }

    @Test
    void delta() {
        assertHostError(
                "An observer runs when the changes it observes are applied, not per tick, so it has no delta: remove"
                        + " @Delta delta",
                "float delta",
                "@OnAdd void a(Health health, @Delta float delta) {}");
    }

    @Test
    void nonVoid() {
        assertHostError(
                "An observer method returns void, and a returns int: return void",
                "int a",
                "@OnCreate int a() {\n        return 0;\n    }");
    }

    @Test
    void privateObserver() {
        assertHostError(
                "An observer method cannot be private, since the generated observer calls it",
                "void a",
                "@OnCreate private void a() {}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"OnAdd", "OnRemove"})
    void noObservedComponent(String annotation) {
        assertHostError(
                "@" + annotation + " observes its first component parameter, or the component its value names, and a"
                        + " has neither: add a component parameter, or name the component, @" + annotation
                        + "(C.class)",
                "@" + annotation,
                "@" + annotation + "\n    void a(@EntityId long entity) {}");
    }

    @Test
    void observedNotAComponent() {
        assertHostError(
                "@OnAdd observes a component, and java.lang.String is not one: name a @Component class",
                "@OnAdd",
                "@OnAdd(String.class)\n    void a(@EntityId long entity) {}");
    }

    @Test
    void observedNullableParameter() {
        assertHostError(
                "@OnAdd observes Health, the type of a's first component parameter health, which is therefore never"
                        + " null: remove @Nullable, or name the observed component, @OnAdd(C.class)",
                "Health health",
                "@OnAdd void a(@Nullable Health health) {}");
    }

    @Test
    void namedObservedComponentAsANullableParameter() {
        assertHostError(
                "a observes Health, which every entity it sees has, so health is never null: remove @Nullable",
                "Health health",
                "@OnAdd(Health.class)\n    void a(Position position, @Nullable Health health) {}");
    }

    @ParameterizedTest
    @ValueSource(strings = {"OnRemove", "OnDestroy"})
    void writableComponentOfARemovalObserver(String annotation) {
        assertHostError(
                "@" + annotation + " observers read the values captured before the change, which they cannot write,"
                        + " and health is not @Read: annotate it @Read",
                "Health health",
                "@" + annotation + "\n    void a(Health health) {}");
    }

    @Test
    void observedComponentExcluded() {
        assertHostError(
                "The aspect of the observer a both requires and excludes Enemy, so it can never match: keep one",
                "void a",
                "@OnAdd(Enemy.class)\n    @Without(Enemy.class)\n    void a(@EntityId long entity) {}");
    }

    @Test
    void observedParameterExcluded() {
        assertHostError(
                "health takes Health, which the aspect excludes, so the observer could never run: remove the parameter"
                        + " or the exclusion",
                "Health health",
                "@OnAdd\n    @Without(Health.class)\n    void a(Health health) {}");
    }

    @Test
    void twoObserversWithOneName() {
        assertHostError(
                "A class has one system or observer per name, and Rules already has an observer named a: rename one of"
                        + " them",
                "void a(@Read Health",
                "@OnAdd void a(Health health) {}\n\n    @OnRemove void a(@Read Health health, @EntityId long e) {}");
    }

    @Test
    void observerThenSystemWithOneName() {
        assertHostError(
                "A class has one system or observer per name, and Rules already has an observer named a: rename one of"
                        + " them",
                "void a(Position",
                "@OnAdd void a(Health health) {}\n\n    @Update void a(Position position) {}");
    }

    @Test
    void systemThenObserverWithOneName() {
        assertHostError(
                "A class has one system or observer per name, and Rules already has a system named a: rename one of"
                        + " them",
                "void a(Health",
                "@Update void a(Position position) {}\n\n    @OnAdd void a(Health health) {}");
    }

    @Test
    void standaloneSystemThenObserverWithOneName() {
        assertHostError(
                "A class has one system or observer per name, and Rules already has a system named a: rename one of"
                        + " them",
                "void a(Health",
                "@Standalone void a(Position position) {}\n\n    @OnAdd void a(Health health) {}");
    }

    @Test
    void interceptedObserver() {
        assertOneError(
                "The intercepting annotation @example.Timed would intercept the observer a, and interception allocates"
                        + " on every call: remove it",
                HOST.formatted("@OnAdd\n    @Timed\n    void a(Health health) {}"),
                "void a",
                with(host("@OnAdd\n    @Timed\n    void a(Health health) {}")));
    }

    @Test
    void interceptedHostWithOnlyObservers() {
        var text = """
                package example;

                import be.imgn.ecs.OnAdd;

                @Timed
                public class Rules {
                    @OnAdd
                    void a(Health health) {}
                }
                """;
        assertOneError(
                "The intercepting annotation @example.Timed on the host Rules would intercept its observers, and"
                        + " interception allocates on every call: remove it, or move the observers to another class",
                text,
                "class Rules",
                with(source("example.Rules", text)));
    }

    @Test
    void aspectAnnotationsAndChangeFiltersOnObserversAndTheirQueries() {
        assertCompiles("""
                @OnAdd
                    @With(Position.class)
                    @Without(Frozen.class)
                    @Changed(Position.class)
                    void a(Health health, @With(Velocity.class) @Added(Velocity.class) Query nearby) {}

                    @OnRemove
                    @ActiveEnemy
                    void b(@Read Health health) {}
                """);
    }

    @Test
    void valueParametersOnObservers() {
        assertCompiles("""
                @OnAdd
                    void a(Health health, @RenderAlpha float alpha, @ActiveCamera @Nullable Camera camera) {}
                """);
    }

    @Test
    void entityIdWithoutComponentsAndExclusionsOnly() {
        assertCompiles("""
                @OnCreate
                    @Without(Enemy.class)
                    void a(@EntityId long entity, Commands commands) {}

                    @OnDestroy
                    void b(@EntityId long entity, World world) {}

                    @OnAdd(Enemy.class)
                    void c(@EntityId long entity, Store<Health> healths) {}
                """);
    }
}

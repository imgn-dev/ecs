package be.imgn.ecs.processor;

import static be.imgn.ecs.processor.AspectFixtures.with;
import static be.imgn.ecs.processor.Fixtures.assertOneError;
import static be.imgn.ecs.processor.Fixtures.source;

import org.junit.jupiter.api.Test;

class AspectErrorsTest {

    private static final String HOST = """
            package example;

            import be.imgn.ecs.AspectAnnotation;
            import be.imgn.ecs.Commands;
            import be.imgn.ecs.Delta;
            import be.imgn.ecs.EntityId;
            import be.imgn.ecs.Query;
            import be.imgn.ecs.Read;
            import be.imgn.ecs.Store;
            import be.imgn.ecs.With;
            import be.imgn.ecs.WithAny;
            import be.imgn.ecs.Without;
            import be.imgn.ecs.World;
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
    void nonComponentInWith() {
        assertHostError(
                "@With names java.lang.String, which is not a component: annotate it @Component, or remove it",
                "@With(String.class)",
                "@Simulation\n    @With(String.class)\n    void a(Position position) {}");
    }

    @Test
    void nonComponentInWithout() {
        assertHostError(
                "@Without names java.lang.String, which is not a component: annotate it @Component, or remove it",
                "@Without",
                "@Simulation\n    @Without({Frozen.class, String.class})\n    void a(Position position) {}");
    }

    @Test
    void nonComponentInWithAny() {
        assertHostError(
                "@WithAny names java.lang.Integer, which is not a component: annotate it @Component, or remove it",
                "@WithAny",
                "@Simulation\n    @WithAny({Burning.class, Integer.class})\n    void a(Position position) {}");
    }

    @Test
    void nonComponentInAReusableAspect() {
        var aspect = source("example.Bad", """
                package example;

                import be.imgn.ecs.AspectAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @AspectAnnotation(with = Enemy.class, withAny = String.class)
                @Target(ElementType.METHOD)
                public @interface Bad {}
                """);
        var text = HOST.formatted("@Simulation\n    @Bad\n    void a(Position position) {}");
        assertOneError(
                "@Bad names java.lang.String in its @AspectAnnotation, which is not a component: annotate it"
                        + " @Component, or remove it",
                text,
                "@Bad",
                with(aspect, source("example.Host", text)));
    }

    @Test
    void emptyWith() {
        assertHostError(
                "An empty @With requires nothing: name at least one component, or remove it",
                "@With({})",
                "@Simulation\n    @With({})\n    void a(Position position) {}");
    }

    @Test
    void emptyWithout() {
        assertHostError(
                "An empty @Without excludes nothing: name at least one component, or remove it",
                "@Without({})",
                "@Simulation\n    @Without({})\n    void a(Position position) {}");
    }

    @Test
    void emptyWithAny() {
        assertHostError(
                "An empty @WithAny offers no alternative: name at least one component, or remove it",
                "@WithAny({})",
                "@Simulation\n    @WithAny({})\n    void a(Position position) {}");
    }

    @Test
    void emptyOnAQuery() {
        assertHostError(
                "An empty @With requires nothing",
                "Query enemies",
                "@Simulation\n    void a(Position position,\n            @With({}) Query enemies) {}");
    }

    @Test
    void reusableAspectNamingNothing() {
        var aspect = source("example.Nothing", """
                package example;

                import be.imgn.ecs.AspectAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @AspectAnnotation
                @Target(ElementType.METHOD)
                public @interface Nothing {}
                """);
        var text = HOST.formatted("@Simulation\n    @Nothing\n    void a(Position position) {}");
        assertOneError(
                "The aspect annotation @Nothing names no component: give its @AspectAnnotation a with, without or"
                        + " withAny",
                text,
                "@Nothing",
                with(aspect, source("example.Host", text)));
    }

    @Test
    void requiredAndExcludedByAnnotations() {
        assertHostError(
                "The aspect of the system a both requires and excludes Frozen, so it can never match: keep one",
                "void a",
                "@Simulation\n    @With(Frozen.class)\n    @Without(Frozen.class)\n    void a(Position p) {}");
    }

    @Test
    void requiredByAnnotationExcludedByAReusableAspect() {
        assertHostError(
                "The aspect of the system a both requires and excludes Dead",
                "void a",
                "@Simulation\n    @ActiveEnemy\n    @With(Dead.class)\n    void a(Position p) {}");
    }

    @Test
    void requiredByAReusableAspectExcludedByAnnotation() {
        assertHostError(
                "The aspect of the system a both requires and excludes Enemy",
                "void a",
                "@Simulation\n    @ActiveEnemy\n    @Without(Enemy.class)\n    void a(Position p) {}");
    }

    @Test
    void parameterExcluded() {
        assertHostError(
                "v takes Velocity, which the aspect excludes, so the system could never run: remove the parameter or"
                        + " the exclusion",
                "Velocity v",
                "@Simulation\n    @Without(Velocity.class)\n    void b(Position p,\n            Velocity v) {}");
    }

    @Test
    void nullableParameterExcluded() {
        assertHostError(
                "v takes Velocity, which the aspect excludes",
                "Velocity v",
                "@Simulation\n    @Without(Velocity.class)\n    void b(Position p,\n"
                        + "            @Nullable Velocity v) {}");
    }

    @Test
    void parameterExcludedByAReusableAspect() {
        var aspect = source("example.Still", """
                package example;

                import be.imgn.ecs.AspectAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @AspectAnnotation(without = Velocity.class)
                @Target(ElementType.METHOD)
                public @interface Still {}
                """);
        var text = HOST.formatted("@Simulation\n    @Still\n    void b(Position p,\n            Velocity v) {}");
        assertOneError(
                "v takes Velocity, which the aspect excludes",
                text,
                "Velocity v",
                with(aspect, source("example.Host", text)));
    }

    @Test
    void everyWithAnyAlternativeExcluded() {
        assertHostError(
                "The aspect of the system a excludes every @WithAny alternative, so it can never match: keep one"
                        + " alternative out of the exclusions",
                "void a",
                "@Simulation\n    @WithAny({Burning.class, Poisoned.class})\n"
                        + "    @Without({Poisoned.class, Burning.class})\n    void a(Position p) {}");
    }

    @Test
    void onlyNullableComponents() {
        assertHostError(
                "Every component parameter of c is @Nullable, and its aspect requires nothing, so c would be a"
                        + " no-entity system, which runs once per tick with no entity: make one parameter non-null, or"
                        + " require a component with @With, @WithAny or an aspect annotation",
                "void c",
                "@Simulation\n    void c(@Nullable Position p) {}");
    }

    @Test
    void onlyNullableComponentsWithExclusions() {
        assertHostError(
                "Every component parameter of c is @Nullable",
                "void c",
                "@Simulation\n    @Without(Dead.class)\n    void c(@Nullable Position p, @Nullable Velocity v) {}");
    }

    @Test
    void nullableComponentRequiredByTheAspect() {
        assertHostError(
                "Velocity is required by the aspect, so v is never null: remove @Nullable",
                "Velocity v",
                "@Simulation\n    @With(Velocity.class)\n    void f(Position p,\n            @Nullable Velocity v) {}");
    }

    @Test
    void nullableComponentRequiredByAReusableAspect() {
        var aspect = source("example.Moving", """
                package example;

                import be.imgn.ecs.AspectAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @AspectAnnotation(with = Velocity.class)
                @Target(ElementType.METHOD)
                public @interface Moving {}
                """);
        var text = HOST.formatted(
                "@Simulation\n    @Moving\n    void f(Position p,\n            @Nullable Velocity v) {}");
        assertOneError(
                "Velocity is required by the aspect, so v is never null: remove @Nullable",
                text,
                "Velocity v",
                with(aspect, source("example.Host", text)));
    }

    @Test
    void nullableOnWorld() {
        assertHostError(
                "@Nullable applies to component parameters, null on the entities without the component, and world is"
                        + " never null: remove @Nullable",
                "World world",
                "@Simulation\n    void a(Position p,\n            @Nullable World world) {}");
    }

    @Test
    void nullableOnCommands() {
        assertHostError(
                "and commands is never null: remove @Nullable",
                "Commands commands",
                "@Simulation\n    void a(Position p,\n            @Nullable Commands commands) {}");
    }

    @Test
    void nullableOnAStore() {
        assertHostError(
                "and positions is never null: remove @Nullable",
                "Store<Position> positions",
                "@Simulation\n    void a(Velocity v,\n            @Nullable Store<Position> positions) {}");
    }

    @Test
    void nullableOnTheEntityId() {
        assertHostError(
                "and self is never null: remove @Nullable",
                "long self",
                "@Simulation\n    void a(Position p,\n            @EntityId @Nullable long self) {}");
    }

    @Test
    void nullableOnATag() {
        assertHostError(
                "Enemy is a tag, which has no value to pass to a system: use Store<Enemy> to test, add or remove it",
                "Enemy enemy",
                "@Simulation\n    void a(Position p,\n            @Nullable Enemy enemy) {}");
    }

    @Test
    void nullableOnALoneTag() {
        assertHostError(
                "Burning is a tag, which has no value to pass to a system: use Store<Burning> to test, add or remove"
                        + " it",
                "Burning burning",
                "@Simulation\n    void a(@Nullable Burning burning) {}");
    }

    @Test
    void nullableOnATagTheAspectRequires() {
        assertHostError(
                "Burning is a tag, which has no value to pass to a system: use Store<Burning> to test, add or remove"
                        + " it",
                "Burning burning",
                "@Simulation\n    @With(Burning.class)\n"
                        + "    void a(Position p,\n            @Nullable Burning burning) {}");
    }

    @Test
    void nullableOnATagTheAspectExcludes() {
        assertHostError(
                "Burning is a tag, which has no value to pass to a system: use Store<Burning> to test, add or remove"
                        + " it",
                "Burning burning",
                "@Simulation\n    @Without(Burning.class)\n"
                        + "    void a(Position p,\n            @Nullable Burning burning) {}");
    }

    @Test
    void readOnAQuery() {
        assertHostError(
                "A Query only reads: remove @Read from enemies",
                "Query enemies",
                "@Simulation\n    void a(Position p,\n            @Read @With(Enemy.class) Query enemies) {}");
    }

    @Test
    void nullableOnAQuery() {
        assertHostError(
                "A Query parameter is never null: remove @Nullable from enemies",
                "Query enemies",
                "@Simulation\n    void a(Position p,\n            @With(Enemy.class) @Nullable Query enemies) {}");
    }

    @Test
    void queryWithoutAspect() {
        assertHostError(
                "The Query all needs an aspect that requires a component, with @With, @WithAny or an aspect"
                        + " annotation: without one, it would hold every entity",
                "Query all",
                "@Simulation\n    void d(Position p,\n            Query all) {}");
    }

    @Test
    void queryWithExclusionsOnly() {
        assertHostError(
                "The Query alive needs an aspect that requires a component",
                "Query alive",
                "@Simulation\n    void d(Position p,\n            @Without(Dead.class) Query alive) {}");
    }

    @Test
    void impossibleQuery() {
        assertHostError(
                "The aspect of the Query none both requires and excludes Frozen, so it can never match: keep one",
                "Query none",
                "@Simulation\n    void d(Position p,\n"
                        + "            @With(Frozen.class) @Without(Frozen.class) Query none) {}");
    }

    @Test
    void impossibleQueryThroughAReusableAspect() {
        assertHostError(
                "The aspect of the Query none both requires and excludes Frozen",
                "Query none",
                "@Simulation\n    void d(Position p,\n            @ActiveEnemy @With(Frozen.class) Query none) {}");
    }

    @Test
    void queryWithEveryAlternativeExcluded() {
        assertHostError(
                "The aspect of the Query none excludes every @WithAny alternative",
                "Query none",
                "@Simulation\n    void d(Position p,\n"
                        + "            @WithAny(Burning.class) @Without(Burning.class) Query none) {}");
    }

    @Test
    void noComponentParameterAndOnlyExclusions() {
        assertHostError(
                "The aspect of e requires nothing and only excludes, so e would be a no-entity system, which runs once"
                        + " per tick with no entity to exclude: require a component with @With, @WithAny or an aspect"
                        + " annotation, or remove the exclusions",
                "void e",
                "@Simulation\n    @Without(Dead.class)\n    void e(@EntityId long entity, Commands commands) {}");
    }

    @Test
    void aspectAnnotationOnAComponentParameter() {
        assertHostError(
                "@With applies to system methods and their Query parameters, and p is a example.Position: move it to"
                        + " the method or to a Query parameter, or remove it",
                "Position p",
                "@Simulation\n    void a(Velocity v,\n            @With(Enemy.class) Position p) {}");
    }

    @Test
    void reusableAspectOnAStoreParameter() {
        assertHostError(
                "@ActiveEnemy applies to system methods and their Query parameters, and positions is a"
                        + " be.imgn.ecs.Store<example.Position>: move it to the method or to a Query parameter, or"
                        + " remove it",
                "Store<Position> positions",
                "@Simulation\n    void a(Velocity v,\n            @ActiveEnemy Store<Position> positions) {}");
    }

    @Test
    void aspectAnnotationOnAMethodThatIsNotASystem() {
        assertHostError(
                "@Without applies to system methods and their Query parameters, and helper has no group, phase"
                        + " or @Standalone annotation: add one, or remove it",
                "@Without(Dead.class)",
                "@Simulation\n    void a(Position p) {}\n\n    @Without(Dead.class)\n    void helper() {}");
    }

    @Test
    void reusableAspectOnAMethodThatIsNotASystem() {
        assertHostError(
                "@ActiveEnemy applies to system methods and their Query parameters, and helper has no group,"
                        + " phase or @Standalone annotation: add one, or remove it",
                "@ActiveEnemy",
                "@ActiveEnemy\n    void helper() {}");
    }

    @Test
    void aspectAnnotationOnAParameterOfAMethodThatIsNotASystem() {
        assertHostError(
                "@With applies to system methods and their Query parameters, and enemies is a parameter of helper,"
                        + " which is not a system: remove it",
                "Query enemies",
                "void helper(\n            @With(Enemy.class) Query enemies) {}");
    }

    @Test
    void aspectAnnotationOnAConstructorParameter() {
        assertHostError(
                "@With applies to system methods and their Query parameters, and enemies is a parameter of a"
                        + " constructor: remove it",
                "Query enemies",
                "Host(\n            @With(Enemy.class) Query enemies) {}");
    }

    @Test
    void nullableOnADelta() {
        assertHostError(
                "@Nullable applies to component parameters, null on the entities without the component, and delta"
                        + " is never null: remove @Nullable",
                "float delta",
                "@Simulation\n    void a(Position p,\n            @Nullable @Delta float delta) {}");
    }

    @Test
    void nullableOnAPlainClass() {
        assertHostError(
                "A system parameter is a component, World, Commands, Store<C>, Query, @Delta float, @EntityId long or"
                        + " a value, @V T, and s is a java.lang.String",
                "String s",
                "@Simulation\n    void a(Position p,\n            @Nullable String s) {}");
    }

    @Test
    void reusableAspectOnAClass() {
        var aspect = source("example.Everywhere", """
                package example;

                import be.imgn.ecs.AspectAnnotation;
                import java.lang.annotation.ElementType;
                import java.lang.annotation.Target;

                @AspectAnnotation(with = Enemy.class)
                @Target({ElementType.TYPE, ElementType.METHOD})
                public @interface Everywhere {}
                """);
        var text = """
                package example;

                @Everywhere
                public final class Host {}
                """;
        assertOneError(
                "@Everywhere applies to system methods and their Query parameters: remove it",
                text,
                "@Everywhere",
                with(aspect, source("example.Host", text)));
    }
}

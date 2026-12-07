package be.imgn.ecs.internal;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.lang.invoke.VarHandle;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/// Several engines share no mutable state: every static field of `be.imgn.ecs..` is a `final` constant of an
/// immutable type (a primitive, `String`, an enum, `Class` or `VarHandle`), or an entry of the allow-list below, each
/// with its reason. Imported from `target/classes` by path, so it holds whatever module mode the tests run in.
class StaticStateTest {

    private static final Set<String> IMMUTABLE_TYPES =
            Set.of(String.class.getName(), Class.class.getName(), VarHandle.class.getName());

    // Owner's binary name and field name, then the reason the field holds no engine state.
    private static final Map<String, String> ALLOWED = Map.ofEntries(
            // The bridges to package-private members of the API classes: each is set once, by its API class's static
            // initializer, and holds no engine state; the static final fields after them cache one.
            bridge("internal.ApiAccess.commands"),
            bridge("internal.ApiAccess.configs"),
            bridge("internal.ApiAccess.cursors"),
            bridge("internal.ApiAccess.queries"),
            bridge("internal.ApiAccess.templates"),
            bridge("internal.QueryState.CURSORS"),
            bridge("internal.StoreSupportImpl.COMMANDS"),
            bridge("spi.Cursors.ACCESS"),
            bridge("spi.Queries.ACCESS"),
            // Immutable values.
            entry("EngineConfig.DEFAULTS", "the default configuration, immutable"),
            entry("EngineConfig$Composition.NONE", "no filter and no required group, immutable"),
            entry("spi.SystemAccess.DEFAULT", "the default access, an immutable record"),
            entry("internal.KeylessNode.INSTANCE", "a stateless node"),
            entry("internal.SnapshotWriter.CODES", "the kinds' codes, an unmodifiable list of enum constants"),
            entry("spi.Snapshots.POSITIONS", "each enum's constant positions, derived from its class alone"),
            entry(
                    "$ChildOf$$Component.SERIALIZED",
                    "the generated descriptor's serialized columns, an immutable List.of of records"),
            // Empty arrays.
            empty("Cursor.NO_ENTITIES"),
            empty("internal.Catalogue.NO_CONSTANTS"),
            empty("internal.EntityRecords.EMPTY"),
            empty("internal.SnapshotReader.NO_INTS"),
            empty("internal.SnapshotReader.NO_LONGS"),
            empty("internal.WorldImpl.NO_SYSTEMS"),
            empty("spi.GeneratedObserver.NO_TABLES"),
            empty("spi.SnapshotInput.NO_CHARS"),
            empty("spi.Table.NONE"),
            // Stateless comparators.
            comparator("internal.Composition.BY_HOST"),
            comparator("internal.EngineImpl.OBSERVER_ORDER"),
            comparator("internal.Schedule.KEY"),
            comparator("internal.Values.ORDER"));

    private static Map.Entry<String, String> entry(String field, String reason) {
        return Map.entry("be.imgn.ecs." + field, reason);
    }

    private static Map.Entry<String, String> bridge(String field) {
        return entry(field, "an ApiAccess bridge, set once by its API class and holding no engine state");
    }

    private static Map.Entry<String, String> empty(String field) {
        return entry(field, "an empty array");
    }

    private static Map.Entry<String, String> comparator(String field) {
        return entry(field, "a stateless comparator");
    }

    @Test
    void staticFieldsAreImmutableConstants() {
        var classes = new ClassFileImporter().importPath(Path.of("target", "classes"));

        fields().that()
                .areStatic()
                .and()
                .areDeclaredInClassesThat()
                .resideInAPackage("be.imgn.ecs..")
                .should(beImmutableConstants())
                .check(classes);
    }

    @Test
    void everyAllowedFieldExists() {
        var classes = new ClassFileImporter().importPath(Path.of("target", "classes"));

        for (var name : ALLOWED.keySet()) {
            var dot = name.lastIndexOf('.');
            assertThat(classes.get(name.substring(0, dot)).tryGetField(name.substring(dot + 1)))
                    .as(name)
                    .isPresent();
        }
    }

    private static ArchCondition<JavaField> beImmutableConstants() {
        return new ArchCondition<>("be final constants of immutable types, or allowed with a reason") {
            @Override
            public void check(JavaField field, ConditionEvents events) {
                var name = field.getOwner().getName() + "." + field.getName();
                var modifiers = field.getModifiers();
                var type = field.getRawType();
                var immutable = modifiers.contains(JavaModifier.FINAL)
                        && (type.isPrimitive() || type.isEnum() || IMMUTABLE_TYPES.contains(type.getName()));
                var allowed = immutable || modifiers.contains(JavaModifier.SYNTHETIC) || ALLOWED.containsKey(name);
                events.add(new SimpleConditionEvent(field, allowed, name + " is " + modifiers + " " + type.getName()));
            }
        };
    }
}

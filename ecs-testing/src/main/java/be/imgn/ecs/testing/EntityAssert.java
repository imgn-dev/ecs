package be.imgn.ecs.testing;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import be.imgn.ecs.World;
import java.util.ArrayList;
import java.util.List;
import org.assertj.core.api.AbstractAssert;
import org.assertj.core.api.ObjectAssert;

/// Assertions on an entity of a test engine's world, between ticks. Messages name the entity by its handle.
public final class EntityAssert extends AbstractAssert<EntityAssert, Long> {

    private final TestEngine test;
    private final World world;
    private final long entity;

    EntityAssert(TestEngine test, long entity) {
        super(entity, EntityAssert.class);
        this.test = test;
        this.world = test.world();
        this.entity = entity;
    }

    /// Verifies that the entity is alive.
    ///
    /// @return this assertion
    public EntityAssert isAlive() {
        if (!world.isAlive(entity)) {
            failWithMessage("Expected entity %s to be alive but it is destroyed", handle());
        }
        return this;
    }

    /// Verifies that the entity is destroyed.
    ///
    /// @return this assertion
    public EntityAssert isDestroyed() {
        if (world.isAlive(entity)) {
            failWithMessage("Expected entity %s to be destroyed but it is alive", handle());
        }
        return this;
    }

    /// Verifies that the entity is alive and has every component given, tags included.
    ///
    /// @param components the components
    /// @return this assertion
    /// @throws IllegalArgumentException if a class is not a component of the world
    public EntityAssert has(Class<?>... components) {
        var missing = new ArrayList<String>();
        alive("to have " + names(List.of(components)));
        for (var component : components) {
            if (!world.has(entity, requireNonNull(component, "component"))) {
                missing.add(component.getName());
            }
        }
        if (!missing.isEmpty()) {
            failWithMessage(
                    "Expected entity %s to have %s but it lacks %s", handle(), names(List.of(components)), missing);
        }
        return this;
    }

    /// Verifies that the entity is alive and has none of the components given, tags included.
    ///
    /// @param components the components
    /// @return this assertion
    /// @throws IllegalArgumentException if a class is not a component of the world
    public EntityAssert doesNotHave(Class<?>... components) {
        var present = new ArrayList<String>();
        alive("not to have " + names(List.of(components)));
        for (var component : components) {
            if (world.has(entity, requireNonNull(component, "component"))) {
                present.add(component.getName());
            }
        }
        if (!present.isEmpty()) {
            failWithMessage(
                    "Expected entity %s not to have %s but it has %s", handle(), names(List.of(components)), present);
        }
        return this;
    }

    /// Reads the entity's component into a new detached value, `world.newValue(type)`, through the world's store,
    /// and starts assertions on that value, in either component shape.
    ///
    /// @param <C> the component type
    /// @param type the component type itself
    /// @return assertions on the value read
    /// @throws IllegalArgumentException if `type` is a tag, which stores nothing: use [#has(Class...)]; or if it is
    ///     not a component of the world
    public <C> ObjectAssert<C> component(Class<C> type) {
        requireNonNull(type, "type");
        checkArgument(!test.isTag(type), "%s is a tag, which stores nothing: use has", type.getName());
        alive("to have component " + type.getName());
        if (!world.has(entity, type)) {
            failWithMessage("Expected entity %s to have component %s but it lacks it", handle(), type.getName());
        }
        var value = world.newValue(type);
        world.store(type).read(entity, value);
        return new ObjectAssert<>(value);
    }

    private void alive(String expectation) {
        if (!world.isAlive(entity)) {
            failWithMessage("Expected entity %s %s but it is destroyed", handle(), expectation);
        }
    }

    private String handle() {
        return "0x%016x".formatted(entity);
    }

    private static List<String> names(List<Class<?>> components) {
        var names = new ArrayList<String>(components.size());
        for (var component : components) {
            names.add(String.valueOf(component == null ? null : component.getName()));
        }
        return names;
    }
}

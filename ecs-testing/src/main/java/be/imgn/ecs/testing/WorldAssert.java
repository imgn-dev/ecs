package be.imgn.ecs.testing;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.World;
import org.assertj.core.api.AbstractAssert;

/// Assertions on a test engine's world, between ticks.
///
/// Template rows are in no table of the world, so they count toward no assertion.
public final class WorldAssert extends AbstractAssert<WorldAssert, World> {

    private final TestEngine test;

    WorldAssert(TestEngine test) {
        super(test.world(), WorldAssert.class);
        this.test = test;
    }

    /// Verifies the number of live entities.
    ///
    /// @param expected the expected number
    /// @return this assertion
    public WorldAssert hasEntityCount(int expected) {
        var count = actual.entityCount();
        if (count != expected) {
            failWithMessage("Expected the world to hold %d entities but it holds %d", expected, count);
        }
        return this;
    }

    /// Verifies that the world holds no live entity.
    ///
    /// @return this assertion
    public WorldAssert hasNoEntities() {
        var count = actual.entityCount();
        if (count != 0) {
            failWithMessage("Expected the world to hold no entities but it holds %d", count);
        }
        return this;
    }

    /// Verifies the number of entities matching an aspect, counted by a query the test engine keeps per aspect, so
    /// equal aspects share one query.
    ///
    /// @param aspect the aspect
    /// @param expected the expected number
    /// @return this assertion
    /// @throws NullPointerException if `aspect` is `null`
    public WorldAssert hasEntitiesMatching(Aspect aspect, int expected) {
        var count = test.query(aspect).count();
        if (count != expected) {
            failWithMessage("Expected %d entities matching %s but %d match", expected, aspect, count);
        }
        return this;
    }

    /// Starts assertions on an entity of the world.
    ///
    /// @param entity the entity's handle
    /// @return the entity's assertions
    public EntityAssert entity(long entity) {
        return new EntityAssert(test, entity);
    }
}

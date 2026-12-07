/// Testing support for imgn ecs.
///
/// [TestEngine] builds an engine over a fresh injector, keeping only the hosts and groups a test names, and
/// [EcsAssertions] starts AssertJ assertions on its world and entities:
///
/// ```java
/// try (var test = TestEngine.builder().hosts(Movement.class).build()) {
///     var world = test.world();
///     long entity = world.create();
///     world.add(entity, world.newValue(Position.class));
///     test.tick(Update.class, 0.5f);
///     assertThat(test).entity(entity).isAlive().has(Position.class);
/// }
/// ```
@NullMarked
package be.imgn.ecs.testing;

import org.jspecify.annotations.NullMarked;

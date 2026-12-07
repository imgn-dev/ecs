# Testing

## Testing systems

A system is a method, and could be tested by calling it with hand-made components. That tests little: what matters is
what the system does to the world, with its aspect, its buffer and its place in the schedule. `ecs-testing` builds a
real engine for one test, small enough to reason about:

```xml
<dependency>
    <groupId>be.imgn.ecs</groupId>
    <artifactId>ecs-testing</artifactId>
    <version>${ecs.version}</version>
    <scope>test</scope>
</dependency>
```

[`TestEngine`](api:be.imgn.ecs.testing.TestEngine) builds an injector and an engine, keeping only the hosts and groups
the test names, and closes both at the end:

```java
try (var test = TestEngine.builder().hosts(Poison.class).build()) {
    var world = test.world();
    long rat = world.create();
    var health = world.newValue(Health.class);
    health.points(3);
    world.add(rat, health);
    world.add(rat, Poisoned.class);

    test.tick(Battle.class, 1);
```

`hosts(Poison.class)` keeps `Poison`'s systems and observers and builds no other: the other hosts on the test
class path are not even created, so their systems cannot interfere, however many the module holds. inject still
checks their dependencies, so whatever they inject must be bound. `groups(...)` filters by group the same way. Both
are the [filters](modularity.md#filters) of the engine's configuration, combined with any filter the test's own
configuration sets.

## Assertions

[`EcsAssertions.assertThat`](api:be.imgn.ecs.testing.EcsAssertions) starts AssertJ assertions on the test engine's
world, between ticks:

```java
assertThat(test)
        .entity(rat)
        .has(Poisoned.class)
        .component(Health.class)
        .extracting(Health::points)
        .isEqualTo(2);
```

```java
assertThat(test).entity(rat).isDestroyed();
assertThat(test).hasEntitiesMatching(Aspect.with(Health.class), 0);
```

`entity` checks an entity's liveness and components, tags included; `component` reads a copy of a component into a
new value of either shape and continues with AssertJ's own assertions on it. Counting by aspect reuses one query per
aspect for the whole test. A failure names the entity by its handle, in hexadecimal, and says what the world holds
instead: which components it lacks, or that it is destroyed.

## Configuring the engine

The builder takes the engine's configuration with `config(EngineConfig)`, and binds a bean in the injector with
`bind(type, instance)`: a fixed clock, a fake network, a recording service. An `EngineConfig` cannot be bound that way,
since the builder adds its filters to the configuration it is given. `property(name, value)` and `properties(map)` set
properties on the test's injector, which inject's conditions read before system properties: a test of a conditional host
sets them there, and tests running at the same time never see each other's.

A test of [parallelism](parallelism.md#workers) passes a configuration with workers, and compares the outcome with
the same test run without them: under the parallel contract, both must be equal.

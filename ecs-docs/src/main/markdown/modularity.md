# Modularity

## Several modules

A game is rarely one module: components in one, the systems of each feature in others, a server and a client that
share some of them. ecs needs nothing global for that. `ecs-processor` generates the code beside each component and
each host, in the module that declares it, and inject finds every host of every module on the path. So each Maven
module that declares components or systems runs both processors, as in the [setup](index.md#setup), and an engine
built from the application's injector holds the systems of every module present.

Modules compiled separately can disagree: a system compiled against one version of a component, run against another.
Each generated system records the layout of every component it uses, its members' names, shapes and types, and the
engine compares it with the component on the path when it is built. A mismatch fails engine build with an
`IllegalStateException` that names the system, its module, the component, and what to recompile: the system's module,
against the component as it is now. A component missing from the path fails the same way. Nothing runs against a
layout it was not compiled for.

Other references between modules are looser by design. An `@After` or `@Before` naming a host whose module is absent
has no effect, so a feature module can order itself against another without depending on it.

## The module path

On the module path, a module that exports a package holding components or systems requires `be.imgn.ecs`
transitively. The classes generated beside them are public and use its types and inject's, so javac's `exports` lint
reports a plain `requires`, an error under `-Werror`. A module that exports none of those packages needs no
`transitive`:

```java
module game.physics {
    requires transitive be.imgn.ecs;

    exports game.physics;
    exports game.physics.components;
}
```

inject discovers the generated factories through `ServiceLoader`, so on the module path each module also declares
them in `provides` directives. The `register-factories` goal of `inject-maven-plugin` adds them to the compiled
descriptor; [inject's guide](https://imgn.dev/inject/module-path.html) explains both routes. ecs itself opens no
package: the generated code reaches private fields of a component through method handles of its own module.

## Filters

One codebase often builds several engines from the same modules: a server that never renders, a tool that only
simulates. [`EngineConfig`](api:be.imgn.ecs.EngineConfig) filters what an engine builds:

```java
var server = EngineConfig.defaults()
        .groupFilter(group -> group != Show.class)
        .requireGroups(Set.of(Serve.class));
```

A group filter keeps the systems of the groups it accepts; a phase's systems follow their group. A host filter,
`hostFilter(host -> ...)`, keeps the systems and observers of the hosts it accepts; standalone systems and observers
belong to no group and are filtered by host only. A host none of whose members is built is never created, though
inject still checks its dependencies, which must be bound. Filters set twice are combined: both apply.

A filter never breaks an ordering constraint: an `@After` or `@Before` naming a system the filter removed has no
effect, as one naming a host whose module is absent.

## Required groups

A filter that removes too much fails silently: a group with no system ticks and does nothing. `requireGroups` turns
that into a failure at engine build. An engine whose required group has no built system, in the group or in its
phases, throws `IllegalStateException` naming every such group, whether a filter, a condition or a missing module
emptied it. Requiring a phase fails too, naming its group, since only a group is ticked.

## Conditions

A host can be present only under a condition, with inject's conditioning annotations:

```java
@ConditionalOnProperty(value = "game.debug", havingValue = "true")
public class DebugOverlay {
    @Show
    void outline(@Read Position position) {}
}
```

Without the property, `DebugOverlay` is not in the injector, and the engine has none of its systems or observers.
Conditions are decided when the injector is created, before the engine is built: they choose what is on the path,
filters choose what an engine builds of it.

A condition reads the injector's own properties first, then the system property of the same name. Setting the
property on the injector keeps it local to that injector, so a test never changes global state:

```java
try (var injector = Injector.builder().property("game.debug", "true").build()) {
    assertThat(injector.getInstance(Engine.class).hasSystem(DebugOverlay.class, "outline"))
            .isTrue();
}
```

## Several engines

An injector has one engine, and an engine has its own world. Several engines in one JVM, a server and a client in
the same process or one per test, come from several injectors, each with its own configuration:

```java
try (var first = Injector.create();
        var second = Injector.create()) {
    var one = first.getInstance(Engine.class);
    var two = second.getInstance(Engine.class);
```

Engines share nothing: each has its own entities and its own workers when it has some, and two engines may be ticked
at the same time from two threads. Each injector creates its own host instances too, so a host's fields are never
shared between engines.

Two engines can also differ by condition, since each injector has its own properties: a headless server and a
client with the debug overlay, in one process.

```java
try (var server = Injector.create();
        var client = Injector.builder().property("game.debug", "true").build()) {
    var headless = server.getInstance(Engine.class);
    var windowed = client.getInstance(Engine.class);
```

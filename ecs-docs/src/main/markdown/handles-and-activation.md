# Handles and activation

A group runs all its systems on every tick. Games need more control than that: a pause menu stops the simulation but
not the camera, a debug overlay comes and goes, a level loads and its navigation data is rebuilt once. Handles give
that control from outside the systems, and a system can use them too, through its buffer. A system outside every
group, run only when the game asks, is a standalone system.

## Standalone systems

A standalone system belongs to no group: it runs only when its handle is ticked, from
[`Engine.system`](api:be.imgn.ecs.Engine).

There is no `@System` annotation: the name would shadow `java.lang.System` in every class that imports it. A system
is a method annotated in one of three ways: with a group annotation, an annotation type marked
[`@GroupingAnnotation`](api:be.imgn.ecs.GroupingAnnotation) such as the shipped `@Update`; with a phase annotation,
an annotation type marked [`@PhaseAnnotation`](api:be.imgn.ecs.PhaseAnnotation) such as the shipped `@PreUpdate`; or
with [`@Standalone`](api:be.imgn.ecs.Standalone), for a system outside every group.
[Declaring systems](systems.md#declaring-systems) shows each way.

A standalone system is declared like any other, with the parameters of its kind, and ticked through its handle:

```java
@Standalone
void rebuildPaths(@Read Position position, @Read Obstacle obstacle) {
    reach = Math.max(reach, position.x() + obstacle.radius());
}
```

```java
SystemHandle<Navigation> rebuild = engine.system(Navigation.class, "rebuildPaths");
rebuild.tick(0);
float reach = rebuild.bean().reach();
```

Use one for work the game runs on its own schedule: rebuilding navigation data after the level changed, a save, a
debug command. Since it has no group, a standalone system has no phase, takes no `@Before` or `@After`, is no
ordering target, and cannot be a `@Flush` point: its own tick applies its changes when it returns.

## System handles

[`engine.system(host, method)`](api:be.imgn.ecs.Engine) looks a system up by its host class and method name and
returns its [`SystemHandle`](api:be.imgn.ecs.SystemHandle). The lookup allocates and the handle's methods do not, so
look a handle up once and keep it; two handles of one system are equal. An unknown host or method throws
`IllegalArgumentException`, and `engine.hasSystem(host, method)` tells first whether there is one, for a system
whose module may be absent.

`bean()` returns the host instance the system runs on, the one the injector created: that is how code outside the
engine reads what a host gathered, as `reach()` above. `group()` returns the system's group, empty for a standalone
system.

## Host handles

A host often holds several systems that only make sense together.
[`SystemGroup.host(host)`](api:be.imgn.ecs.SystemGroup)
returns a [`HostHandle`](api:be.imgn.ecs.HostHandle) for every system of that host in the group, across its phases:

```java
public class Radar {
    private int sweeps;
    private int reports;

    int sweeps() {
        return sweeps;
    }

    int reports() {
        return reports;
    }

    @Sim
    void sweep() {
        sweeps++;
    }

    @PostSim
    void report() {
        reports++;
    }
}
```

```java
var sim = engine.systems(Sim.class);
HostHandle<Radar> radar = sim.host(Radar.class);

radar.deactivate();
sim.tick(1);
```

Neither `sweep` nor `report` runs in that tick. The host's systems in other groups, and its standalone systems, keep
their own state.

## Activation

Every system is active when the engine is built. A [handle](api:be.imgn.ecs.Activatable) deactivates it and
activates it again; an inactive system is skipped by its group's tick, as if it had no entity to run for:

```java
var sim = engine.systems(Sim.class);
SystemHandle<Radar> sweep = engine.system(Radar.class, "sweep");

sweep.deactivate();
sim.tick(1);
sweep.activate();
sim.tick(1);
```

What a skipped system leaves stays as it is. An interval system keeps its accumulator while inactive and resumes
with it; its phase and its ordering constraints still order the systems around it; and a `@Flush` point it carries
still applies, since the flush belongs to the group's schedule, not to the system's run.

A handle's `activate` and `deactivate` work between ticks; during a tick they throw `IllegalStateException`, because
a group must not change its set of running systems while it runs. A system records the change on its
[`Commands`](api:be.imgn.ecs.Commands) instead, and it applies with the buffer, in record order with the structural
changes:

```java
public class Power {
    private final Provider<Engine> engine;
    private @Nullable HostHandle<Radar> radar;
    private int charge = 3;

    @Inject
    public Power(Provider<Engine> engine) {
        this.engine = engine;
    }

    @Sim
    void drain(Commands commands) {
        charge--;
        if (charge == 0) {
            commands.deactivate(radar());
        }
    }

    private HostHandle<Radar> radar() {
        if (radar == null) {
            radar = engine.get().systems(Sim.class).host(Radar.class);
        }
        return radar;
    }
}
```

`Power` takes a `Provider<Engine>` rather than the engine, which is built from its systems, and looks the handle up
once, on first use. The deactivation applies when `drain`'s buffer does: at the end of the tick, or at an earlier
[flush point](structural-changes.md#flush-points), after which the radar's later systems in the same tick no longer
run. A handle of another engine is refused with `IllegalArgumentException`.

## Ticking one system

`handle.tick(delta)` runs one system on its own, grouped or standalone, as in a tick of a group holding only it: a
per-entity system over all its entities, a no-entity system once, an interval system when its interval has
accumulated, sharing its accumulator with its group's ticks. The changes it records are applied when it returns; if
it throws, they are discarded and the throwable propagates, and the next tick runs normally.

Its checks are those of a group's tick, in the same order: a negative, NaN or infinite delta throws
`IllegalArgumentException`; a tick already running, an observer running or a cursor open between ticks throws
`IllegalStateException`. Only then does an inactive system return without running. A grouped system's phase and
ordering constraints have nothing to order in a tick of one, and are ignored there.

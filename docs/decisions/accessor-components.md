# Components are interfaces of accessors, implemented by generated views

**Status:** accepted: the owner's criterion, "the more performant model", applied by the Milestone 1 spike; decided by
the owner on the aarch64 result alone at the spike gate (x86-64 unmeasured). Supersedes
[flyweight-components](flyweight-components.md).

## Context

The owner wants components to be user types and storage to be primitive arrays (vision §6). The vision left two
component models open (§10.1): plain classes copied into reusable flyweights around each call, or interfaces of
accessors implemented by generated code over the columns. The spike measured both in the exact shape each would
generate ([milestone-1-spike](../benchmarks/milestone-1-spike.md)): on the aarch64 development machine the weighted
geometric mean of accessor / flyweight is 3.44 (interval [3.27, 3.61]), every W1 cell favours accessors (1.90 to
3.27), and it is still about 1.59 without the wide-component workload. Flyweights win only tracked writes at 10k and
100k entities (0.85, 0.76). Accessor loops reach 0.56 to 1.11 of the idiomatic hand-written loop on W1, flyweight
loops 0.29 to 0.41: the accessor loop vectorizes, the flyweight one cannot. Both allocate exactly 0 bytes per tick.

## Alternatives considered

1. **Flyweights** ([flyweight-components](flyweight-components.md)): plain classes, every field copied in and out
   around each call. Slower in every workload but one; the object stores block vectorization.
2. **Interfaces of accessors with generated views** (chosen).
3. **Abstract classes with abstract accessors**: the same generated code, but a class hierarchy the user must extend,
   and no benefit over an interface (no state can live in the class).
4. **Generated value classes users instantiate** (`new PositionValue()`) to pass values around: users would name
   generated types, against [typed-stores](typed-stores.md)'s reasons.

## Decision

**Declaration.** A component is an interface annotated `@Component`. A *property* is a pair of abstract methods with
the same name: a getter `T name()` and a setter `void name(T value)`, of the same type `T`, which is a primitive, an
enum or another reference type (parameterized ones such as `List<Item>` included; a raw type anywhere in `T` is
rejected, since the generated override of a raw setter cannot compile without a `rawtypes` warning). Every abstract
method belongs to one complete pair, with one exception: the target of a `@Relation` component is a getter alone
(below). Accessors declare no checked exception and are not varargs. Properties are ordered by their getters'
declaration order, which is the column order and the serialization order. Property annotations (jspecify's
`@Nullable` on the getter's return type, `@EntityRef`, `@NotSerialized`) go on the getter; the setter parameter's
nullness must agree with the getter's, and `@Nullable` on a primitive is rejected. Reserved names: a property may not
be named after a method of `Object`, nor clash with a member of `ComponentView`. Default, static and private methods
are allowed and are not properties (`default void translate(float dx, float dy)`). The interface is top-level or
nested, accessible from the top level of its package, non-generic, not sealed, and extends no interface. An interface
without properties is a tag. Classes, records, enums and annotations are not components.

**Defaults.** A new component's properties start at their type's zero value (`0`, `false`, `null`), unless the
interface declares one `default void` method without parameters annotated `@Defaults`, which sets them through the
setters. The engine runs it once per world, when the world is built, on a view of a private one-row *defaults table*;
every add then starts from that row with one array copy per column. A reference property whose getter is not annotated
`@Nullable` and that is still `null` after `@Defaults` (or that has no `@Defaults` at all) fails the world's build,
naming the component and the property. Setters do not check nullness. Default reference values are shared by every
component created from them, so they should be immutable.

**Views.** The processor generates final view classes in the component's package, each implementing the interface
and extending `ComponentView` (`be.imgn.ecs.spi`): `attachView(table, column)` takes the component's column arrays
(once per table) and records the column holder it took them from; `pointAt(row)` sets the row (once per entity); the
accessors index the arrays directly.

- `$C$$View` reads and writes the columns.
- `$C$$ReadView` reads; its setters throw `UnsupportedOperationException` and leave the row unchanged. `@Read`
  parameters, `@Read Store<C>` stores' `get` and removal observers receive it.
- `$C$$TrackedView` (with change detection): a setter compares the bits (`Float.floatToRawIntBits`,
  `Double.doubleToRawLongBits`, identity for references), and on a difference writes, stamps the row and sets a
  `touched` flag that the loop reads once per table; the tracked views of stores and observers also raise the table's
  latest stamp on each change.
- The `@EntityRef` setters of views on live rows reject provisional handles; views on command-buffer slots accept them,
  since the flush remaps them there.

A system receives one view per component parameter; the generated loop re-points it at each row before the call. A
setter writes the column at once: nothing is written back after the call, so a component read and written through a
store in the same call stays consistent. A view is valid only until it is re-pointed: a system that keeps a view past
its call, or a caller that keeps one past the next call on the store or world that returned it, past the next
structural change between ticks, or (for a world-owned store or `World.add`) into a tick, reads and writes other rows.
Documented, and unchecked on the hot path.

**Values outside system parameters.** Every way of supplying values returns a view to set them through, never takes
an instance:

- `Store<C>`: `C get(long entity)` and `C get(Cursor cursor)` return the store's view on that row (its read view for
  a `@Read Store<C>`, and for a parameter store used outside its owner's run). `C add(Commands, long entity)` records
  an add and returns a writable view on the buffered values, which start at the defaults; recording is structural, so
  `@Read` stores record too, and a store handed to a system records only into that system's buffer. Stores the world
  owns (`world.store`) also add and remove at once between ticks; `C add(long entity)` returns a view on the row.
  Adding a present component replaces it in place: the defaults, then what the view sets.
- `World`: `<C> C add(long entity, Class<C> component)`, the generic form for setup code (a class lookup), with the
  same semantics. The events of an immediate add are dispatched when the next call on the world, its stores or
  queries, or the next tick begins, so observers see the values set through the view.
- Templates: `with(Class<C> component)` adds the defaults (or, in a derived template, the base's values),
  `with(Class<C> component, Consumer<? super C> values)` sets values through a view at setup (a lambda once per
  template, never per spawn). Templates reject relationship components.
- Relationships: the target is not settable through a view; `RelationStore<C>.add(commands, source, target)` records
  it and returns the view for the other properties; target-less adds throw. Re-targeting is adding the relationship
  again.
- Copying a component between entities reads its properties into locals, since a store hands out one view at a time.

## Reasons

- Fastest in the measured common case by a wide margin, and the gap grows with SIMD width, since the accessor loop
  vectorizes after inlining.
- A system pays only for the properties it touches: a wide component read partially costs its used columns.
- Writes go straight to the columns, so stores and parameters never overwrite each other, and `@Read` is enforced
  rather than silently ignored.
- Values flow through views everywhere, so no instance is ever created per entity, per add or per spawn.

## Consequences

- Components are no longer plain classes; the owner's brief ("Users write plain classes for components") yields to
  the owner's performance criterion, as the vision gate agreed. Arithmetic reads `p.x(p.x() + v.dx() * delta)`;
  default methods on the component can name common updates.
- Tracked writes cost more than flyweights' at small and medium sizes (the stamping view makes a call site
  bimorphic when tracked and untracked tables alternate).
- Records and classes cannot be tags; a tag is an empty interface.
- `transient` cannot mark a property: serialization uses `@NotSerialized` on the getter.
- A view has identity `equals`; values are compared property by property.
- The spike's flyweight code stays in `ecs-benchmarks` so the measurement can be repeated (x86-64 especially).

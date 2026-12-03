# Components of any shape: fields, accessors, or both

**Status:** accepted by the owner (2026-12-03, Milestone 1 spike gate). Amends
[flyweight-components](flyweight-components.md).

## Context

The spike ([milestone-1-spike](../benchmarks/milestone-1-spike.md)) measured two component shapes on aarch64. Plain
classes with fields, copied into a reusable instance around each call (flyweights), and interfaces of accessors
(`float x(); void x(float)`) implemented over the columns. Accessors were faster: 1.9 to 3.3 times in the common case,
and about 1.6 times overall once the wide-component workload is left out. The owner's direction: components are
whatever the user wants. The documentation may guide users towards the faster shape, but nothing may force it. The
only restriction is that the component type is not `final`.

## Decision

- **What a component is.** Any class or interface annotated `@Component` that is not `final`. Records and enums are
  implicitly final, so they are excluded.
- **One generated subclass per component** (`$C$$Impl`, in the component's package). It extends the class or
  implements the interface, and each member gets the fastest mechanism the shape allows:
  - *Abstract accessor pairs* (`T x()` with `void x(T)`, in an interface or an abstract class) are implemented
    directly on the column arrays: a getter returns `column[row]`, a setter stores into it. Nothing is copied.
  - *Instance fields* (any visibility) are copied from the row into the instance before the call. After the call they
    are written back (flyweight), compared bit by bit first where change tracking needs it. Fields the generated code
    can reach are accessed directly; the others (private ones, and package-private or `protected` fields of a supertype
    in another package) go through `static final` `VarHandle`s that the generated class obtains with
    `MethodHandles.privateLookupIn(D.class, lookup())`, D being the class that declares the field. That is legal without
    `opens` because D and the generated class are in the same module, and C2 reduces such handles to plain field access.
    A `final` instance field is a compile error (the owner's decision, 2026-12-03): an instance the engine builds cannot
    hold a per-entity value in it.
  - *Concrete methods* are left untouched. They see the fields and call the accessors like any other code.
  - A class may mix fields and abstract accessors; each member uses its own mechanism.
- **Columns.** One column per stored field and per accessor pair, of its type, in layout order (see *Hierarchy*).
- **Instances.** The generated subclass calls a non-private constructor of the component. Java cannot create an
  instance otherwise, so a class whose constructors are all private is a compile error. A no-argument constructor
  also gives the default values, as in the approved vision. Without one, the processor uses another non-private
  constructor and passes each parameter's zero value, and the defaults are whatever that constructor produces.
- **Abstract methods that are not accessor pairs** are compile errors: generated code cannot know what they should
  do.
- **API.** The approved API stays: values are passed as instances (`world.add(entity, value)`,
  `store.read(entity, into)`, `store.write(entity, from)`, templates' `with(value)`). The copy reads and writes
  through the component's own members, so any instance of the type works, the user's own implementations of an
  interface included. The constructor `$C$$Impl` calls is the no-argument one, or else the only non-private one with
  zero-valued arguments; several candidates, only private constructors, or checked exceptions are compile errors.
- **Guidance, not obligation.** The `@Component` Javadoc and the user documentation say, with the spike's numbers,
  that abstract accessors avoid the per-call copy (and may let C2 vectorize loops, which the spike did not measure),
  so they are the faster choice in hot systems. Fields remain fully supported.

## Details settled by speed

The owner leaves the details that follow from this decision to the fastest option ("I just want the FASTEST stuff.
You decide."). They are settled here; the vision states them.

- **Tags.** A tag is a component with no stored member: a non-final class, abstract class or interface with no stored
  field and no accessor pair. Records are final, so empty records are not tags.
- **Values of any shape.** `World.newValue(Class<C>)` (an allocation, for setup like `new`) returns a detached
  `$C$$Impl` on its own one-row columns, the class the hot path uses, so call sites that see it stay monomorphic. `new
  C()` still works for concrete classes, and so do the user's own implementations of an interface.
- **Default values** are those of a new detached `$C$$Impl`: what the constructor produces, zeros for an interface.
- **Generic `world.add(entity, value)`.** A `ClassValue` maps each runtime class to its nearest `@Component`
  supertype, computed once per class and allocation-free afterwards. A class that is two components at once is
  rejected with `IllegalArgumentException`. Typed stores never take this path.
- **Hierarchy.** Supertypes that are not components are allowed, and their instance fields are stored too; columns
  follow layout order, stable whether a type comes from sources or class files: by type (the superclass chain from the
  topmost down, then interfaces depth-first in declaration order, each once, the component last), then fields before
  accessor pairs, then by name. A pair belongs to the type declaring its getter; an accessor inherited along several
  paths is one pair; two stored members with the same name are a compile error. A field typed by a type variable of a
  generic supertype takes the component's type argument; an unresolved one is a compile error. A component that extends
  or implements another component is a compile error, as are generic, inner, local, anonymous, sealed and private
  component types, and a field of a supertype in another module (unreachable without `opens`).
- **One generated class per component.** `$C$$Impl` holds the column arrays, set by `$attach(table, firstColumn)` once
  per table (it fetches its own columns, so no signature grows with the column count), and the row, set by `$row(int)`
  once per row: the shape the spike measured. Every generated member's name starts with `$`, and a component's own
  member named so is a compile error, so generated and user members never collide. Every instance starts on its own
  one-row columns, created by its constructor before `super(...)` (flexible constructor bodies, Java 25), so setters a
  component's constructor calls already work and set the defaults. Accessor setters are plain array stores. Writing
  through a `@Read` parameter is unsupported and documented as such; accessor writes through it reach storage. There is
  no read-only class: a second class would make call sites bimorphic, the cost W3 measured.
- **Change detection for accessor writes.** In the stamping loop variant only, the loop reads the bits of the tracked
  accessor columns of the row before the call and compares them after it, as field write-back compares. Setters never
  stamp: the spike's separate stamping cursor lost W3 at 10k and 100k entities because it made call sites bimorphic.
  The change-detection milestone's benchmarks measure this choice. If the user method throws, a generated `catch`
  in the stamping variant compares and stamps the current row and raises the table's latest stamp before rethrowing.
- **`@EntityRef` and relationship targets.** `@EntityRef` goes on a `long` field or on the getter of a `long` accessor
  pair. A relation's target is a field: an accessor setter would bypass the relation index, so a `@Relation` component
  is a class with a non-final `long` target field.
- **Serialization** reads and writes columns, so private fields need nothing more. An accessor column is named after
  its accessor. Accessor columns are always serialized; a value to leave out is declared as a `transient` field.
- **Layout across compilations.** The descriptor publishes its layout as a constant: per column, the member name, its
  shape (field or accessor), type, kind and `@EntityRef`. The processor reads that constant for components of earlier
  compilations, and the layout hash covers the same data.
- **Generated classes.** `$C$$Component` stays (layout, codec, defaults, store factory, value copy); `$C$$Impl` is
  added. Columns are attached through fields, so the 255-slot limit of a `load(C, columns..., row)` signature is gone.
- **Value copy** (`world.add`, `store.write`, templates' `with`) reads the source through the component's own members.
  Those call sites stay monomorphic while one class reaches them, as with `World.newValue` values.
- **A getter without a setter** (or a setter without a getter) is a compile error. `default` methods are concrete
  methods, not accessors.
- **Fields generated code cannot reach directly** (private ones, and package-private or `protected` fields of a
  supertype in another package) go through `static final` `VarHandle`s obtained once in static initializers with
  `privateLookupIn` and invoked with exact types: class initialization, not reflection on the hot path.
- **Writes are immediate.** A throwing system leaves its accessor writes in place, as completed writes already stay.
  Reference setters store without comparing; reference fields still compare before write-back.
- **Allocation rule** (the owner's choice at the spike gate): exact per-thread allocation counts over N ticks, as
  `SpikeAllocationTest` does, replace JMH's `-prof gc` criterion, which counts JMH's own threads.

## Reasons

The user keeps the choice of shape, and each shape gets the fastest implementation it allows. The accessor shape
reaches near hand-written speed; the field shape keeps the plain-class experience of the owner's brief at the
flyweight's cost.

## Consequences

- Generated code has two mechanisms, plus their mix. The benchmarks measure each shape against its own baseline, and
  report the accessor shape against the field shape so the guidance stays backed by numbers.
- An instance received as a parameter is valid only during the call, whatever its shape: kept, its fields are
  overwritten by the next row, and its accessors read whichever row it is placed on next.
- The vision, the records built on flyweights and Milestones 1–3 follow this record; Milestones 4–13 are revised
  before their own plans.

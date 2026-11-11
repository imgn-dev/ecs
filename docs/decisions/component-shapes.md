# Components of any shape: fields, accessors, or both

**Status:** proposed to the owner (Milestone 1 spike gate). Amends [flyweight-components](flyweight-components.md);
the vision text changes only once the owner approves.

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
    are written back (flyweight), compared bit by bit first where change tracking needs it. Non-private fields are
    accessed directly. Private fields go through `static final` `VarHandle`s that the generated class obtains with
    `MethodHandles.privateLookupIn(C.class, lookup())`. That is legal without `opens` because the generated class is
    in the same module, and C2 reduces such handles to plain field access. A `final` instance field is a per-instance
    constant set by the constructor: it is not stored per entity.
  - *Concrete methods* are left untouched. They see the fields and call the accessors like any other code.
  - A class may mix fields and abstract accessors; each member uses its own mechanism.
- **Columns.** One column per stored field and per accessor pair, of its type, in declaration order.
- **Instances.** The generated subclass calls a non-private constructor of the component. Java cannot create an
  instance otherwise, so a class whose constructors are all private is a compile error. A no-argument constructor
  also gives the default values, as in the approved vision. Without one, the processor uses another non-private
  constructor and passes each parameter's zero value, and the defaults are whatever that constructor produces.
- **Abstract methods that are not accessor pairs** are compile errors: generated code cannot know what they should
  do.
- **API.** The approved API stays: values are passed as instances (`world.add(entity, value)`,
  `store.read(entity, into)`, `store.write(entity, from)`, templates' `with(value)`). The copy reads and writes
  through the component's own members, so any instance of the type works, the user's own implementations of an
  interface included.
- **Guidance, not obligation.** The `@Component` Javadoc and the user documentation say, with the spike's numbers,
  that abstract accessors avoid the per-call copy and let the JIT vectorize loops, so they are the faster choice in
  hot systems. Fields remain fully supported.

## Reasons

The user keeps the choice of shape, and each shape gets the fastest implementation it allows. The accessor shape
reaches near hand-written speed; the field shape keeps the plain-class experience of the owner's brief at the
flyweight's cost.

## Consequences

- Generated code has two mechanisms, plus their mix. The benchmarks measure each shape against its own baseline, and
  report the accessor shape against the field shape so the guidance stays backed by numbers.
- The field shape keeps the flyweight caveat: an instance is valid only during the call.
- The change to the vision (§3.2 components, §4.1 and §4.3 generated code, §10.1) and to Milestones 1–3 is written
  only after the owner approves this record.

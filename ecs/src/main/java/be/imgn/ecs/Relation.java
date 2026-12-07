package be.imgn.ecs;

import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Marks a component class as a relationship: its one [EntityRef] member, a non-final `long` field, is its target,
/// and the engine keeps a reverse index from each target to the entities holding the relationship towards it, its
/// sources.
///
/// An entity holds at most one instance of each relationship, so it has one target per relationship component; the
/// other members are ordinary data, of either shape. An accessor target and `@Relation` on an interface are compile
/// errors: an accessor's setter would write the cell past the index.
///
/// A relationship is added with a value, which carries its target: a value-less add (`store.add(commands, entity)`,
/// `store.add(entity)`, `world.add(entity, C.class)`) throws [IllegalArgumentException]. Every add copies the value
/// complete, target included: adding it again to an entity that has it re-targets it, relinking the entity under its
/// new target (or keeping its place in the list if the target is unchanged), stamping it changed and raising no
/// `@OnAdd`. The target is never written back: write-backs of a system or an observer and `Store.write` copy every
/// member but the target.
///
/// Between ticks, adding a relationship whose target is provisional, `0L` or dead throws [IllegalArgumentException]
/// and leaves the world unchanged. At a flush, where the target may have died earlier in the same flush, the add
/// applies [#onTargetDestroyed()] as if its target had just been destroyed.
///
/// The sources of a target are walked through [RelationStore], most recently linked first. During a tick the index is
/// frozen with the structure.
///
/// @since 0.1.0
@Retention(CLASS)
@Target(TYPE)
public @interface Relation {

    /// Returns what happens to the sources when their target is destroyed.
    ///
    /// @return the policy, [OnTargetDestroyed#REMOVE] by default
    /// @since 0.1.0
    OnTargetDestroyed onTargetDestroyed() default OnTargetDestroyed.REMOVE;
}

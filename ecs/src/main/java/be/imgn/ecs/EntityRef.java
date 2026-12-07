package be.imgn.ecs;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.RetentionPolicy.CLASS;

import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/// Marks a `long` member of a component as an entity reference: a `long` field, or the getter of a `long` accessor
/// pair.
///
/// The engine checks and remaps references, nothing more: a value recorded into [Commands] may hold a provisional
/// handle of the current flush, which is replaced by the real handle when the buffer is applied; a provisional handle
/// outside its buffer's range is rejected with [IllegalArgumentException] when the value is recorded, and any
/// provisional handle is rejected by the immediate calls between ticks (`World.add`, `Store.add(entity, value)`).
/// Write-backs and `Store.write` do not check references: keeping a provisional handle past its flush is invalid.
///
/// A plain reference is never followed nor indexed: the entity it names may die, and [World#isAlive(long)] tells.
/// A [Relation] component's reference is its target, which the engine indexes.
///
/// @since 0.1.0
@Retention(CLASS)
@Target({FIELD, METHOD})
public @interface EntityRef {}

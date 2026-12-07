package be.imgn.ecs.processor;

import javax.lang.model.element.TypeElement;

/// An ordering constraint of a system, `@Before` or `@After`, checked.
///
/// @param before whether the system runs before the target, else after it
/// @param host the target's class
/// @param method the target system's name, or empty for every system of the host in the constrained system's group
/// and phase
record ConstraintModel(boolean before, TypeElement host, String method) {}

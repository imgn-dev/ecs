package be.imgn.ecs.tests;

import be.imgn.ecs.GroupingAnnotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/// The recharge systems: over fields reached through `VarHandle`s and an accessor pair whose value copy goes through
/// `MethodHandle`s, without allocating.
@GroupingAnnotation
@Target(ElementType.METHOD)
public @interface Recharge {}

package be.imgn.ecs.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.OnTargetDestroyed;
import be.imgn.ecs.Relation;

/// A test relationship, a relationship whose sources keep their stale value ([OnTargetDestroyed#NONE]).
@Component
@Relation(onTargetDestroyed = OnTargetDestroyed.NONE)
public class Grudge extends Link {}

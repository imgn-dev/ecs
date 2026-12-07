package be.imgn.ecs.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.OnTargetDestroyed;
import be.imgn.ecs.Relation;

/// A test relationship, a relationship removed from its sources when their target dies ([OnTargetDestroyed#REMOVE]).
@Component
@Relation(onTargetDestroyed = OnTargetDestroyed.REMOVE)
public class Leash extends Link {}

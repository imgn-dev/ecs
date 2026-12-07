package be.imgn.ecs.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.OnTargetDestroyed;
import be.imgn.ecs.Relation;

/// A test relationship, a relationship whose sources die with their target ([OnTargetDestroyed#DESTROY_SOURCE]).
@Component
@Relation(onTargetDestroyed = OnTargetDestroyed.DESTROY_SOURCE)
public class Bond extends Link {}

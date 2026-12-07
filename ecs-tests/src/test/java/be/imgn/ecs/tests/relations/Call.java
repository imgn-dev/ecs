package be.imgn.ecs.tests.relations;

import be.imgn.ecs.ChildOf;
import be.imgn.ecs.Commands;
import be.imgn.ecs.RelationStore;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.relations.components.LastAttacker;
import be.imgn.ecs.tests.relations.components.Targets;

/// What a scripted member received, handed to its script.
///
/// @param entity the entity of the event, or `0` for a system
/// @param world the world
/// @param commands the member's buffer
/// @param parents the member's `ChildOf` store
/// @param targets the member's `Targets` store
/// @param attackers the member's `LastAttacker` store
public record Call(
        long entity,
        World world,
        Commands commands,
        RelationStore<ChildOf> parents,
        RelationStore<Targets> targets,
        RelationStore<LastAttacker> attackers) {}

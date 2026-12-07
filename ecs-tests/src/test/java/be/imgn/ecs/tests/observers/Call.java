package be.imgn.ecs.tests.observers;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Query;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Trigger;
import be.imgn.ecs.tests.components.Vitality;

/// What a scripted member received, handed to its script.
///
/// @param entity the entity of the event, or `0` for a system
/// @param world the world
/// @param commands the member's buffer
/// @param vitality the member's vitality store
/// @param triggers the member's trigger store
/// @param query the member's query of entities with a vitality
public record Call(
        long entity, World world, Commands commands, Store<Vitality> vitality, Store<Trigger> triggers, Query query) {}

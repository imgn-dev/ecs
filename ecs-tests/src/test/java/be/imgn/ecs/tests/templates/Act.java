package be.imgn.ecs.tests.templates;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.templates.components.Station;
import be.imgn.ecs.tests.templates.components.Turret;

/// What a scripted yard system received, handed to the script a test set.
///
/// @param world the world
/// @param commands the system's buffer
/// @param stations the system's store of stations
/// @param turrets the system's store of turrets
public record Act(World world, Commands commands, Store<Station> stations, Store<Turret> turrets) {}

package be.imgn.ecs.benchmarks.build;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.build.components.Inventory;
import be.imgn.ecs.benchmarks.build.components.Mob;
import be.imgn.ecs.benchmarks.build.components.Shield;
import be.imgn.ecs.benchmarks.build.components.Sprite;
import be.imgn.ecs.benchmarks.build.components.Stamina;

/// Systems over the fixture's other components, one per shape the `ecs-tests` fixture covers.
final class Upkeep {

    @Simulation
    void rest(Stamina stamina, @Delta float delta) {
        stamina.current = Math.min(stamina.max(), stamina.current + delta);
    }

    @Simulation
    void wander(Mob mob, @Delta float delta) {
        mob.speed(mob.speed() + mob.pace() * delta);
    }

    @Simulation
    void recharge(Shield shield, @Delta float delta) {
        shield.recharge(delta);
    }

    @Simulation
    void animate(Sprite sprite) {
        sprite.frame++;
    }

    @Simulation
    void count(@Read Inventory inventory, Stamina stamina) {
        stamina.current -= inventory.items().size();
    }
}

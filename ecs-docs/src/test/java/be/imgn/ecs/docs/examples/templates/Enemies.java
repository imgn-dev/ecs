package be.imgn.ecs.docs.examples.templates;

import be.imgn.ecs.Template;
import be.imgn.ecs.World;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

@Singleton
public class Enemies {
    private final Template goblin;
    private final Template archer;

    @Inject
    public Enemies(World world) {
        var health = world.newValue(Health.class);
        health.points(30);
        goblin = world.template()
                .with(world.newValue(Position.class))
                .with(health)
                .tag(Enemy.class)
                .build();
        archer = goblin.derive().with(new Bow()).build();
    }

    Template goblin() {
        return goblin;
    }

    Template archer() {
        return archer;
    }
}

package be.imgn.ecs.tests;

import be.imgn.ecs.EntityId;
import be.imgn.ecs.Read;
import be.imgn.ecs.tests.Readings.ChargeReading;
import be.imgn.ecs.tests.Readings.HealthReading;
import be.imgn.ecs.tests.Readings.InventoryReading;
import be.imgn.ecs.tests.Readings.MobReading;
import be.imgn.ecs.tests.Readings.PositionReading;
import be.imgn.ecs.tests.Readings.ShieldReading;
import be.imgn.ecs.tests.Readings.SpriteReading;
import be.imgn.ecs.tests.Readings.StaminaReading;
import be.imgn.ecs.tests.Readings.TargetReading;
import be.imgn.ecs.tests.components.Charge;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Inventory;
import be.imgn.ecs.tests.components.Mob;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Shield;
import be.imgn.ecs.tests.components.Sprite;
import be.imgn.ecs.tests.components.Stamina;
import be.imgn.ecs.tests.components.Target;
import be.imgn.inject.Inject;

/// Systems that copy each entity's component values into `Readings`: the world has no other read access before
/// typed stores, so the tests observe it through generated systems.
public final class Inspection {

    private final Readings readings;

    @Inject
    public Inspection(Readings readings) {
        this.readings = readings;
    }

    @Inspect
    void position(@Read Position position, @EntityId long entity) {
        readings.put(entity, new PositionReading(position.x(), position.y()));
    }

    @Inspect
    void stamina(@Read Stamina stamina, @EntityId long entity) {
        readings.put(entity, new StaminaReading(stamina.current, stamina.maximum()));
    }

    @Inspect
    void mob(@Read Mob mob, @EntityId long entity) {
        readings.put(entity, new MobReading(mob.armor(), mob.kind(), mob.level(), mob.name, mob.speed()));
    }

    @Inspect
    void shield(@Read Shield shield, @EntityId long entity) {
        readings.put(entity, new ShieldReading(shield.level()));
    }

    @Inspect
    void sprite(@Read Sprite sprite, @EntityId long entity) {
        readings.put(entity, new SpriteReading(sprite.layer, sprite.name, sprite.frame, sprite.visible));
    }

    @Inspect
    void target(@Read Target target, @EntityId long entity) {
        readings.put(entity, new TargetReading(target.entity));
    }

    @Inspect
    void charge(@Read Charge charge, @EntityId long entity) {
        readings.put(entity, new ChargeReading(charge.value));
    }

    @Inspect
    void health(@Read Health health, @EntityId long entity) {
        readings.put(entity, new HealthReading(health.points));
    }

    @Inspect
    void inventory(@Read Inventory inventory, @EntityId long entity) {
        readings.put(entity, new InventoryReading(inventory.items()));
    }
}

package be.imgn.ecs.tests;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Read;
import be.imgn.ecs.tests.components.Inventory;
import be.imgn.ecs.tests.components.Item;
import be.imgn.ecs.tests.components.Layer;
import be.imgn.ecs.tests.components.Mob;
import be.imgn.ecs.tests.components.Position;
import be.imgn.ecs.tests.components.Shield;
import be.imgn.ecs.tests.components.Sprite;
import be.imgn.ecs.tests.components.Stamina;
import be.imgn.ecs.tests.components.Target;
import java.util.ArrayList;
import java.util.List;

/// Systems over every component shape, each reading and writing through the component's own members.
public final class Caretaker {

    /// The level from which a mob is drawn on the user interface layer.
    static final int UI_LEVEL = 3;

    /// How much `look` changes a sprite's frame, which a `@Read` parameter does not write back.
    static final int FRAME_STEP = 100;

    // A public field and a private one (through a VarHandle), each read and written.
    @Upkeep
    void rest(Stamina stamina, @Delta float delta) {
        stamina.regain(delta);
        if (stamina.current == stamina.maximum()) {
            stamina.train(1);
        }
    }

    // The mix: a package-private field of the superclass, private fields (one typed by its type variable), a public
    // field and an accessor pair, beside an accessor component.
    @Upkeep
    void grow(Mob mob, Position position) {
        mob.levelUp();
        mob.armor(mob.armor() + 1);
        if (mob.level() >= UI_LEVEL) {
            mob.kind(Layer.UI);
        }
        mob.name = mob.name + "+";
        position.x(position.x() + mob.speed());
    }

    @Upkeep
    void charge(Shield shield, @Delta float delta) {
        shield.charge(delta);
    }

    // Writing through a @Read parameter is unsupported; its fields are not written back.
    @Upkeep
    void look(@Read Sprite sprite, Target target) {
        target.entity = sprite.frame;
        sprite.frame += FRAME_STEP;
        sprite.name = "changed";
    }

    @Upkeep
    void pack(Inventory inventory) {
        var items = inventory.items();
        var packed = new ArrayList<Item>(items == null ? List.of() : items);
        packed.add(new Item("map"));
        inventory.items(List.copyOf(packed));
    }
}

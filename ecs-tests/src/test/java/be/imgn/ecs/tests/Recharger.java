package be.imgn.ecs.tests;

import be.imgn.ecs.Delta;
import be.imgn.ecs.tests.components.Shield;
import be.imgn.ecs.tests.components.Stamina;

/// Systems that allocate nothing, over the members generated code reaches through handles.
public final class Recharger {

    // Stamina's private maximum is loaded and stored through a VarHandle.
    @Recharge
    void rest(Stamina stamina, @Delta float delta) {
        stamina.regain(delta);
    }

    // Shield's protected accessor pair, whose value copy goes through MethodHandles.
    @Recharge
    void charge(Shield shield, @Delta float delta) {
        shield.charge(delta);
    }
}

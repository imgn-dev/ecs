package be.imgn.ecs.docs.examples.handlesandactivation;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Engine;
import be.imgn.ecs.HostHandle;
import be.imgn.inject.Inject;
import be.imgn.inject.Provider;
import org.jspecify.annotations.Nullable;

public class Power {
    private final Provider<Engine> engine;
    private @Nullable HostHandle<Radar> radar;
    private int charge = 3;

    @Inject
    public Power(Provider<Engine> engine) {
        this.engine = engine;
    }

    @Sim
    void drain(Commands commands) {
        charge--;
        if (charge == 0) {
            commands.deactivate(radar());
        }
    }

    private HostHandle<Radar> radar() {
        if (radar == null) {
            radar = engine.get().systems(Sim.class).host(Radar.class);
        }
        return radar;
    }

    void recharge() {
        charge = 3;
    }
}

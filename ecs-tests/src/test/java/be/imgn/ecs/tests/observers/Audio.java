package be.imgn.ecs.tests.observers;

import be.imgn.ecs.Changed;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.Read;
import be.imgn.ecs.tests.components.Armor;
import be.imgn.ecs.tests.components.Echo;
import be.imgn.ecs.tests.components.Exploding;
import be.imgn.ecs.tests.components.Locus;
import be.imgn.ecs.tests.components.Muffled;
import be.imgn.inject.Inject;
import org.jspecify.annotations.Nullable;

/// The milestone's `Audio`: a provider of the listener's position, and observers consuming it once per batch.
public final class Audio {

    private final Vec2 ears = new Vec2();
    private final Ledger ledger;
    private int ticks;

    /// Creates the host.
    ///
    /// @param ledger the ledger
    @Inject
    public Audio(Ledger ledger) {
        this.ledger = ledger;
    }

    @Vigil
    @ListenerPosition
    Vec2 listener() {
        ticks++;
        ears.set(ticks, -ticks);
        return ears;
    }

    @OnAdd(Exploding.class)
    void boom(@Read Locus locus, @ListenerPosition @Nullable Vec2 listener) {
        ledger.add("boom " + locus.x() + (listener == null ? " unheard" : " heard at " + listener.x()));
    }

    @OnAdd(Echo.class)
    void echo(@ListenerPosition Vec2 listener) {
        ledger.add("echo " + listener.x());
    }

    @OnAdd(Muffled.class)
    @Changed(Armor.class)
    void muffled(@EntityId long entity, @ListenerPosition Vec2 listener) {
        ledger.add("muffled " + entity + " at " + listener.x());
    }
}

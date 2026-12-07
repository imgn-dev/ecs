package be.imgn.ecs.spi;

import static java.util.Objects.requireNonNull;

import org.jspecify.annotations.Nullable;

// The starts of a system's runs or an observer's batches, shared by GeneratedSystem and GeneratedObserver so their
// change windows never drift: the previous start, the current one, and the world's counter they advance.
final class StartClock {

    private @Nullable StoreSupport stores;
    private boolean started;
    private int lastStart;
    private int since;

    void attach(StoreSupport stores) {
        this.stores = requireNonNull(stores, "stores");
    }

    // The previous start becomes since, the counter advances, and its new value is the start; a member that never
    // started gets a since older than any stamp the world keeps.
    int begin(Object member) {
        var start = stores(member).advance();
        since = started ? lastStart : start - Integer.MAX_VALUE;
        lastStart = start;
        started = true;
        return start;
    }

    int since() {
        return since;
    }

    void advance(Object member) {
        stores(member).advance();
    }

    void clampStart(int floor) {
        if (started && Stamps.newer(floor, lastStart)) {
            lastStart = floor;
        }
    }

    private StoreSupport stores(Object member) {
        var stores = this.stores;
        if (stores == null) {
            throw new IllegalStateException("The member is not attached to a world: " + member);
        }
        return stores;
    }
}

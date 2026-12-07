package be.imgn.ecs.tests.modules;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// What the modularity hosts did, per injector: how often each host was constructed and each member ran.
@Singleton
public final class Counts {

    private int stepper;
    private int tracker;
    private int painter;
    private int badged;
    private int tracked;
    private int painted;
    private int primed;
    private int overlaid;
    private int flashed;

    /// Creates empty counts.
    @Inject
    public Counts() {}

    void add(String what) {
        switch (what) {
            case "stepper" -> stepper++;
            case "tracker" -> tracker++;
            case "painter" -> painter++;
            case "badged" -> badged++;
            case "tracked" -> tracked++;
            case "painted" -> painted++;
            case "primed" -> primed++;
            case "overlaid" -> overlaid++;
            case "flashed" -> flashed++;
            default -> throw new IllegalArgumentException(what);
        }
    }

    /// Returns how many times `Stepper` was constructed.
    ///
    /// @return the count
    public int stepper() {
        return stepper;
    }

    /// Returns how many times `Tracker` was constructed.
    ///
    /// @return the count
    public int tracker() {
        return tracker;
    }

    /// Returns how many times `Painter` was constructed.
    ///
    /// @return the count
    public int painter() {
        return painter;
    }

    /// Returns how many badged entities `Stepper` observed.
    ///
    /// @return the count
    public int badged() {
        return badged;
    }

    /// Returns how many rows `Tracker` saw.
    ///
    /// @return the count
    public int tracked() {
        return tracked;
    }

    /// Returns how many rows `Painter` drew.
    ///
    /// @return the count
    public int painted() {
        return painted;
    }

    /// Returns how many times `Painter`'s phase system ran.
    ///
    /// @return the count
    public int primed() {
        return primed;
    }

    /// Returns how many times `Painter`'s standalone system ran.
    ///
    /// @return the count
    public int overlaid() {
        return overlaid;
    }

    /// Returns how many times `Beacon`'s system ran.
    ///
    /// @return the count
    public int flashed() {
        return flashed;
    }
}

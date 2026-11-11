package be.imgn.ecs.benchmarks.spike;

/**
 * Loads and uses every implementation of each component interface (plain cursor, stamping cursor, value holder) through
 * call sites of its own, as a real accessor engine would have them loaded, so class-hierarchy analysis cannot
 * devirtualize the measured calls without a type guard.
 */
final class Implementors {
    private Implementors() {}

    static void load() {
        float[] one = {0};
        var stamps = new int[1];
        var position = new PositionCursor();
        position.attach(one, one);
        var stampingPosition = new StampingPositionCursor();
        stampingPosition.attach(one, one, stamps, 1);
        touch(position);
        touch(stampingPosition);
        touch(new PositionValue());
        var velocity = new VelocityCursor();
        velocity.attach(one, one);
        var stampingVelocity = new StampingVelocityCursor();
        stampingVelocity.attach(one, one, stamps, 1);
        touch(velocity);
        touch(stampingVelocity);
        touch(new VelocityValue());
        var value = new OneCursor();
        value.attach(one);
        var stampingValue = new StampingOneCursor();
        stampingValue.attach(one, stamps, 1);
        touch(value);
        touch(stampingValue);
        touch(new OneValue());
        var wide = new WideCursor();
        wide.attach(one, one, one, one, one, one, one, one, one, one, one, one, one, one, one, one);
        var stampingWide = new StampingWideCursor();
        stampingWide.attach(one, one, one, one, one, one, one, one, one, one, one, one, one, one, one, one, stamps, 1);
        touch(wide);
        touch(stampingWide);
        touch(new WideValue());
    }

    private static void touch(PositionView view) {
        view.x(view.x());
        view.y(view.y());
    }

    private static void touch(VelocityView view) {
        view.dx(view.dx());
        view.dy(view.dy());
    }

    private static void touch(OneView view) {
        view.value(view.value());
    }

    private static void touch(WideView view) {
        view.f0(view.f0());
        view.f15(view.f15());
    }
}

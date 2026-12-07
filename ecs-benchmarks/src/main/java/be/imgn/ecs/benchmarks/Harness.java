package be.imgn.ecs.benchmarks;

import be.imgn.ecs.HostHandle;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// What the library benchmarks share: the tick's delta, the baselines' group, and the placeholders their state
/// holds until `@Setup` builds the engine.
public final class Harness {

    /// The delta of every tick: one frame at 60 Hz.
    public static final float DELTA = 1f / 60;

    /// The group of every baseline: a name no `tick` uses, so the engine matches tables to the baselines without
    /// running them.
    public static final String BASELINE_GROUP = "be.imgn.ecs.benchmarks.Baseline";

    /// A group placeholder, before setup.
    public static final SystemGroup NO_GROUP = group(delta -> {});

    /// The host of a hand-written system with no host class of its own: lookups by handle never name it.
    public static final Object NO_HOST = new Object();

    /// A system placeholder, before setup.
    public static final GeneratedSystem NO_SYSTEM = new NoSystem();

    private Harness() {}

    /// A group whose tick runs a loop of a benchmark instead of systems, for a benchmark method that ticks either.
    ///
    /// @param tick the loop
    /// @return a group running it; its [SystemGroup#host(Class)] is unsupported
    public static SystemGroup group(Tick tick) {
        return new LoopGroup(tick);
    }

    /// The metadata of a baseline, in the baselines' group.
    ///
    /// @param host the binary name of the host class the baseline calls, or of the baseline itself
    /// @param method the host method the baseline calls
    /// @param components the binary names of the components the engine matches tables against
    /// @return the baseline's metadata
    public static SystemInfo baseline(String host, String method, String... components) {
        return new SystemInfo(host, method, 0, BASELINE_GROUP, components);
    }

    /// A loop a benchmark ticks like a group.
    @FunctionalInterface
    public interface Tick {

        /// Runs the loop once.
        ///
        /// @param delta the time step of the tick
        void tick(float delta);
    }

    private record LoopGroup(Tick loop) implements SystemGroup {
        @Override
        public void tick(float delta) {
            loop.tick(delta);
        }

        @Override
        public <H> HostHandle<H> host(Class<H> host) {
            throw new UnsupportedOperationException("A benchmark loop has no host");
        }
    }

    private static final class NoSystem extends GeneratedSystem {
        NoSystem() {
            super(baseline(NoSystem.class.getName(), "run"), NO_HOST);
        }

        @Override
        public void run(float delta) {}
    }
}

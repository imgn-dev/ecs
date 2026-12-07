package be.imgn.ecs.benchmarks.phased;

import static be.imgn.ecs.benchmarks.Harness.baseline;

import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// The hand-written steps of [Ticks]' counters, one class each, as the generated systems are. The flush point has
/// none: its empty buffer and its call are the library's own cost.
final class TickSteps {
    private TickSteps() {}

    static GeneratedSystem countPre(Ticks host) {
        return new CountPre(info("countPre"), host);
    }

    static GeneratedSystem countUpdate(Ticks host) {
        return new CountUpdate(info("countUpdate"), host);
    }

    static GeneratedSystem countPost(Ticks host) {
        return new CountPost(info("countPost"), host);
    }

    private static SystemInfo info(String method) {
        return baseline(TickSteps.class.getName(), method);
    }

    private static final class CountPre extends GeneratedSystem {
        private final Ticks host;

        CountPre(SystemInfo info, Ticks host) {
            super(info, host);
            this.host = host;
        }

        @Override
        public void run(float delta) {
            host.countPre();
        }
    }

    private static final class CountUpdate extends GeneratedSystem {
        private final Ticks host;

        CountUpdate(SystemInfo info, Ticks host) {
            super(info, host);
            this.host = host;
        }

        @Override
        public void run(float delta) {
            host.countUpdate();
        }
    }

    private static final class CountPost extends GeneratedSystem {
        private final Ticks host;

        CountPost(SystemInfo info, Ticks host) {
            super(info, host);
            this.host = host;
        }

        @Override
        public void run(float delta) {
            host.countPost();
        }
    }
}

package be.imgn.ecs.benchmarks.values;

import be.imgn.ecs.spi.BooleanValue;
import be.imgn.ecs.spi.ByteValue;
import be.imgn.ecs.spi.CharValue;
import be.imgn.ecs.spi.DoubleValue;
import be.imgn.ecs.spi.FloatValue;
import be.imgn.ecs.spi.IntValue;
import be.imgn.ecs.spi.LongValue;
import be.imgn.ecs.spi.ShortValue;

/// `ProviderDispatchBenchmark`'s `accessorBaseline`: the group's 32 calls hand-written as final subclasses of an
/// abstract class, called through an array in the group's order (the 16 providers, then the 16 consumers), the
/// providers storing into, and the consumers reading from, the same value slots the engine uses.
abstract class Steps {

    /// Runs the step's call.
    abstract void run();

    /// The steps, in the group's order.
    static Steps[] create(DispatchHost host) {
        var slot0 = new IntValue();
        var slot1 = new LongValue();
        var slot2 = new FloatValue();
        var slot3 = new DoubleValue();
        var slot4 = new BooleanValue();
        var slot5 = new ByteValue();
        var slot6 = new ShortValue();
        var slot7 = new CharValue();
        var slot8 = new IntValue();
        var slot9 = new LongValue();
        var slot10 = new FloatValue();
        var slot11 = new DoubleValue();
        var slot12 = new BooleanValue();
        var slot13 = new ByteValue();
        var slot14 = new ShortValue();
        var slot15 = new CharValue();
        return new Steps[] {
            new Provide0(host, slot0),
            new Provide1(host, slot1),
            new Provide2(host, slot2),
            new Provide3(host, slot3),
            new Provide4(host, slot4),
            new Provide5(host, slot5),
            new Provide6(host, slot6),
            new Provide7(host, slot7),
            new Provide8(host, slot8),
            new Provide9(host, slot9),
            new Provide10(host, slot10),
            new Provide11(host, slot11),
            new Provide12(host, slot12),
            new Provide13(host, slot13),
            new Provide14(host, slot14),
            new Provide15(host, slot15),
            new Consume0(host, slot0),
            new Consume1(host, slot1),
            new Consume2(host, slot2),
            new Consume3(host, slot3),
            new Consume4(host, slot4),
            new Consume5(host, slot5),
            new Consume6(host, slot6),
            new Consume7(host, slot7),
            new Consume8(host, slot8),
            new Consume9(host, slot9),
            new Consume10(host, slot10),
            new Consume11(host, slot11),
            new Consume12(host, slot12),
            new Consume13(host, slot13),
            new Consume14(host, slot14),
            new Consume15(host, slot15),
        };
    }

    private static final class Provide0 extends Steps {
        private final DispatchHost host;
        private final IntValue slot;

        Provide0(DispatchHost host, IntValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            slot.set(host.provide0());
        }
    }

    private static final class Consume0 extends Steps {
        private final DispatchHost host;
        private final IntValue slot;

        Consume0(DispatchHost host, IntValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            host.consume0(slot.get());
        }
    }

    private static final class Provide1 extends Steps {
        private final DispatchHost host;
        private final LongValue slot;

        Provide1(DispatchHost host, LongValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            slot.set(host.provide1());
        }
    }

    private static final class Consume1 extends Steps {
        private final DispatchHost host;
        private final LongValue slot;

        Consume1(DispatchHost host, LongValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            host.consume1(slot.get());
        }
    }

    private static final class Provide2 extends Steps {
        private final DispatchHost host;
        private final FloatValue slot;

        Provide2(DispatchHost host, FloatValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            slot.set(host.provide2());
        }
    }

    private static final class Consume2 extends Steps {
        private final DispatchHost host;
        private final FloatValue slot;

        Consume2(DispatchHost host, FloatValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            host.consume2(slot.get());
        }
    }

    private static final class Provide3 extends Steps {
        private final DispatchHost host;
        private final DoubleValue slot;

        Provide3(DispatchHost host, DoubleValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            slot.set(host.provide3());
        }
    }

    private static final class Consume3 extends Steps {
        private final DispatchHost host;
        private final DoubleValue slot;

        Consume3(DispatchHost host, DoubleValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            host.consume3(slot.get());
        }
    }

    private static final class Provide4 extends Steps {
        private final DispatchHost host;
        private final BooleanValue slot;

        Provide4(DispatchHost host, BooleanValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            slot.set(host.provide4());
        }
    }

    private static final class Consume4 extends Steps {
        private final DispatchHost host;
        private final BooleanValue slot;

        Consume4(DispatchHost host, BooleanValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            host.consume4(slot.get());
        }
    }

    private static final class Provide5 extends Steps {
        private final DispatchHost host;
        private final ByteValue slot;

        Provide5(DispatchHost host, ByteValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            slot.set(host.provide5());
        }
    }

    private static final class Consume5 extends Steps {
        private final DispatchHost host;
        private final ByteValue slot;

        Consume5(DispatchHost host, ByteValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            host.consume5(slot.get());
        }
    }

    private static final class Provide6 extends Steps {
        private final DispatchHost host;
        private final ShortValue slot;

        Provide6(DispatchHost host, ShortValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            slot.set(host.provide6());
        }
    }

    private static final class Consume6 extends Steps {
        private final DispatchHost host;
        private final ShortValue slot;

        Consume6(DispatchHost host, ShortValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            host.consume6(slot.get());
        }
    }

    private static final class Provide7 extends Steps {
        private final DispatchHost host;
        private final CharValue slot;

        Provide7(DispatchHost host, CharValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            slot.set(host.provide7());
        }
    }

    private static final class Consume7 extends Steps {
        private final DispatchHost host;
        private final CharValue slot;

        Consume7(DispatchHost host, CharValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            host.consume7(slot.get());
        }
    }

    private static final class Provide8 extends Steps {
        private final DispatchHost host;
        private final IntValue slot;

        Provide8(DispatchHost host, IntValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            slot.set(host.provide8());
        }
    }

    private static final class Consume8 extends Steps {
        private final DispatchHost host;
        private final IntValue slot;

        Consume8(DispatchHost host, IntValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            host.consume8(slot.get());
        }
    }

    private static final class Provide9 extends Steps {
        private final DispatchHost host;
        private final LongValue slot;

        Provide9(DispatchHost host, LongValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            slot.set(host.provide9());
        }
    }

    private static final class Consume9 extends Steps {
        private final DispatchHost host;
        private final LongValue slot;

        Consume9(DispatchHost host, LongValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            host.consume9(slot.get());
        }
    }

    private static final class Provide10 extends Steps {
        private final DispatchHost host;
        private final FloatValue slot;

        Provide10(DispatchHost host, FloatValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            slot.set(host.provide10());
        }
    }

    private static final class Consume10 extends Steps {
        private final DispatchHost host;
        private final FloatValue slot;

        Consume10(DispatchHost host, FloatValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            host.consume10(slot.get());
        }
    }

    private static final class Provide11 extends Steps {
        private final DispatchHost host;
        private final DoubleValue slot;

        Provide11(DispatchHost host, DoubleValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            slot.set(host.provide11());
        }
    }

    private static final class Consume11 extends Steps {
        private final DispatchHost host;
        private final DoubleValue slot;

        Consume11(DispatchHost host, DoubleValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            host.consume11(slot.get());
        }
    }

    private static final class Provide12 extends Steps {
        private final DispatchHost host;
        private final BooleanValue slot;

        Provide12(DispatchHost host, BooleanValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            slot.set(host.provide12());
        }
    }

    private static final class Consume12 extends Steps {
        private final DispatchHost host;
        private final BooleanValue slot;

        Consume12(DispatchHost host, BooleanValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            host.consume12(slot.get());
        }
    }

    private static final class Provide13 extends Steps {
        private final DispatchHost host;
        private final ByteValue slot;

        Provide13(DispatchHost host, ByteValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            slot.set(host.provide13());
        }
    }

    private static final class Consume13 extends Steps {
        private final DispatchHost host;
        private final ByteValue slot;

        Consume13(DispatchHost host, ByteValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            host.consume13(slot.get());
        }
    }

    private static final class Provide14 extends Steps {
        private final DispatchHost host;
        private final ShortValue slot;

        Provide14(DispatchHost host, ShortValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            slot.set(host.provide14());
        }
    }

    private static final class Consume14 extends Steps {
        private final DispatchHost host;
        private final ShortValue slot;

        Consume14(DispatchHost host, ShortValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            host.consume14(slot.get());
        }
    }

    private static final class Provide15 extends Steps {
        private final DispatchHost host;
        private final CharValue slot;

        Provide15(DispatchHost host, CharValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            slot.set(host.provide15());
        }
    }

    private static final class Consume15 extends Steps {
        private final DispatchHost host;
        private final CharValue slot;

        Consume15(DispatchHost host, CharValue slot) {
            this.host = host;
            this.slot = slot;
        }

        @Override
        void run() {
            host.consume15(slot.get());
        }
    }
}

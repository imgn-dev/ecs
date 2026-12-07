package be.imgn.ecs.benchmarks.noentity;

/// `accessorBaseline`'s steps: 64 hand-written final subclasses of an abstract class, one per host method, as the
/// generated systems are one class per system, so the call to `run` dispatches over as many classes.
abstract class Step {

    /// Runs the step once.
    ///
    /// @param delta the tick's delta, unused, as the generated systems' is
    abstract void run(float delta);

    /// Creates the 64 steps, in the host's declaration order.
    static Step[] create(Counters host) {
        var first = first(host);
        var second = second(host);
        var steps = new Step[first.length + second.length];
        System.arraycopy(first, 0, steps, 0, first.length);
        System.arraycopy(second, 0, steps, first.length, second.length);
        return steps;
    }

    private static Step[] first(Counters host) {
        return new Step[] {
            new Count00(host),
            new Count01(host),
            new Count02(host),
            new Count03(host),
            new Count04(host),
            new Count05(host),
            new Count06(host),
            new Count07(host),
            new Count08(host),
            new Count09(host),
            new Count10(host),
            new Count11(host),
            new Count12(host),
            new Count13(host),
            new Count14(host),
            new Count15(host),
            new Count16(host),
            new Count17(host),
            new Count18(host),
            new Count19(host),
            new Count20(host),
            new Count21(host),
            new Count22(host),
            new Count23(host),
            new Count24(host),
            new Count25(host),
            new Count26(host),
            new Count27(host),
            new Count28(host),
            new Count29(host),
            new Count30(host),
            new Count31(host)
        };
    }

    private static Step[] second(Counters host) {
        return new Step[] {
            new Count32(host),
            new Count33(host),
            new Count34(host),
            new Count35(host),
            new Count36(host),
            new Count37(host),
            new Count38(host),
            new Count39(host),
            new Count40(host),
            new Count41(host),
            new Count42(host),
            new Count43(host),
            new Count44(host),
            new Count45(host),
            new Count46(host),
            new Count47(host),
            new Count48(host),
            new Count49(host),
            new Count50(host),
            new Count51(host),
            new Count52(host),
            new Count53(host),
            new Count54(host),
            new Count55(host),
            new Count56(host),
            new Count57(host),
            new Count58(host),
            new Count59(host),
            new Count60(host),
            new Count61(host),
            new Count62(host),
            new Count63(host)
        };
    }

    private static final class Count00 extends Step {
        private final Counters host;

        Count00(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count00();
        }
    }

    private static final class Count01 extends Step {
        private final Counters host;

        Count01(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count01();
        }
    }

    private static final class Count02 extends Step {
        private final Counters host;

        Count02(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count02();
        }
    }

    private static final class Count03 extends Step {
        private final Counters host;

        Count03(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count03();
        }
    }

    private static final class Count04 extends Step {
        private final Counters host;

        Count04(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count04();
        }
    }

    private static final class Count05 extends Step {
        private final Counters host;

        Count05(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count05();
        }
    }

    private static final class Count06 extends Step {
        private final Counters host;

        Count06(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count06();
        }
    }

    private static final class Count07 extends Step {
        private final Counters host;

        Count07(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count07();
        }
    }

    private static final class Count08 extends Step {
        private final Counters host;

        Count08(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count08();
        }
    }

    private static final class Count09 extends Step {
        private final Counters host;

        Count09(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count09();
        }
    }

    private static final class Count10 extends Step {
        private final Counters host;

        Count10(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count10();
        }
    }

    private static final class Count11 extends Step {
        private final Counters host;

        Count11(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count11();
        }
    }

    private static final class Count12 extends Step {
        private final Counters host;

        Count12(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count12();
        }
    }

    private static final class Count13 extends Step {
        private final Counters host;

        Count13(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count13();
        }
    }

    private static final class Count14 extends Step {
        private final Counters host;

        Count14(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count14();
        }
    }

    private static final class Count15 extends Step {
        private final Counters host;

        Count15(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count15();
        }
    }

    private static final class Count16 extends Step {
        private final Counters host;

        Count16(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count16();
        }
    }

    private static final class Count17 extends Step {
        private final Counters host;

        Count17(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count17();
        }
    }

    private static final class Count18 extends Step {
        private final Counters host;

        Count18(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count18();
        }
    }

    private static final class Count19 extends Step {
        private final Counters host;

        Count19(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count19();
        }
    }

    private static final class Count20 extends Step {
        private final Counters host;

        Count20(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count20();
        }
    }

    private static final class Count21 extends Step {
        private final Counters host;

        Count21(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count21();
        }
    }

    private static final class Count22 extends Step {
        private final Counters host;

        Count22(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count22();
        }
    }

    private static final class Count23 extends Step {
        private final Counters host;

        Count23(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count23();
        }
    }

    private static final class Count24 extends Step {
        private final Counters host;

        Count24(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count24();
        }
    }

    private static final class Count25 extends Step {
        private final Counters host;

        Count25(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count25();
        }
    }

    private static final class Count26 extends Step {
        private final Counters host;

        Count26(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count26();
        }
    }

    private static final class Count27 extends Step {
        private final Counters host;

        Count27(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count27();
        }
    }

    private static final class Count28 extends Step {
        private final Counters host;

        Count28(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count28();
        }
    }

    private static final class Count29 extends Step {
        private final Counters host;

        Count29(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count29();
        }
    }

    private static final class Count30 extends Step {
        private final Counters host;

        Count30(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count30();
        }
    }

    private static final class Count31 extends Step {
        private final Counters host;

        Count31(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count31();
        }
    }

    private static final class Count32 extends Step {
        private final Counters host;

        Count32(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count32();
        }
    }

    private static final class Count33 extends Step {
        private final Counters host;

        Count33(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count33();
        }
    }

    private static final class Count34 extends Step {
        private final Counters host;

        Count34(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count34();
        }
    }

    private static final class Count35 extends Step {
        private final Counters host;

        Count35(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count35();
        }
    }

    private static final class Count36 extends Step {
        private final Counters host;

        Count36(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count36();
        }
    }

    private static final class Count37 extends Step {
        private final Counters host;

        Count37(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count37();
        }
    }

    private static final class Count38 extends Step {
        private final Counters host;

        Count38(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count38();
        }
    }

    private static final class Count39 extends Step {
        private final Counters host;

        Count39(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count39();
        }
    }

    private static final class Count40 extends Step {
        private final Counters host;

        Count40(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count40();
        }
    }

    private static final class Count41 extends Step {
        private final Counters host;

        Count41(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count41();
        }
    }

    private static final class Count42 extends Step {
        private final Counters host;

        Count42(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count42();
        }
    }

    private static final class Count43 extends Step {
        private final Counters host;

        Count43(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count43();
        }
    }

    private static final class Count44 extends Step {
        private final Counters host;

        Count44(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count44();
        }
    }

    private static final class Count45 extends Step {
        private final Counters host;

        Count45(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count45();
        }
    }

    private static final class Count46 extends Step {
        private final Counters host;

        Count46(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count46();
        }
    }

    private static final class Count47 extends Step {
        private final Counters host;

        Count47(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count47();
        }
    }

    private static final class Count48 extends Step {
        private final Counters host;

        Count48(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count48();
        }
    }

    private static final class Count49 extends Step {
        private final Counters host;

        Count49(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count49();
        }
    }

    private static final class Count50 extends Step {
        private final Counters host;

        Count50(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count50();
        }
    }

    private static final class Count51 extends Step {
        private final Counters host;

        Count51(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count51();
        }
    }

    private static final class Count52 extends Step {
        private final Counters host;

        Count52(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count52();
        }
    }

    private static final class Count53 extends Step {
        private final Counters host;

        Count53(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count53();
        }
    }

    private static final class Count54 extends Step {
        private final Counters host;

        Count54(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count54();
        }
    }

    private static final class Count55 extends Step {
        private final Counters host;

        Count55(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count55();
        }
    }

    private static final class Count56 extends Step {
        private final Counters host;

        Count56(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count56();
        }
    }

    private static final class Count57 extends Step {
        private final Counters host;

        Count57(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count57();
        }
    }

    private static final class Count58 extends Step {
        private final Counters host;

        Count58(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count58();
        }
    }

    private static final class Count59 extends Step {
        private final Counters host;

        Count59(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count59();
        }
    }

    private static final class Count60 extends Step {
        private final Counters host;

        Count60(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count60();
        }
    }

    private static final class Count61 extends Step {
        private final Counters host;

        Count61(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count61();
        }
    }

    private static final class Count62 extends Step {
        private final Counters host;

        Count62(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count62();
        }
    }

    private static final class Count63 extends Step {
        private final Counters host;

        Count63(Counters host) {
            this.host = host;
        }

        @Override
        void run(float delta) {
            host.count63();
        }
    }
}

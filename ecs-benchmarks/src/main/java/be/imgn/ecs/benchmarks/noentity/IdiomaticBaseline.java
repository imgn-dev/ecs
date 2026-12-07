package be.imgn.ecs.benchmarks.noentity;

/// `idiomaticBaseline`: the 64 host methods called directly, in declaration order, without dispatch. The calls are
/// split over two private methods only to keep each method short; the JIT inlines both into [#run()].
final class IdiomaticBaseline {
    private final Counters host;

    IdiomaticBaseline(Counters host) {
        this.host = host;
    }

    /// Calls every host method once, in declaration order.
    void run() {
        first();
        second();
    }

    private void first() {
        host.count00();
        host.count01();
        host.count02();
        host.count03();
        host.count04();
        host.count05();
        host.count06();
        host.count07();
        host.count08();
        host.count09();
        host.count10();
        host.count11();
        host.count12();
        host.count13();
        host.count14();
        host.count15();
        host.count16();
        host.count17();
        host.count18();
        host.count19();
        host.count20();
        host.count21();
        host.count22();
        host.count23();
        host.count24();
        host.count25();
        host.count26();
        host.count27();
        host.count28();
        host.count29();
        host.count30();
        host.count31();
    }

    private void second() {
        host.count32();
        host.count33();
        host.count34();
        host.count35();
        host.count36();
        host.count37();
        host.count38();
        host.count39();
        host.count40();
        host.count41();
        host.count42();
        host.count43();
        host.count44();
        host.count45();
        host.count46();
        host.count47();
        host.count48();
        host.count49();
        host.count50();
        host.count51();
        host.count52();
        host.count53();
        host.count54();
        host.count55();
        host.count56();
        host.count57();
        host.count58();
        host.count59();
        host.count60();
        host.count61();
        host.count62();
        host.count63();
    }
}

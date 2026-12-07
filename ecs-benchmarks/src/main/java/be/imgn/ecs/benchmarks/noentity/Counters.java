package be.imgn.ecs.benchmarks.noentity;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The host of `NoEntitySystemBenchmark`'s 64 no-entity systems, each incrementing its own counter. A singleton, so
/// the equivalence test reads the counters the generated systems wrote.
@Singleton
final class Counters {

    /// The systems in the group.
    static final int SYSTEMS = 64;

    private long count00;
    private long count01;
    private long count02;
    private long count03;
    private long count04;
    private long count05;
    private long count06;
    private long count07;
    private long count08;
    private long count09;
    private long count10;
    private long count11;
    private long count12;
    private long count13;
    private long count14;
    private long count15;
    private long count16;
    private long count17;
    private long count18;
    private long count19;
    private long count20;
    private long count21;
    private long count22;
    private long count23;
    private long count24;
    private long count25;
    private long count26;
    private long count27;
    private long count28;
    private long count29;
    private long count30;
    private long count31;
    private long count32;
    private long count33;
    private long count34;
    private long count35;
    private long count36;
    private long count37;
    private long count38;
    private long count39;
    private long count40;
    private long count41;
    private long count42;
    private long count43;
    private long count44;
    private long count45;
    private long count46;
    private long count47;
    private long count48;
    private long count49;
    private long count50;
    private long count51;
    private long count52;
    private long count53;
    private long count54;
    private long count55;
    private long count56;
    private long count57;
    private long count58;
    private long count59;
    private long count60;
    private long count61;
    private long count62;
    private long count63;

    @Inject
    Counters() {}

    /// Returns the sum of the counters.
    long total() {
        return count00 + count01 + count02 + count03 + count04 + count05 + count06 + count07 + count08 + count09
                + count10 + count11 + count12 + count13 + count14 + count15 + count16 + count17 + count18 + count19
                + count20 + count21 + count22 + count23 + count24 + count25 + count26 + count27 + count28 + count29
                + count30 + count31 + count32 + count33 + count34 + count35 + count36 + count37 + count38 + count39
                + count40 + count41 + count42 + count43 + count44 + count45 + count46 + count47 + count48 + count49
                + count50 + count51 + count52 + count53 + count54 + count55 + count56 + count57 + count58 + count59
                + count60 + count61 + count62 + count63;
    }

    @NoEntityGroup
    void count00() {
        count00++;
    }

    @NoEntityGroup
    void count01() {
        count01++;
    }

    @NoEntityGroup
    void count02() {
        count02++;
    }

    @NoEntityGroup
    void count03() {
        count03++;
    }

    @NoEntityGroup
    void count04() {
        count04++;
    }

    @NoEntityGroup
    void count05() {
        count05++;
    }

    @NoEntityGroup
    void count06() {
        count06++;
    }

    @NoEntityGroup
    void count07() {
        count07++;
    }

    @NoEntityGroup
    void count08() {
        count08++;
    }

    @NoEntityGroup
    void count09() {
        count09++;
    }

    @NoEntityGroup
    void count10() {
        count10++;
    }

    @NoEntityGroup
    void count11() {
        count11++;
    }

    @NoEntityGroup
    void count12() {
        count12++;
    }

    @NoEntityGroup
    void count13() {
        count13++;
    }

    @NoEntityGroup
    void count14() {
        count14++;
    }

    @NoEntityGroup
    void count15() {
        count15++;
    }

    @NoEntityGroup
    void count16() {
        count16++;
    }

    @NoEntityGroup
    void count17() {
        count17++;
    }

    @NoEntityGroup
    void count18() {
        count18++;
    }

    @NoEntityGroup
    void count19() {
        count19++;
    }

    @NoEntityGroup
    void count20() {
        count20++;
    }

    @NoEntityGroup
    void count21() {
        count21++;
    }

    @NoEntityGroup
    void count22() {
        count22++;
    }

    @NoEntityGroup
    void count23() {
        count23++;
    }

    @NoEntityGroup
    void count24() {
        count24++;
    }

    @NoEntityGroup
    void count25() {
        count25++;
    }

    @NoEntityGroup
    void count26() {
        count26++;
    }

    @NoEntityGroup
    void count27() {
        count27++;
    }

    @NoEntityGroup
    void count28() {
        count28++;
    }

    @NoEntityGroup
    void count29() {
        count29++;
    }

    @NoEntityGroup
    void count30() {
        count30++;
    }

    @NoEntityGroup
    void count31() {
        count31++;
    }

    @NoEntityGroup
    void count32() {
        count32++;
    }

    @NoEntityGroup
    void count33() {
        count33++;
    }

    @NoEntityGroup
    void count34() {
        count34++;
    }

    @NoEntityGroup
    void count35() {
        count35++;
    }

    @NoEntityGroup
    void count36() {
        count36++;
    }

    @NoEntityGroup
    void count37() {
        count37++;
    }

    @NoEntityGroup
    void count38() {
        count38++;
    }

    @NoEntityGroup
    void count39() {
        count39++;
    }

    @NoEntityGroup
    void count40() {
        count40++;
    }

    @NoEntityGroup
    void count41() {
        count41++;
    }

    @NoEntityGroup
    void count42() {
        count42++;
    }

    @NoEntityGroup
    void count43() {
        count43++;
    }

    @NoEntityGroup
    void count44() {
        count44++;
    }

    @NoEntityGroup
    void count45() {
        count45++;
    }

    @NoEntityGroup
    void count46() {
        count46++;
    }

    @NoEntityGroup
    void count47() {
        count47++;
    }

    @NoEntityGroup
    void count48() {
        count48++;
    }

    @NoEntityGroup
    void count49() {
        count49++;
    }

    @NoEntityGroup
    void count50() {
        count50++;
    }

    @NoEntityGroup
    void count51() {
        count51++;
    }

    @NoEntityGroup
    void count52() {
        count52++;
    }

    @NoEntityGroup
    void count53() {
        count53++;
    }

    @NoEntityGroup
    void count54() {
        count54++;
    }

    @NoEntityGroup
    void count55() {
        count55++;
    }

    @NoEntityGroup
    void count56() {
        count56++;
    }

    @NoEntityGroup
    void count57() {
        count57++;
    }

    @NoEntityGroup
    void count58() {
        count58++;
    }

    @NoEntityGroup
    void count59() {
        count59++;
    }

    @NoEntityGroup
    void count60() {
        count60++;
    }

    @NoEntityGroup
    void count61() {
        count61++;
    }

    @NoEntityGroup
    void count62() {
        count62++;
    }

    @NoEntityGroup
    void count63() {
        count63++;
    }
}

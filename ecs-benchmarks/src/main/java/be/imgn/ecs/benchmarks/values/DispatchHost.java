package be.imgn.ecs.benchmarks.values;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// `ProviderDispatchBenchmark`'s host: 16 providers of every primitive kind, twice, and 16 no-entity consumers, one
/// per value, summing what they read.
@Singleton
final class DispatchHost {
    private int counter;
    private long sum;

    @Inject
    DispatchHost() {}

    long sum() {
        return sum;
    }

    @Groups.Dispatch
    @Provided.Dispatch0
    int provide0() {
        return ++counter;
    }

    @Groups.Dispatch
    @Provided.Dispatch1
    long provide1() {
        return ++counter;
    }

    @Groups.Dispatch
    @Provided.Dispatch2
    float provide2() {
        return ++counter;
    }

    @Groups.Dispatch
    @Provided.Dispatch3
    double provide3() {
        return ++counter;
    }

    @Groups.Dispatch
    @Provided.Dispatch4
    boolean provide4() {
        return (++counter & 1) == 0;
    }

    @Groups.Dispatch
    @Provided.Dispatch5
    byte provide5() {
        return (byte) ++counter;
    }

    @Groups.Dispatch
    @Provided.Dispatch6
    short provide6() {
        return (short) ++counter;
    }

    @Groups.Dispatch
    @Provided.Dispatch7
    char provide7() {
        return (char) ++counter;
    }

    @Groups.Dispatch
    @Provided.Dispatch8
    int provide8() {
        return ++counter;
    }

    @Groups.Dispatch
    @Provided.Dispatch9
    long provide9() {
        return ++counter;
    }

    @Groups.Dispatch
    @Provided.Dispatch10
    float provide10() {
        return ++counter;
    }

    @Groups.Dispatch
    @Provided.Dispatch11
    double provide11() {
        return ++counter;
    }

    @Groups.Dispatch
    @Provided.Dispatch12
    boolean provide12() {
        return (++counter & 1) == 0;
    }

    @Groups.Dispatch
    @Provided.Dispatch13
    byte provide13() {
        return (byte) ++counter;
    }

    @Groups.Dispatch
    @Provided.Dispatch14
    short provide14() {
        return (short) ++counter;
    }

    @Groups.Dispatch
    @Provided.Dispatch15
    char provide15() {
        return (char) ++counter;
    }

    @Groups.Dispatch
    void consume0(@Provided.Dispatch0 int value) {
        sum += value;
    }

    @Groups.Dispatch
    void consume1(@Provided.Dispatch1 long value) {
        sum += value;
    }

    @Groups.Dispatch
    void consume2(@Provided.Dispatch2 float value) {
        sum += (long) value;
    }

    @Groups.Dispatch
    void consume3(@Provided.Dispatch3 double value) {
        sum += (long) value;
    }

    @Groups.Dispatch
    void consume4(@Provided.Dispatch4 boolean value) {
        sum += value ? 1 : 0;
    }

    @Groups.Dispatch
    void consume5(@Provided.Dispatch5 byte value) {
        sum += value;
    }

    @Groups.Dispatch
    void consume6(@Provided.Dispatch6 short value) {
        sum += value;
    }

    @Groups.Dispatch
    void consume7(@Provided.Dispatch7 char value) {
        sum += value;
    }

    @Groups.Dispatch
    void consume8(@Provided.Dispatch8 int value) {
        sum += value;
    }

    @Groups.Dispatch
    void consume9(@Provided.Dispatch9 long value) {
        sum += value;
    }

    @Groups.Dispatch
    void consume10(@Provided.Dispatch10 float value) {
        sum += (long) value;
    }

    @Groups.Dispatch
    void consume11(@Provided.Dispatch11 double value) {
        sum += (long) value;
    }

    @Groups.Dispatch
    void consume12(@Provided.Dispatch12 boolean value) {
        sum += value ? 1 : 0;
    }

    @Groups.Dispatch
    void consume13(@Provided.Dispatch13 byte value) {
        sum += value;
    }

    @Groups.Dispatch
    void consume14(@Provided.Dispatch14 short value) {
        sum += value;
    }

    @Groups.Dispatch
    void consume15(@Provided.Dispatch15 char value) {
        sum += value;
    }
}

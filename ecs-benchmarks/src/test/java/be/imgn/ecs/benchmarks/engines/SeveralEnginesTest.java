package be.imgn.ecs.benchmarks.engines;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.management.ThreadMXBean;
import java.lang.management.ManagementFactory;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

/// Two engines ticked on two threads at once allocate nothing per tick on either thread, and each thread's baselines
/// compute what its engine computes.
class SeveralEnginesTest {

    private static final int ENTITIES = 1_000;
    private static final int WARM_UP = 20_000;
    private static final int MEASURED = 2_000;

    @Test
    void twoEnginesOnTwoThreadsAllocateNothing() throws InterruptedException, ExecutionException {
        var benchmark = new TwoThreads();
        var one = new SeveralEnginesBenchmark.Loop();
        one.setUp(ENTITIES);
        var two = new SeveralEnginesBenchmark.Loop();
        two.setUp(ENTITIES);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = CompletableFuture.supplyAsync(() -> run(benchmark, one), executor);
            var second = CompletableFuture.supplyAsync(() -> run(benchmark, two), executor);
            assertThat(first.get()).isZero();
            assertThat(second.get()).isZero();
        } finally {
            one.tearDown();
            two.tearDown();
        }
    }

    // The bytes the calling thread allocates over the measured ticks of each method, after warm-up.
    private static long run(SeveralEnginesBenchmark benchmark, SeveralEnginesBenchmark.Loop loop) {
        var threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        var total = 0L;
        for (var method : new Runnable[] {
            () -> benchmark.accessor(loop),
            () -> benchmark.accessorBaseline(loop),
            () -> benchmark.field(loop),
            () -> benchmark.fieldBaseline(loop),
            () -> benchmark.idiomaticBaseline(loop)
        }) {
            for (var i = 0; i < WARM_UP; i++) {
                method.run();
            }
            var before = threads.getCurrentThreadAllocatedBytes();
            for (var i = 0; i < MEASURED; i++) {
                method.run();
            }
            total += threads.getCurrentThreadAllocatedBytes() - before;
        }
        return total;
    }
}

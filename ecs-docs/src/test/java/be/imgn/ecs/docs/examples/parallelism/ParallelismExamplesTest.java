package be.imgn.ecs.docs.examples.parallelism;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.EngineConfig;
import org.junit.jupiter.api.Test;

class ParallelismExamplesTest {

    @Test
    void workersGiveTheSequentialResult() {
        var threads = Thread.ofPlatform().name("ecs-worker-", 0).daemon(true).factory();
        var config = EngineConfig.defaults().workers(threads);

        var parallel = Simulation.run(config, 3);
        var sequential = Simulation.run(EngineConfig.defaults(), 3);

        assertThat(parallel).isEqualTo(sequential);
        assertThat(sequential.entities()).isEqualTo(4_000);
        assertThat(sequential.published()).isEqualTo(12_000);
    }

    @Test
    void aGroupKeptSequentialStillRuns() {
        var threads = Thread.ofPlatform().name("ecs-worker-", 0).daemon(true).factory();
        var config = EngineConfig.defaults().workers(threads, 3).parallel(Sim.class, false);

        assertThat(Simulation.run(config, 3)).isEqualTo(Simulation.run(EngineConfig.defaults(), 3));
    }
}

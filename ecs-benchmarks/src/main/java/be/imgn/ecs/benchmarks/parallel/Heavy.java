package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.Parallel;
import be.imgn.ecs.Read;
import be.imgn.ecs.benchmarks.components.Force;
import be.imgn.ecs.benchmarks.components.ForceFields;
import be.imgn.ecs.benchmarks.components.Particle;
import be.imgn.ecs.benchmarks.components.ParticleFields;

/// `parallelHeavy`'s systems: sixteen dependent multiply-add steps per entity, split into chunks across the workers.
final class Heavy {

    @HeavyAccessor
    @Parallel
    void simulate(Particle particle, @Read Force force, @Delta float delta) {
        particle.x(Kernels.heavy(particle.x(), force.a(), force.b(), delta));
    }

    @HeavyField
    @Parallel
    void simulateFields(ParticleFields particle, @Read ForceFields force, @Delta float delta) {
        particle.x = Kernels.heavy(particle.x, force.a, force.b, delta);
    }
}

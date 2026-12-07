package be.imgn.ecs.docs.examples.parallelism;

import be.imgn.ecs.Parallel;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;

public class Splitter {
    @Sim
    @Parallel
    void repair(@Read Velocity velocity, Store<Health> healths) {}
}

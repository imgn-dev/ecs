package be.imgn.ecs.benchmarks.changes;

import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.benchmarks.components.Fresh;
import be.imgn.ecs.benchmarks.components.Spot;
import be.imgn.ecs.benchmarks.components.SpotFields;

/// What `ChangeDetectionBenchmark` changes before each tick, through the world's stores and calls.
interface Feed {

    /// Changes nothing.
    Feed NONE = () -> {};

    /// Makes the changes.
    void feed();

    /// Writes a new abscissa to every target through the world's store of `Spot`.
    final class Writes implements Feed {
        private final Store<Spot> store;
        private final Spot value;
        private final long[] targets;

        Writes(Store<Spot> store, Spot value, long[] targets) {
            this.store = store;
            this.value = value;
            this.targets = targets.clone();
        }

        @Override
        public void feed() {
            value.x(value.x() + 1);
            for (var target : targets) {
                store.write(target, value);
            }
        }
    }

    /// Writes a new abscissa to every target through the world's store of `SpotFields`.
    final class FieldWrites implements Feed {
        private final Store<SpotFields> store;
        private final SpotFields value;
        private final long[] targets;

        FieldWrites(Store<SpotFields> store, SpotFields value, long[] targets) {
            this.store = store;
            this.value = value;
            this.targets = targets.clone();
        }

        @Override
        public void feed() {
            value.x++;
            for (var target : targets) {
                store.write(target, value);
            }
        }
    }

    /// Adds `Fresh` to one half of the targets and removes it from the other, alternating each tick, so each tick
    /// 1 % of the entities gain it and the 1 % that gained it the tick before lose it.
    final class Tags implements Feed {
        private final World world;
        private final long[] targets;
        private int tick;

        Tags(World world, long[] targets) {
            this.world = world;
            this.targets = targets.clone();
            for (var i = 1; i < this.targets.length; i += 2) {
                world.add(this.targets[i], Fresh.class);
            }
        }

        @Override
        public void feed() {
            var gaining = tick++ & 1;
            for (var i = 0; i < targets.length; i++) {
                if ((i & 1) == gaining) {
                    world.add(targets[i], Fresh.class);
                } else {
                    world.remove(targets[i], Fresh.class);
                }
            }
        }
    }
}

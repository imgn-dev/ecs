package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Crate;
import be.imgn.ecs.tests.kinds.Batched;
import be.imgn.ecs.tests.kinds.Batcher;
import be.imgn.ecs.tests.kinds.Chore;
import be.imgn.ecs.tests.kinds.Chores;
import be.imgn.ecs.tests.kinds.Measured;
import be.imgn.ecs.tests.kinds.Metronome;
import be.imgn.ecs.tests.kinds.Paced;
import be.imgn.ecs.tests.kinds.Tamperer;
import be.imgn.ecs.tests.kinds.Tamperer.Call;
import be.imgn.ecs.tests.kinds.Tampering;
import be.imgn.inject.Injector;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/// No-entity and interval systems, generated: their runs, the delta an interval system receives, and the flush point
/// of an interval system that does not fire.
class SystemKindsTest {

    private final Injector injector = Injectors.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private final Metronome metronome = injector.getInstance(Metronome.class);

    @AfterEach
    void close() {
        injector.close();
    }

    // The vision's cadence: ticks of 0.3 with an interval of 0.5 run at 0.6, 1.2, 1.5 and 2.1.
    @Test
    void ticksOfThreeTenthsRunAHalfIntervalAtTheVisionsTimes() {
        world.add(world.create(), world.newValue(Crate.class));

        var runs = runs(engine.systems(Paced.class), 0.3f, 0.3f, 0.3f, 0.3f, 0.3f, 0.3f, 0.3f, 0.3f);

        assertThat(runs).containsExactly(2, 4, 5, 7);
        assertThat(metronome.beats()).containsExactly(0.5f, 0.5f, 0.5f, 0.5f);
        assertThat(metronome.steps()).containsExactly(0.5f, 0.5f, 0.5f, 0.5f);
    }

    // Exactly representable deltas: ticks of 0.25 with an interval of 0.375 run at 0.5, 0.75, 1.25 and 1.5.
    @Test
    void exactlyRepresentableTicksRunAtTheExactTimes() {
        world.add(world.create(), world.newValue(Crate.class));

        var runs = runs(engine.systems(Measured.class), 0.25f, 0.25f, 0.25f, 0.25f, 0.25f, 0.25f);

        assertThat(runs).containsExactly(2, 3, 5, 6);
        assertThat(metronome.beats()).containsExactly(0.375f, 0.375f, 0.375f, 0.375f);
        assertThat(metronome.steps()).containsExactly(0.375f, 0.375f, 0.375f, 0.375f);
    }

    // The accumulator is clamped to twice the amount: a tick of 10 runs once, the next tick of 0.3 once more, and the
    // cadence of 0.3 then resumes.
    @Test
    void aLongTickRunsOnceAndTheNextOnceMore() {
        world.add(world.create(), world.newValue(Crate.class));

        var runs = runs(engine.systems(Paced.class), 10f, 0.3f, 0.3f, 0.3f, 0.3f, 0.3f, 0.3f, 0.3f, 0.3f);

        assertThat(runs).containsExactly(1, 2, 3, 5, 6, 8);
        assertThat(metronome.beats()).hasSize(6).containsOnly(0.5f);
        assertThat(metronome.steps()).hasSize(6).containsOnly(0.5f);
    }

    @Test
    void aPerEntityIntervalSystemRunsForEveryEntityWhenItFires() {
        for (var i = 0; i < 3; i++) {
            world.add(world.create(), world.newValue(Crate.class));
        }

        var runs = runs(engine.systems(Paced.class), 0.3f, 0.3f);

        assertThat(runs).containsExactly(2);
        assertThat(metronome.beats()).containsExactly(0.5f);
        assertThat(metronome.steps()).containsExactly(0.5f, 0.5f, 0.5f);
    }

    @Test
    void noEntitySystemsRunOncePerTickWithEveryParameterKind() {
        var chores = injector.getInstance(Chores.class);
        for (var i = 0; i < 3; i++) {
            world.add(world.create(), world.newValue(Crate.class));
        }
        var group = engine.systems(Chore.class);

        group.tick(1);

        assertThat(chores.runs()).containsExactly(1, 1, 1, 1);
        assertThat(chores.entities()).isEqualTo(3);
        assertThat(chores.crates()).isEqualTo(3);
        // The buffer and the store each created an entity, applied at the end of the tick, one of them with a crate.
        assertThat(world.entityCount()).isEqualTo(5);

        group.tick(1);

        assertThat(chores.runs()).containsExactly(2, 2, 2, 2);
        assertThat(chores.entities()).isEqualTo(5);
        assertThat(chores.crates()).isEqualTo(4);
    }

    @ParameterizedTest
    @EnumSource(Call.class)
    void anImmediateStructuralStoreCallFromANoEntitySystemThrows(Call call) {
        var entity = world.create();
        if (call == Call.REMOVE) {
            world.add(entity, world.newValue(Crate.class));
        }
        injector.getInstance(Tamperer.class).prepare(call, entity);

        assertThatThrownBy(() -> engine.systems(Tampering.class).tick(1)).isInstanceOf(IllegalStateException.class);
        assertThat(world.store(Crate.class).has(entity)).isEqualTo(call == Call.REMOVE);
    }

    // An interval @Flush system with an interval of 10 never fires over these ticks, yet each crate packed before it
    // exists for the system after it.
    @Test
    void anIntervalFlushPointAppliesTheCommandsBeforeItWhenItsSystemDoesNotRun() {
        var batcher = injector.getInstance(Batcher.class);
        var group = engine.systems(Batched.class);

        group.tick(1);

        assertThat(batcher.shipped()).isZero();
        assertThat(batcher.counted()).isEqualTo(1);

        group.tick(1);

        assertThat(batcher.shipped()).isZero();
        assertThat(batcher.counted()).isEqualTo(1 + 2);
    }

    // Ticks a group with each delta, and returns the ticks, from 1, after which the no-entity system had run once more.
    private List<Integer> runs(SystemGroup group, float... deltas) {
        var runs = new ArrayList<Integer>();
        for (var i = 0; i < deltas.length; i++) {
            var before = metronome.beats().size();
            group.tick(deltas[i]);
            var after = metronome.beats().size();
            assertThat(after - before).as("runs on tick %d", i + 1).isLessThanOrEqualTo(1);
            if (after > before) {
                runs.add(i + 1);
            }
        }
        return Collections.unmodifiableList(runs);
    }
}

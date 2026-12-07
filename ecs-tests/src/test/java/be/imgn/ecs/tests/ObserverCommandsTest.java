package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Commands;
import be.imgn.ecs.Engine;
import be.imgn.ecs.Store;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Chilled;
import be.imgn.ecs.tests.components.Corpse;
import be.imgn.ecs.tests.components.Locus;
import be.imgn.ecs.tests.components.Trigger;
import be.imgn.ecs.tests.components.Vitality;
import be.imgn.ecs.tests.observers.Drifter;
import be.imgn.ecs.tests.observers.Ledger;
import be.imgn.ecs.tests.observers.Vigil;
import be.imgn.inject.Injector;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// Observers' buffers: further passes before the call returns or within the flush, the pass bound, activation from
/// an observer, provisional handles passed between observers and systems, the order buffers apply in, and the
/// recording flags of buffers and stores kept past their member's run.
class ObserverCommandsTest {

    private final Injector injector = Injectors.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();
    private final Ledger ledger = injector.getInstance(Ledger.class);
    private final SystemGroup vigil = engine.systems(Vigil.class);

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void anObserversBufferAppliesInAFurtherPassWithinTheFlush() {
        var entity = world.create();
        world.add(entity, vitality(3));
        ledger.script("Scripted.act", call -> call.vitality().remove(call.commands(), entity));
        ledger.clear();

        vigil.tick(1);

        // The removal at the flush point adds a corpse in a further pass, before the systems after it run.
        assertThat(ledger.entries()).containsSubsequence("lost " + entity + " 3", "corpse " + entity, "Scripted.late");
        assertThat(world.has(entity, Corpse.class)).isTrue();
    }

    @Test
    void aCascadeLongerThanThePassBoundThrowsAndLeavesTheWorldUsable() {
        var entity = world.create();
        ledger.script("Scripted.added", call -> {
            call.triggers().remove(call.commands(), call.entity());
            call.triggers().add(call.commands(), call.entity(), trigger(0));
        });

        assertThatThrownBy(() -> world.add(entity, trigger(0)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("exceeds 1000");

        ledger.unscript("Scripted.added");
        var other = world.create();
        world.add(other, trigger(1));
        assertThat(world.has(other, Trigger.class)).isTrue();
    }

    @Test
    void anObserverDeactivatesASystemThroughItsBufferAsAFurtherRound() {
        var entity = world.create();
        world.add(entity, locus(0, 0));
        vigil.tick(1);
        assertThat(x(entity)).isEqualTo(1);

        world.add(entity, Chilled.class);
        vigil.tick(1);

        assertThat(x(entity)).isEqualTo(1);
        assertThat(engine.system(Drifter.class, "drift").isActive()).isFalse();
    }

    @Test
    void aHandleCreatedByALaterObserverAndUsedByAnEarlierOneInTheSameRoundFailsThePass() {
        // An earlier flush of Zeta's buffer resolved its first slot to a live entity, the bystander.
        var shared = new long[1];
        ledger.script("Zeta.drop", call -> {
            shared[0] = call.commands().create();
            call.vitality().add(call.commands(), shared[0], vitality(99));
        });
        var earlier = world.create();
        world.add(earlier, trigger(0));
        world.remove(earlier, Trigger.class);
        var bystander = only(Vitality.class);
        var removed = world.create();
        world.add(removed, trigger(0));
        var added = world.create();
        ledger.script("Zeta.drop", call -> shared[0] = call.commands().create());
        ledger.script("Alpha.take", call -> call.commands().destroy(shared[0]));

        // Zeta's removal observer runs first and creates; Alpha's buffer applies first and uses it.
        assertThatThrownBy(() -> commands(commands -> {
                    world.store(Trigger.class).remove(commands, removed);
                    world.store(Trigger.class).add(commands, added, trigger(1));
                }))
                .isInstanceOf(IllegalStateException.class);
        assertThat(world.isAlive(bystander)).isTrue();
    }

    @Test
    void aRoundFailingInTheMiddleOfABufferKeepsItsEarlierOperationsAndDispatchesNothingOfIt() {
        var shared = new long[1];
        var tagged = world.create();
        var removed = world.create();
        world.add(removed, trigger(0));
        var added = world.create();
        var vitalities = world.query(Aspect.with(Vitality.class)).count();
        ledger.script("Zeta.drop", call -> {
            shared[0] = call.commands().create();
            call.vitality().add(call.commands(), shared[0], vitality(99));
        });
        ledger.script("Alpha.take", call -> {
            if (call.entity() == added) {
                call.triggers().add(call.commands(), tagged, trigger(5));
                call.commands().destroy(shared[0]);
            }
        });
        ledger.clear();

        assertThatThrownBy(() -> commands(commands -> {
                    world.store(Trigger.class).remove(commands, removed);
                    world.store(Trigger.class).add(commands, added, trigger(1));
                }))
                .isInstanceOf(IllegalStateException.class);

        // Alpha's buffer applied its add before the destroy threw; Zeta's buffer, after it, never applied.
        assertThat(world.has(tagged, Trigger.class)).isTrue();
        assertThat(world.query(Aspect.with(Vitality.class)).count()).isEqualTo(vitalities);
        // The failed pass's add of the tag was never dispatched.
        assertThat(ledger.entries("Alpha.take")).containsExactly("Alpha.take " + added);
        assertThat(ledger.entries("Scripted.added")).doesNotContain("Scripted.added 5");
    }

    @Test
    void aHandleCreatedByALaterObserverAndUsedByAnEarlierOneFailsTheTickDuringATick() {
        var shared = new long[1];
        var removed = world.create();
        world.add(removed, trigger(0));
        var added = world.create();
        ledger.script("Scripted.act", call -> {
            call.triggers().remove(call.commands(), removed);
            call.triggers().add(call.commands(), added, trigger(1));
        });
        ledger.script("Zeta.drop", call -> shared[0] = call.commands().create());
        ledger.script("Alpha.take", call -> call.commands().destroy(shared[0]));

        assertThatThrownBy(() -> vigil.tick(1)).isInstanceOf(IllegalStateException.class);

        ledger.unscript("Scripted.act");
        ledger.unscript("Zeta.drop");
        ledger.unscript("Alpha.take");
        ledger.clear();
        vigil.tick(1);
        assertThat(ledger.entries("Scripted.")).containsExactly("Scripted.act", "Scripted.barrier", "Scripted.late");
    }

    @Test
    void aHandleCreatedByAnEarlierObserverReachesItsEntityInALaterObserversBuffer() {
        var shared = new long[1];
        var removed = world.create();
        world.add(removed, trigger(0));
        var added = world.create();
        ledger.script("Alpha.drop", call -> shared[0] = call.commands().create());
        ledger.script("Zeta.take", call -> call.vitality().add(call.commands(), shared[0], vitality(42)));
        var count = world.query(Aspect.with(Vitality.class)).count();

        commands(commands -> {
            world.store(Trigger.class).remove(commands, removed);
            world.store(Trigger.class).add(commands, added, trigger(1));
        });

        assertThat(world.query(Aspect.with(Vitality.class)).count()).isEqualTo(count + 1);
        assertThat(ledger.entries("lost ")).isEmpty();
    }

    @Test
    void aHandleCreatedInOnePassReachesItsEntityWhenUsedInALaterPass() {
        var shared = new long[1];
        var relay = world.create();
        ledger.script("Zeta.drop", call -> {
            shared[0] = call.commands().create();
            call.triggers().add(call.commands(), relay, trigger(7));
        });
        ledger.script("Alpha.take", call -> {
            if (call.entity() == relay) {
                call.vitality().add(call.commands(), shared[0], vitality(7));
            }
        });
        var removed = world.create();
        world.add(removed, trigger(0));
        ledger.clear();

        world.remove(removed, Trigger.class);

        assertThat(ledger.entries()).contains("Alpha.take " + relay);
        assertThat(world.query(Aspect.with(Vitality.class)).count()).isEqualTo(1);
    }

    @Test
    void aSystemsHandleKeptInItsHostIsUsedByAnObserverOfTheSameHostInTheSecondPass() {
        var first = world.create();
        var second = world.create();
        var shared = new long[1];
        ledger.script("Scripted.act", call -> {
            shared[0] = call.commands().create();
            call.triggers().add(call.commands(), first, trigger(1));
        });
        ledger.script("Alpha.take", call -> {
            if (call.entity() == first) {
                call.triggers().add(call.commands(), second, trigger(2));
            }
        });
        ledger.script("Scripted.added", call -> {
            if (call.entity() == second) {
                call.vitality().add(call.commands(), shared[0], vitality(5));
            }
        });

        vigil.tick(1);

        assertThat(world.query(Aspect.with(Vitality.class)).count()).isEqualTo(1);
    }

    @Test
    void observerBuffersApplyInObserverOrder() {
        // Each observer of the first add tags a new entity; the second pass sees them in the order the buffers applied.
        var probe = trigger(0);
        script("Alpha.take", probe, trigger(10));
        script("Scripted.added", probe, trigger(11));
        script("Zeta.take", probe, trigger(12));
        var entity = world.create();
        ledger.clear();

        world.add(entity, trigger(0));

        assertThat(ledger.entries("Scripted.added"))
                .containsExactly("Scripted.added 0", "Scripted.added 10", "Scripted.added 11", "Scripted.added 12");
    }

    @Test
    void anObserverRecordingIntoASystemsKeptBufferThrowsAndItsOwnBufferStillRecords() {
        var kept = new Holder<Commands>();
        ledger.script("Scripted.act", call -> kept.value = call.commands());
        vigil.tick(1);
        ledger.script("Scripted.added", call -> kept.get().create());
        var entity = world.create();

        assertThatThrownBy(() -> world.add(entity, trigger(0))).isInstanceOf(IllegalStateException.class);

        ledger.script("Scripted.added", call -> call.vitality().add(call.commands(), call.entity(), vitality(1)));
        var other = world.create();
        world.add(other, trigger(1));
        assertThat(world.has(other, Vitality.class)).isTrue();
    }

    @Test
    void anObserverRecordingIntoAnotherObserversKeptBufferThrows() {
        var kept = new Holder<Commands>();
        ledger.script("Alpha.take", call -> kept.value = call.commands());
        world.add(world.create(), trigger(0));
        ledger.unscript("Alpha.take");
        ledger.script("Zeta.take", call -> kept.get().create());

        assertThatThrownBy(() -> world.add(world.create(), trigger(1))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void writingThroughAnObserversKeptStoreThrowsOutsideItsBatchButReadsWork() {
        var entity = world.create();
        world.add(entity, vitality(5));
        var kept = new Holder<Store<Vitality>>();
        ledger.script("Alpha.take", call -> kept.value = call.vitality());
        world.add(world.create(), trigger(0));
        ledger.unscript("Alpha.take");
        var store = kept.get();

        // Between ticks.
        assertThatThrownBy(() -> store.write(entity, vitality(9))).isInstanceOf(IllegalStateException.class);
        var read = world.newValue(Vitality.class);
        store.read(entity, read);
        assertThat(read.points).isEqualTo(5);
        assertThat(store.has(entity)).isTrue();

        // By a system, and by another observer.
        var failures = new ArrayList<Throwable>();
        ledger.script("Scripted.act", call -> capture(failures, () -> store.write(entity, vitality(9))));
        ledger.script("Zeta.take", call -> capture(failures, () -> store.write(entity, vitality(9))));
        vigil.tick(1);
        world.add(world.create(), trigger(1));
        assertThat(failures).hasSize(2).allMatch(IllegalStateException.class::isInstance);
        store.read(entity, read);
        assertThat(read.points).isEqualTo(5);

        // It writes normally in its own next batch.
        ledger.script("Alpha.take", call -> call.vitality().write(entity, vitality(11)));
        world.add(world.create(), trigger(2));
        store.read(entity, read);
        assertThat(read.points).isEqualTo(11);
    }

    @Test
    void writingThroughASystemsKeptStoreFromAnObserverThrows() {
        var entity = world.create();
        world.add(entity, vitality(5));
        var kept = new Holder<Store<Vitality>>();
        ledger.script("Scripted.act", call -> kept.value = call.vitality());
        vigil.tick(1);
        var failures = new ArrayList<Throwable>();
        ledger.script("Zeta.take", call -> capture(failures, () -> kept.get().write(entity, vitality(9))));

        world.add(world.create(), trigger(0));

        assertThat(failures).singleElement().isInstanceOf(IllegalStateException.class);
        var read = world.newValue(Vitality.class);
        world.store(Vitality.class).read(entity, read);
        assertThat(read.points).isEqualTo(5);
    }

    @Test
    void anObserverFiredAtTheLastCursorCloseCannotRecordIntoTheWorldsCommands() {
        var failures = new ArrayList<Throwable>();
        ledger.script("Zeta.take", call -> capture(failures, () -> call.world().commands()));

        commands(commands -> world.store(Trigger.class).add(commands, commands.create(), trigger(0)));

        assertThat(failures).singleElement().isInstanceOf(IllegalStateException.class);
    }

    // The observer tags a new entity with `tag` when its event's trigger has `probe`'s code.
    private void script(String member, Trigger probe, Trigger tag) {
        var code = probe.code;
        ledger.script(member, call -> {
            call.triggers().read(call.entity(), probe);
            if (probe.code == code) {
                call.triggers().add(call.commands(), call.commands().create(), tag);
            }
        });
    }

    private long only(Class<?> component) {
        try (var cursor = world.query(Aspect.with(component)).cursor()) {
            assertThat(cursor.next()).isTrue();
            var entity = cursor.entity();
            assertThat(cursor.next()).isFalse();
            return entity;
        }
    }

    private static void capture(List<Throwable> failures, Runnable action) {
        try {
            action.run();
        } catch (IllegalStateException e) {
            failures.add(e);
        }
    }

    private void commands(Consumer<Commands> recording) {
        // An open cursor freezes the world, so world.commands() records; its close applies the buffer as one round.
        var cursor = world.query(Aspect.with(Corpse.class)).cursor();
        try {
            recording.accept(world.commands());
        } finally {
            cursor.close();
        }
    }

    private float x(long entity) {
        var locus = world.newValue(Locus.class);
        world.store(Locus.class).read(entity, locus);
        return locus.x();
    }

    private Vitality vitality(int points) {
        var vitality = world.newValue(Vitality.class);
        vitality.points = points;
        return vitality;
    }

    private Locus locus(float x, float y) {
        var locus = world.newValue(Locus.class);
        locus.x(x);
        locus.y(y);
        return locus;
    }

    private Trigger trigger(int code) {
        var trigger = world.newValue(Trigger.class);
        trigger.code = code;
        return trigger;
    }

    private static final class Holder<T> {
        private @Nullable T value;

        T get() {
            var held = value;
            if (held == null) {
                throw new AssertionError("Nothing kept");
            }
            return held;
        }
    }
}

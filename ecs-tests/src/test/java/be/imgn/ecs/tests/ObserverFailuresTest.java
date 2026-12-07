package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Commands;
import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Armor;
import be.imgn.ecs.tests.components.Corpse;
import be.imgn.ecs.tests.components.Muffled;
import be.imgn.ecs.tests.components.Trigger;
import be.imgn.ecs.tests.components.Vitality;
import be.imgn.ecs.tests.observers.Ledger;
import be.imgn.ecs.tests.observers.Vigil;
import be.imgn.inject.Injector;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// Observers throwing between ticks, during a tick and during a cascade pass: earlier rounds stay applied, the rest
/// is discarded, the call rethrows, and the world, the engine and change detection work normally afterwards.
class ObserverFailuresTest {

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
    void anObserverThrowingInACascadePassBetweenTicksKeepsEarlierRoundsAndDiscardsTheRest() {
        var removed = world.create();
        world.add(removed, trigger(0));
        var relay = world.create();
        var tagged = trigger(1);
        ledger.script("Scripted.removed", call -> call.triggers().add(call.commands(), relay, tagged));
        ledger.script("Alpha.take", call -> {
            throw new IllegalStateException("Alpha fails");
        });
        ledger.clear();

        assertThatThrownBy(() -> world.remove(removed, Trigger.class)).hasMessage("Alpha fails");

        // The removal and the pass's add were applied; the observers after Alpha were never dispatched.
        assertThat(world.has(removed, Trigger.class)).isFalse();
        assertThat(world.has(relay, Trigger.class)).isTrue();
        assertThat(ledger.entries("Zeta.take")).isEmpty();
        assertWorldUsable();
    }

    @Test
    void anObserverThrowingAtAFlushPointFailsTheTickAndTheNextTickRunsNormally() {
        var entity = world.create();
        var added = trigger(0);
        ledger.script("Scripted.act", call -> call.triggers().add(call.commands(), entity, added));
        ledger.script("Alpha.take", call -> {
            throw new IllegalStateException("Alpha fails");
        });
        ledger.clear();

        assertThatThrownBy(() -> vigil.tick(1)).hasMessage("Alpha fails");

        assertThat(ledger.entries("Scripted.")).containsExactly("Scripted.act", "Scripted.barrier");
        assertThat(world.has(entity, Trigger.class)).isTrue();
        ledger.unscript("Scripted.act");
        ledger.unscript("Alpha.take");
        ledger.clear();
        vigil.tick(1);
        assertThat(ledger.entries("Scripted.")).containsExactly("Scripted.act", "Scripted.barrier", "Scripted.late");
    }

    @Test
    void anObserverFailingItsValueCheckLeavesNoStartOpen() {
        var first = world.create();
        world.add(first, armor(0));
        var second = world.create();
        world.add(second, armor(0));

        // The listener position is not provided yet, so the batch fails its value check.
        assertThatThrownBy(() -> world.add(first, Muffled.class)).isInstanceOf(IllegalStateException.class);
        world.store(Armor.class).write(second, armor(9));
        vigil.tick(1);
        world.add(second, Muffled.class);

        // The write made after the failed batch is seen: the failed batch left no start behind as the next window.
        assertThat(ledger.entries("muffled ")).containsExactly("muffled " + second + " at 1.0");
    }

    @Test
    void anAddedFilteredObserverWhoseBatchThrewSeesTheNextAddInItsNextBatch() {
        var first = world.create();
        var second = world.create();
        ledger.failAt(first);

        assertThatThrownBy(() -> world.add(first, vitality(1))).hasMessage("vetted failed at " + first);
        world.add(second, vitality(2));

        assertThat(ledger.entries("vetted ")).containsExactly("vetted " + first, "vetted " + second);
    }

    @Test
    void anObserverWritingAndThrowingPartwayLeavesExactlyTheRowsChangedBeforeTheThrowToChangeFilters() {
        var entities = new long[4];
        for (var i = 0; i < entities.length; i++) {
            entities[i] = world.create();
            world.add(entities[i], vitality(0));
        }
        vigil.tick(1);
        ledger.clear();
        ledger.failAt(entities[2]);

        assertThatThrownBy(() -> commands(commands -> {
                    for (var entity : entities) {
                        world.store(Armor.class).add(commands, entity);
                    }
                }))
                .hasMessage("harden failed at " + entities[2]);
        ledger.failAt(0);
        vigil.tick(1);

        assertThat(ledger.entries("seen "))
                .containsExactly("seen " + entities[0] + " 100", "seen " + entities[1] + " 100");
    }

    private void assertWorldUsable() {
        ledger.unscript("Scripted.removed");
        ledger.unscript("Alpha.take");
        var entity = world.create();
        world.add(entity, vitality(1));
        world.remove(entity, Vitality.class);
        assertThat(world.has(entity, Corpse.class)).isTrue();
        vigil.tick(1);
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

    private Vitality vitality(int points) {
        var vitality = world.newValue(Vitality.class);
        vitality.points = points;
        return vitality;
    }

    private Trigger trigger(int code) {
        var trigger = world.newValue(Trigger.class);
        trigger.code = code;
        return trigger;
    }

    private Armor armor(int rating) {
        var armor = world.newValue(Armor.class);
        armor.rating = rating;
        return armor;
    }
}

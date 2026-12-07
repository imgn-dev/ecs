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
import be.imgn.ecs.tests.components.Exploding;
import be.imgn.ecs.tests.components.Hostile;
import be.imgn.ecs.tests.components.Locus;
import be.imgn.ecs.tests.components.Trigger;
import be.imgn.ecs.tests.components.Vitality;
import be.imgn.ecs.tests.observers.Call;
import be.imgn.ecs.tests.observers.Ledger;
import be.imgn.ecs.tests.observers.Scripted;
import be.imgn.ecs.tests.observers.Vigil;
import be.imgn.inject.Injector;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// Observer events through generated observers: when each event fires between ticks and during a tick, what removal
/// and add observers see, creations, `@Nullable` components and queries in observers, removals reached through a
/// destroy, value writes firing nothing, batching, and change detection around observers.
class ObserverEventsTest {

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
    void aWorldAddBetweenTicksHasRunItsObserversWhenItReturns() {
        var entity = world.create();
        world.add(entity, Hostile.class);
        ledger.factor(3);

        world.add(entity, vitality(10));

        assertThat(ledger.entries()).containsExactly("enlisted " + entity, "scale " + entity + " 30");
        assertThat(points(entity)).isEqualTo(30);
    }

    @Test
    void anImmediateStoreCallIsARoundOfItsOwnWithItsFurtherRoundsBeforeItReturns() {
        var store = world.store(Vitality.class);
        var entity = world.create();

        store.add(entity, vitality(4));
        store.remove(entity);

        assertThat(ledger.entries()).containsExactly("lost " + entity + " 4", "corpse " + entity);
        assertThat(world.has(entity, Corpse.class)).isTrue();
    }

    @Test
    void observersRunAtEachFlushPointAndAtTheEndOfATick() {
        var first = world.create();
        var second = world.create();
        ledger.script("Scripted.act", call -> call.triggers().add(call.commands(), first, trigger(1)));
        ledger.script("Scripted.late", call -> call.triggers().add(call.commands(), second, trigger(2)));

        vigil.tick(1);

        assertThat(ledger.entries("Scripted."))
                .containsExactly(
                        "Scripted.act", "Scripted.barrier", "Scripted.added 1", "Scripted.late", "Scripted.added 2");
    }

    @Test
    void aSystemsOwnTickRunsItsObserversAtItsEnd() {
        var entity = world.create();
        ledger.script("Scripted.act", call -> call.triggers().add(call.commands(), entity, trigger(5)));

        engine.system(Scripted.class, "act").tick(1);

        assertThat(ledger.entries("Scripted.")).containsExactly("Scripted.act", "Scripted.added 5");
    }

    @Test
    void theWorldsCommandsRunTheirObserversWhenTheLastCursorCloses() {
        var entity = world.create();
        world.add(entity, Locus.class);
        var query = world.query(Aspect.with(Locus.class));

        try (var outer = query.cursor()) {
            try (var inner = query.cursor()) {
                world.store(Trigger.class).add(world.commands(), entity, trigger(9));
                assertThat(inner.next()).isTrue();
            }
            assertThat(ledger.entries("Scripted.")).isEmpty();
            assertThat(outer.next()).isTrue();
        }

        assertThat(ledger.entries("Scripted.")).containsExactly("Scripted.added 9");
    }

    @Test
    void aRemovalObserverSeesTheValueAsItWasAndAnAddObserverTheCurrentValue() {
        var entity = world.create();
        world.add(entity, Hostile.class);
        world.add(entity, vitality(5));
        world.store(Vitality.class).write(entity, vitality(6));
        ledger.clear();
        ledger.factor(2);

        commands(commands -> {
            var store = world.store(Vitality.class);
            store.remove(commands, entity);
            store.add(commands, entity, vitality(7));
        });

        // Remove then add fires both, the removal first, each with its own value; the corpse comes in a further round.
        assertThat(ledger.entries())
                .containsExactly("lost " + entity + " 6", "scale " + entity + " 14", "corpse " + entity);
    }

    @Test
    void addThenRemoveFiresOnlyTheRemovalWithTheValueAddedAndAnOverwriteFiresNothing() {
        var entity = world.create();
        var other = world.create();
        world.add(other, vitality(1));
        ledger.clear();

        commands(commands -> {
            var store = world.store(Vitality.class);
            store.add(commands, entity, vitality(4));
            store.remove(commands, entity);
            store.add(commands, other, vitality(2));
        });

        // The removal adds a corpse in a further round; the overwrite of `other` fires nothing.
        assertThat(ledger.entries()).containsExactly("lost " + entity + " 4", "corpse " + entity);
        assertThat(points(other)).isEqualTo(2);
    }

    @Test
    void aDestroyFiresEachRemovalThenTheDestructionWithADeadHandle() {
        var entity = world.create();
        world.add(entity, vitality(8));
        world.add(entity, locus(3, 4));
        ledger.clear();

        world.destroy(entity);

        // The removal observer sees a dead handle and adds no corpse.
        assertThat(ledger.entries()).containsExactly("lost " + entity + " 8 dead", "died " + entity + " 3.0,4.0");
        assertThat(world.isAlive(entity)).isFalse();
    }

    @Test
    void aRemovalReachedThroughADestroyCannotRecordOnOrReadItsDeadEntity() {
        var actions = List.<Consumer<Call>>of(
                call -> call.vitality().add(call.commands(), call.entity(), vitality(1)),
                call -> call.commands().destroy(call.entity()),
                call -> call.vitality().read(call.entity(), vitality(0)));
        for (var action : actions) {
            var entity = world.create();
            world.add(entity, trigger(0));
            var alive = new ArrayList<Boolean>();
            ledger.script("Scripted.removed", call -> {
                alive.add(call.world().isAlive(call.entity()));
                action.accept(call);
            });

            assertThatThrownBy(() -> world.destroy(entity)).isInstanceOf(IllegalArgumentException.class);

            assertThat(alive).containsExactly(false);
            assertThat(world.isAlive(entity)).isFalse();
        }
    }

    @Test
    void observersAreRegisteredAtEngineBuildOnly() {
        try (var early = Injectors.create()) {
            var earlyWorld = early.getInstance(World.class);
            var entity = earlyWorld.create();
            earlyWorld.add(entity, Hostile.class);
            earlyWorld.add(entity, vitality(earlyWorld, 10));
            var earlyLedger = early.getInstance(Ledger.class);
            assertThat(earlyLedger.entries()).isEmpty();

            early.getInstance(Engine.class);
            earlyWorld.add(earlyWorld.create(), Hostile.class);

            assertThat(earlyLedger.entries()).hasSize(1).first().asString().startsWith("enlisted ");
        }
    }

    @Test
    void aCreationObserverWithAComponentFiresForABufferedCreateAndAddNeverForAWorldCreate() {
        var created = new long[1];
        commands(commands -> {
            created[0] = commands.create();
            world.store(Locus.class).add(commands, created[0], locus(2, 0));
        });
        var direct = world.create();
        world.add(direct, locus(5, 0));

        assertThat(ledger.entries()).containsExactly("created " + resolved(2) + " 2.0");
        assertThat(direct).isNotEqualTo(resolved(2));
    }

    @Test
    void nullableComponentsAreReadPerEntityFromTheirCapturedTable() {
        var armored = world.create();
        world.add(armored, locus(0, 0));
        world.add(armored, armor(3));
        var bare = world.create();
        world.add(bare, locus(0, 0));

        commands(commands -> {
            world.store(Exploding.class).add(commands, armored);
            world.store(Exploding.class).add(commands, bare);
        });
        commands(commands -> {
            world.store(Exploding.class).remove(commands, armored);
            world.store(Exploding.class).remove(commands, bare);
        });

        assertThat(ledger.entries("braced ")).containsExactly("braced " + armored + " 3", "braced " + bare + " bare");
        assertThat(ledger.entries("spared ")).containsExactly("spared " + armored + " 3", "spared " + bare + " bare");
    }

    @Test
    void anObserversQueryPoolIsResetAfterEachCall() {
        var holder = world.create();
        world.add(holder, vitality(1));
        var counts = new ArrayList<Integer>();
        ledger.script("Scripted.added", call -> {
            // Never closed: the pool is reset after the call, so the pool of four never runs out.
            var cursor = call.query().cursor();
            var count = 0;
            while (cursor.next()) {
                count++;
            }
            counts.add(count);
        });

        commands(commands -> {
            for (var i = 0; i < 10; i++) {
                world.store(Trigger.class).add(commands, commands.create(), trigger(i));
            }
        });

        assertThat(counts).hasSize(10).containsOnly(1);
    }

    @Test
    void anObserverFiredAtTheLastCursorCloseOpensItsOwnCursorWithoutFreezingTheWorldAgain() {
        var holder = world.create();
        world.add(holder, vitality(1));
        var counts = new ArrayList<Integer>();
        ledger.script("Scripted.added", call -> {
            try (var cursor = call.query().cursor()) {
                var count = 0;
                while (cursor.next()) {
                    count++;
                }
                counts.add(count);
            }
        });
        var entity = world.create();

        try (var cursor = world.query(Aspect.with(Vitality.class)).cursor()) {
            world.store(Trigger.class).add(world.commands(), entity, trigger(1));
            assertThat(cursor.next()).isTrue();
        }

        // The observer ran once; the world is not frozen afterwards, and nothing was applied a second time.
        assertThat(counts).containsExactly(1);
        assertThat(ledger.entries("Scripted.added")).containsExactly("Scripted.added 1");
        world.add(world.create(), Hostile.class);
        assertThat(ledger.entries("enlisted ")).hasSize(1);
    }

    @Test
    void valueWritesFireNothing() {
        var entity = world.create();
        world.add(entity, Hostile.class);
        world.add(entity, vitality(1));
        ledger.clear();
        ledger.healing(true);
        ledger.script("Scripted.act", call -> call.vitality().write(entity, vitality(50)));

        world.store(Vitality.class).write(entity, vitality(20));
        vigil.tick(1);

        assertThat(ledger.entries())
                .noneMatch(entry -> entry.startsWith("scale ") || entry.startsWith("lost "))
                .noneMatch(entry -> entry.startsWith("Scripted.added") || entry.startsWith("noticed "));
        // The healing system ran after the write, as a write-back, and fired nothing either.
        assertThat(points(entity)).isEqualTo(51);
    }

    @Test
    void anObserverIsDispatchedOncePerRoundWithEveryEntityOfItsEvent() {
        var entities = List.of(world.create(), world.create(), world.create());

        commands(commands -> entities.forEach(
                entity -> world.store(Trigger.class).add(commands, entity, trigger((int) (entity & 0xff)))));

        // Each observer sees the whole batch before the next observer runs.
        var takes = ledger.entries().stream()
                .filter(entry -> entry.startsWith("Alpha.take") || entry.startsWith("Zeta.take"))
                .map(entry -> entry.substring(0, entry.indexOf(' ')))
                .toList();
        assertThat(takes)
                .containsExactly("Alpha.take", "Alpha.take", "Alpha.take", "Zeta.take", "Zeta.take", "Zeta.take");
    }

    @Test
    void writeBacksOfObserversAreSeenByChangeFilteredSystemsAndObservers() {
        var entity = world.create();
        vigil.tick(1);
        ledger.clear();
        ledger.factor(2);

        world.add(entity, Hostile.class);
        world.add(entity, vitality(4));
        vigil.tick(1);

        assertThat(ledger.entries("seen ")).containsExactly("seen " + entity + " 8");

        world.add(entity, trigger(0));
        world.remove(entity, Trigger.class);
        world.add(entity, trigger(0));
        world.store(Vitality.class).write(entity, vitality(9));
        world.remove(entity, Trigger.class);
        world.add(entity, trigger(0));

        // The first batch sees the scaled write-back; the second sees nothing new; the third sees the store write.
        assertThat(ledger.entries("noticed ")).containsExactly("noticed " + entity + " 8", "noticed " + entity + " 9");
    }

    @Test
    void anObserversChangeFilteredQuerySeesTheChangesSinceItsLastBatch() {
        var entity = world.create();
        world.add(entity, vitality(1));
        var other = world.create();
        world.add(other, vitality(1));
        var probe = world.create();
        world.add(probe, trigger(0));
        world.store(Vitality.class).write(entity, vitality(2));
        world.remove(probe, Trigger.class);
        world.add(probe, trigger(0));
        world.remove(probe, Trigger.class);
        world.add(probe, trigger(0));

        assertThat(ledger.entries("surveyed ")).containsExactly("surveyed 2", "surveyed 1", "surveyed 0");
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

    private long resolved(int x) {
        try (var cursor = world.query(Aspect.with(Locus.class)).cursor()) {
            var store = world.store(Locus.class);
            var locus = world.newValue(Locus.class);
            while (cursor.next()) {
                store.read(cursor, locus);
                if (locus.x() == x) {
                    return cursor.entity();
                }
            }
        }
        throw new AssertionError("No entity at " + x);
    }

    private int points(long entity) {
        var value = world.newValue(Vitality.class);
        world.store(Vitality.class).read(entity, value);
        return value.points;
    }

    private Vitality vitality(int points) {
        return vitality(world, points);
    }

    private static Vitality vitality(World world, int points) {
        var vitality = world.newValue(Vitality.class);
        vitality.points = points;
        return vitality;
    }

    private Armor armor(int rating) {
        var armor = world.newValue(Armor.class);
        armor.rating = rating;
        return armor;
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
}

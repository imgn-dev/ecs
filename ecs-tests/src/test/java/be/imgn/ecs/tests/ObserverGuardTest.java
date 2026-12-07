package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Engine;
import be.imgn.ecs.SystemGroup;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Chilled;
import be.imgn.ecs.tests.components.Trigger;
import be.imgn.ecs.tests.components.Vitality;
import be.imgn.ecs.tests.observers.Alpha;
import be.imgn.ecs.tests.observers.Call;
import be.imgn.ecs.tests.observers.Ledger;
import be.imgn.ecs.tests.observers.Scripted;
import be.imgn.ecs.tests.observers.Vigil;
import be.imgn.inject.Injector;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// The observer guard, between ticks and during a tick: every structural, setup and tick call from an observer
/// throws, a tick with a bad delta reports the delta first, and observers have no handle.
class ObserverGuardTest {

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
    void everyGuardedCallFromAnObserverThrowsBetweenTicks() {
        for (var guarded : guardedCalls().entrySet()) {
            ledger.script("Alpha.take", guarded.getValue());
            var entity = world.create();
            world.add(entity, vitality());

            assertThatThrownBy(() -> world.add(entity, trigger()))
                    .as(guarded.getKey())
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("observer");
        }
        assertWorldUsable();
    }

    @Test
    void everyGuardedCallFromAnObserverThrowsDuringATick() {
        for (var guarded : guardedCalls().entrySet()) {
            ledger.script("Alpha.take", guarded.getValue());
            var entity = world.create();
            world.add(entity, vitality());
            var added = trigger();
            ledger.script("Scripted.act", call -> call.triggers().add(call.commands(), entity, added));

            var failure = assertThatThrownBy(() -> vigil.tick(1)).as(guarded.getKey());

            failure.isInstanceOf(IllegalStateException.class);
            if (!guarded.getKey().endsWith("tick")) {
                failure.hasMessageContaining("observer");
            }
        }
        ledger.unscript("Scripted.act");
        assertWorldUsable();
    }

    @Test
    void aTickFromAnObserverDuringATickReportsTheRunningTick() {
        var entity = world.create();
        ledger.script("Alpha.take", call -> vigil.tick(1));
        var added = trigger();
        ledger.script("Scripted.act", call -> call.triggers().add(call.commands(), entity, added));

        assertThatThrownBy(() -> vigil.tick(1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageNotContaining("observer");
    }

    @Test
    void aTickFromAnObserverWithABadDeltaReportsTheDeltaFirst() {
        var handle = engine.system(Scripted.class, "late");
        ledger.script("Alpha.take", call -> vigil.tick(-1));

        assertThatThrownBy(() -> world.add(world.create(), trigger())).isInstanceOf(IllegalArgumentException.class);

        ledger.script("Alpha.take", call -> handle.tick(Float.NaN));

        assertThatThrownBy(() -> world.add(world.create(), trigger())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void observersHaveNoHandle() {
        assertThatThrownBy(() -> engine.system(Alpha.class, "take")).isInstanceOf(IllegalArgumentException.class);
        assertThat(engine.hasSystem(Alpha.class, "take")).isFalse();
        assertThatThrownBy(() -> engine.system(Scripted.class, "added")).isInstanceOf(IllegalArgumentException.class);
        assertThat(engine.hasSystem(Scripted.class, "added")).isFalse();
        assertThat(engine.hasSystem(Scripted.class, "act")).isTrue();
    }

    private Map<String, Consumer<Call>> guardedCalls() {
        var store = world.store(Vitality.class);
        var late = engine.system(Scripted.class, "late");
        var calls = new LinkedHashMap<String, Consumer<Call>>();
        calls.put("World.create", call -> call.world().create());
        calls.put("World.destroy", call -> call.world().destroy(call.entity()));
        calls.put("World.add", call -> call.world().add(call.entity(), Chilled.class));
        calls.put("World.remove", call -> call.world().remove(call.entity(), Vitality.class));
        calls.put("World.trim", call -> call.world().trim());
        calls.put("World.commands", call -> call.world().commands());
        calls.put("World.query", call -> call.world().query(Aspect.with(Vitality.class)));
        calls.put("World.store", call -> call.world().store(Vitality.class));
        calls.put("parameter Store.add", call -> call.vitality().add(call.entity()));
        calls.put("parameter Store.remove", call -> call.vitality().remove(call.entity()));
        calls.put("world Store.add", call -> store.add(call.entity()));
        calls.put("world Store.remove", call -> store.remove(call.entity()));
        calls.put("SystemHandle.activate", call -> late.activate());
        calls.put("SystemHandle.deactivate", call -> late.deactivate());
        calls.put("SystemGroup.tick", call -> vigil.tick(1));
        calls.put("SystemHandle.tick", call -> late.tick(1));
        return calls;
    }

    private void assertWorldUsable() {
        ledger.unscript("Alpha.take");
        var entity = world.create();
        world.add(entity, trigger());
        world.remove(entity, Trigger.class);
        world.destroy(entity);
        vigil.tick(1);
        assertThat(world.isAlive(entity)).isFalse();
    }

    private Vitality vitality() {
        return world.newValue(Vitality.class);
    }

    private Trigger trigger() {
        return world.newValue(Trigger.class);
    }
}

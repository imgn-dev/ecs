package be.imgn.ecs.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.$PostRender$$Phase;
import be.imgn.ecs.$PostUpdate$$Phase;
import be.imgn.ecs.$PreRender$$Phase;
import be.imgn.ecs.$PreUpdate$$Phase;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.PostUpdate;
import be.imgn.ecs.PreUpdate;
import be.imgn.ecs.Render;
import be.imgn.ecs.Update;
import be.imgn.ecs.components.Frozen;
import be.imgn.ecs.components.Position;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.OrderingConstraint;
import be.imgn.ecs.spi.PhaseDescriptor;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.systems.Contribution;
import be.imgn.ecs.systems.ScriptedSystem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/// The engine's groups built from the defined order: the runner's arrays, phases, and no-entity systems.
class EngineScheduleTest {

    private static final String UPDATE = Update.class.getName();
    private static final Set<PhaseDescriptor> SHIPPED = Set.of(
            new $PreUpdate$$Phase(), new $PostUpdate$$Phase(), new $PreRender$$Phase(), new $PostRender$$Phase());

    private final WorldImpl world = Fixtures.world();
    private final List<String> log = new ArrayList<>();

    private EngineImpl engine(SystemInfo... infos) {
        var contribution = new Contribution(
                List.of(infos),
                context -> Arrays.stream(infos)
                        .map(info -> new ScriptedSystem(info, log))
                        .toArray(GeneratedSystem[]::new));
        return new EngineImpl(
                world, new LinkedHashSet<>(List.of(contribution)), SHIPPED, Set.of(), EngineConfig.defaults());
    }

    private static SystemInfo positioned(SystemInfo info) {
        return info.withAspect(new String[] {Position.class.getName()}, new String[0], new String[0]);
    }

    private static List<String> names(GeneratedSystem[] systems) {
        return Arrays.stream(systems).map(system -> system.info().toString()).toList();
    }

    @Test
    void theRunnersArrayAndFlushIndicesFollowTheDefinedOrder() {
        var engine = engine(
                new SystemInfo("c.C", "post", 0, UPDATE).withPhase(PostUpdate.class.getName()),
                new SystemInfo("b.B", "spawn", 0, UPDATE, true),
                new SystemInfo("a.A", "main", 0, UPDATE),
                new SystemInfo("z.Z", "pre", 0, UPDATE).withPhase(PreUpdate.class.getName()),
                new SystemInfo("d.D", "last", 0, UPDATE, true)
                        .withPhase(PostUpdate.class.getName())
                        .withConstraints(new OrderingConstraint(false, "c.C", "post")));

        var group = (SystemGroupImpl) engine.systems(Update.class);

        assertThat(names(group.systems())).containsExactly("z.Z#pre", "a.A#main", "b.B#spawn", "c.C#post", "d.D#last");
        assertThat(group.flushes()).containsExactly(2, 4);
        group.tick(1f);
        assertThat(log).containsExactly("z.Z#pre", "a.A#main", "b.B#spawn", "c.C#post", "d.D#last");
    }

    @Test
    void aPhaseIsNotAGroup() {
        var engine = engine(new SystemInfo("a.A", "pre", 0, UPDATE).withPhase(PreUpdate.class.getName()));

        assertThatThrownBy(() -> engine.systems(PreUpdate.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("be.imgn.ecs.PreUpdate is a phase of group be.imgn.ecs.Update: tick the group, which runs"
                        + " every phase of it");
        assertThat(engine.systems(Render.class)).isSameAs(engine.systems(Render.class));
    }

    @Test
    void aNoEntitySystemGetsNoTable() {
        var position = world.store(Position.class);
        position.add(world.create(), Fixtures.position(world, 1, 2));
        var noEntity = new SystemInfo("a.A", "count", 0, UPDATE);
        var perEntity = positioned(new SystemInfo("a.A", "move", 1, UPDATE));

        var group = (SystemGroupImpl) engine(noEntity, perEntity).systems(Update.class);
        var entity = world.create();
        position.add(entity, Fixtures.position(world, 3, 4));
        world.add(entity, Frozen.class);

        var systems = group.systems();
        assertThat(((ScriptedSystem) systems[0]).tableCount()).isZero();
        assertThat(((ScriptedSystem) systems[1]).tableCount()).isEqualTo(2);
        group.tick(1f);
        assertThat(log).containsExactly("a.A#count", "a.A#move");
    }

    @Test
    void aSystemWithOnlyExclusionsIsTreatedAsNoEntity() {
        var excluding = new SystemInfo("a.A", "skip", 0, UPDATE)
                .withAspect(new String[0], new String[] {Position.class.getName()}, new String[0]);
        world.create();

        var group = (SystemGroupImpl) engine(excluding).systems(Update.class);

        assertThat(((ScriptedSystem) group.systems()[0]).tableCount()).isZero();
    }

    @Test
    void anEngineBuildCheckFailsTheEngine() {
        assertThatThrownBy(() -> engine(
                        new SystemInfo("a.A", "x", 0, UPDATE),
                        new SystemInfo("b.B", "y", 0, UPDATE)
                                .withConstraints(new OrderingConstraint(true, "a.A", "missing"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System b.B#y's @Before(a.A, method = \"missing\") names no system of a.A");
    }
}

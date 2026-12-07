package be.imgn.ecs.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.Standalone;
import be.imgn.ecs.Store;
import be.imgn.ecs.components.HealthDescriptor;
import be.imgn.ecs.components.PositionDescriptor;
import be.imgn.ecs.spi.ColumnKind;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.EventBatch;
import be.imgn.ecs.spi.GeneratedObserver;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.LayoutUse;
import be.imgn.ecs.spi.MemberInfo;
import be.imgn.ecs.spi.ObserverEvent;
import be.imgn.ecs.spi.ObserverInfo;
import be.imgn.ecs.spi.OrderingConstraint;
import be.imgn.ecs.spi.PhaseDescriptor;
import be.imgn.ecs.spi.StoreSupport;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.spi.Table;
import be.imgn.ecs.spi.ValueDescriptor;
import be.imgn.ecs.spi.ValueUse;
import be.imgn.ecs.systems.Contribution;
import be.imgn.ecs.systems.ScriptedSystem;
import java.io.IOException;
import java.lang.annotation.Annotation;
import java.net.URI;
import java.security.CodeSource;
import java.security.ProtectionDomain;
import java.security.cert.Certificate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/// Engine composition: host and group filters, the built set and `builds`, the layout check, the creation checks and
/// required groups, over hand-written contributions in the shape ecs-processor generates.
class CompositionTest {

    private static final String SHIP = Ship.class.getName();
    private static final String CAMERA = Camera.class.getName();
    private static final String PHYSICS = Physics.class.getName();
    private static final String RENDER = Render.class.getName();
    private static final String PRE_RENDER = PreRender.class.getName();
    private static final String AUDIO = Audio.class.getName();
    private static final String POSITION = "be.imgn.ecs.components.Position";
    private static final String HEALTH = "be.imgn.ecs.components.Health";
    private static final String LEVEL = "v.Level";

    private final List<String> log = new ArrayList<>();
    private final WorldImpl world = Fixtures.world();

    private static SystemInfo grouped(String host, String method, int index, Class<? extends Annotation> group) {
        return new SystemInfo(host, method, index, group.getName()).withGroupType(group);
    }

    private static SystemInfo phased(String host, String method, int index) {
        return new SystemInfo(host, method, index, RENDER)
                .withGroupType(Render.class)
                .withPhase(PRE_RENDER);
    }

    private static ObserverInfo observer(String host, String method, int index) {
        return new ObserverInfo(host, method, index, ObserverEvent.CREATE, null);
    }

    private EngineImpl engine(EngineConfig config, SystemContribution... contributions) {
        return engine(world, config, Set.of(), contributions);
    }

    private EngineImpl engine(
            WorldImpl world, EngineConfig config, Set<ValueDescriptor> values, SystemContribution... contributions) {
        return new EngineImpl(
                world, new LinkedHashSet<>(List.of(contributions)), Set.of(new PreRenderPhase()), values, config);
    }

    @Test
    void aHostTheHostFilterRejectsIsNeverAskedForAnythingNorCreated() {
        var ship = new Hosted(Ship.class, grouped(SHIP, "move", 0, Physics.class), observer(SHIP, "spawned", 1));
        var camera = new Hosted(Camera.class, grouped(CAMERA, "follow", 0, Physics.class));

        var engine = engine(EngineConfig.defaults().hostFilter(host -> host != Ship.class), ship, camera);

        assertThat(ship.calls).isZero();
        assertThat(ship.gets).isZero();
        assertThat(camera.gets).isEqualTo(1);
        assertThat(engine.hasSystem(Ship.class, "move")).isFalse();
        assertThat(engine.hasSystem(Camera.class, "follow")).isTrue();
        assertThatThrownBy(() -> engine.system(Ship.class, "move"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("No system " + SHIP + "#move");
    }

    @Test
    void theGroupFilterExcludesGroupedAndPhaseSystemsByGroupButNeitherStandaloneSystemsNorObservers() {
        var ship = new Hosted(
                Ship.class,
                grouped(SHIP, "move", 0, Physics.class),
                phased(SHIP, "draw", 1),
                new SystemInfo(SHIP, "debug", 2, null),
                observer(SHIP, "spawned", 3));

        var engine = engine(EngineConfig.defaults().groupFilter(group -> group != Render.class), ship);

        assertThat(ship.answers).containsExactly("move=true", "draw=false", "debug=true", "spawned=true");
        assertThat(ship.gets).isEqualTo(1);
        assertThat(engine.hasSystem(Ship.class, "move")).isTrue();
        assertThat(engine.hasSystem(Ship.class, "draw")).isFalse();
        assertThat(engine.hasSystem(Ship.class, "debug")).isTrue();
        assertThat(((SystemGroupImpl) engine.systems(Render.class)).size()).isZero();
        assertThat(((SystemGroupImpl) engine.systems(Physics.class)).size()).isEqualTo(1);
    }

    @Test
    void aPhaseSystemIsFilteredByItsGroupNotByItsPhase() {
        var ship = new Hosted(Ship.class, phased(SHIP, "draw", 0));

        var engine = engine(EngineConfig.defaults().groupFilter(group -> group != PreRender.class), ship);

        assertThat(ship.answers).containsExactly("draw=true");
        assertThat(engine.hasSystem(Ship.class, "draw")).isTrue();
    }

    @Test
    void aHostWithEveryMemberFilteredIsNeverCreatedAndOneWithAMemberBuiltIsCreatedOnce() {
        var ship = new Hosted(Ship.class, grouped(SHIP, "draw", 0, Render.class));
        var camera = new Hosted(
                Camera.class,
                grouped(CAMERA, "draw", 0, Render.class),
                grouped(CAMERA, "follow", 1, Physics.class),
                observer(CAMERA, "spawned", 2));

        var engine = engine(EngineConfig.defaults().groupFilter(group -> group != Render.class), ship, camera);

        assertThat(ship.answers).containsExactly("draw=false");
        assertThat(ship.gets).isZero();
        assertThat(camera.gets).isEqualTo(1);
        assertThat(engine.system(Camera.class, "follow").bean()).isSameAs(camera.observerHosts.getFirst());
    }

    @Test
    void filtersAreAndedAcrossCalls() {
        var ship = new Hosted(Ship.class, grouped(SHIP, "move", 0, Physics.class));
        var camera = new Hosted(
                Camera.class, grouped(CAMERA, "follow", 0, Physics.class), grouped(CAMERA, "play", 1, Audio.class));
        var config = EngineConfig.defaults()
                .hostFilter(host -> host != Ship.class)
                .hostFilter(host -> true)
                .groupFilter(group -> group != Audio.class)
                .groupFilter(group -> true);

        var engine = engine(config, ship, camera);

        assertThat(engine.hasSystem(Ship.class, "move")).isFalse();
        assertThat(engine.hasSystem(Camera.class, "follow")).isTrue();
        assertThat(engine.hasSystem(Camera.class, "play")).isFalse();
    }

    @Test
    void ofTwoHostsEachWithAMoveOnlyTheOneInTheAcceptedGroupIsBuilt() {
        var ship = new Hosted(Ship.class, grouped(SHIP, "move", 0, Physics.class));
        var camera = new Hosted(Camera.class, grouped(CAMERA, "move", 0, Render.class));

        var engine = engine(EngineConfig.defaults().groupFilter(group -> group == Physics.class), ship, camera);

        assertThat(ship.answers).containsExactly("move=true");
        assertThat(camera.answers).containsExactly("move=false");
        assertThat(engine.hasSystem(Ship.class, "move")).isTrue();
        assertThat(engine.hasSystem(Camera.class, "move")).isFalse();
    }

    @Test
    void aPhaseSystemWithStaleMetadataFailsWhetherTheGroupFilterAcceptsItsGroupOrNot() {
        for (var accepts : List.of(true, false)) {
            var unknown = new Hosted(
                    Ship.class,
                    new SystemInfo(SHIP, "draw", 0, RENDER)
                            .withGroupType(Render.class)
                            .withPhase("p.Gone"));
            assertThatThrownBy(() -> engine(EngineConfig.defaults().groupFilter(group -> accepts), unknown))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("System " + SHIP + "#draw is in phase p.Gone, which has no descriptor: compile it"
                            + " with ecs-processor");
            var moved = new Hosted(
                    Ship.class,
                    new SystemInfo(SHIP, "draw", 0, AUDIO)
                            .withGroupType(Audio.class)
                            .withPhase(PRE_RENDER));
            assertThatThrownBy(() -> engine(EngineConfig.defaults().groupFilter(group -> accepts), moved))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("System " + SHIP + "#draw records group " + AUDIO + " for phase " + PRE_RENDER
                            + ", whose descriptor names group " + RENDER + ": recompile " + SHIP);
        }
    }

    @Test
    void aConstraintNamingAFilteredSystemHasNoEffect() {
        var ship = new Hosted(
                Ship.class,
                grouped(SHIP, "move", 0, Physics.class)
                        .withConstraints(new OrderingConstraint(false, CAMERA, "follow")),
                grouped(SHIP, "steer", 1, Physics.class).withConstraints(new OrderingConstraint(false, CAMERA, "")));
        var camera = new Hosted(Camera.class, grouped(CAMERA, "follow", 0, Physics.class));

        var filtered = engine(EngineConfig.defaults().hostFilter(host -> host != Camera.class), ship, camera);
        filtered.systems(Physics.class).tick(1f);
        assertThat(log).containsExactly(SHIP + "#move", SHIP + "#steer");

        log.clear();
        var groupFiltered = engine(
                Fixtures.world(),
                EngineConfig.defaults().groupFilter(group -> true),
                Set.of(),
                new Hosted(Ship.class, ship.membersCopy()),
                new Hosted(Camera.class, camera.membersCopy()));
        groupFiltered.systems(Physics.class).tick(1f);
        assertThat(log).containsExactly(CAMERA + "#follow", SHIP + "#move", SHIP + "#steer");
    }

    @Test
    void aConstraintNamingAnAbsentMethodOfAPresentHostStillFails() {
        var ship = new Hosted(
                Ship.class,
                grouped(SHIP, "move", 0, Physics.class).withConstraints(new OrderingConstraint(true, CAMERA, "gone")));
        var camera = new Hosted(Camera.class, grouped(CAMERA, "follow", 0, Render.class));

        assertThatThrownBy(() ->
                        engine(EngineConfig.defaults().groupFilter(group -> group != Render.class), ship, camera))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System " + SHIP + "#move's @Before(" + CAMERA + ", method = \"gone\") names no system of "
                        + CAMERA);
    }

    @Test
    void aConsumerWhoseProviderIsFilteredOutFailsNamingTheValue() {
        var provider = new Hosted(Camera.class, grouped(CAMERA, "level", 0, Render.class));
        provider.values.add(new ValueUse(CAMERA, "level", LEVEL, ColumnKind.FLOAT, "float", true, false));
        var consumer = new Hosted(Ship.class, grouped(SHIP, "move", 0, Physics.class));
        consumer.values.add(new ValueUse(SHIP, "move", LEVEL, ColumnKind.FLOAT, "float", false, false));

        assertThatThrownBy(() -> engine(
                        world,
                        EngineConfig.defaults().groupFilter(group -> group != Render.class),
                        Set.of(new LevelValue()),
                        provider,
                        consumer))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("Value " + LEVEL + " is consumed by " + SHIP + "#move but has no provider");
        var unfiltered = new EngineImpl(
                Fixtures.world(),
                new LinkedHashSet<>(List.of(
                        new Hosted(Camera.class, provider.membersCopy()).withValues(provider.values),
                        new Hosted(Ship.class, consumer.membersCopy()).withValues(consumer.values))),
                Set.of(new PreRenderPhase()),
                Set.of(new LevelValue()),
                EngineConfig.defaults());
        assertThat(unfiltered.hasSystem(Ship.class, "move")).isTrue();
    }

    @Test
    void aFilteredMembersValueUsesAreIgnored() {
        var provider = new Hosted(Camera.class, grouped(CAMERA, "level", 0, Render.class));
        provider.values.add(new ValueUse(CAMERA, "level", LEVEL, ColumnKind.FLOAT, "float", true, false));
        var consumer = new Hosted(Ship.class, grouped(SHIP, "draw", 0, Render.class));
        consumer.values.add(new ValueUse(SHIP, "draw", LEVEL, ColumnKind.FLOAT, "float", false, false));

        var engine = engine(
                world,
                EngineConfig.defaults().groupFilter(group -> group != Render.class),
                Set.of(new LevelValue()),
                provider,
                consumer);

        assertThat(engine.hasSystem(Ship.class, "draw")).isFalse();
    }

    @Test
    void requiredGroupsMustHaveASystemBuilt() {
        var ship = new Hosted(Ship.class, grouped(SHIP, "move", 0, Physics.class), phased(SHIP, "draw", 1));

        var byGroupFilter = EngineConfig.defaults()
                .requireGroups(Set.of(Physics.class))
                .groupFilter(group -> group != Physics.class);
        var filtered = ship.copy();
        assertThatThrownBy(() -> engine(byGroupFilter, filtered))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Required groups have no system built: " + PHYSICS + ". A group filter or a host filter"
                        + " may exclude their systems, an inject condition may remove their hosts, their module may be"
                        + " absent, or the annotation may be no group of any system");
        assertThat(filtered.creates).as("nothing is created before the check").isZero();
        assertThat(filtered.gets).isZero();
        var byHostFilter =
                EngineConfig.defaults().requireGroups(Set.of(Physics.class)).hostFilter(host -> host != Ship.class);
        assertThatThrownBy(() -> engine(byHostFilter, ship.copy()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("Required groups have no system built: " + PHYSICS + ". ");
        var noGroup = EngineConfig.defaults().requireGroups(Set.of(Audio.class)).requireGroups(Set.of(Test.class));
        assertThatThrownBy(() -> engine(noGroup, ship.copy()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith(
                        "Required groups have no system built: " + AUDIO + ", " + Test.class.getName() + ". ");
        // A group whose only systems are in its phases, and a group whose systems are inactive, both pass.
        var engine = engine(EngineConfig.defaults().requireGroups(Set.of(Physics.class, Render.class)), ship.copy());
        engine.system(Ship.class, "move").deactivate();
        assertThat(engine.hasSystem(Ship.class, "draw")).isTrue();
    }

    @Test
    void aContributionMissingABuiltObserverFails() {
        var ship = new Hosted(Ship.class, grouped(SHIP, "move", 0, Physics.class), observer(SHIP, "seen", 1));
        ship.skip = "seen";

        assertThatThrownBy(() -> engine(EngineConfig.defaults(), ship))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Observers [" + SHIP + "#seen] were not created by their contribution, though engine build"
                        + " decided to build them");
    }

    @Test
    void aGroupTypeIsLoadedByNameThroughTheContributionsLoader() {
        var loader = CompositionTest.class.getClassLoader();

        assertThat(new SystemInfo(SHIP, "move", 0, PHYSICS)
                        .withGroupTypeFrom(loader)
                        .groupType())
                .isEqualTo(Physics.class);
        assertThatThrownBy(() -> new SystemInfo(SHIP, "move", 0, "game.Gone").withGroupTypeFrom(loader))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The group game.Gone of " + SHIP + "#move cannot be loaded: recompile " + SHIP)
                .hasCauseInstanceOf(ClassNotFoundException.class);
        assertThatThrownBy(() -> new SystemInfo(SHIP, "move", 0, SHIP).withGroupTypeFrom(loader))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The group " + SHIP + " of " + SHIP + "#move is not an annotation type: recompile " + SHIP);
        assertThatThrownBy(() -> new SystemInfo(SHIP, "move", 0, null).withGroupTypeFrom(loader))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aRequiredPhaseFailsNamingItsGroup() {
        var config = EngineConfig.defaults().requireGroups(Set.of(PreRender.class));

        assertThatThrownBy(() -> engine(config, new Hosted(Ship.class, phased(SHIP, "draw", 0))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(PRE_RENDER + " is a phase of group " + RENDER + ": require " + RENDER);
    }

    @Test
    @SuppressWarnings("NullAway")
    void requireGroupsChecksItsArguments() {
        var defaults = EngineConfig.defaults();
        Set<Class<? extends Annotation>> standalone = Set.of(Physics.class, Standalone.class);
        var withNull = new LinkedHashSet<Class<? extends Annotation>>();
        withNull.add(null);

        assertThatThrownBy(() -> defaults.requireGroups(standalone))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Standalone systems form no group");
        assertThatThrownBy(() -> defaults.requireGroups(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> defaults.requireGroups(withNull)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> defaults.hostFilter(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> defaults.groupFilter(null)).isInstanceOf(NullPointerException.class);
        assertThat(ApiAccess.configs().hostFilter(defaults)).isNull();
        assertThat(ApiAccess.configs().groupFilter(defaults)).isNull();
        assertThat(ApiAccess.configs().requiredGroups(defaults)).isEmpty();
        assertThat(ApiAccess.configs()
                        .requiredGroups(
                                defaults.requireGroups(Set.of(Physics.class)).requireGroups(Set.of(Audio.class))))
                .containsExactlyInAnyOrder(Physics.class, Audio.class);
    }

    @Test
    void aMemberCompiledAgainstAMissingOrChangedComponentFailsBeforeAnyMemberIsCreated() {
        var missing = new Hosted(Ship.class, grouped(SHIP, "move", 0, Physics.class));
        missing.layouts.add(new LayoutUse("move", "game.Gone", 1L));
        var origin = "module " + Ship.class.getModule().getName();
        var moduleName = Ship.class.getModule().getName();

        assertThatThrownBy(() -> engine(EngineConfig.defaults(), missing))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(SHIP + ".move (" + origin + ") uses component game.Gone, which has no descriptor on the"
                        + " path: add its module or recompile " + moduleName);
        assertThat(missing.creates).isZero();
        var changed = new Hosted(Ship.class, grouped(SHIP, "move", 0, Physics.class));
        changed.layouts.add(new LayoutUse("move", POSITION, PositionDescriptor.LAYOUT_HASH));
        changed.layouts.add(new LayoutUse("move", HEALTH, 0x9a07L));
        assertThatThrownBy(() -> engine(EngineConfig.defaults(), changed))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(SHIP + ".move (" + origin + ") was compiled against component " + HEALTH
                        + " with layout 0x0000000000009a07, but " + HEALTH + " on the path has layout "
                        + String.format("0x%016x", HealthDescriptor.LAYOUT_HASH) + ": recompile " + moduleName);
        assertThat(changed.gets).isZero();
    }

    @Test
    void aComponentCompiledWithoutALayoutHashFailsNamingIt() {
        var stale = WorldImplTest.world(new PositionDescriptor(), new StaleDescriptor());
        var ship = new Hosted(Ship.class, grouped(SHIP, "move", 0, Physics.class));
        ship.layouts.add(new LayoutUse("move", Stale.class.getName(), 1L));
        var moduleName = StaleDescriptor.class.getModule().getName();

        assertThatThrownBy(() -> engine(stale, EngineConfig.defaults(), Set.of(), ship))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Component " + Stale.class.getName() + " (module " + moduleName
                        + ") has no layout hash: recompile " + moduleName)
                .hasCauseInstanceOf(UnsupportedOperationException.class);
        assertThat(ship.creates).isZero();
    }

    @Test
    void aFilteredMembersLayoutsAreNotChecked() {
        var ship =
                new Hosted(Ship.class, grouped(SHIP, "move", 0, Physics.class), grouped(SHIP, "draw", 1, Render.class));
        ship.layouts.add(new LayoutUse("move", POSITION, PositionDescriptor.LAYOUT_HASH));
        ship.layouts.add(new LayoutUse("draw", "game.Gone", 1L));

        var engine = engine(EngineConfig.defaults().groupFilter(group -> group != Render.class), ship);

        assertThat(engine.hasSystem(Ship.class, "move")).isTrue();
    }

    @Test
    void theOriginOfAHostInTheUnnamedModuleIsItsCodeSource() throws Exception {
        var unknown = new DetachedLoader(null).detached();
        var located = new DetachedLoader(
                        new CodeSource(URI.create("file:/game-physics.jar").toURL(), (Certificate[]) null))
                .detached();

        assertThat(unknown.getModule().isNamed()).isFalse();
        assertThat(Composition.origin(unknown)).isEqualTo("an unknown location");
        assertThat(Composition.origin(located)).isEqualTo("file:/game-physics.jar");
        var host = new Hosted(located, new SystemInfo(located.getName(), "move", 0, null));
        host.layouts.add(new LayoutUse("move", "game.Gone", 1L));
        assertThatThrownBy(() -> engine(EngineConfig.defaults(), host))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(located.getName() + ".move (file:/game-physics.jar) uses component game.Gone, which has"
                        + " no descriptor on the path: add its module or recompile file:/game-physics.jar");
    }

    @Test
    void aContributionCreatingAMemberItWasNotAskedToBuildFails() {
        var ship =
                new Hosted(Ship.class, grouped(SHIP, "move", 0, Physics.class), grouped(SHIP, "draw", 1, Render.class));
        ship.ignoreBuilds = true;

        assertThatThrownBy(() -> engine(EngineConfig.defaults().groupFilter(group -> group != Render.class), ship))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Contribution " + Hosted.class.getName() + " created " + SHIP + "#draw, which engine build"
                        + " did not decide to build: create a member only when EngineContext.builds answers true for"
                        + " the instance members() lists");
    }

    @Test
    void aContributionCreatingAMemberItDoesNotListOrSkippingABuiltOneFails() {
        var ship = new Hosted(Ship.class, grouped(SHIP, "move", 0, Physics.class));
        ship.extra = new SystemInfo(SHIP, "hidden", 1, PHYSICS);
        assertThatThrownBy(() -> engine(EngineConfig.defaults(), ship))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("No contribution lists " + SHIP + "#hidden in its members(): pass one of the very instances"
                        + " it lists");

        var lazy = new Hosted(
                Ship.class, grouped(SHIP, "move", 0, Physics.class), grouped(SHIP, "steer", 1, Physics.class));
        lazy.skip = "steer";
        assertThatThrownBy(() -> engine(EngineConfig.defaults(), lazy))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System " + SHIP + "#steer was not created by its contribution, though engine build"
                        + " decided to build it");
    }

    @Test
    void aGroupedSystemWithoutAGroupTypeFailsUnderAGroupFilterOnly() {
        var ship = new Hosted(Ship.class, new SystemInfo(SHIP, "move", 0, PHYSICS));

        assertThatThrownBy(() -> engine(EngineConfig.defaults().groupFilter(group -> true), ship))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("System " + SHIP + "#move has no group type, which the group filter is given: recompile "
                        + SHIP + " with ecs-processor");
        assertThat(engine(EngineConfig.defaults(), ship.copy()).hasSystem(Ship.class, "move"))
                .isTrue();
    }

    @Test
    void legacyContributionsAreBuiltWithoutFiltersBesideNewOnes() {
        var legacy = new Contribution(
                context -> new GeneratedSystem[] {new ScriptedSystem(new SystemInfo(SHIP, "old", 0, PHYSICS), log)});
        var camera = new Hosted(
                Camera.class,
                grouped(CAMERA, "follow", 0, Physics.class).withConstraints(new OrderingConstraint(true, SHIP, "old")));

        var engine =
                engine(EngineConfig.defaults().hostFilter(host -> false).groupFilter(group -> false), legacy, camera);
        engine.systems(Physics.class).tick(1f);

        assertThat(log).containsExactly(SHIP + "#old");
        assertThat(camera.calls).isZero();
        var both = engine(Fixtures.world(), EngineConfig.defaults(), Set.of(), legacy, camera.copy());
        log.clear();
        both.systems(Physics.class).tick(1f);
        assertThat(log).containsExactly(CAMERA + "#follow", SHIP + "#old");
    }

    @Test
    @SuppressWarnings("NullAway")
    void withGroupTypeChecksItsArguments() {
        var info = new SystemInfo(SHIP, "move", 0, PHYSICS);

        assertThat(info.groupType()).isNull();
        assertThat(info.withGroupType(Physics.class).groupType()).isEqualTo(Physics.class);
        assertThat(info.withGroupType(Physics.class)
                        .withPhase(PHYSICS)
                        .withInterval(1f)
                        .groupType())
                .isEqualTo(Physics.class);
        assertThatThrownBy(() -> info.withGroupType(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> info.withGroupType(Render.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("groupType " + RENDER + " is not the group of " + SHIP + "#move, " + PHYSICS);
        assertThatThrownBy(() -> new SystemInfo(SHIP, "debug", 0, null).withGroupType(Physics.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("A standalone system has no group: " + SHIP + "#debug");
        assertThatThrownBy(() -> new LayoutUse(null, POSITION, 0L)).isInstanceOf(NullPointerException.class);
    }

    /// A contribution in the generated shape: its members and layouts are fixed, its host is created by the first
    /// member built, and its `create` and `observers` record each `builds` answer.
    private final class Hosted extends SystemContribution {
        private final Class<?> hostType;
        private final List<MemberInfo> members;
        private final List<LayoutUse> layouts = new ArrayList<>();
        private final List<ValueUse> values = new ArrayList<>();
        private final List<String> answers = new ArrayList<>();
        private final List<Object> observerHosts = new ArrayList<>();
        private @Nullable Object host;
        private @Nullable MemberInfo extra;
        private @Nullable String skip;
        private boolean ignoreBuilds;
        // Calls of everything but hostType(), and of the host provider's get().
        private int calls;
        private int creates;
        private int gets;

        Hosted(Class<?> hostType, MemberInfo... members) {
            this(hostType, List.of(members));
        }

        Hosted(Class<?> hostType, List<MemberInfo> members) {
            this.hostType = hostType;
            this.members = members;
        }

        List<MemberInfo> membersCopy() {
            return members;
        }

        Hosted copy() {
            var copy = new Hosted(hostType, members);
            copy.layouts.addAll(layouts);
            copy.values.addAll(values);
            return copy;
        }

        Hosted withValues(List<ValueUse> uses) {
            values.addAll(uses);
            return this;
        }

        @Override
        public Class<?> hostType() {
            return hostType;
        }

        @Override
        public List<MemberInfo> members() {
            calls++;
            return members;
        }

        @Override
        public List<LayoutUse> layouts() {
            calls++;
            return layouts;
        }

        @Override
        public List<ValueUse> values() {
            calls++;
            return values;
        }

        @Override
        public GeneratedSystem[] create(EngineContext context) {
            calls++;
            creates++;
            var systems = new ArrayList<GeneratedSystem>();
            for (var member : members) {
                if (member instanceof SystemInfo info) {
                    var builds = context.builds(info);
                    answers.add(info.method() + "=" + builds);
                    if ((builds || ignoreBuilds) && !info.method().equals(skip)) {
                        systems.add(new ScriptedSystem(info, host(), log));
                    }
                }
            }
            var extra = this.extra;
            if (extra != null) {
                context.builds(extra);
            }
            return systems.toArray(GeneratedSystem[]::new);
        }

        @Override
        public GeneratedObserver[] observers(EngineContext context) {
            calls++;
            var observers = new ArrayList<GeneratedObserver>();
            for (var member : members) {
                if (member instanceof ObserverInfo info) {
                    var builds = context.builds(info);
                    answers.add(info.method() + "=" + builds);
                    if (builds && !info.method().equals(skip)) {
                        var host = host();
                        observerHosts.add(host);
                        observers.add(new Quiet(info, host));
                    }
                }
            }
            return observers.toArray(GeneratedObserver[]::new);
        }

        private Object host() {
            var created = host;
            if (created == null) {
                gets++;
                created = hostType == Ship.class ? new Ship() : hostType == Camera.class ? new Camera() : new Object();
                host = created;
            }
            return created;
        }
    }

    /// An observer that does nothing.
    private static final class Quiet extends GeneratedObserver {
        Quiet(ObserverInfo info, Object host) {
            super(info, host);
        }

        @Override
        public void dispatch(EventBatch batch) {}
    }

    /// The descriptor of the test's phase of `Render`.
    private static final class PreRenderPhase extends PhaseDescriptor {
        PreRenderPhase() {
            super(PRE_RENDER, RENDER, List.of(RENDER), List.of());
        }
    }

    /// The descriptor of a `float` value.
    private static final class LevelValue extends ValueDescriptor {
        LevelValue() {
            super(LEVEL, ColumnKind.FLOAT, "float");
        }
    }

    /// Defines `Detached` again in a loader of its own, so it is in that loader's unnamed module, with a code source.
    private static final class DetachedLoader extends ClassLoader {
        private final @Nullable CodeSource source;

        DetachedLoader(@Nullable CodeSource source) {
            super(null);
            this.source = source;
        }

        Class<?> detached() throws IOException {
            var name = Detached.class.getName();
            try (var in = Objects.requireNonNull(
                    Detached.class.getResourceAsStream(CompositionTest.class.getSimpleName() + "$Detached.class"),
                    "class file")) {
                var bytes = in.readAllBytes();
                return defineClass(name, bytes, 0, bytes.length, new ProtectionDomain(source, null));
            }
        }
    }

    // The test's groups and phase; only their class literals and binary names matter to the engine.
    @interface Physics {}

    @interface Render {}

    @interface PreRender {}

    @interface Audio {}

    static final class Ship {}

    static final class Camera {}

    static final class Detached {}

    // A tag compiled before layout hashes existed: its descriptor keeps ComponentDescriptor's default layoutHash().
    static final class Stale {}

    static final class StaleDescriptor extends ComponentDescriptor {
        StaleDescriptor() {
            super(Stale.class);
        }

        @Override
        public Object newValue() {
            return new Stale();
        }

        @Override
        public void copyIn(Object value, Table table, int column, int row) {}

        @Override
        public void copyOut(Table table, int column, int row, Object into) {}

        @Override
        public Store<?> newStore(StoreSupport support, int componentId) {
            throw new UnsupportedOperationException("No store in this test");
        }

        @Override
        public Object[] newReferenceColumn(int column, int capacity) {
            throw new IllegalArgumentException("Not a reference column: " + column);
        }
    }
}

package be.imgn.ecs.spi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.components.HealthDescriptor;
import be.imgn.ecs.components.PositionDescriptor;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class SpiTest {

    @Test
    void systemInfoCopiesItsComponents() {
        var components = new String[] {"a.Position", "a.Velocity"};
        var info = new SystemInfo("a.Host", "move", 2, "a.Simulation", components);
        components[0] = "changed";

        assertThat(info.host()).isEqualTo("a.Host");
        assertThat(info.method()).isEqualTo("move");
        assertThat(info.declarationIndex()).isEqualTo(2);
        assertThat(info.group()).isEqualTo("a.Simulation");
        assertThat(info.components()).containsExactly("a.Position", "a.Velocity");
        assertThatThrownBy(() -> info.components().add("x")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void systemInfoTellsWhetherTheSystemFlushes() {
        assertThat(new SystemInfo("a.Host", "m", 0, "a.G", "a.C").flush()).isFalse();
        var info = new SystemInfo("a.Host", "m", 0, "a.G", true, "a.C", "a.D");

        assertThat(info.flush()).isTrue();
        assertThat(info.components()).containsExactly("a.C", "a.D");
        assertThatThrownBy(() -> new SystemInfo("a.Host", "m", -1, "a.G", true))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void systemInfoAspectDefaultsToTheComponentParameters() {
        var info = new SystemInfo("a.Host", "m", 3, "a.G", true, "a.C", "a.D");

        assertThat(info.all()).containsExactly("a.C", "a.D");
        assertThat(info.none()).isEmpty();
        assertThat(info.any()).isEmpty();
    }

    @Test
    void systemInfoTakesAnAspect() {
        var base = new SystemInfo("a.Host", "m", 3, "a.G", true, "a.C", "a.N");
        var info = base.withAspect(new String[] {"a.C", "a.W"}, new String[] {"a.X"}, new String[] {"a.Y", "a.Z"});

        assertThat(info).isNotSameAs(base);
        assertThat(info.host()).isEqualTo("a.Host");
        assertThat(info.method()).isEqualTo("m");
        assertThat(info.declarationIndex()).isEqualTo(3);
        assertThat(info.group()).isEqualTo("a.G");
        assertThat(info.flush()).isTrue();
        assertThat(info.components()).containsExactly("a.C", "a.N");
        assertThat(info.all()).containsExactly("a.C", "a.W");
        assertThat(info.none()).containsExactly("a.X");
        assertThat(info.any()).containsExactly("a.Y", "a.Z");
        assertThat(base.all()).containsExactly("a.C", "a.N");
    }

    @Test
    @SuppressWarnings("NullAway")
    void systemInfoAspectRejectsNull() {
        var info = new SystemInfo("a.Host", "m", 0, "a.G", "a.C");

        assertThatThrownBy(() -> info.withAspect(new String[] {null}, new String[0], new String[0]))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> info.withAspect(new String[0], null, new String[0]))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void systemInfoChecksItsArguments() {
        assertThatThrownBy(() -> new SystemInfo("a.Host", "move", -1, "a.G", "a.C"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aStandaloneSystemInfoHasNoGroupNorPhaseNorConstraintNorFlush() {
        var info = new SystemInfo("a.Host", "m", 0, null, "a.C").withInterval(0.5f);

        assertThat(info.group()).isNull();
        assertThat(info.phase()).isNull();
        assertThat(info.interval()).isEqualTo(0.5f);
        assertThat(info.withConstraints().constraints()).isEmpty();
        assertThatThrownBy(() -> info.withPhase("a.P"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("A standalone system has no phase: a.Host#m");
        assertThatThrownBy(() -> info.withConstraints(new OrderingConstraint(true, "b.B", "")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("A standalone system cannot be ordered: a.Host#m");
        assertThatThrownBy(() -> new SystemInfo("a.Host", "m", 0, null, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A standalone system cannot be @Flush: a.Host#m");
    }

    @Test
    void systemInfoTakesChangeFiltersAndKeepsThemAcrossCopies() {
        var info = new SystemInfo("a.Host", "m", 0, "a.G", "a.C")
                .withChanges(new String[] {"a.C", "a.D"}, new String[] {"a.T"})
                .withAspect(new String[] {"a.C", "a.D", "a.T"}, new String[0], new String[0])
                .withInterval(1f);

        assertThat(info.changed()).containsExactly("a.C", "a.D");
        assertThat(info.added()).containsExactly("a.T");
        assertThat(info.all()).containsExactly("a.C", "a.D", "a.T");
        assertThat(new SystemInfo("a.Host", "m", 0, "a.G").changed()).isEmpty();
        assertThat(new SystemInfo("a.Host", "m", 0, "a.G").added()).isEmpty();
    }

    @Test
    @SuppressWarnings("NullAway")
    void systemInfoChangeFiltersRejectNull() {
        var info = new SystemInfo("a.Host", "m", 0, "a.G");

        assertThatThrownBy(() -> info.withChanges(null, new String[0])).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> info.withChanges(new String[0], new String[] {null}))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void aSystemThatWasNotAttachedCannotBegin() {
        var system = new GeneratedSystem(new SystemInfo("a.Host", "m", 0, "a.G"), new Object()) {
            @Override
            public void run(float delta) {
                begin();
            }
        };

        assertThatThrownBy(() -> system.run(1f))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("a.Host#m");
    }

    @Test
    @SuppressWarnings("NullAway")
    void aGeneratedSystemRejectsANullHost() {
        assertThatThrownBy(() -> new GeneratedSystem(new SystemInfo("a.Host", "m", 0, "a.G"), null) {
                    @Override
                    public void run(float delta) {}
                })
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @SuppressWarnings("NullAway")
    void systemInfoRejectsANullComponent() {
        assertThatThrownBy(() -> new SystemInfo("a.Host", "move", 0, "a.G", "a.C", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void systemInfoDefaultsToTheMainPhaseNoIntervalAndNoConstraint() {
        var info = new SystemInfo("a.Host", "m", 0, "a.G", "a.C");

        assertThat(info.phase()).isEqualTo("a.G");
        assertThat(info.interval()).isZero();
        assertThat(info.constraints()).isEmpty();
        assertThat(info).hasToString("a.Host#m");
    }

    @Test
    void systemInfoCopiesKeepEveryOtherField() {
        var constraint = new OrderingConstraint(true, "b.Other", "run");
        var info = new SystemInfo("a.Host", "m", 4, "a.G", true, "a.C")
                .withAspect(new String[] {"a.C"}, new String[] {"a.F"}, new String[0])
                .withPhase("a.Phase")
                .withInterval(0.5f)
                .withConstraints(constraint, new OrderingConstraint(false, "b.Other", ""));

        assertThat(info.declarationIndex()).isEqualTo(4);
        assertThat(info.flush()).isTrue();
        assertThat(info.none()).containsExactly("a.F");
        assertThat(info.phase()).isEqualTo("a.Phase");
        assertThat(info.interval()).isEqualTo(0.5f);
        assertThat(info.constraints()).containsExactly(constraint, new OrderingConstraint(false, "b.Other", ""));
        assertThat(info.withAspect(new String[0], new String[0], new String[0]).phase())
                .isEqualTo("a.Phase");
        assertThatThrownBy(() -> info.constraints().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void systemInfoChecksItsScheduleArguments() {
        var info = new SystemInfo("a.Host", "m", 0, "a.G");

        for (var interval : new float[] {0f, -1f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
            assertThatThrownBy(() -> info.withInterval(interval))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageStartingWith("interval must be positive and finite");
        }
        assertThat(info.withInterval(Float.MIN_VALUE).interval()).isEqualTo(Float.MIN_VALUE);
        assertThatThrownBy(() -> info.withPhase(nullString())).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> info.withConstraints(new OrderingConstraint[] {null}))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void orderingConstraintRejectsNull() {
        assertThatThrownBy(() -> new OrderingConstraint(true, nullString(), ""))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new OrderingConstraint(true, "a.A", nullString()))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void phaseDescriptorCopiesAndChecksItsArguments() {
        var before = new ArrayList<>(List.of("a.G"));
        var descriptor = new TestPhase("a.Pre", "a.G", before, List.of());
        before.add("changed");

        assertThat(descriptor.phase()).isEqualTo("a.Pre");
        assertThat(descriptor.group()).isEqualTo("a.G");
        assertThat(descriptor.before()).containsExactly("a.G");
        assertThat(descriptor.after()).isEmpty();
        assertThatThrownBy(() -> descriptor.before().add("x")).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> new TestPhase("a.Lone", "a.G", List.of(), List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Phase a.Lone orders itself before or after nothing");
        assertThatThrownBy(() -> new TestPhase(nullString(), "a.G", List.of("a.G"), List.of()))
                .isInstanceOf(NullPointerException.class);
    }

    @SuppressWarnings("NullAway")
    private static String nullString() {
        return null;
    }

    @Test
    void descriptorDescribesItsColumns() {
        var descriptor = new HealthDescriptor();

        assertThat(descriptor.type().getName()).isEqualTo("be.imgn.ecs.components.Health");
        assertThat(descriptor.columnCount()).isEqualTo(3);
        assertThat(descriptor.kind(2)).isEqualTo(ColumnKind.REFERENCE);
        assertThatThrownBy(() -> descriptor.kind(3)).isInstanceOf(IndexOutOfBoundsException.class);
        assertThatThrownBy(() -> new PositionDescriptor().newReferenceColumn(0, 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void generatedSystemGrowsItsTables() {
        var host = new Object();
        var system = new GeneratedSystem(new SystemInfo("a.Host", "m", 0, "a.G", "a.C"), host) {
            @Override
            public void run(float delta) {}

            int count() {
                return tableCount;
            }
        };
        var table = new Table(0, new ComponentDescriptor[0], new int[0], 1);

        for (var i = 0; i < 20; i++) {
            system.addTable(table);
        }

        assertThat(system.count()).isEqualTo(20);
        assertThat(system.host()).isSameAs(host);
    }

    @Test
    void defaultConfigurationIsShared() {
        assertThat(EngineConfig.defaults()).isSameAs(EngineConfig.defaults());
    }

    @Test
    void valueDescriptorKeepsItsValueKindAndType() {
        var descriptor = new TestValue("a.Alpha", ColumnKind.FLOAT, "float");

        assertThat(descriptor.value()).isEqualTo("a.Alpha");
        assertThat(descriptor.kind()).isEqualTo(ColumnKind.FLOAT);
        assertThat(descriptor.type()).isEqualTo("float");
    }

    @Test
    @SuppressWarnings("NullAway")
    void valueDescriptorAndValueUseRejectNull() {
        assertThatThrownBy(() -> new TestValue(null, ColumnKind.FLOAT, "float"))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new TestValue("a.Alpha", null, "float")).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new TestValue("a.Alpha", ColumnKind.FLOAT, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ValueUse(null, "m", "a.V", ColumnKind.INT, "int", true, false))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ValueUse("a.H", null, "a.V", ColumnKind.INT, "int", true, false))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ValueUse("a.H", "m", null, ColumnKind.INT, "int", true, false))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ValueUse("a.H", "m", "a.V", null, "int", true, false))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ValueUse("a.H", "m", "a.V", ColumnKind.INT, null, true, false))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void aContributionListsNoValueUseByDefault() {
        var contribution = new SystemContribution() {
            @Override
            public GeneratedSystem[] create(EngineContext context) {
                return new GeneratedSystem[0];
            }

            @Override
            public Class<?> hostType() {
                return Object.class;
            }

            @Override
            public List<MemberInfo> members() {
                return List.of();
            }

            @Override
            public List<LayoutUse> layouts() {
                return List.of();
            }
        };

        assertThat(contribution.values()).isEmpty();
    }

    @Test
    void everyPrimitiveSlotHoldsItsDefaultUntilSet() {
        var booleans = new BooleanValue();
        var bytes = new ByteValue();
        var shorts = new ShortValue();
        var chars = new CharValue();
        var ints = new IntValue();
        var longs = new LongValue();
        var floats = new FloatValue();
        var doubles = new DoubleValue();

        assertThat(booleans.get()).isFalse();
        assertThat(bytes.get()).isZero();
        assertThat(shorts.get()).isZero();
        assertThat(chars.get()).isEqualTo((char) 0);
        assertThat(ints.get()).isZero();
        assertThat(longs.get()).isZero();
        assertThat(floats.get()).isZero();
        assertThat(doubles.get()).isZero();

        booleans.set(true);
        bytes.set((byte) 1);
        shorts.set((short) 2);
        chars.set('c');
        ints.set(3);
        longs.set(4L);
        floats.set(5f);
        doubles.set(6d);

        assertThat(booleans.get()).isTrue();
        assertThat(bytes.get()).isEqualTo((byte) 1);
        assertThat(shorts.get()).isEqualTo((short) 2);
        assertThat(chars.get()).isEqualTo('c');
        assertThat(ints.get()).isEqualTo(3);
        assertThat(longs.get()).isEqualTo(4L);
        assertThat(floats.get()).isEqualTo(5f);
        assertThat(doubles.get()).isEqualTo(6d);
    }

    private static final class TestValue extends ValueDescriptor {
        TestValue(String value, ColumnKind kind, String type) {
            super(value, kind, type);
        }
    }

    private static final class TestPhase extends PhaseDescriptor {
        TestPhase(String phase, String group, List<String> before, List<String> after) {
            super(phase, group, before, after);
        }
    }
}

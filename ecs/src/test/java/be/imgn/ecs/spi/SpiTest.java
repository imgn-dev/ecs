package be.imgn.ecs.spi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.components.HealthDescriptor;
import be.imgn.ecs.components.PositionDescriptor;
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
    @SuppressWarnings("NullAway")
    void systemInfoRejectsANullComponent() {
        assertThatThrownBy(() -> new SystemInfo("a.Host", "move", 0, "a.G", "a.C", null))
                .isInstanceOf(NullPointerException.class);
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
        var system = new GeneratedSystem(new SystemInfo("a.Host", "m", 0, "a.G", "a.C")) {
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
    }

    @Test
    void defaultConfigurationIsShared() {
        assertThat(EngineConfig.defaults()).isSameAs(EngineConfig.defaults());
    }
}

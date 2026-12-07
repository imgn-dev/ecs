package be.imgn.ecs.benchmarks;

import be.imgn.ecs.spi.ColumnKind;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.MemberInfo;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.spi.Table;
import be.imgn.inject.Inject;
import be.imgn.inject.IntoSet;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/// A test-only contribution whose one system requires any one of the engine's components, so the engine hands it every
/// table holding a component, and never runs it: it lets the equivalence tests read every column of the most recently
/// built engine, which `World` cannot. Entities without components, which have no column, are not read.
@IntoSet(SystemContribution.class)
public final class TableProbe extends BaselineContribution {

    private static Probe last = new Probe(info(List.of()), List.of(), new int[0]);

    private final List<ComponentDescriptor> descriptors;
    private final SystemInfo info;

    /// Creates the contribution.
    ///
    /// @param descriptors every component of the engine
    @Inject
    public TableProbe(Set<ComponentDescriptor> descriptors) {
        this.descriptors = descriptors.stream()
                .sorted(Comparator.comparing(descriptor -> descriptor.type().getName()))
                .toList();
        info = info(this.descriptors);
    }

    @Override
    public List<MemberInfo> members() {
        return List.of(info);
    }

    @Override
    public GeneratedSystem[] create(EngineContext context) {
        var ids = descriptors.stream()
                .mapToInt(descriptor -> context.componentId(descriptor.type().getName()))
                .toArray();
        last = new Probe(info, descriptors, ids);
        return new GeneratedSystem[] {last};
    }

    // The probe's metadata: it requires any one of the components.
    private static SystemInfo info(List<ComponentDescriptor> descriptors) {
        return new SystemInfo(TableProbe.class.getName(), "snapshot", 0, Harness.BASELINE_GROUP)
                .withAspect(
                        new String[0],
                        new String[0],
                        descriptors.stream()
                                .map(descriptor -> descriptor.type().getName())
                                .toArray(String[]::new));
    }

    /// Returns every row of every table of the most recently built engine: entities and columns, in table order.
    ///
    /// @return the tables' contents, as text
    public static String snapshot() {
        return last.snapshot();
    }

    private static final class Probe extends GeneratedSystem {
        private final List<ComponentDescriptor> descriptors;
        private final int[] ids;

        Probe(SystemInfo info, List<ComponentDescriptor> descriptors, int[] ids) {
            super(info, Harness.NO_HOST);
            this.descriptors = descriptors;
            this.ids = ids;
        }

        @Override
        public void run(float delta) {
            throw new UnsupportedOperationException("The probe only reads tables");
        }

        String snapshot() {
            var out = new StringBuilder();
            for (var t = 0; t < tableCount; t++) {
                var table = tables[t];
                var size = table.size();
                out.append("table ")
                        .append(table.id())
                        .append(' ')
                        .append(Arrays.toString(Arrays.copyOf(table.entities(), size)))
                        .append('\n');
                for (var d = 0; d < descriptors.size(); d++) {
                    if (ids[d] >= 0 && table.contains(ids[d])) {
                        var descriptor = descriptors.get(d);
                        for (var c = 0; c < descriptor.columnCount(); c++) {
                            out.append("  ")
                                    .append(descriptor.type().getSimpleName())
                                    .append('#')
                                    .append(c)
                                    .append(' ')
                                    .append(column(table, descriptor.kind(c), table.column(ids[d]) + c, size))
                                    .append('\n');
                        }
                    }
                }
            }
            return out.toString();
        }

        private static String column(Table table, ColumnKind kind, int column, int size) {
            return switch (kind) {
                case BOOLEAN -> Arrays.toString(Arrays.copyOf(table.booleans(column), size));
                case BYTE -> Arrays.toString(Arrays.copyOf(table.bytes(column), size));
                case SHORT -> Arrays.toString(Arrays.copyOf(table.shorts(column), size));
                case CHAR -> Arrays.toString(Arrays.copyOf(table.chars(column), size));
                case INT -> Arrays.toString(Arrays.copyOf(table.ints(column), size));
                case LONG -> Arrays.toString(Arrays.copyOf(table.longs(column), size));
                case FLOAT -> Arrays.toString(Arrays.copyOf(table.floats(column), size));
                case DOUBLE -> Arrays.toString(Arrays.copyOf(table.doubles(column), size));
                case REFERENCE -> Arrays.toString(Arrays.copyOf(table.references(column), size));
            };
        }
    }
}

package be.imgn.ecs.internal;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Template;
import be.imgn.ecs.spi.Table;
import java.util.BitSet;
import org.jspecify.annotations.Nullable;

/// The builder of a template: the components added so far, and one private table per data component holding its
/// value in row 0.
///
/// The value tables, like the template's row table, are never registered in the world.
final class TemplateBuilder implements Template.Builder {

    private static final int VALUE_CAPACITY = 2;

    private final WorldImpl world;
    // Indexed by component id.
    private final boolean[] present;
    private final @Nullable Table[] values;

    TemplateBuilder(WorldImpl world) {
        this.world = world;
        present = new boolean[world.componentCount()];
        values = new Table[world.componentCount()];
    }

    /// A builder holding a copy of a template's values.
    TemplateBuilder(WorldImpl world, TemplateState template) {
        this(world);
        var row = template.row();
        for (var component : template.components()) {
            present[component] = true;
            if (world.descriptors()[component].columnCount() != 0) {
                var table = valueTable(component);
                table.copyComponent(component, table.append(0L), row, 0);
            }
        }
    }

    @Override
    public Template.Builder with(Object component) {
        requireNonNull(component, "component");
        var id = world.valueType(component).id();
        var descriptor = world.descriptors()[id];
        if (descriptor.columnCount() == 0) {
            present[id] = true;
            return this;
        }
        var table = valueTable(id);
        var row = table.append(0L);
        // The value is copied and checked in a row of its own, dropped if either throws, so a refused value leaves
        // the builder as it was; then it replaces the previous value, if any.
        var copied = false;
        try {
            descriptor.copyIn(component, table, table.column(id), row);
            world.checkReferences(table, row, id);
            copied = true;
        } finally {
            if (!copied) {
                table.swapRemove(row);
            }
        }
        if (row != 0) {
            table.swapRemove(0);
        }
        present[id] = true;
        return this;
    }

    /// Adds a component with the value in a row of a table holding it, read from a written template.
    void copy(int component, Table from, int row) {
        present[component] = true;
        if (world.descriptors()[component].columnCount() != 0) {
            var table = valueTable(component);
            if (table.size() == 0) {
                table.append(0L);
            }
            table.copyComponent(component, 0, from, row);
        }
    }

    @Override
    public Template.Builder tag(Class<?> tag) {
        requireNonNull(tag, "tag");
        var type = world.exactType(tag);
        if (type.descriptor().columnCount() != 0) {
            throw new IllegalArgumentException(tag.getName() + " is a data component: add it with with(value), for"
                    + " example with(world.newValue(" + tag.getSimpleName() + ".class))");
        }
        present[type.id()] = true;
        return this;
    }

    @Override
    public Template build() {
        world.checkTemplateBuild();
        var ids = new BitSet(present.length);
        var relations = 0;
        for (var id = 0; id < present.length; id++) {
            if (present[id]) {
                ids.set(id);
                if (world.relationTarget(id) >= 0) {
                    relations++;
                }
            }
        }
        var components = ids.stream().toArray();
        var row = new Table(0, world.descriptors(), components, 1);
        row.append(0L);
        var relationIds = new int[relations];
        var targetColumns = new int[relations];
        var k = 0;
        for (var id : components) {
            var table = values[id];
            if (table != null) {
                row.copyComponent(id, 0, table, 0);
            }
            if (world.relationTarget(id) >= 0) {
                relationIds[k] = id;
                targetColumns[k] = row.column(id) + world.relationTarget(id);
                k++;
            }
        }
        // A target alive when `with` copied it may have died since, in a kept or derived builder; checked before the
        // target table is resolved, so a refused build creates no table.
        for (var id : relationIds) {
            world.checkReferences(row, 0, id);
        }
        var target = world.tables().forComponents(ids);
        // Spawning copies the row cell by cell into the target without comparing their layouts, so check them once.
        for (var id = 0; id < present.length; id++) {
            if (row.contains(id) != target.contains(id)) {
                throw new IllegalStateException("The table of a template's components differs from its row");
            }
        }
        return ApiAccess.templates()
                .newTemplate(new TemplateState(world, row, target, components, relationIds, targetColumns));
    }

    private Table valueTable(int component) {
        var table = values[component];
        if (table == null) {
            table = new Table(0, world.descriptors(), new int[] {component}, VALUE_CAPACITY);
            values[component] = table;
        }
        return table;
    }
}

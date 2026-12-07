package be.imgn.ecs.internal;

import be.imgn.ecs.Template;
import be.imgn.ecs.spi.Table;

/// The state behind a [Template]: its world, its one-row table of values, the world's table it spawns into, and its
/// relationships.
///
/// The row table holds the template's components, with `0L` in its entity column. It is created with `new Table`,
/// never through the world's tables, so no listener, tracking, trimming or enumeration of the world ever sees it;
/// the target table is a table of the world, which keeps it for its lifetime.
public final class TemplateState {

    private final WorldImpl world;
    private final Table row;
    private final Table target;
    private final int[] components;
    private final int[] relations;
    private final int[] targetColumns;

    /// Creates the state of a template.
    ///
    /// @param world its world
    /// @param row its one-row table of values
    /// @param target the world's table of the same components
    /// @param components the ids of its components, ascending
    /// @param relations the ids of its relationship components, ascending
    /// @param targetColumns the column of each relationship's target in the row table
    TemplateState(WorldImpl world, Table row, Table target, int[] components, int[] relations, int[] targetColumns) {
        this.world = world;
        this.row = row;
        this.target = target;
        this.components = components;
        this.relations = relations;
        this.targetColumns = targetColumns;
    }

    WorldImpl world() {
        return world;
    }

    /// Returns the one-row table of values.
    ///
    /// @return the row table
    public Table row() {
        return row;
    }

    /// Returns the world's table the template spawns into.
    ///
    /// @return the target table
    public Table target() {
        return target;
    }

    int[] components() {
        return components;
    }

    int[] relations() {
        return relations;
    }

    /// Returns a relationship's target in the template.
    long relationTarget(int k) {
        return row.longs(targetColumns[k])[0];
    }

    /// Tells whether every relationship target of the template is alive.
    boolean targetsAlive() {
        for (var k = 0; k < relations.length; k++) {
            if (!world.isAliveEntity(relationTarget(k))) {
                return false;
            }
        }
        return true;
    }

    /// Returns a builder holding a copy of the template's values.
    ///
    /// @return a new builder
    /// @throws IllegalStateException if an observer is running, or if a tick is running
    public Template.Builder derive() {
        world.checkTemplateCall("Template.derive()");
        return new TemplateBuilder(world, this);
    }
}

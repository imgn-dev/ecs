package be.imgn.ecs.components;

import be.imgn.ecs.spi.Columns;
import be.imgn.ecs.spi.Table;

/// `Frozen`'s implementation, hand-written in the generated shape of a tag: no columns, nothing to copy.
public final class FrozenImpl extends Frozen {
    public void $attach(Table table, int first) {}

    public void $attach(Columns columns, int first) {}

    public void $row(int row) {}

    public void $load() {}

    public void $store() {}
}

package be.imgn.ecs.internal;

import be.imgn.ecs.spi.Table;

/// Told about each table of a world once: the existing ones when it registers, then each new one on creation.
@FunctionalInterface
interface TableListener {

    void tableCreated(Table table);
}

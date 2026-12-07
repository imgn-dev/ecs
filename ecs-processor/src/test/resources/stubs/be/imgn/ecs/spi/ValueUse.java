package be.imgn.ecs.spi;

public record ValueUse(
        String host, String method, String value, ColumnKind kind, String type, boolean provides, boolean nullable) {}

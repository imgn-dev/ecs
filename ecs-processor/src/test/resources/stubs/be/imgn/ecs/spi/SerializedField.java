package be.imgn.ecs.spi;

public record SerializedField(String name, FieldKind kind, int column, String enumType) {}

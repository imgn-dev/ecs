package be.imgn.ecs.spi;

public record OrderingConstraint(boolean before, String host, String method) {}

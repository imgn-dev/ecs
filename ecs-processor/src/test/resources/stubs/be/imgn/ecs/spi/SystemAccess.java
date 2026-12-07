package be.imgn.ecs.spi;

import java.util.List;

public record SystemAccess(
        List<String> reads, List<String> writes, boolean declared, boolean groupParallel, boolean parallel) {}

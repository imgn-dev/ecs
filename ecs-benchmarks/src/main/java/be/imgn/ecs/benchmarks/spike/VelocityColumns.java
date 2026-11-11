package be.imgn.ecs.benchmarks.spike;

import be.imgn.ecs.benchmarks.spike.components.Velocity;

/** The static helpers of {@code $Velocity$$Component}, in the generated shape (vision §4.1, §4.3). */
final class VelocityColumns {
    private VelocityColumns() {}

    static void load(Velocity c, float[] dx, float[] dy, int row) {
        c.dx = dx[row];
        c.dy = dy[row];
    }

    static void store(Velocity c, float[] dx, float[] dy, int row) {
        dx[row] = c.dx;
        dy[row] = c.dy;
    }
}

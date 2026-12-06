package be.imgn.ecs.benchmarks.cursorscan;

/// What every `CursorScanBenchmark` scan shares: the sum of the temperatures it reads, and the rotating selection of
/// the 1 % of scanned rows whose entity it toggles `Frozen` on.
abstract class Toggling {

    /// One scanned row in this many is toggled.
    static final int PERIOD = 100;

    private double sum;
    private int phase;

    /// The sum of every temperature read so far.
    final double sum() {
        return sum;
    }

    /// The countdown of the next scan: the row whose countdown reaches zero is toggled, then every `PERIOD`-th.
    final int countdown() {
        return phase + 1;
    }

    /// Ends a scan: adds its sum, and moves the selection on by one row.
    final void scanned(double sum) {
        this.sum += sum;
        phase = (phase + 1) % PERIOD;
    }

    /// Runs one scan.
    abstract void run();
}

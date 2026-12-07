package be.imgn.ecs.docs.examples.handlesandactivation;

public class Radar {
    private int sweeps;
    private int reports;

    @Sim
    void sweep() {
        sweeps++;
    }

    @PostSim
    void report() {
        reports++;
    }

    int sweeps() {
        return sweeps;
    }

    int reports() {
        return reports;
    }
}

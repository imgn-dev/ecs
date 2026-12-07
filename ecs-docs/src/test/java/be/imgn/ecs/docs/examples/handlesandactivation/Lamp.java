package be.imgn.ecs.docs.examples.handlesandactivation;

public class Lamp {
    private int glows;

    @Shift
    void glow() {
        glows++;
    }

    int glows() {
        return glows;
    }
}

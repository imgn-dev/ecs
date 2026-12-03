package be.imgn.ecs.components;

import be.imgn.ecs.Component;

/// A field component: a public field with a default, private fields, and a concrete method reading them.
@Component
public class Health {
    public int points = 100;
    private int armor;
    private String title = "";

    public void equip(int armor, String title) {
        this.armor = armor;
        this.title = title;
    }

    public String describe() {
        return title + ":" + armor;
    }
}

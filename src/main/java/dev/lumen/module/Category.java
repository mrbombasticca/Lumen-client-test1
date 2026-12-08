package dev.lumen.module;

/** Groups modules into the panels of the GUI. Order here is the order of the panels. */
public enum Category {
    COMBAT("Combat"),
    MOVEMENT("Movement"),
    PLAYER("Player"),
    RENDER("Render"),
    BASE("Base"),
    MISC("Misc");

    public final String label;

    Category(String label) {
        this.label = label;
    }
}

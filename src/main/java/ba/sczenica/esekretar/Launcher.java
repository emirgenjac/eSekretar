package ba.sczenica.esekretar;

/**
 * Ulazna tačka za IDE / jpackage (JavaFX Application nije pouzdan main u fat JAR-u).
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Main.main(args);
    }
}

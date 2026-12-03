package ba.sczenica.esekretar.model;

/** Spol studenta (kolona student.spol: 'M' / 'Z'). */
public enum Spol {
    M("M"),
    Z("Ž");

    private final String oznaka;

    Spol(String oznaka) {
        this.oznaka = oznaka;
    }

    public String getOznaka() {
        return oznaka;
    }

    @Override
    public String toString() {
        return oznaka;
    }
}

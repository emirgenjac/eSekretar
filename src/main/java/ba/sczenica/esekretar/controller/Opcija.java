package ba.sczenica.esekretar.controller;

/** Stavka ComboBox-a filtera: tekst za prikaz i vrijednost (null = bez filtera). */
record Opcija<T>(String naziv, T vrijednost) {

    @Override
    public String toString() {
        return naziv;
    }
}

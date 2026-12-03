package ba.sczenica.esekretar.model;

/** Broj telefona roditelja (tabela student_telefon_roditelja). Student ih može imati više. */
public class TelefonRoditelja {
    private Long id;
    private Long studentId;
    private String broj;
    private String opis;
    private int redoslijed;

    public TelefonRoditelja() {
    }

    public TelefonRoditelja(String opis, String broj) {
        this.opis = opis;
        this.broj = broj;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public String getBroj() {
        return broj;
    }

    public void setBroj(String broj) {
        this.broj = broj;
    }

    public String getOpis() {
        return opis;
    }

    public void setOpis(String opis) {
        this.opis = opis;
    }

    public int getRedoslijed() {
        return redoslijed;
    }

    public void setRedoslijed(int redoslijed) {
        this.redoslijed = redoslijed;
    }
}

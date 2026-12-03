package ba.sczenica.esekretar.model;

/** Fotografija studenta (tabela student_fotografija). Čita se samo za karticu studenta, nikad za listu. */
public class Fotografija {
    private Long studentId;
    private byte[] slika;
    private String mimeTip;


    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public byte[] getSlika() {
        return slika;
    }

    public void setSlika(byte[] slika) {
        this.slika = slika;
    }

    public String getMimeTip() {
        return mimeTip;
    }

    public void setMimeTip(String mimeTip) {
        this.mimeTip = mimeTip;
    }
}

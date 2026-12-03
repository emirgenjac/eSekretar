package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.StudentPregledRed;
import java.util.List;

/** Lista studenata za AG (D05-01). Ne čita student_fotografija.slika (TC-FR05-06). */
public interface StudentPregledDao {

    /** Svi studenti; prijava polja su popunjena za one koji imaju prijavu u toj AG. */
    List<StudentPregledRed> findByGodina(Long godinaId);

    /**
     * Globalna pretraga (header, M-02): ime, prezime, ime roditelja, JMBG, lična, pasoš, država, e-mail,
     * telefon, a za izabranu AG i ugovor, kartica, soba i fakultet. Najviše {@code limit} redova.
     */
    List<StudentPregledRed> pretrazi(String tekst, Long godinaId, int limit);
}

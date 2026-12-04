package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.IzvjestajRed;
import java.util.List;

/** Čitanje podataka za predefinisane izvještaje (N-05, FR-15). */
public interface IzvjestajDao {

    /**
     * Sve prijave AG iz {@code v_student_pregled}, po prezimenu, imenu i imenu roditelja. Sortira baza
     * (kolacija utf8mb4_hr_0900_ai_ci: C, Č, Ć, D, Dž, Đ ...), da redoslijed bude isti na ekranu, u PDF-u i
     * u Excelu (D-07 §5, TC-FR15-07).
     */
    List<IzvjestajRed> findByGodina(Long godinaId);
}

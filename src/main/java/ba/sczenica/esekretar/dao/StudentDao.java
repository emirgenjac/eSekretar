package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.model.Student;
import ba.sczenica.esekretar.model.TelefonRoditelja;
import java.util.List;
import java.util.Optional;

/** Student (FR-05). findById puni i telefone roditelja. */
public interface StudentDao extends CrudDao<Student, Long> {

    Optional<Student> findByJmbg(String jmbg);

    Optional<Student> findByBrojPasosa(String brojPasosa);

    /** Briše stare brojeve i upisuje nove redom. Pozivati u transakciji. */
    void snimiTelefoneRoditelja(Long studentId, List<TelefonRoditelja> telefoni);

    List<TelefonRoditelja> findTelefoneRoditelja(Long studentId);

    /** Već upisane općine, za autocomplete na formi. */
    List<String> findOpcine();

    /** Da li neka prijava studenta ima smještaj ili uplatu (tada se student ne briše, TC-FR05-07). */
    boolean imaSmjestajIliUplate(Long studentId);
}

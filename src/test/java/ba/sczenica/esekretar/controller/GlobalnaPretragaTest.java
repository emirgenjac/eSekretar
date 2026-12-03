package ba.sczenica.esekretar.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ba.sczenica.esekretar.dao.StudentFilterTest;
import ba.sczenica.esekretar.model.StatusPrijave;
import org.junit.jupiter.api.Test;

class GlobalnaPretragaTest {

    @Test
    void detaljiDomacegIStranogStudenta() {
        assertEquals("JMBG 0909003170041 · prijavljen · ugovor 09-130-820-311/26",
                GlobalnaPretraga.detalji(StudentFilterTest.red(1, "Tarik", "Kovačević", 10L, StatusPrijave.PRIJAVLJEN)));
        assertEquals("JMBG 0909003170043 · bez prijave u AG",
                GlobalnaPretraga.detalji(StudentFilterTest.red(3, "Haris", "Đulić", null, null)));
        assertEquals("pasoš U12345678, Turska · prijavljen",
                GlobalnaPretraga.detalji(StudentFilterTest.strani(9, "Elif", "Yılmaz", "U12345678", "Turska")));
    }
}

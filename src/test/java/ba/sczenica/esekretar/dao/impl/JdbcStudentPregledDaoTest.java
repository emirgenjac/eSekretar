package ba.sczenica.esekretar.dao.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Dijelovi globalne pretrage koji ne trebaju bazu (TC-FR14-03, NFR-02). */
class JdbcStudentPregledDaoTest {

    @Test
    void posebniZnakoviSeTraziDoslovno() {
        assertEquals("%50!%%", JdbcStudentPregledDao.likeUzorak("50%"));
        assertEquals("%!_%", JdbcStudentPregledDao.likeUzorak("_"));
        assertEquals("%a!!b%", JdbcStudentPregledDao.likeUzorak("a!b"));
        assertEquals("%O'Brien%", JdbcStudentPregledDao.likeUzorak("O'Brien"));
    }

    @Test
    void tekstSeDijeliNaRijeciNajviseSest() {
        assertEquals(List.of("tarik", "kovac"), JdbcStudentPregledDao.rijeci("  tarik   kovac "));
        assertTrue(JdbcStudentPregledDao.rijeci("   ").isEmpty());
        assertEquals(JdbcStudentPregledDao.MAX_RIJECI, JdbcStudentPregledDao.rijeci("a b c d e f g h").size());
    }

    @Test
    void listaNeCitaSliku() {
        assertFalse(JdbcStudentPregledDao.SQL.contains("slika"));
    }
}

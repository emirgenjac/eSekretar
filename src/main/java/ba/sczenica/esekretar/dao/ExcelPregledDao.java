package ba.sczenica.esekretar.dao;

import ba.sczenica.esekretar.excel.ExcelRed;
import java.util.List;

/** Redovi {@code v_student_pregled} spremni za "Pregled kao Excel". */
public interface ExcelPregledDao {

    List<ExcelRed> aktivni(long godinaId);

    List<ExcelRed> razduzeni(long godinaId);
}

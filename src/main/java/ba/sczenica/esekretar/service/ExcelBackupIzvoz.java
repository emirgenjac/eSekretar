package ba.sczenica.esekretar.service;

import java.nio.file.Path;

/**
 * Excel backup (.xlsx, sheetovi aktivni + razduženi). Implementacija je dio E-06;
 * ekran Backup samo poziva ovaj interfejs.
 */
public interface ExcelBackupIzvoz {

    void izvezi(Path odrediste) throws Exception;
}

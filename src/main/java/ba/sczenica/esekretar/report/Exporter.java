package ba.sczenica.esekretar.report;

import java.io.IOException;
import java.io.OutputStream;

/** Pravi fajl izvještaja iz {@link TableData}. Implementacije: {@link PdfExporter}, {@link ExcelExporter}. */
public interface Exporter {

    void izvezi(TableData podaci, OutputStream izlaz) throws IOException;
}

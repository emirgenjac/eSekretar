package ba.sczenica.esekretar.query;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import ba.sczenica.esekretar.service.ValidacijaException;
import java.util.ArrayList;
import java.util.List;

/** JSON šablona u {@code upit_sablon.definicija}. Ključevi su imena enuma, ne SQL. */
public final class UpitJson {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .setSerializationInclusion(JsonInclude.Include.NON_NULL)
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, true);

    private UpitJson() {
    }

    public static String zapisi(DefinicijaUpita definicija) {
        QueryBuilder.provjeri(definicija);
        try {
            return MAPPER.writeValueAsString(Dto.iz(definicija));
        } catch (Exception e) {
            throw new ValidacijaException("Šablon se ne može snimiti.");
        }
    }

    public static DefinicijaUpita procitaj(String json) {
        if (json == null || json.isBlank()) {
            throw new ValidacijaException("Šablon je prazan.");
        }
        Dto dto;
        try {
            dto = MAPPER.readValue(json, Dto.class);
        } catch (Exception e) {
            throw new ValidacijaException("Šablon nije ispravan.");
        }
        if (dto.kolone == null || dto.kolone.isEmpty()) {
            throw new ValidacijaException("Šablon nema kolone.");
        }
        List<KolonaUpita> kolone = new ArrayList<>();
        for (String ime : dto.kolone) {
            kolone.add(kolona(ime));
        }
        List<FilterUpita> filteri = new ArrayList<>();
        if (dto.filteri != null) {
            for (FilterDto f : dto.filteri) {
                filteri.add(new FilterUpita(kolona(f.kolona), operator(f.operator), f.vrijednost, f.vrijednostDo,
                        f.vrijednosti));
            }
        }
        DefinicijaUpita definicija = new DefinicijaUpita(kolone, filteri);
        QueryBuilder.provjeri(definicija);
        return definicija;
    }

    private static KolonaUpita kolona(String ime) {
        try {
            return KolonaUpita.valueOf(ime);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new ValidacijaException("Šablon sadrži kolonu koja nije dozvoljena.");
        }
    }

    private static OperatorUpita operator(String ime) {
        try {
            return OperatorUpita.valueOf(ime);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new ValidacijaException("Šablon sadrži operator koji nije dozvoljen.");
        }
    }

    private static final class Dto {
        public List<String> kolone;
        public List<FilterDto> filteri;

        static Dto iz(DefinicijaUpita definicija) {
            Dto dto = new Dto();
            dto.kolone = definicija.kolone().stream().map(Enum::name).toList();
            dto.filteri = definicija.filteri().stream().map(FilterDto::iz).toList();
            return dto;
        }
    }

    private static final class FilterDto {
        public String kolona;
        public String operator;
        public String vrijednost;
        public String vrijednostDo;
        public List<String> vrijednosti;

        static FilterDto iz(FilterUpita filter) {
            FilterDto dto = new FilterDto();
            dto.kolona = filter.kolona().name();
            dto.operator = filter.operator().name();
            dto.vrijednost = filter.vrijednost();
            dto.vrijednostDo = filter.vrijednostDo();
            dto.vrijednosti = filter.vrijednosti().isEmpty() ? null : filter.vrijednosti();
            return dto;
        }
    }
}

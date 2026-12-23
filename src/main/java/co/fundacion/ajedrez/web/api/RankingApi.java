package co.fundacion.ajedrez.web.api;

import co.fundacion.ajedrez.domain.model.Categoria;
import co.fundacion.ajedrez.domain.model.Jugador;
import co.fundacion.ajedrez.domain.model.Modalidad;
import co.fundacion.ajedrez.domain.model.Sexo;
import co.fundacion.ajedrez.repository.EloRepository.RegistroElo;
import co.fundacion.ajedrez.service.EloService;
import co.fundacion.ajedrez.service.FilaRanking;
import co.fundacion.ajedrez.service.ValidacionException;
import co.fundacion.ajedrez.web.dto.RankingDto;
import co.fundacion.ajedrez.web.dto.RankingDto.FilaDto;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** GET /api/ranking: el ranking de la fundación por modalidad, con filtros. */
public class RankingApi {

    private final EloService elo;

    public RankingApi(EloService elo) {
        this.elo = elo;
    }

    /**
     * @param modalidad       CLASICO, RAPIDO o BLITZ
     * @param categoria       SUB_10, LIBRE... o null/vacío = todas
     * @param sexo            M, F o null/vacío = todos
     * @param soloConPartidas true = solo quienes ya jugaron partidas valederas en esa modalidad
     */
    public RankingDto ranking(String modalidad, String categoria, String sexo, boolean soloConPartidas) {
        Modalidad m = enumeracion(Modalidad.class, modalidad, "modalidad");
        if (m == null) {
            throw new ValidacionException(List.of("Elige la modalidad del ranking."));
        }
        List<FilaRanking> filas = elo.ranking(m, enumeracion(Categoria.class, categoria, "categoría"),
                enumeracion(Sexo.class, sexo, "sexo"), soloConPartidas);

        List<FilaDto> dto = new ArrayList<>();
        RegistroElo masReciente = null;
        for (FilaRanking f : filas) {
            Jugador j = f.jugador();
            // Su último torneo en esta modalidad (el historial viene del más reciente al más antiguo)
            Optional<RegistroElo> ultimo = elo.historial(j.id()).stream()
                    .filter(r -> r.modalidad() == m).findFirst();
            if (ultimo.isPresent() && (masReciente == null || ultimo.get().fecha().isAfter(masReciente.fecha()))) {
                masReciente = ultimo.get();
            }
            dto.add(new FilaDto(f.posicion(), j.id(), j.nombreCompleto(), j.club(), j.categoria().toString(), j.nivel(),
                    j.sexo() == null ? null : j.sexo().name(), f.elo(), f.partidas(), f.eloMaximo(),
                    ultimo.map(RegistroElo::variacion).orElse(null),
                    ultimo.map(RegistroElo::torneo).orElse(null)));
        }
        dto.sort(Comparator.comparingInt(FilaDto::posicion)); // ya vienen en orden; por si acaso
        return new RankingDto(m.name(), masReciente == null ? null : masReciente.torneo(), dto);
    }

    private static <E extends Enum<E>> E enumeracion(Class<E> tipo, String codigo, String que) {
        if (codigo == null || codigo.isBlank()) {
            return null;
        }
        try {
            return Enum.valueOf(tipo, codigo);
        } catch (IllegalArgumentException e) {
            throw new ValidacionException(List.of("Valor desconocido para " + que + ": " + codigo));
        }
    }
}

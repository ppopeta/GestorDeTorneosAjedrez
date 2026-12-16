package co.fundacion.ajedrez.web.api;

import co.fundacion.ajedrez.service.RespaldoService;
import co.fundacion.ajedrez.web.dto.RespaldosDto;
import co.fundacion.ajedrez.web.dto.RespaldosDto.RespaldoDto;

/** Copias de seguridad desde Configuración: ver, crear y restaurar. */
public class RespaldosApi {

    private final RespaldoService respaldos;

    public RespaldosApi(RespaldoService respaldos) {
        this.respaldos = respaldos;
    }

    /** GET /api/respaldos — de la más reciente a la más antigua */
    public RespaldosDto listar() {
        return new RespaldosDto(respaldos.carpeta().toAbsolutePath().toString(), respaldos.listar().stream()
                .map(r -> new RespaldoDto(r.archivo(), r.fecha().toString(), r.motivo(), r.bytes()))
                .toList());
    }

    /** POST /api/respaldos — copia manual ("Crear copia ahora") */
    public RespaldosDto crear() {
        respaldos.crear("Copia manual");
        return listar();
    }

    /** POST /api/respaldos/restaurar */
    public RespaldosDto restaurar(String archivo) {
        respaldos.restaurar(archivo);
        return listar();
    }
}

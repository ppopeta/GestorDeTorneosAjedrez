/** Una copia de seguridad (RespaldosDto.RespaldoDto en Java) */
export interface Respaldo {
  archivo: string // "2026-12-15 17.42.10 - Cierre de ronda 3 · Abierto.db"
  fecha: string // ISO: "2026-12-15T17:42:10"
  motivo: string
  bytes: number
}

/** GET /api/respaldos */
export interface Respaldos {
  carpeta: string // dónde están en el computador
  copias: Respaldo[] // de la más reciente a la más antigua
}

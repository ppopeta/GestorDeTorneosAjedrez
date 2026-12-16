// Igual a ResumenDto de Java (web/dto)

export interface TorneoEnCurso {
  id: number
  nombre: string
  lugar: string | null
  sistema: string
  modalidad: string
  ritmo: string | null
  jugadores: number
  rondas: number
  rondaActual: number // la que se está jugando (0 = aún no hay rondas)
  resultados: number // registrados en la ronda actual…
  partidas: number // …de este total (sin contar byes)
}

export interface Resumen {
  anio: number
  jugadoresActivos: number
  torneosDelAnio: number
  partidasElo: number
  enCurso: TorneoEnCurso | null
}
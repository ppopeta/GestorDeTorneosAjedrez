// Igual a RankingDto de Java (web/dto)
import type { ModalidadCodigo } from './Jugador'

export interface FilaRanking {
  posicion: number
  jugadorId: number
  nombre: string
  club: string | null
  categoria: string
  nivel: string | null
  sexo: 'M' | 'F' | null
  elo: number
  partidas: number
  eloMaximo: number | null
  ultimaVariacion: number | null // cambio en su último torneo de esta modalidad
  ultimoTorneo: string | null
}

export interface Ranking {
  modalidad: ModalidadCodigo
  actualizadoCon: string | null // último torneo que movió el Elo de alguien de la lista
  filas: FilaRanking[]
}

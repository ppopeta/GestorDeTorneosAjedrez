// Iguales a RondasDto y CierreEloDto de Java (web/dto)

/** Códigos de Resultado en Java */
export type CodigoResultado =
  | 'GANAN_BLANCAS'
  | 'TABLAS'
  | 'GANAN_NEGRAS'
  | 'INCOMPARECENCIA_NEGRAS'
  | 'INCOMPARECENCIA_BLANCAS'
  | 'DOBLE_INCOMPARECENCIA'
  | 'BYE'

export interface JugadorMesa {
  id: number
  numero: number | null
  nombre: string
  elo: number | null
  puntos: number // los que llevaba al empezar la ronda
  retirado: boolean
}

export interface PartidaMesa {
  id: number
  mesa: number
  juego: number // 1 = ida; 2 = vuelta (solo en los sistemas "doble")
  blancas: JugadorMesa
  negras: JugadorMesa | null // null = bye
  resultado: CodigoResultado | null // null = pendiente
  resultadoTexto: string | null
  valorBye: number | null // solo en byes: lo que vale, en puntos del torneo
  byeDelArbitro: boolean // solo en byes: lo puso el árbitro, no el emparejador
}

export interface RondaTorneo {
  numero: number
  cerrada: boolean
  editable: boolean // se pueden intercambiar jugadores (suizo, abierta y sin resultados)
  pendientes: number
  partidasConRival: number
  partidas: PartidaMesa[]
  sinPartida: JugadorMesa[] // ronda abierta: inscritos activos sin partida ni bye (llegaron tarde)
}

export interface RondasTorneo {
  estadoCodigo: string
  roundRobin: boolean
  doble: boolean
  totalRondas: number
  faltaEmparejar: boolean
  victoria: number // lo que vale ganar una partida
  maximoBye: number // lo más que puede valer un bye (ganar la ronda)
  rondas: RondaTorneo[]
}

export interface CambioElo {
  jugadorId: number
  numero: number | null
  nombre: string
  eloAntes: number
  k: number
  partidas: number
  puntos: number
  esperado: number
  eloDespues: number
  variacion: number
}

export interface CierreElo {
  estadoCodigo: string
  valederoElo: boolean
  provisional: boolean // en curso: los cambios se recalculan con cada resultado
  puedeAplicar: boolean
  partidasValederas: number
  cambios: CambioElo[]
}

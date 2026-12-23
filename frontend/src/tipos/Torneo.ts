// Iguales a los DTO de Java (web/dto): si cambias uno, cambia el otro.

export type EstadoCodigo = 'BORRADOR' | 'EN_CURSO' | 'FINALIZADO' | 'ELO_APLICADO'

export interface TorneoResumen {
  id: number
  nombre: string
  fechaInicio: string // ISO: 2026-11-14
  fechaFin: string | null
  sistema: string
  modalidad: string
  rondas: number
  jugadores: number
  estadoCodigo: EstadoCodigo
  estado: string
  lugar: string | null
  ritmo: string | null
  valederoElo: boolean
}

/** Un jugador inscrito en un torneo (igual a InscritoDto) */
export interface Inscrito {
  jugadorId: number
  numero: number | null // número de salida: 1 = el de más Elo
  nombre: string
  club: string | null
  categoria: string
  elo: number | null // Elo con que se inscribió, en la modalidad del torneo
  presente: boolean
  retirado: boolean
}

export interface Desempate {
  codigo: string
  abreviatura: string
  nombre: string
}

export interface FilaClasificacion {
  posicion: number
  jugadorId: number
  nombre: string
  elo: number | null
  retirado: boolean
  puntos: number
  desempates: Record<string, number>
}

export interface Clasificacion {
  torneoId: number
  torneo: string
  estado: string
  rondasCerradas: number // las que cuentan en la tabla (la ronda en juego no, hasta cerrarse)
  desempates: Desempate[]
  filas: FilaClasificacion[]
}

// ---------------------------------------------------------------- formulario

/** Lo que envía el formulario de torneo (igual a TorneoFormDto). */
export interface TorneoFormulario {
  nombre: string
  lugar: string
  fechaInicio: string // "2026-12-12"
  fechaFin: string // "" = sin fecha de fin
  sistema: string // SUIZO, DOBLE_SUIZO, ROUND_ROBIN, DOBLE_ROUND_ROBIN
  modalidad: string // CLASICO, RAPIDO, BLITZ
  ritmo: string
  rondas: number
  valederoElo: boolean
  victoria: number
  tablas: number
  derrota: number
  bye: number
  desempates: string[] // códigos, en orden
}

export interface TorneoDatos {
  id: number
  estadoCodigo: EstadoCodigo
  editable: boolean // false = ya empezó: sistema, modalidad, puntuación y valedero quedan fijos
  datos: TorneoFormulario
}

export interface Opcion {
  codigo: string
  nombre: string
  abreviatura: string | null // solo desempates
  roundRobin: boolean // solo sistemas
  porDefecto: string[] // solo sistemas: desempates sugeridos
}

export interface OpcionesTorneo {
  sistemas: Opcion[]
  modalidades: Opcion[]
  desempates: Opcion[]
  maxRondasSuizo: number
}
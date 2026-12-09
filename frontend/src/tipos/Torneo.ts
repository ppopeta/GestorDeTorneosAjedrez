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
  desempates: Desempate[]
  filas: FilaClasificacion[]
}
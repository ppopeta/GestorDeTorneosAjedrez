// Iguales a los DTO de Java (web/dto): si cambias uno, cambia el otro.

export interface TorneoResumen {
  id: number
  nombre: string
  sistema: string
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
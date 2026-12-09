// Iguales a los DTO de Java (web/dto): si cambias uno, cambia el otro.

export type ModalidadCodigo = 'CLASICO' | 'RAPIDO' | 'BLITZ'

export interface JugadorResumen {
  id: number
  nombre: string
  documento: string | null
  club: string | null
  categoria: string // "Sub-12", "Mayores", "—"
  // Elo por modalidad; null = sin rating. Se llaman como la modalidad en minúscula
  clasico: number | null
  rapido: number | null
  blitz: number | null
}

export interface Rating {
  modalidadCodigo: ModalidadCodigo
  modalidad: string
  elo: number | null
  partidas: number
  eloMaximo: number | null
}

export interface RegistroHistorial {
  torneoId: number
  torneo: string
  modalidadCodigo: ModalidadCodigo
  fecha: string
  eloAntes: number | null
  eloDespues: number
  variacion: number
  partidas: number
  puntos: number
}

export interface JugadorDetalle {
  id: number
  nombres: string
  apellidos: string
  nombre: string
  documento: string | null
  fechaNacimiento: string | null
  edad: number | null
  sexo: 'M' | 'F' | null
  club: string | null
  fideId: string | null
  telefono: string | null
  activo: boolean
  categoria: string
  ratings: Rating[] // siempre las tres, en orden: clásico, rápido, blitz
  historial: RegistroHistorial[] // del más reciente al más antiguo
}
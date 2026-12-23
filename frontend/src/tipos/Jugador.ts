// Iguales a los DTO de Java (web/dto): si cambias uno, cambia el otro.

export type ModalidadCodigo = 'CLASICO' | 'RAPIDO' | 'BLITZ'

export interface JugadorResumen {
  id: number
  nombre: string
  documento: string | null
  club: string | null
  categoria: string // "Sub-12"… "Libre" (también sin fecha de nacimiento)
  nivel: string | null // nivel del club (A, B, C…)
  // Elo por modalidad; null = sin rating. Se llaman como la modalidad en minúscula
  clasico: number | null
  rapido: number | null
  blitz: number | null
  activo: boolean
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
  nivel: string | null
  ratings: Rating[] // siempre las tres, en orden: clásico, rápido, blitz
  historial: RegistroHistorial[] // del más reciente al más antiguo
  sePuedeEliminar: boolean // nunca ha estado en un torneo (si no, solo se desactiva)
}

/** Lo que envía el formulario (igual a JugadorFormDto). Textos vacíos = sin dato. */
export interface JugadorFormulario {
  nombres: string
  apellidos: string
  documento: string
  fechaNacimiento: string // "" o "2015-03-02" (lo que da CampoFecha)
  sexo: '' | 'M' | 'F'
  club: string
  fideId: string
  telefono: string
  activo: boolean
  // null = usar el Elo inicial del club
  clasico: number | null
  rapido: number | null
  blitz: number | null
  confirmarDuplicados: boolean
  nivel: string // "" = sin nivel
}

export interface Duplicado {
  id: number
  nombre: string
  motivo: string
  bloqueante: boolean // true = mismo documento, no se puede guardar
}
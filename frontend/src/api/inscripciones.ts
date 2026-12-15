import type { JugadorResumen } from '../tipos/Jugador'
import type { Inscrito } from '../tipos/Torneo'
import { enviar, pedir } from './cliente'

// Todas las acciones devuelven la lista de inscritos ya actualizada (con los números recalculados)

const base = (torneoId: number | string) => `api/torneos/${torneoId}/inscritos`

export const listarInscritos = (torneoId: number | string) => pedir<Inscrito[]>(base(torneoId))

export const listarDisponibles = (torneoId: number | string) =>
  pedir<JugadorResumen[]>(`api/torneos/${torneoId}/disponibles`)

export const inscribir = (torneoId: number | string, jugadorId: number) =>
  enviar<Inscrito[]>(base(torneoId), 'POST', { jugadorId })

export const quitarInscrito = (torneoId: number | string, jugadorId: number) =>
  pedir<Inscrito[]>(`${base(torneoId)}/${jugadorId}`, { method: 'DELETE' })

export const marcarPresente = (torneoId: number | string, jugadorId: number, presente: boolean) =>
  enviar<Inscrito[]>(`${base(torneoId)}/${jugadorId}/presente`, 'PUT', { presente })

export const marcarTodos = (torneoId: number | string, presente: boolean) =>
  enviar<Inscrito[]>(`${base(torneoId)}/presentes`, 'PUT', { presente })
import type { CodigoResultado, RondasTorneo } from '../tipos/Rondas'
import { enviar, pedir } from './cliente'

// Todas las acciones devuelven las rondas del torneo ya actualizadas

const base = (torneoId: number | string) => `api/torneos/${torneoId}`

export const iniciarTorneo = (torneoId: number | string, sortear: boolean) =>
  enviar<RondasTorneo>(`${base(torneoId)}/iniciar`, 'POST', { sortear })

export const obtenerRondas = (torneoId: number | string) => pedir<RondasTorneo>(`${base(torneoId)}/rondas`)

/** resultado null = borrar el resultado de la partida */
export const registrarResultado = (torneoId: number | string, partidaId: number, resultado: CodigoResultado | null) =>
  enviar<RondasTorneo>(`${base(torneoId)}/partidas/${partidaId}/resultado`, 'PUT', { resultado })

export const cerrarRonda = (torneoId: number | string, numero: number) =>
  enviar<RondasTorneo>(`${base(torneoId)}/rondas/${numero}/cerrar`, 'POST', {})

export const emparejarSiguiente = (torneoId: number | string) =>
  enviar<RondasTorneo>(`${base(torneoId)}/rondas/emparejar`, 'POST', {})

/** Avisos (revanchas, bye repetido) de intercambiar a dos jugadores; no cambia nada */
export const revisarIntercambio = (torneoId: number | string, numero: number, a: number, b: number) =>
  enviar<string[]>(`${base(torneoId)}/rondas/${numero}/revisar-intercambio`, 'POST', { a, b })

export const intercambiar = (torneoId: number | string, numero: number, a: number, b: number) =>
  enviar<RondasTorneo>(`${base(torneoId)}/rondas/${numero}/intercambiar`, 'POST', { a, b })

/** Corrige el resultado de una partida de una ronda YA CERRADA (se anotó mal) */
export const corregirResultado = (torneoId: number | string, partidaId: number, resultado: CodigoResultado) =>
  enviar<RondasTorneo>(`${base(torneoId)}/partidas/${partidaId}/corregir`, 'POST', { resultado })

/** Bye a criterio del árbitro en la ronda abierta, con el valor que él quiera */
export const darBye = (torneoId: number | string, numero: number, jugadorId: number, puntos: number) =>
  enviar<RondasTorneo>(`${base(torneoId)}/rondas/${numero}/bye`, 'POST', { jugadorId, puntos })

/** Cambia lo que vale un bye de la ronda abierta */
export const cambiarBye = (torneoId: number | string, partidaId: number, puntos: number) =>
  enviar<RondasTorneo>(`${base(torneoId)}/partidas/${partidaId}/bye`, 'PUT', { puntos })

export const quitarBye = (torneoId: number | string, partidaId: number) =>
  pedir<RondasTorneo>(`${base(torneoId)}/partidas/${partidaId}/bye`, { method: 'DELETE' })

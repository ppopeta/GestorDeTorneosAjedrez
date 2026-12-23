import type { Clasificacion, OpcionesTorneo, TorneoDatos, TorneoFormulario, TorneoResumen } from '../tipos/Torneo'
import { enviar, pedir } from './cliente'

// Rutas relativas ("api/..." sin "/" al inicio): funcionan con base './'
export const listarTorneos = () => pedir<TorneoResumen[]>('api/torneos')

/** La cabecera de la página del torneo */
export const obtenerResumenTorneo = (id: number | string) => pedir<TorneoResumen>(`api/torneos/${id}/resumen`)

export const obtenerClasificacion = (torneoId: number | string) =>
  pedir<Clasificacion>(`api/torneos/${torneoId}/clasificacion`)

export const obtenerOpcionesTorneo = () => pedir<OpcionesTorneo>('api/torneos/opciones')

export const obtenerTorneo = (id: number | string) => pedir<TorneoDatos>(`api/torneos/${id}`)

export const crearTorneo = (datos: TorneoFormulario) => enviar<TorneoDatos>('api/torneos', 'POST', datos)

export const actualizarTorneo = (id: number | string, datos: TorneoFormulario) =>
  enviar<TorneoDatos>(`api/torneos/${id}`, 'PUT', datos)
/** Solo torneos en borrador (con sus inscripciones; los jugadores no se borran) */
export const eliminarTorneo = (id: number) => pedir<null>(`api/torneos/${id}`, { method: 'DELETE' })

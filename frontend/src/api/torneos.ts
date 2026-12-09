import type { Clasificacion, TorneoResumen } from '../tipos/Torneo'
import { pedir } from './cliente'

// Rutas relativas ("api/..." sin "/" al inicio): funcionan con base './'
export const listarTorneos = () => pedir<TorneoResumen[]>('api/torneos')

export const obtenerClasificacion = (torneoId: number | string) =>
  pedir<Clasificacion>(`api/torneos/${torneoId}/clasificacion`)
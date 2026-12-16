import type { Respaldos } from '../tipos/Respaldos'
import { enviar, pedir } from './cliente'

export const obtenerRespaldos = () => pedir<Respaldos>('api/respaldos')

/** "Crear copia ahora" */
export const crearRespaldo = () => enviar<Respaldos>('api/respaldos', 'POST', {})

/** Vuelve la base de datos al estado de esa copia (antes guarda una copia del estado actual) */
export const restaurarRespaldo = (archivo: string) =>
  enviar<Respaldos>('api/respaldos/restaurar', 'POST', { archivo })

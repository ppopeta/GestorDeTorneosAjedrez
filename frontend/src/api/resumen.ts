import type { Resumen } from '../tipos/Resumen'
import { pedir } from './cliente'

export const obtenerResumen = () => pedir<Resumen>('api/resumen')
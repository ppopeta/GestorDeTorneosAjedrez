import type { Configuracion, Fundacion, ReglasElo } from '../tipos/Configuracion'
import { enviar, pedir } from './cliente'

export const obtenerConfiguracion = () => pedir<Configuracion>('api/configuracion')

export const guardarReglasElo = (reglas: ReglasElo) => enviar<Configuracion>('api/configuracion/elo', 'PUT', reglas)

export const guardarFundacion = (datos: Fundacion) =>
  enviar<Configuracion>('api/configuracion/fundacion', 'PUT', datos)

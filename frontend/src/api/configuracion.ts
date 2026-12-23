import type { Configuracion, Fundacion, NivelEditado, ReglasElo, RitmosPorDefecto } from '../tipos/Configuracion'
import { enviar, pedir } from './cliente'

export const obtenerConfiguracion = () => pedir<Configuracion>('api/configuracion')

export const guardarReglasElo = (reglas: ReglasElo) => enviar<Configuracion>('api/configuracion/elo', 'PUT', reglas)

export const guardarFundacion = (datos: Fundacion) =>
  enviar<Configuracion>('api/configuracion/fundacion', 'PUT', datos)

/** La lista completa: los niveles renombrados se cambian a sus jugadores; a los quitados se les borra */
export const guardarNiveles = (niveles: NivelEditado[]) =>
  enviar<Configuracion>('api/configuracion/niveles', 'PUT', niveles)

export const guardarRitmos = (ritmos: RitmosPorDefecto) =>
  enviar<Configuracion>('api/configuracion/ritmos', 'PUT', ritmos)

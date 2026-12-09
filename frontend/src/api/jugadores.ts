import type { Duplicado, JugadorDetalle, JugadorFormulario, JugadorResumen } from '../tipos/Jugador'
import { enviar, pedir } from './cliente'

export const listarJugadores = () => pedir<JugadorResumen[]>('api/jugadores')

export const obtenerJugador = (id: number) => pedir<JugadorDetalle>(`api/jugadores/${id}`)

/** id = el jugador que se edita (null si es nuevo), para no compararlo consigo mismo */
export const buscarDuplicados = (id: number | null, datos: JugadorFormulario) =>
  enviar<Duplicado[]>(id === null ? 'api/jugadores/duplicados' : `api/jugadores/duplicados?id=${id}`, 'POST', datos)

export const crearJugador = (datos: JugadorFormulario) => enviar<JugadorDetalle>('api/jugadores', 'POST', datos)

export const actualizarJugador = (id: number, datos: JugadorFormulario) =>
  enviar<JugadorDetalle>(`api/jugadores/${id}`, 'PUT', datos)
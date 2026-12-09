import type { JugadorDetalle, JugadorResumen } from '../tipos/Jugador'
import { pedir } from './cliente'

export const listarJugadores = () => pedir<JugadorResumen[]>('api/jugadores')

export const obtenerJugador = (id: number) => pedir<JugadorDetalle>(`api/jugadores/${id}`)
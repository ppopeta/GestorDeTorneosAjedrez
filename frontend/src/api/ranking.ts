import type { ModalidadCodigo } from '../tipos/Jugador'
import type { Ranking } from '../tipos/Ranking'
import { pedir } from './cliente'

/** categoria y sexo: '' = todos */
export function obtenerRanking(modalidad: ModalidadCodigo, categoria: string, sexo: string, soloConPartidas: boolean) {
  // URLSearchParams arma "modalidad=RAPIDO&categoria=SUB_12&..." escapando lo que haga falta
  const filtros = new URLSearchParams({ modalidad, categoria, sexo, soloConPartidas: String(soloConPartidas) })
  return pedir<Ranking>(`api/ranking?${filtros}`)
}

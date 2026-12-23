import type { ResultadoImportacion } from '../tipos/Importacion'
import type { Duplicado, JugadorDetalle, JugadorFormulario, JugadorResumen } from '../tipos/Jugador'
import { enviar, pedir } from './cliente'

/** inactivos = true: también los desactivados (para poder reactivarlos) */
export const listarJugadores = (inactivos = false) =>
  pedir<JugadorResumen[]>(inactivos ? 'api/jugadores?inactivos=true' : 'api/jugadores')

export const obtenerJugador = (id: number) => pedir<JugadorDetalle>(`api/jugadores/${id}`)

/** id = el jugador que se edita (null si es nuevo), para no compararlo consigo mismo */
export const buscarDuplicados = (id: number | null, datos: JugadorFormulario) =>
  enviar<Duplicado[]>(id === null ? 'api/jugadores/duplicados' : `api/jugadores/duplicados?id=${id}`, 'POST', datos)

export const crearJugador = (datos: JugadorFormulario) => enviar<JugadorDetalle>('api/jugadores', 'POST', datos)

export const actualizarJugador = (id: number, datos: JugadorFormulario) =>
  enviar<JugadorDetalle>(`api/jugadores/${id}`, 'PUT', datos)
/**
 * Importa jugadores desde un CSV. Se manda el archivo tal cual (bytes): Java averigua si viene en
 * UTF-8 o en la codificación de Windows con que guarda Excel.
 */
export async function importarJugadores(archivo: File) {
  return pedir<ResultadoImportacion>('api/jugadores/importar', {
    method: 'POST',
    headers: { 'Content-Type': 'text/csv' },
    body: await archivo.arrayBuffer(),
  })
}

export const cambiarActivo = (id: number, activo: boolean) =>
  enviar<JugadorDetalle>(`api/jugadores/${id}/activo`, 'PUT', { activo })

/** Solo si nunca ha estado en un torneo (si no, el servidor responde con el motivo) */
export const eliminarJugador = (id: number) => pedir<null>(`api/jugadores/${id}`, { method: 'DELETE' })

/** Los clubes que ya tienen los jugadores, para autocompletar el formulario */
export const listarClubes = () => pedir<string[]>('api/jugadores/clubes')

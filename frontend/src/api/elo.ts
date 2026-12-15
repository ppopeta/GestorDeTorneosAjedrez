import type { CierreElo } from '../tipos/Rondas'
import { enviar, pedir } from './cliente'

export const obtenerCierreElo = (torneoId: number | string) => pedir<CierreElo>(`api/torneos/${torneoId}/elo`)

export const aplicarElo = (torneoId: number | string) =>
  enviar<CierreElo>(`api/torneos/${torneoId}/elo/aplicar`, 'POST', {})

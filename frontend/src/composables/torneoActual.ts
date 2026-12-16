import { inject, type InjectionKey, type Ref } from 'vue'
import type { TorneoResumen } from '../tipos/Torneo'

/**
 * Lo que la página del torneo (TorneoVista) comparte con sus pestañas:
 * los datos de la cabecera y una función para volver a pedirlos (p. ej. tras inscribir a alguien,
 * para que "Inscritos (n)" se actualice).
 */
export interface TorneoActual {
  torneo: Ref<TorneoResumen | null>
  recargar: () => Promise<void>
}

/** La "llave" con que TorneoVista lo ofrece (provide) y las pestañas lo piden (inject) */
export const TORNEO_ACTUAL: InjectionKey<TorneoActual> = Symbol('torneoActual')

/** Para usar dentro de una pestaña: const { torneo, recargar } = usarTorneoActual() */
export function usarTorneoActual(): TorneoActual {
  const actual = inject(TORNEO_ACTUAL)
  if (!actual) throw new Error('Esta pestaña solo funciona dentro de la página del torneo')
  return actual
}
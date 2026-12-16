import { ref } from 'vue'
import { obtenerRespaldos } from '../api/respaldos'
import type { Respaldo } from '../tipos/Respaldos'

/**
 * La copia de seguridad más reciente, para el pie del menú ("Última copia: Hoy, 5:42 p. m.").
 * Compartida como en fundacion.ts: Configuración la actualiza al crear una copia.
 */
const ultimaCopia = ref<Respaldo | null>(null)

async function cargarUltimaCopia() {
  try {
    ultimaCopia.value = (await obtenerRespaldos()).copias[0] ?? null
  } catch {
    // El pie es solo informativo: si falla, no se muestra nada
  }
}

export function usarUltimaCopia() {
  return { ultimaCopia, cargarUltimaCopia }
}

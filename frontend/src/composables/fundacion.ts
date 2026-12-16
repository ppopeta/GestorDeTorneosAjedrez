import { ref } from 'vue'
import { obtenerConfiguracion } from '../api/configuracion'
import type { Fundacion } from '../tipos/Configuracion'

/**
 * Nombre y logo de la fundación, compartidos por toda la app (el menú los muestra y
 * Configuración los cambia).
 *
 * El ref está FUERA de la función: así existe una sola copia para todos los componentes que
 * llamen a usarFundacion(). Si estuviera adentro, cada uno tendría la suya y el menú no se
 * enteraría de un cambio hecho en Configuración.
 */
const fundacion = ref<Fundacion>({ nombre: 'Ajedrez Para Todos', ciudad: null, logo: null })

async function cargarFundacion() {
  try {
    fundacion.value = (await obtenerConfiguracion()).fundacion
    // El título de la página es también el de la ventana de la app (App.java lo copia)
    document.title = fundacion.value.nombre
  } catch {
    // Si falla, el menú se queda con el nombre por defecto: no vale la pena mostrar un error
  }
}

export function usarFundacion() {
  return { fundacion, cargarFundacion }
}

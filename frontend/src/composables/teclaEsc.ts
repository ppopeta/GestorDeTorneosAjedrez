import { onBeforeUnmount, onMounted, watch, type WatchSource } from 'vue'

/**
 * Salir con Esc de las pantallas de edición (crear o editar un torneo o un jugador, iniciar un
 * torneo, editar emparejamientos, las preguntas de «¿Seguro?»…).
 *
 * Las salidas se apilan: si sobre el formulario de un torneo se abre algo más, Esc cierra solo lo
 * último que se abrió. Un campo que use Esc para sí mismo (el calendario, una lista de sugerencias)
 * llama a stopPropagation y la tecla no llega hasta aquí.
 */
const pila: (() => void)[] = []

function alPresionar(e: KeyboardEvent) {
  if (e.key !== 'Escape' || e.defaultPrevented || pila.length === 0) return
  e.preventDefault()
  pila[pila.length - 1]()
}

/** Pone una salida encima de la pila; devuelve la función que la quita. */
function apilar(salir: () => void): () => void {
  if (pila.length === 0) window.addEventListener('keydown', alPresionar)
  pila.push(salir)
  return () => {
    const i = pila.lastIndexOf(salir)
    if (i >= 0) pila.splice(i, 1)
    if (pila.length === 0) window.removeEventListener('keydown', alPresionar)
  }
}

/** Esc ejecuta {@code salir} mientras el componente esté en pantalla. */
export function usarEsc(salir: () => void) {
  let quitar: (() => void) | null = null
  onMounted(() => (quitar = apilar(salir)))
  onBeforeUnmount(() => quitar?.())
}

/** Esc ejecuta {@code salir} solo mientras {@code activo} sea verdadero (un modo de edición, una pregunta). */
export function usarEscMientras(activo: WatchSource<boolean>, salir: () => void) {
  let quitar: (() => void) | null = null
  watch(
    activo,
    (si) => {
      if (si && !quitar) quitar = apilar(salir)
      else if (!si && quitar) {
        quitar()
        quitar = null
      }
    },
    { immediate: true },
  )
  onBeforeUnmount(() => quitar?.())
}

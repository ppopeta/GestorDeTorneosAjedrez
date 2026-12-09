/** Error que devuelve el backend: trae la lista de mensajes de ValidacionException. */
export class ErrorApi extends Error {
  readonly errores: string[]

  constructor(errores: string[]) {
    super(errores.join(' '))
    this.errores = errores
  }
}

/**
 * Hace la petición y devuelve el JSON ya convertido al tipo T.
 * Si el servidor responde con error (400, 500...), lanza ErrorApi con sus mensajes.
 */
export async function pedir<T>(url: string, opciones?: RequestInit): Promise<T> {
  const respuesta = await fetch(url, opciones)
  const datos = await respuesta.json().catch(() => null)
  if (!respuesta.ok) {
    throw new ErrorApi(datos?.errores ?? [`Error del servidor (${respuesta.status})`])
  }
  return datos as T
}

/** Envía un objeto como JSON (POST, PUT…) y devuelve la respuesta convertida al tipo T. */
export function enviar<T>(url: string, metodo: 'POST' | 'PUT', cuerpo: unknown): Promise<T> {
  return pedir<T>(url, {
    method: metodo,
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(cuerpo),
  })
}
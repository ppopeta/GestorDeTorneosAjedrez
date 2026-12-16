/** Una fila del CSV que no se importó (ResultadoImportacion.FilaOmitida en Java) */
export interface FilaOmitida {
  fila: number // como en Excel: el encabezado es la fila 1
  nombre: string
  motivo: string
}

/** POST /api/jugadores/importar */
export interface ResultadoImportacion {
  importados: number
  repetidos: FilaOmitida[]
  conErrores: FilaOmitida[]
  columnasIgnoradas: string[]
}

/** Puntos de ajedrez, igual que Formatos.puntos en Java: 2.5 → "2½", 3 → "3", 2.25 → "2,25". */
export function puntos(p: number): string {
  if (p * 2 !== Math.floor(p * 2)) return p.toFixed(2).replace('.', ',')
  const entero = Math.floor(p)
  if (p === entero) return String(entero)
  return entero === 0 ? '½' : `${entero}½`
}

const MESES = ['ene', 'feb', 'mar', 'abr', 'may', 'jun', 'jul', 'ago', 'sep', 'oct', 'nov', 'dic']

/**
 * Fechas de un torneo, cortas como en el prototipo:
 * "2026-11-01" + "2026-11-29" → "1–29 nov"; sin fin o el mismo día → "30 ago";
 * meses distintos → "28 nov – 2 dic". El año va aparte (filtro por año).
 */
export function rangoFechas(inicio: string, fin: string | null): string {
  // "2026-11-01" → [2026, 11, 1]. No uso new Date(): con zona horaria podría correrse un día.
  const [, m1, d1] = inicio.split('-').map(Number)
  if (!fin || fin === inicio) return `${d1} ${MESES[m1 - 1]}`
  const [, m2, d2] = fin.split('-').map(Number)
  if (m1 === m2) return `${d1}–${d2} ${MESES[m1 - 1]}`
  return `${d1} ${MESES[m1 - 1]} – ${d2} ${MESES[m2 - 1]}`
}

/** "Suizo" + 7 → "Suizo · 7 r."; en round robin las rondas salen solas, no se muestran. */
export function sistemaConRondas(sistema: string, rondas: number): string {
  return sistema.toLowerCase().includes('suizo') ? `${sistema} · ${rondas} r.` : sistema
}

/** Variación de Elo con signo: 17 → "+17", -12 → "−12" (signo menos tipográfico), 0 → "0". */
export function variacion(v: number): string {
  if (v > 0) return `+${v}`
  if (v < 0) return `−${Math.abs(v)}`
  return '0'
}

/** "2026-11-29" → "nov 2026" (para los extremos de la gráfica). */
export function mesAnio(fecha: string): string {
  const [anio, mes] = fecha.split('-').map(Number)
  return `${MESES[mes - 1]} ${anio}`
}

/** La fecha de hoy como "2026-12-09", en la hora local (toISOString usa UTC: de noche daría mañana). */
export function hoyIso(): string {
  const d = new Date()
  const dos = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${dos(d.getMonth() + 1)}-${dos(d.getDate())}`
}

/** 1204 → "1.204" (separador de miles como se escribe en Colombia). */
export function entero(n: number): string {
  return n.toLocaleString('es-CO')
}
/** 17 → "5:00 p. m.", 9 → "9:00 a. m." (hora de 12 horas, como se usa en Colombia). */
export function hora(d: Date): string {
  const h = d.getHours()
  const minutos = String(d.getMinutes()).padStart(2, '0')
  return `${h % 12 === 0 ? 12 : h % 12}:${minutos} ${h < 12 ? 'a. m.' : 'p. m.'}`
}

/**
 * Fecha y hora cortas, relativas a hoy:
 * "Hoy, 5:42 p. m." · "Ayer, 9:10 a. m." · "12 dic, 3:05 p. m." · "12 dic 2025, 3:05 p. m."
 */
export function cuando(fecha: Date | string): string {
  const d = typeof fecha === 'string' ? new Date(fecha) : fecha
  const hoy = new Date()
  const ayer = new Date(hoy.getFullYear(), hoy.getMonth(), hoy.getDate() - 1)
  const mismoDia = (a: Date, b: Date) =>
    a.getFullYear() === b.getFullYear() && a.getMonth() === b.getMonth() && a.getDate() === b.getDate()

  if (mismoDia(d, hoy)) return `Hoy, ${hora(d)}`
  if (mismoDia(d, ayer)) return `Ayer, ${hora(d)}`
  const anio = d.getFullYear() === hoy.getFullYear() ? '' : ` ${d.getFullYear()}`
  return `${d.getDate()} ${MESES[d.getMonth()]}${anio}, ${hora(d)}`
}

/** Tamaño de un archivo: 812 → "812 B", 184320 → "180 KB", 1258291 → "1,2 MB". */
export function tamano(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`
  return `${(bytes / (1024 * 1024)).toFixed(1).replace('.', ',')} MB`
}

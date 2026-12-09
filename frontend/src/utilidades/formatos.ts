/** Puntos de ajedrez, igual que Formatos.puntos en Java: 2.5 → "2½", 3 → "3", 2.25 → "2,25". */
export function puntos(p: number): string {
  if (p * 2 !== Math.floor(p * 2)) return p.toFixed(2).replace('.', ',')
  const entero = Math.floor(p)
  if (p === entero) return String(entero)
  return entero === 0 ? '½' : `${entero}½`
}
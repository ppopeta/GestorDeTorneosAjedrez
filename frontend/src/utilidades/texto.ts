/** "Ríos " → "rios": sin tildes, en minúscula y sin espacios en los extremos. Para buscar. */
export function normalizar(texto: string | null | undefined): string {
  return (texto ?? '')
    .normalize('NFD') // separa "í" en "i" + tilde
    .replace(/[\u0300-\u036f]/g, '') // y borra las tildes
    .toLowerCase()
    .trim()
}
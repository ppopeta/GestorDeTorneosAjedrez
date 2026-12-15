/**
 * Lo que la app de escritorio (App.java → PuenteEscritorio) le ofrece a la página como
 * window.escritorio. En el navegador (npm run dev) no existe, y cada función usa lo del navegador.
 *
 * Ojo: no se llama window.app porque el <div id="app"> de index.html ya ocupa ese nombre
 * (el navegador crea window.app solo por el id) y parecería que estamos en la app de escritorio.
 */
interface PuenteEscritorio {
  imprimir(): void
  abrirCarpetaRespaldos(): void
}

/** window.escritorio, si la página está dentro de la app de escritorio */
function puente(): PuenteEscritorio | undefined {
  return (window as unknown as { escritorio?: PuenteEscritorio }).escritorio
}

/** true dentro de la app de escritorio, false en el navegador */
export function enEscritorio(): boolean {
  return puente() !== undefined
}

/**
 * Imprime la pantalla actual con los estilos de impresión (sin menú ni botones; ver @media print
 * en base.css). Para un PDF se elige la impresora "Microsoft Print to PDF".
 */
export function imprimir() {
  const app = puente()
  if (app) app.imprimir()
  else window.print() // en el WebView de JavaFX window.print() no hace nada: por eso el puente
}

/** Abre la carpeta de las copias de seguridad en el Explorador (solo en la app de escritorio) */
export function abrirCarpetaRespaldos() {
  puente()?.abrirCarpetaRespaldos()
}

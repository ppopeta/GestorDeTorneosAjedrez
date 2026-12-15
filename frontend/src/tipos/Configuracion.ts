// Igual a ConfiguracionDto de Java (web/dto)

export interface Fundacion {
  nombre: string
  ciudad: string | null
  logo: string | null // imagen como data URL ("data:image/png;base64,...")
}

export interface ReglasElo {
  eloInicial: number
  kBajo: number
  kMedio: number
  kAlto: number
  umbralMedio: number // desde este Elo se usa kMedio
  umbralAlto: number // desde este Elo se usa kAlto
  piso: number
  reglaDe400: boolean
}

export interface Configuracion {
  fundacion: Fundacion
  elo: ReglasElo
}

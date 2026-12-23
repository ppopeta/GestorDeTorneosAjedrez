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

/** El ritmo que se propone al crear un torneo de cada modalidad ("45+30"…) */
export interface RitmosPorDefecto {
  clasico: string
  rapido: string
  blitz: string
}

/** Un nivel en la lista que se guarda: antes = su nombre anterior (null si es nuevo) */
export interface NivelEditado {
  antes: string | null
  nombre: string
}

export interface Configuracion {
  fundacion: Fundacion
  elo: ReglasElo
  niveles: string[] // los niveles del club (A, B, C…), en el orden del árbitro
  ritmos: RitmosPorDefecto
}

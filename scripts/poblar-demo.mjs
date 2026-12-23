/**
 * Llena una base de datos VACÍA con datos de prueba: 36 jugadores y 8 torneos en todos los
 * estados (borrador, en curso, finalizado con Elo pendiente y con Elo aplicado), para ver
 * todas las pantallas con contenido.
 *
 * Usa la API de la app (no escribe en la base directamente): así pasa por las mismas reglas que
 * la interfaz y el Elo se calcula de verdad, torneo por torneo, en orden de fechas.
 *
 * Uso (ver README de la carpeta scripts):
 *   1. Arrancar la app con una base aparte y el puerto fijo:
 *        mvn javafx:run "-Dajedrez.puerto=7070" "-Dajedrez.home=D:\proyectos\ajedrez-demo"
 *   2. En otra terminal, desde la raíz del proyecto:
 *        node scripts/poblar-demo.mjs
 *
 * Si la base ya tiene torneos, el script se detiene (para no mezclar datos de prueba con datos reales).
 * Los resultados salen "al azar" pero siempre iguales (semilla fija) y dependen del Elo: el más
 * fuerte gana más seguido.
 */

const BASE = process.env.AJEDREZ_URL ?? 'http://127.0.0.1:7070/'

// ---------------------------------------------------------------- utilidades

async function api(metodo, ruta, cuerpo) {
  const r = await fetch(BASE + ruta, {
    method: metodo,
    headers: { 'Content-Type': 'application/json' },
    body: cuerpo === undefined ? undefined : JSON.stringify(cuerpo),
  })
  const datos = await r.json().catch(() => null)
  if (!r.ok) throw new Error(`${metodo} ${ruta} → ${r.status}: ${JSON.stringify(datos)}`)
  return datos
}

/** Números "al azar" repetibles (mulberry32): con la misma semilla, siempre los mismos resultados */
function crearAzar(semilla) {
  let a = semilla
  return () => {
    a |= 0
    a = (a + 0x6d2b79f5) | 0
    let t = Math.imul(a ^ (a >>> 15), 1 | a)
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296
  }
}
const azar = crearAzar(2026)

/** Resultado según la diferencia de Elo: probabilidad de ganar de la fórmula Elo, con ~15 % de tablas */
function resultadoProbable(eloBlancas, eloNegras) {
  const esperado = 1 / (1 + 10 ** (((eloNegras ?? 1500) - (eloBlancas ?? 1500)) / 400))
  const r = azar()
  if (r < esperado - 0.075) return 'GANAN_BLANCAS'
  if (r < esperado + 0.075) return 'TABLAS'
  return 'GANAN_NEGRAS'
}

// ---------------------------------------------------------------- jugadores

// [nombres, apellidos, nacimiento, sexo, club, rápido, clásico, blitz]  (null = Elo inicial)
const JUGADORES = [
  ['Valentina', 'Muñoz Ortega', '2010-03-14', 'F', 'Ajedrez Para Todos', 1712, 1690, 1650],
  ['Santiago', 'Ríos Caicedo', '2011-07-02', 'M', 'Colegio INEM', 1685, 1702, 1710],
  ['Mateo', 'Guerrero Paz', '2014-01-20', 'M', 'Ajedrez Para Todos', 1640, 1590, 1575],
  ['Isabella', 'Paz Mosquera', '2010-11-08', 'F', 'Liga del Cauca', 1598, 1611, 1560],
  ['Samuel', 'Ordóñez Vivas', '1992-05-30', 'M', 'Ajedrez Para Todos', 1572, 1580, 1601],
  ['Juan José', 'Velasco Muñoz', '2014-09-17', 'M', 'Colegio Champagnat', 1544, 1530, 1502],
  ['Mariana', 'Chantre López', '2015-04-03', 'F', 'Ajedrez Para Todos', 1510, 1495, 1460],
  ['Tomás', 'Daza Bolaños', '2012-12-12', 'M', 'Liga del Cauca', 1487, 1480, 1499],
  ['Luciana', 'Bravo Anacona', '2017-02-25', 'F', 'Ajedrez Para Todos', 1463, null, null],
  ['Emmanuel', 'Collazos Ruiz', '2006-08-19', 'M', 'Colegio INEM', 1441, 1452, 1470],
  ['Sara', 'Muñoz Hurtado', '2013-06-06', 'F', 'Ajedrez Para Todos', 1420, null, 1400],
  ['Daniel', 'Campo Fernández', '2009-10-10', 'M', 'Colegio Champagnat', 1352, 1360, 1371],
  ['Antonella', 'Hurtado Gómez', '2016-03-28', 'F', 'Ajedrez Para Todos', 1376, null, null],
  ['Jerónimo', 'Imbachí Quinayás', '2018-05-15', 'M', 'Ajedrez Para Todos', null, null, null],
  ['Gabriela', 'Ledezma Rojas', '2012-01-09', 'F', 'Liga del Cauca', 1330, 1345, 1290],
  ['Martín', 'Cerón Valencia', '2013-08-21', 'M', 'Colegio INEM', 1305, null, 1320],
  ['Sofía', 'Anacona Majin', '2016-11-30', 'F', 'Ajedrez Para Todos', 1288, null, null],
  ['Miguel Ángel', 'Ruiz Burbano', '2011-04-14', 'M', 'Colegio Champagnat', 1270, 1255, 1281],
  ['Salomé', 'Quilindo Pino', '2017-09-09', 'F', 'Ajedrez Para Todos', 1251, null, null],
  ['Andrés', 'Majin Collazos', '2000-02-02', 'M', 'Liga del Cauca', 1880, 1905, 1850],
  ['Nicolás', 'Bolaños Erazo', '2015-07-27', 'M', 'Ajedrez Para Todos', 1210, null, null],
  ['Camila', 'Yace Trochez', '2016-12-01', 'F', 'Colegio INEM', null, null, null],
  ['Felipe', 'Caicedo Narváez', '1998-03-17', 'M', 'Liga del Cauca', 2010, 2045, 1985],
  ['Laura', 'Muñoz Chicangana', '2018-08-08', 'F', 'Ajedrez Para Todos', null, null, null],
  ['Diego', 'Fernández Solarte', '1987-06-23', 'M', 'Ajedrez Para Todos', 1765, 1790, 1740],
  ['Paula', 'Solarte Idrobo', '2004-10-05', 'F', 'Colegio INEM', 1622, 1640, 1600],
  ['Esteban', 'Idrobo Cerón', '2012-02-14', 'M', 'Colegio Champagnat', 1455, null, 1430],
  ['Valeria', 'Pino Ordóñez', '2014-05-19', 'F', 'Liga del Cauca', 1398, null, null],
  ['Julián', 'Erazo Vidal', '2010-09-29', 'M', 'Ajedrez Para Todos', 1533, 1520, 1550],
  ['Manuela', 'Vidal Sandoval', '2015-01-11', 'F', 'Ajedrez Para Todos', 1302, null, null],
  ['Sebastián', 'Sandoval Ramos', '1995-12-24', 'M', 'Liga del Cauca', 1820, 1850, 1795],
  ['Ana Sofía', 'Ramos Daza', '2013-03-03', 'F', 'Colegio Champagnat', 1366, null, 1350],
  ['Kevin', 'Trochez Calambás', '2011-11-11', 'M', 'Colegio INEM', 1418, 1405, 1432],
  ['María José', 'Calambás Pito', '2017-04-22', 'F', 'Ajedrez Para Todos', null, null, null],
  ['Alejandro', 'Narváez Bastidas', '2008-07-07', 'M', 'Ajedrez Para Todos', 1590, 1610, 1575],
  ['Luisa', 'Bastidas Guevara', '1990-09-15', 'F', 'Liga del Cauca', 1655, 1680, 1630],
]

// ---------------------------------------------------------------- torneos

/** Opciones por defecto de un torneo; cada definición cambia lo que necesita */
function torneo(nombre, inicio, fin, sistema, modalidad, rondas, extra = {}) {
  return {
    datos: {
      nombre, lugar: 'Sede del club', fechaInicio: inicio, fechaFin: fin, sistema, modalidad,
      ritmo: modalidad === 'BLITZ' ? '3+2' : modalidad === 'CLASICO' ? '60+30' : '15+10',
      rondas, valederoElo: true, victoria: 1, tablas: 0.5, derrota: 0, bye: 1, desempates: [],
      ...extra.datos,
    },
    jugadores: extra.jugadores, // índices en JUGADORES
    ausentes: extra.ausentes ?? 0, // los últimos N inscritos no llegan el día del torneo
    hasta: extra.hasta, // 'borrador' | 'en curso' | 'finalizado' | 'aplicado'
    rondaEnJuego: extra.rondaEnJuego, // en curso: ronda que queda a medias
    retiro: extra.retiro, // { jugador: índice, ronda: n } se retira al empezar esa ronda
  }
}
const rango = (desde, hasta) => Array.from({ length: hasta - desde + 1 }, (_, i) => desde + i)

const TORNEOS = [
  torneo('Abierto de Fin de Año 2025', '2025-12-13', '2025-12-14', 'SUIZO', 'RAPIDO', 5, {
    jugadores: [0, 1, 2, 3, 4, 5, 6, 7, 9, 10, 19, 24, 25, 28], hasta: 'aplicado',
  }),
  torneo('Relámpago de Reyes', '2026-01-10', '2026-01-10', 'SUIZO', 'BLITZ', 7, {
    jugadores: [0, 1, 4, 7, 9, 19, 22, 24, 25, 30, 34, 35], hasta: 'aplicado',
  }),
  torneo('Festival Infantil de Vacaciones', '2026-07-04', '2026-07-04', 'ROUND_ROBIN', 'RAPIDO', 0, {
    datos: { victoria: 3, tablas: 2, derrota: 1, bye: 3, ritmo: '10+5' },
    jugadores: [8, 12, 13, 16, 18, 23], hasta: 'aplicado',
  }),
  torneo('Relámpago Fiestas de Pubenza', '2026-08-30', '2026-08-30', 'DOBLE_SUIZO', 'BLITZ', 4, {
    jugadores: [1, 2, 3, 10, 14, 15, 26, 31, 32, 34], hasta: 'aplicado',
  }),
  torneo('Round Robin Élite Sub-16', '2026-09-13', '2026-09-27', 'ROUND_ROBIN', 'CLASICO', 0, {
    jugadores: [0, 1, 3, 7, 14, 28], hasta: 'aplicado',
  }),
  torneo('Abierto Juvenil Octubre 2026', '2026-10-04', '2026-10-25', 'SUIZO', 'RAPIDO', 6, {
    jugadores: [0, 1, 2, 3, 5, 6, 7, 8, 10, 11, 12, 14, 15, 17, 26, 27, 28, 32],
    retiro: { jugador: 17, ronda: 4 }, hasta: 'finalizado',
  }),
  torneo('Abierto Juvenil Noviembre 2026', '2026-11-01', '2026-12-20', 'SUIZO', 'RAPIDO', 7, {
    jugadores: [0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 14, 15, 16, 20, 26, 27, 29],
    hasta: 'en curso', rondaEnJuego: 4,
  }),
  torneo('Interescolar Diciembre', '2026-12-19', '2026-12-20', 'SUIZO', 'RAPIDO', 5, {
    jugadores: [2, 5, 6, 8, 11, 12, 13, 16, 18, 20, 21, 23], ausentes: 4, hasta: 'borrador',
  }),
]

// ---------------------------------------------------------------- jugar un torneo

/** Registra resultados en la ronda abierta; con `cuantos` deja el resto pendiente */
async function jugarRonda(id, rondas, cuantos = Infinity) {
  const ronda = rondas.rondas.find((r) => !r.cerrada)
  let hechos = 0
  for (const p of ronda.partidas) {
    if (!p.negras || p.resultado || hechos >= cuantos) continue
    rondas = await api('PUT', `api/torneos/${id}/partidas/${p.id}/resultado`, {
      resultado: resultadoProbable(p.blancas.elo, p.negras.elo),
    })
    hechos++
  }
  return { rondas, numero: ronda.numero }
}

async function crearTorneo(def, ids, opciones) {
  const sistema = opciones.sistemas.find((s) => s.codigo === def.datos.sistema)
  const t = await api('POST', 'api/torneos', { ...def.datos, desempates: sistema.porDefecto })
  const id = t.id

  const inscritos = def.jugadores.map((i) => ids[i])
  for (const j of inscritos) await api('POST', `api/torneos/${id}/inscritos`, { jugadorId: j })
  for (const j of inscritos.slice(0, inscritos.length - def.ausentes)) {
    await api('PUT', `api/torneos/${id}/inscritos/${j}/presente`, { presente: true })
  }
  if (def.hasta === 'borrador') return id

  let rondas = await api('POST', `api/torneos/${id}/iniciar`, { sortear: false })
  while (rondas.estadoCodigo === 'EN_CURSO') {
    const abierta = rondas.rondas.find((r) => !r.cerrada)
    if (def.retiro && abierta.numero === def.retiro.ronda) {
      await api('POST', `api/torneos/${id}/inscritos/${ids[def.retiro.jugador]}/retirar`, {})
      rondas = await api('GET', `api/torneos/${id}/rondas`)
    }
    if (def.hasta === 'en curso' && abierta.numero === def.rondaEnJuego) {
      const total = abierta.partidas.filter((p) => p.negras).length
      await jugarRonda(id, rondas, Math.ceil(total * 0.6)) // ronda a medias: ~60 % de resultados
      return id
    }
    const jugada = await jugarRonda(id, rondas)
    rondas = await api('POST', `api/torneos/${id}/rondas/${jugada.numero}/cerrar`, {})
    if (rondas.faltaEmparejar) rondas = await api('POST', `api/torneos/${id}/rondas/emparejar`, {})
  }
  if (def.hasta === 'aplicado') await api('POST', `api/torneos/${id}/elo/aplicar`, {})
  return id
}

// ---------------------------------------------------------------- principal

const existentes = await api('GET', 'api/torneos').catch((e) => {
  console.error(`No se pudo conectar con la app en ${BASE}. ¿La arrancaste con "-Dajedrez.puerto=7070"?`)
  console.error(e.message)
  process.exit(1)
})
if (existentes.length > 0) {
  console.error(`La base ya tiene ${existentes.length} torneos: el script solo llena una base vacía.`)
  console.error('Arranca la app con "-Dajedrez.home=D:\\proyectos\\ajedrez-demo" (una carpeta nueva) y vuelve a intentar.')
  process.exit(1)
}

console.log('Creando jugadores…')
const ids = []
for (const [nombres, apellidos, nacimiento, sexo, club, rapido, clasico, blitz] of JUGADORES) {
  const j = await api('POST', 'api/jugadores', {
    nombres, apellidos, documento: String(1061700000 + ids.length * 7919), fechaNacimiento: nacimiento, sexo,
    club, fideId: '', telefono: '', activo: true, rapido, clasico, blitz, confirmarDuplicados: true,
  })
  ids.push(j.id)
}
console.log(`  ${ids.length} jugadores`)

const opciones = await api('GET', 'api/torneos/opciones')
for (const def of TORNEOS) {
  await crearTorneo(def, ids, opciones)
  console.log(`  ${def.datos.nombre} → ${def.hasta}`)
}
console.log('Listo. Recarga la ventana de la app.')

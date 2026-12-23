<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { ErrorApi } from '../../api/cliente'
import {
  cambiarBye,
  cerrarRonda,
  corregirResultado,
  darBye,
  emparejarSiguiente,
  intercambiar,
  obtenerRondas,
  quitarBye,
  registrarResultado,
  revisarIntercambio,
} from '../../api/rondas'
import BotonConfirmar from '../../componentes/BotonConfirmar.vue'
import BotonImprimir from '../../componentes/BotonImprimir.vue'
import EncabezadoImpresion from '../../componentes/EncabezadoImpresion.vue'
import { usarEscMientras } from '../../composables/teclaEsc'
import { usarTorneoActual } from '../../composables/torneoActual'
import type { CodigoResultado, JugadorMesa, PartidaMesa, RondasTorneo } from '../../tipos/Rondas'
import { puntos } from '../../utilidades/formatos'

/**
 * Pestaña "Rondas": las mesas de cada ronda, los resultados (se guardan al hacer clic), cerrar la
 * ronda, emparejar la siguiente (suizo) y el editor manual de emparejamientos.
 */
const props = defineProps<{ id: string }>()
const { torneo, recargar } = usarTorneoActual()

const datos = ref<RondasTorneo | null>(null)
const numero = ref(0) // la ronda que se está viendo
const errores = ref<string[]>([])
const ocupado = ref(false)

const ronda = computed(() => datos.value?.rondas.find((r) => r.numero === numero.value) ?? null)
/**
 * Una fila por mesa. En los sistemas "doble" la mesa tiene dos partidas (ida y vuelta) entre los
 * mismos jugadores: se muestran una vez, con los dos resultados uno debajo del otro.
 * El "jugador A" es el de blancas en la ida; los resultados se leen siempre como A – B.
 */
interface Mesa {
  mesa: number
  a: JugadorMesa
  b: JugadorMesa | null // null = bye
  juegos: { partida: PartidaMesa; etiqueta: string; aBlancas: boolean }[]
}
const mesas = computed<Mesa[]>(() => {
  const lista: Mesa[] = []
  for (const p of ronda.value?.partidas ?? []) {
    const existente = lista.find((m) => m.mesa === p.mesa)
    if (!existente) {
      lista.push({ mesa: p.mesa, a: p.blancas, b: p.negras, juegos: [] })
    }
    const m = existente ?? lista[lista.length - 1]
    if (p.negras === null && m.juegos.length > 0) continue // el bye de la vuelta repite el de la ida
    const vuelta = p.juego === 2
    m.juegos.push({ partida: p, etiqueta: vuelta ? 'Vuelta' : 'Ida', aBlancas: !vuelta })
  }
  return lista
})
const enCurso = computed(() => datos.value?.estadoCodigo === 'EN_CURSO')
const esUltima = computed(() => numero.value >= (datos.value?.totalRondas ?? 0))
// Rondas que todavía no existen (suizo): se muestran como botones punteados y desactivados
const futuras = computed(() => {
  const d = datos.value
  if (!d) return []
  const hechas = d.rondas.length
  return Array.from({ length: Math.max(0, d.totalRondas - hechas) }, (_, i) => hechas + i + 1)
})

/** La ronda que conviene ver: la primera sin cerrar o, si todas están cerradas, la última */
function rondaEnJuego(d: RondasTorneo): number {
  return d.rondas.find((r) => !r.cerrada)?.numero ?? d.rondas[d.rondas.length - 1]?.numero ?? 0
}

/**
 * Hace una acción que devuelve las rondas actualizadas. Si cambia el estado del torneo
 * (por ejemplo, al cerrar la última ronda) recarga la cabecera.
 */
async function hacer(accion: () => Promise<RondasTorneo>, irALaRondaEnJuego = false) {
  errores.value = []
  ocupado.value = true
  try {
    const antes = datos.value?.estadoCodigo
    datos.value = await accion()
    if (irALaRondaEnJuego) numero.value = rondaEnJuego(datos.value)
    if (datos.value.estadoCodigo !== antes) await recargar()
  } catch (e) {
    errores.value = e instanceof ErrorApi ? e.errores : [(e as Error).message]
  } finally {
    ocupado.value = false
  }
}

onMounted(() => hacer(() => obtenerRondas(props.id), true))

// ---- resultados
// Los botones se leen como A – B (en los sistemas simples, A = blancas). En la vuelta A lleva negras,
// así que al guardar se "voltea": 1-0 para A en la vuelta es GANAN_NEGRAS.
const BOTONES: { codigo: CodigoResultado; texto: string }[] = [
  { codigo: 'GANAN_BLANCAS', texto: '1-0' },
  { codigo: 'TABLAS', texto: '½-½' },
  { codigo: 'GANAN_NEGRAS', texto: '0-1' },
]
// Los resultados sin jugar van en un menú aparte para no llenar la fila de botones
const sinJugar = computed<{ codigo: CodigoResultado; texto: string }[]>(() => {
  const [a, b] = datos.value?.doble ? ['A', 'B'] : ['blancas', 'negras']
  return [
    { codigo: 'INCOMPARECENCIA_NEGRAS', texto: `+/− faltó ${b}` },
    { codigo: 'INCOMPARECENCIA_BLANCAS', texto: `−/+ faltó ${a}` },
    { codigo: 'DOBLE_INCOMPARECENCIA', texto: '−/− faltaron ambos' },
  ]
})
const TEXTO: Record<CodigoResultado, string> = {
  GANAN_BLANCAS: '1-0',
  TABLAS: '½-½',
  GANAN_NEGRAS: '0-1',
  INCOMPARECENCIA_NEGRAS: '+/−',
  INCOMPARECENCIA_BLANCAS: '−/+',
  DOBLE_INCOMPARECENCIA: '−/−',
  BYE: 'bye',
}
const VOLTEADO: Record<CodigoResultado, CodigoResultado> = {
  GANAN_BLANCAS: 'GANAN_NEGRAS',
  GANAN_NEGRAS: 'GANAN_BLANCAS',
  INCOMPARECENCIA_NEGRAS: 'INCOMPARECENCIA_BLANCAS',
  INCOMPARECENCIA_BLANCAS: 'INCOMPARECENCIA_NEGRAS',
  TABLAS: 'TABLAS',
  DOBLE_INCOMPARECENCIA: 'DOBLE_INCOMPARECENCIA',
  BYE: 'BYE',
}
/** Blancas/negras ↔ A/B: la misma función sirve de ida y de vuelta */
const desdeA = (c: CodigoResultado | null, aBlancas: boolean) => (c === null || aBlancas ? c : VOLTEADO[c])
const esSinJugar = (c: CodigoResultado | null) => sinJugar.value.some((s) => s.codigo === c)

/**
 * Clic en un resultado (escrito como A – B). Ronda abierta: se guarda de una; clic en el que ya está
 * marcado lo borra. Corrigiendo una ronda cerrada: primero se pide confirmar.
 */
function marcar(j: Mesa['juegos'][number], mesa: Mesa, codigoA: CodigoResultado | null) {
  const p = j.partida
  const actualA = desdeA(p.resultado, j.aBlancas)
  if (corrigiendo.value) {
    if (codigoA === null || codigoA === actualA) return
    porCorregir.value = { partida: p, mesa, etiqueta: j.etiqueta, antes: actualA, despues: codigoA, real: desdeA(codigoA, j.aBlancas)! }
    return
  }
  const nuevoA = actualA === codigoA ? null : codigoA
  hacer(() => registrarResultado(props.id, p.id, desdeA(nuevoA, j.aBlancas)))
}

const sePuedeMarcar = computed(() => enCurso.value && ronda.value !== null && !ronda.value.cerrada)
/** Muestra los botones: ronda abierta, o una cerrada que se está corrigiendo */
const conBotones = computed(() => (sePuedeMarcar.value || corrigiendo.value) && !editando.value)

// ---- corregir un resultado de una ronda ya cerrada (se anotó mal)
const corrigiendo = ref(false)
const porCorregir = ref<{
  partida: PartidaMesa
  mesa: Mesa
  etiqueta: string
  antes: CodigoResultado | null
  despues: CodigoResultado
  real: CodigoResultado
} | null>(null)
const corregido = ref('')
const sePuedeCorregir = computed(
  () => ronda.value !== null && ronda.value.cerrada && datos.value !== null && datos.value.estadoCodigo !== 'BORRADOR',
)

function alternarCorreccion() {
  corrigiendo.value = !corrigiendo.value
  porCorregir.value = null
  corregido.value = ''
}

async function confirmarCorreccion() {
  const c = porCorregir.value!
  await hacer(() => corregirResultado(props.id, c.partida.id, c.real))
  if (errores.value.length === 0) {
    corregido.value = `Mesa ${c.mesa.mesa}${datos.value?.doble ? ` (${c.etiqueta.toLowerCase()})` : ''}: quedó ${TEXTO[c.despues]}.`
    corrigiendo.value = false
  }
  porCorregir.value = null
}

// ---- cerrar / emparejar
const textoCerrar = computed(() => {
  if (!datos.value) return ''
  if (esUltima.value) return `Cerrar ronda ${numero.value} y terminar el torneo`
  if (!datos.value.roundRobin) return `Cerrar ronda ${numero.value} y emparejar la ${numero.value + 1}`
  return `Cerrar ronda ${numero.value}`
})

/** En suizo, cerrar y emparejar la siguiente van juntos (como en el prototipo) */
function cerrar() {
  const n = numero.value
  const emparejarDespues = !datos.value!.roundRobin && !esUltima.value
  hacer(async () => {
    const cerradas = await cerrarRonda(props.id, n)
    return emparejarDespues ? emparejarSiguiente(props.id) : cerradas
  }, true)
}

function emparejar() {
  hacer(() => emparejarSiguiente(props.id), true)
}

// ---- editor manual: elegir dos jugadores, revisar avisos e intercambiar
const editando = ref(false)
const primero = ref<JugadorMesa | null>(null)
const segundo = ref<JugadorMesa | null>(null)
const avisos = ref<string[]>([])

function alternarEditor() {
  editando.value = !editando.value
  cancelarCambio()
}

function cancelarCambio() {
  primero.value = null
  segundo.value = null
  avisos.value = []
}

async function elegir(j: JugadorMesa) {
  if (!editando.value || segundo.value) return
  if (!primero.value) {
    primero.value = j
    return
  }
  if (primero.value.id === j.id) {
    primero.value = null // clic otra vez en el mismo: se suelta
    return
  }
  segundo.value = j
  try {
    avisos.value = await revisarIntercambio(props.id, numero.value, primero.value.id, j.id)
  } catch (e) {
    errores.value = e instanceof ErrorApi ? e.errores : [(e as Error).message]
    cancelarCambio()
  }
}

async function confirmarCambio() {
  const a = primero.value!.id
  const b = segundo.value!.id
  await hacer(() => intercambiar(props.id, numero.value, a, b))
  cancelarCambio()
}

// Esc termina de editar emparejamientos o de corregir
usarEscMientras(editando, alternarEditor)
usarEscMientras(corrigiendo, alternarCorreccion)

// ---- byes del árbitro: cambiar lo que vale un bye, quitarlo o dar uno a quien llegó tarde
const sePuedenTocarByes = computed(() => sePuedeMarcar.value && !editando.value && !datos.value?.roundRobin)

/** Lo que vale el bye de una mesa (en los dobles, la suma de sus dos partidas) */
function valorBye(m: Mesa): number {
  return (ronda.value?.partidas ?? [])
    .filter((p) => p.mesa === m.mesa && p.negras === null)
    .reduce((suma, p) => suma + (p.valorBye ?? 0), 0)
}
const byeDelArbitro = (m: Mesa) => m.juegos[0]?.partida.byeDelArbitro ?? false

/** Valores para elegir: de 0 a lo que da ganar la ronda, de medio en medio */
const valoresBye = computed(() => {
  const lista: number[] = []
  for (let v = 0; v <= (datos.value?.maximoBye ?? 1) + 1e-9; v += 0.5) lista.push(v)
  return lista
})

function cambiarValorBye(m: Mesa, valor: string) {
  hacer(() => cambiarBye(props.id, m.juegos[0].partida.id, Number(valor)))
}

function quitarElBye(m: Mesa) {
  hacer(() => quitarBye(props.id, m.juegos[0].partida.id))
}

/**
 * «+ Agregar bye»: el árbitro le da un bye, con el valor que quiera, a un inscrito que no tenga
 * partida en la ronda (llegó después del emparejamiento, o se le quitó el bye).
 */
const dandoBye = ref(false)
const jugadorBye = ref<number | null>(null)
const valorNuevoBye = ref(1)
usarEscMientras(dandoBye, () => (dandoBye.value = false))

/**
 * Puntos que se le pueden dar: hasta lo que tendría tras esta ronda si las hubiera ganado todas
 * (a quien llegó tarde se le pueden reconocer también las rondas que se perdió).
 */
const valoresDarBye = computed(() => {
  const j = ronda.value?.sinPartida.find((x) => x.id === jugadorBye.value)
  const tope = (datos.value?.maximoBye ?? 1) * numero.value - (j?.puntos ?? 0)
  const lista: number[] = []
  for (let v = 0; v <= tope + 1e-9; v += 0.5) lista.push(v)
  return lista
})
watch(valoresDarBye, (lista) => {
  if (!lista.includes(valorNuevoBye.value)) valorNuevoBye.value = lista[lista.length - 1] ?? 0
})

function abrirDarBye() {
  jugadorBye.value = ronda.value?.sinPartida[0]?.id ?? null
  const lista = valoresDarBye.value
  valorNuevoBye.value = Math.min(datos.value?.victoria ?? 1, lista[lista.length - 1] ?? 0)
  dandoBye.value = true
}

async function confirmarBye() {
  if (jugadorBye.value === null) return
  const id = jugadorBye.value
  await hacer(() => darBye(props.id, numero.value, id, valorNuevoBye.value))
  if (errores.value.length === 0) dandoBye.value = false
}

const elegido = (j: JugadorMesa | null) => j !== null && (primero.value?.id === j.id || segundo.value?.id === j.id)
</script>

<template>
  <ul v-if="errores.length > 0" class="aviso error" role="alert">
    <li v-for="e in errores" :key="e">{{ e }}</li>
  </ul>

  <section v-if="torneo?.estadoCodigo === 'BORRADOR'" class="tarjeta vacio">
    <p>El torneo todavía no ha empezado.</p>
    <RouterLink :to="`/torneos/${id}/inscritos`" class="boton boton-primario">Ir a Inscritos para iniciarlo</RouterLink>
  </section>

  <template v-else-if="datos && ronda">
    <EncabezadoImpresion
      :titulo="torneo?.nombre ?? 'Rondas'"
      :subtitulo="`Ronda ${numero} de ${datos.totalRondas} · ${ronda.cerrada ? 'resultados' : 'emparejamientos'}`"
    />

    <!-- ======== barra: rondas y acciones ======== -->
    <div class="barra no-imprimir">
      <div class="selector" role="group" aria-label="Rondas">
        <button
          v-for="r in datos.rondas"
          :key="r.numero"
          type="button"
          class="chip"
          :class="{ activa: r.numero === numero, abierta: !r.cerrada }"
          :aria-pressed="r.numero === numero"
          :title="r.cerrada ? 'Cerrada' : `${r.pendientes} resultados pendientes`"
          @click="((numero = r.numero), (editando = false), cancelarCambio(), (corrigiendo = false), (porCorregir = null))"
        >
          R{{ r.numero }}
        </button>
        <button v-for="f in futuras" :key="f" type="button" class="chip futura" disabled>R{{ f }}</button>
      </div>
      <div class="acciones">
        <button
          v-if="ronda.editable"
          type="button"
          class="boton boton-neutro pequeno"
          :class="{ activo: editando }"
          @click="alternarEditor"
        >
          {{ editando ? 'Terminar de editar' : 'Editar emparejamientos' }}
        </button>
        <button
          v-if="sePuedeCorregir"
          type="button"
          class="boton boton-neutro pequeno"
          :class="{ activo: corrigiendo }"
          @click="alternarCorreccion"
        >
          {{ corrigiendo ? 'Terminar de corregir' : 'Corregir un resultado' }}
        </button>
        <!-- Impresa sirve para pegar en la sala: con los resultados en blanco para anotarlos -->
        <BotonImprimir v-if="!editando && !corrigiendo" />
      </div>
    </div>

    <!-- ======== editor manual ======== -->
    <div v-if="editando" class="aviso editor no-imprimir" role="status">
      <template v-if="!segundo">
        <strong>Editor de emparejamientos.</strong>
        {{ primero ? `Elegiste a ${primero.nombre}. Ahora elige con quién cambia de lugar.` : 'Haz clic en dos jugadores para que cambien de lugar (mesa y color).' }}
      </template>
      <template v-else>
        <p>
          <strong>{{ primero!.nombre }}</strong> ↔ <strong>{{ segundo.nombre }}</strong>
        </p>
        <ul v-if="avisos.length > 0" class="avisos">
          <li v-for="a in avisos" :key="a">⚠ {{ a }}</li>
        </ul>
        <p v-else class="suave">El cambio cumple las reglas (sin revanchas ni byes repetidos).</p>
        <div class="botones">
          <button type="button" class="boton boton-neutro pequeno" @click="cancelarCambio">Cancelar</button>
          <button type="button" class="boton boton-primario pequeno" :disabled="ocupado" @click="confirmarCambio">
            {{ avisos.length > 0 ? 'Intercambiar de todos modos' : 'Intercambiar' }}
          </button>
        </div>
      </template>
    </div>

    <!-- ======== corregir un resultado de una ronda cerrada ======== -->
    <p v-if="corregido" class="aviso corregido no-imprimir" role="status">✓ Resultado corregido. {{ corregido }}</p>
    <div v-if="corrigiendo" class="aviso editor no-imprimir" role="status">
      <template v-if="!porCorregir">
        <strong>Corregir un resultado.</strong> Haz clic en el resultado correcto de la partida que se anotó mal.
      </template>
      <template v-else>
        <p>
          Mesa {{ porCorregir.mesa.mesa }}<template v-if="datos.doble"> ({{ porCorregir.etiqueta.toLowerCase() }})</template>:
          <strong>{{ porCorregir.mesa.a.nombre }}</strong> – <strong>{{ porCorregir.mesa.b?.nombre }}</strong>
          pasa de <strong>{{ porCorregir.antes ? TEXTO[porCorregir.antes] : '—' }}</strong> a
          <strong>{{ TEXTO[porCorregir.despues] }}</strong>.
        </p>
        <ul class="notas">
          <li>La clasificación se recalcula sola.</li>
          <li v-if="!datos.roundRobin && !esUltima">Las rondas que ya se emparejaron no cambian.</li>
          <li v-if="datos.estadoCodigo === 'ELO_APLICADO'">
            El Elo ya se aplicó: a los dos jugadores se les suma o resta solo la diferencia.
          </li>
        </ul>
        <div class="botones">
          <button type="button" class="boton boton-neutro pequeno" @click="porCorregir = null">Cancelar</button>
          <button type="button" class="boton boton-primario pequeno" :disabled="ocupado" @click="confirmarCorreccion">
            Sí, corregir
          </button>
        </div>
      </template>
    </div>

    <!-- ======== mesas ======== -->
    <section class="tarjeta mesas" :aria-label="`Emparejamientos de la ronda ${numero}`">
      <div class="tabla-contenedor">
        <table>
          <thead>
            <tr>
              <th class="col-mesa">Mesa</th>
              <th class="der">{{ datos.doble ? 'Jugador A (blancas en la ida)' : 'Blancas' }}</th>
              <th class="centro col-resultado">{{ datos.doble ? 'Resultado (A – B)' : 'Resultado' }}</th>
              <th>{{ datos.doble ? 'Jugador B' : 'Negras' }}</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="m in mesas"
              :key="m.mesa"
              :class="{ pendiente: m.b && !ronda.cerrada && m.juegos.some((j) => !j.partida.resultado) }"
            >
              <td class="col-mesa">{{ m.mesa }}</td>

              <td class="der">
                <component
                  :is="editando ? 'button' : 'span'"
                  :type="editando ? 'button' : undefined"
                  class="jugador"
                  :class="{ elegible: editando, elegido: elegido(m.a) }"
                  @click="elegir(m.a)"
                >
                  <strong :class="{ retirado: m.a.retirado }">{{ m.a.nombre }}</strong>
                  <span class="suave datos">({{ puntos(m.a.puntos) }}) {{ m.a.elo ?? 'SR' }}</span>
                </component>
              </td>

              <td class="centro">
                <div v-if="!m.b" class="celda-bye">
                  <span class="bye">
                    {{ byeDelArbitro(m) ? 'Bye del árbitro' : 'Descansa (bye)' }} ·
                    <strong>{{ puntos(valorBye(m)) }}</strong>
                  </span>
                  <span v-if="sePuedenTocarByes" class="controles-bye no-imprimir">
                    <select
                      :value="valorBye(m)"
                      :disabled="ocupado"
                      aria-label="Cuánto vale el bye"
                      title="Cuánto vale el bye"
                      @change="cambiarValorBye(m, ($event.target as HTMLSelectElement).value)"
                    >
                      <option v-for="v in valoresBye" :key="v" :value="v">vale {{ puntos(v) }}</option>
                    </select>
                    <BotonConfirmar
                      texto="Quitar"
                      pregunta="¿Quitar el bye?"
                      confirmar="Sí, quitar"
                      clase="boton-neutro pequeno"
                      :deshabilitado="ocupado"
                      @confirmado="quitarElBye(m)"
                    />
                  </span>
                </div>
                <div v-else class="juegos">
                  <div v-for="j in m.juegos" :key="j.partida.id" class="juego">
                    <small v-if="datos.doble" class="etiqueta-juego">{{ j.etiqueta }}</small>
                    <div v-if="conBotones" class="resultados">
                      <button
                        v-for="b in BOTONES"
                        :key="b.codigo"
                        type="button"
                        class="resultado"
                        :class="{
                          marcado: desdeA(j.partida.resultado, j.aBlancas) === b.codigo,
                          propuesto: porCorregir?.partida.id === j.partida.id && porCorregir.despues === b.codigo,
                        }"
                        :aria-pressed="desdeA(j.partida.resultado, j.aBlancas) === b.codigo"
                        :disabled="ocupado"
                        @click="marcar(j, m, b.codigo)"
                      >
                        {{ b.texto }}
                      </button>
                      <select
                        class="otro"
                        :class="{ marcado: esSinJugar(desdeA(j.partida.resultado, j.aBlancas)) }"
                        :value="esSinJugar(desdeA(j.partida.resultado, j.aBlancas)) ? desdeA(j.partida.resultado, j.aBlancas) : ''"
                        :disabled="ocupado"
                        aria-label="Resultado sin jugar"
                        @change="marcar(j, m, (($event.target as HTMLSelectElement).value || null) as CodigoResultado | null)"
                      >
                        <option value="">Sin jugar…</option>
                        <option v-for="o in sinJugar" :key="o.codigo" :value="o.codigo">{{ o.texto }}</option>
                      </select>
                      <!-- En el papel: el resultado, o una línea para anotarlo a mano -->
                      <strong class="solo-impresion">
                        {{ j.partida.resultado ? TEXTO[desdeA(j.partida.resultado, j.aBlancas)!] : '_______' }}
                      </strong>
                    </div>
                    <strong v-else class="fijo">
                      {{ j.partida.resultado ? TEXTO[desdeA(j.partida.resultado, j.aBlancas)!] : '—' }}
                    </strong>
                  </div>
                </div>
              </td>

              <td>
                <component
                  :is="editando ? 'button' : 'span'"
                  v-if="m.b"
                  :type="editando ? 'button' : undefined"
                  class="jugador"
                  :class="{ elegible: editando, elegido: elegido(m.b) }"
                  @click="elegir(m.b!)"
                >
                  <strong :class="{ retirado: m.b.retirado }">{{ m.b.nombre }}</strong>
                  <span class="suave datos">({{ puntos(m.b.puntos) }}) {{ m.b.elo ?? 'SR' }}</span>
                </component>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- ======== quienes no tienen partida en la ronda abierta (llegaron tarde) ======== -->
      <div v-if="sePuedenTocarByes" class="dar-bye no-imprimir">
        <button v-if="!dandoBye" type="button" class="boton boton-neutro" :disabled="ocupado" @click="abrirDarBye">
          + Agregar bye
          <span v-if="ronda.sinPartida.length > 0" class="cuenta">{{ ronda.sinPartida.length }} sin partida</span>
        </button>

        <div v-else class="sin-partida">
          <h3 class="titulo-seccion">Agregar bye en esta ronda ({{ numero }})</h3>
          <template v-if="ronda.sinPartida.length > 0">
            <p class="suave">
              Para inscritos que no tienen partida en esta ronda (llegaron después del emparejamiento o se les quitó
              el bye). Se le puede dar hasta lo que tendría si hubiera ganado todas las rondas hasta esta. Desde la
              próxima ronda se empareja normalmente.
            </p>
            <div class="fila-bye">
              <label>
                Jugador
                <select v-model.number="jugadorBye" :disabled="ocupado">
                  <option v-for="j in ronda.sinPartida" :key="j.id" :value="j.id">
                    {{ j.nombre }} ({{ puntos(j.puntos) }})
                  </option>
                </select>
              </label>
              <label>
                Puntos
                <select v-model.number="valorNuevoBye" :disabled="ocupado">
                  <option v-for="v in valoresDarBye" :key="v" :value="v">{{ puntos(v) }}</option>
                </select>
              </label>
              <button type="button" class="boton boton-neutro" :disabled="ocupado" @click="dandoBye = false">
                Cancelar
              </button>
              <button type="button" class="boton boton-primario" :disabled="ocupado" @click="confirmarBye">
                Dar bye
              </button>
            </div>
          </template>
          <template v-else>
            <p class="suave">
              Todos los inscritos tienen partida o bye en esta ronda. Para darle bye a alguien emparejado, primero
              edita los emparejamientos; a quien no está inscrito, agrégalo en Inscritos.
            </p>
            <button type="button" class="boton boton-neutro" @click="dandoBye = false">Cerrar</button>
          </template>
        </div>
      </div>

      <!-- ======== pie: progreso y cerrar ======== -->
      <div class="pie no-imprimir">
        <div v-if="!ronda.cerrada">
          <strong>{{ ronda.partidasConRival - ronda.pendientes }} de {{ ronda.partidasConRival }}</strong>
          <span class="suave"> resultados registrados · se guardan al hacer clic</span>
        </div>
        <div v-else class="suave">Ronda cerrada.</div>

        <BotonConfirmar
          v-if="enCurso && !ronda.cerrada"
          :texto="textoCerrar"
          :pregunta="esUltima ? '¿Terminar el torneo? Ya no se podrán cambiar resultados.' : '¿Cerrar la ronda? Sus resultados quedan fijos.'"
          confirmar="Sí, cerrar"
          :deshabilitado="ocupado || ronda.pendientes > 0"
          @confirmado="cerrar"
        />
        <button v-else-if="datos.faltaEmparejar" type="button" class="boton boton-primario" :disabled="ocupado" @click="emparejar">
          Emparejar ronda {{ datos.rondas.length + 1 }}
        </button>
        <RouterLink
          v-else-if="datos.estadoCodigo === 'FINALIZADO' || datos.estadoCodigo === 'ELO_APLICADO'"
          :to="`/torneos/${id}/elo`"
          class="boton boton-primario"
        >
          Torneo terminado: ver Cierre y Elo
        </RouterLink>
      </div>
    </section>
  </template>

  <p v-else-if="!errores.length" class="suave">Cargando…</p>
</template>

<style scoped src="../../estilos/vistas/rondas.css"></style>

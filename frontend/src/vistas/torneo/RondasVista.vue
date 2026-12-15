<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { ErrorApi } from '../../api/cliente'
import {
  cerrarRonda,
  emparejarSiguiente,
  intercambiar,
  obtenerRondas,
  registrarResultado,
  revisarIntercambio,
} from '../../api/rondas'
import BotonConfirmar from '../../componentes/BotonConfirmar.vue'
import BotonImprimir from '../../componentes/BotonImprimir.vue'
import EncabezadoImpresion from '../../componentes/EncabezadoImpresion.vue'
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
// En los sistemas "doble" el bye viene dos veces (ida y vuelta): se muestra una sola fila
const filas = computed(() => ronda.value?.partidas.filter((p) => p.negras !== null || p.juego === 1) ?? [])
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
const BOTONES: { codigo: CodigoResultado; texto: string }[] = [
  { codigo: 'GANAN_BLANCAS', texto: '1-0' },
  { codigo: 'TABLAS', texto: '½-½' },
  { codigo: 'GANAN_NEGRAS', texto: '0-1' },
]
// Los resultados sin jugar van en un menú aparte para no llenar la fila de botones
const SIN_JUGAR: { codigo: CodigoResultado; texto: string }[] = [
  { codigo: 'INCOMPARECENCIA_NEGRAS', texto: '+/− faltó negras' },
  { codigo: 'INCOMPARECENCIA_BLANCAS', texto: '−/+ faltó blancas' },
  { codigo: 'DOBLE_INCOMPARECENCIA', texto: '−/− faltaron ambos' },
]
const esSinJugar = (c: CodigoResultado | null) => SIN_JUGAR.some((s) => s.codigo === c)

/** Clic en un resultado: lo guarda; clic en el que ya está marcado: lo borra */
function marcar(p: PartidaMesa, codigo: CodigoResultado | null) {
  const nuevo = p.resultado === codigo ? null : codigo
  hacer(() => registrarResultado(props.id, p.id, nuevo))
}

const sePuedeMarcar = computed(() => enCurso.value && ronda.value !== null && !ronda.value.cerrada)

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
          @click="((numero = r.numero), (editando = false), cancelarCambio())"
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
        <!-- Impresa sirve para pegar en la sala: con los resultados en blanco para anotarlos -->
        <BotonImprimir v-if="!editando" />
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

    <!-- ======== mesas ======== -->
    <section class="tarjeta mesas" :aria-label="`Emparejamientos de la ronda ${numero}`">
      <div class="tabla-contenedor">
        <table>
          <thead>
            <tr>
              <th class="col-mesa">Mesa</th>
              <th class="der">Blancas</th>
              <th class="centro col-resultado">Resultado</th>
              <th>Negras</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="p in filas"
              :key="p.id"
              :class="{ pendiente: p.negras && !p.resultado && !ronda.cerrada, vuelta: p.juego === 2 }"
            >
              <td class="col-mesa">
                {{ p.juego === 1 ? p.mesa : '' }}
                <small v-if="datos.doble && p.negras" class="suave">{{ p.juego === 1 ? 'ida' : 'vuelta' }}</small>
              </td>

              <td class="der">
                <component
                  :is="editando ? 'button' : 'span'"
                  :type="editando ? 'button' : undefined"
                  class="jugador"
                  :class="{ elegible: editando, elegido: elegido(p.blancas) }"
                  @click="elegir(p.blancas)"
                >
                  <strong :class="{ retirado: p.blancas.retirado }">{{ p.blancas.nombre }}</strong>
                  <span class="suave datos">({{ puntos(p.blancas.puntos) }}) {{ p.blancas.elo ?? 'SR' }}</span>
                </component>
              </td>

              <td class="centro">
                <span v-if="!p.negras" class="bye">Descansa (bye)</span>
                <div v-else-if="sePuedeMarcar && !editando" class="resultados">
                  <button
                    v-for="b in BOTONES"
                    :key="b.codigo"
                    type="button"
                    class="resultado"
                    :class="{ marcado: p.resultado === b.codigo }"
                    :aria-pressed="p.resultado === b.codigo"
                    :disabled="ocupado"
                    @click="marcar(p, b.codigo)"
                  >
                    {{ b.texto }}
                  </button>
                  <select
                    class="otro"
                    :class="{ marcado: esSinJugar(p.resultado) }"
                    :value="esSinJugar(p.resultado) ? p.resultado : ''"
                    :disabled="ocupado"
                    aria-label="Resultado sin jugar"
                    @change="marcar(p, (($event.target as HTMLSelectElement).value || null) as CodigoResultado | null)"
                  >
                    <option value="">Sin jugar…</option>
                    <option v-for="s in SIN_JUGAR" :key="s.codigo" :value="s.codigo">{{ s.texto }}</option>
                  </select>
                  <!-- En el papel: el resultado, o una línea para anotarlo a mano -->
                  <strong class="solo-impresion">{{ p.resultadoTexto ?? '_______' }}</strong>
                </div>
                <strong v-else class="fijo">{{ p.resultadoTexto ?? '—' }}</strong>
              </td>

              <td>
                <component
                  :is="editando ? 'button' : 'span'"
                  v-if="p.negras"
                  :type="editando ? 'button' : undefined"
                  class="jugador"
                  :class="{ elegible: editando, elegido: elegido(p.negras) }"
                  @click="elegir(p.negras!)"
                >
                  <strong :class="{ retirado: p.negras.retirado }">{{ p.negras.nombre }}</strong>
                  <span class="suave datos">({{ puntos(p.negras.puntos) }}) {{ p.negras.elo ?? 'SR' }}</span>
                </component>
              </td>
            </tr>
          </tbody>
        </table>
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

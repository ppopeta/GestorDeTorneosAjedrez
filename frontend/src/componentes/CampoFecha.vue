<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'

/**
 * Campo de fecha con calendario propio. La ventana de la app (WebView de JavaFX) no trae el
 * calendario del navegador: un <input type="date"> se vuelve un campo de texto y lo que se escribe
 * a mano (03/04/2010) no llega en el formato que espera Java.
 *
 * - Se ve y se escribe como dd/mm/aaaa; el valor (v-model) es ISO: "2010-04-03", o "" si está vacío.
 * - El botón abre un calendario como el de Google o el iPhone: al tocar «Diciembre 2026» se ven los
 *   años en cuadrícula, luego los meses y luego los días (para una fecha de nacimiento no hay que
 *   pasar mes por mes). Esc o un clic afuera lo cierran sin cerrar la pantalla de atrás.
 */
const props = withDefaults(
  defineProps<{
    modelValue: string
    min?: string // ISO; antes de esto no se puede elegir
    max?: string // ISO
    anioDesde?: number // primer año de la lista (por defecto, hace 100 años)
    anioHasta?: number // último año de la lista (por defecto, el próximo)
    requerido?: boolean
    id?: string
  }>(),
  { min: '', max: '', anioDesde: 0, anioHasta: 0, requerido: false, id: undefined },
)
const emit = defineEmits<{ 'update:modelValue': [valor: string] }>()

const MESES_CORTOS = ['Ene', 'Feb', 'Mar', 'Abr', 'May', 'Jun', 'Jul', 'Ago', 'Sep', 'Oct', 'Nov', 'Dic']
const MESES = [
  'Enero', 'Febrero', 'Marzo', 'Abril', 'Mayo', 'Junio',
  'Julio', 'Agosto', 'Septiembre', 'Octubre', 'Noviembre', 'Diciembre',
]
const DIAS = ['Lu', 'Ma', 'Mi', 'Ju', 'Vi', 'Sá', 'Do']

// ---------------------------------------------------------------- conversiones

const dos = (n: number) => String(n).padStart(2, '0')
const aIso = (a: number, m: number, d: number) => `${a}-${dos(m + 1)}-${dos(d)}` // m: 0 = enero

/** "2010-04-03" → "03/04/2010" */
function aTexto(iso: string): string {
  const p = /^(\d{4})-(\d{2})-(\d{2})$/.exec(iso)
  return p ? `${p[3]}/${p[2]}/${p[1]}` : ''
}

/** Lo que se escribió (3/4/2010, 03-04-2010, 3.4.10, 2010-04-03) → ISO, o null si no es una fecha */
function leer(texto: string): string | null {
  const t = texto.trim()
  let a: number, m: number, d: number
  const iso = /^(\d{4})-(\d{1,2})-(\d{1,2})$/.exec(t)
  const dma = /^(\d{1,2})[/.\- ](\d{1,2})[/.\- ](\d{2}|\d{4})$/.exec(t)
  if (iso) {
    ;[a, m, d] = [Number(iso[1]), Number(iso[2]), Number(iso[3])]
  } else if (dma) {
    ;[d, m, a] = [Number(dma[1]), Number(dma[2]), Number(dma[3])]
    if (dma[3].length === 2) {
      // 2 cifras: 10 → 2010; 85 → 1985 (lo que quede en el futuro se toma del siglo pasado)
      const hoy = new Date().getFullYear()
      a += 2000
      if (a > hoy + 1) a -= 100
    }
  } else {
    return null
  }
  const f = new Date(a, m - 1, d)
  if (f.getFullYear() !== a || f.getMonth() !== m - 1 || f.getDate() !== d) return null // 31/02
  return aIso(a, m - 1, d)
}

const hoyIso = (() => {
  const h = new Date()
  return aIso(h.getFullYear(), h.getMonth(), h.getDate())
})()

// ---------------------------------------------------------------- el campo de texto

const texto = ref(aTexto(props.modelValue))
const invalido = ref(false)
watch(
  () => props.modelValue,
  (v) => {
    if (leer(texto.value) !== v) texto.value = aTexto(v) // no pisar lo que se está escribiendo
    invalido.value = false
  },
)

function alEscribir() {
  const t = texto.value.trim()
  if (t === '') {
    invalido.value = false
    emit('update:modelValue', '')
    return
  }
  const iso = leer(t)
  if (iso) {
    invalido.value = false
    emit('update:modelValue', iso)
  }
}

/** Al salir del campo: se muestra bien escrita, o se marca en rojo si no es una fecha */
function alSalir() {
  const t = texto.value.trim()
  if (t === '') return
  const iso = leer(t)
  invalido.value = iso === null
  if (iso) texto.value = aTexto(iso)
}

// ---------------------------------------------------------------- el calendario

const abierto = ref(false)
const raiz = ref<HTMLElement | null>(null)
// Si el campo está cerca del borde derecho o de abajo de la ventana, el calendario se abre hacia el otro lado
const haciaIzquierda = ref(false)
const haciaArriba = ref(false)
const mes = ref(0)
const anio = ref(2000)
// Qué se ve en el calendario: los días del mes, la cuadrícula de años o la de meses
const vista = ref<'dias' | 'anios' | 'meses'>('dias')
const rejillaAnios = ref<HTMLElement | null>(null)

const anios = computed(() => {
  const actual = new Date().getFullYear()
  const desde = props.anioDesde || actual - 100
  const hasta = props.anioHasta || actual + 1
  const lista: number[] = []
  for (let a = desde; a <= hasta; a++) lista.push(a)
  if (!lista.includes(anio.value)) lista.push(anio.value) // una fecha fuera del rango no se pierde
  return lista.sort((x, y) => x - y)
})

const anioElegido = computed(() => (props.modelValue ? Number(props.modelValue.slice(0, 4)) : null))
const mesElegido = computed(() =>
  props.modelValue && anioElegido.value === anio.value ? Number(props.modelValue.slice(5, 7)) - 1 : null,
)
const anioActual = new Date().getFullYear()

/** Un año o un mes entero fuera de min/max no se puede elegir */
const anioFuera = (a: number) =>
  (props.min !== '' && `${a}-12-31` < props.min) || (props.max !== '' && `${a}-01-01` > props.max)
const mesFuera = (m: number) =>
  (props.min !== '' && aIso(anio.value, m, new Date(anio.value, m + 1, 0).getDate()) < props.min) ||
  (props.max !== '' && aIso(anio.value, m, 1) > props.max)

/** «Diciembre 2026 ▾»: de los días pasa a los años; de los años o los meses, vuelve a los días */
function alternarVista() {
  if (vista.value === 'dias') verAnios()
  else vista.value = 'dias'
}

function verAnios() {
  vista.value = 'anios'
  // que el año que se está viendo quede en el centro de la cuadrícula
  nextTick(() => {
    const caja = rejillaAnios.value
    const elegido = caja?.querySelector<HTMLElement>('.anio.actual-vista')
    if (caja && elegido) {
      caja.scrollTop = elegido.offsetTop - caja.clientHeight / 2 + elegido.clientHeight / 2
      elegido.focus()
    }
  })
}

function elegirAnio(a: number) {
  anio.value = a
  vista.value = 'meses'
}

function elegirMes(m: number) {
  mes.value = m
  vista.value = 'dias'
}

/** Las casillas del mes: null = hueco antes del día 1 (la semana empieza el lunes) */
const casillas = computed(() => {
  const primero = new Date(anio.value, mes.value, 1).getDay() // 0 = domingo
  const huecos = (primero + 6) % 7
  const dias = new Date(anio.value, mes.value + 1, 0).getDate()
  const lista: (number | null)[] = Array(huecos).fill(null)
  for (let d = 1; d <= dias; d++) lista.push(d)
  return lista
})

function fueraDeRango(iso: string): boolean {
  return (props.min !== '' && iso < props.min) || (props.max !== '' && iso > props.max)
}

function abrir() {
  const base = props.modelValue || (props.max && props.max < hoyIso ? props.max : hoyIso)
  const [a, m] = base.split('-').map(Number)
  anio.value = a
  mes.value = m - 1
  vista.value = 'dias'
  const r = raiz.value?.getBoundingClientRect()
  haciaIzquierda.value = !!r && r.left + 300 > window.innerWidth
  haciaArriba.value = !!r && r.bottom + 360 > window.innerHeight && r.top > 360
  abierto.value = true
  document.addEventListener('mousedown', clicAfuera)
  nextTick(() => raiz.value?.querySelector<HTMLElement>('.dia.elegido, .dia.hoy, .dia')?.focus())
}

function cerrar() {
  abierto.value = false
  document.removeEventListener('mousedown', clicAfuera)
}

function clicAfuera(e: MouseEvent) {
  if (raiz.value && !raiz.value.contains(e.target as Node)) cerrar()
}
onBeforeUnmount(cerrar)

function moverMes(paso: number) {
  const f = new Date(anio.value, mes.value + paso, 1)
  anio.value = f.getFullYear()
  mes.value = f.getMonth()
}

function elegir(dia: number) {
  const iso = aIso(anio.value, mes.value, dia)
  if (fueraDeRango(iso)) return
  texto.value = aTexto(iso)
  invalido.value = false
  emit('update:modelValue', iso)
  cerrar()
}

function elegirHoy() {
  if (fueraDeRango(hoyIso)) return
  texto.value = aTexto(hoyIso)
  emit('update:modelValue', hoyIso)
  cerrar()
}

function borrar() {
  texto.value = ''
  invalido.value = false
  emit('update:modelValue', '')
  cerrar()
}

/** Con el calendario abierto, Esc lo cierra solo a él (stop: que no llegue a la pantalla, que también se cierra con Esc) */
function teclaEnCalendario(e: KeyboardEvent) {
  if (e.key === 'Escape' && abierto.value) {
    e.stopPropagation()
    if (vista.value !== 'dias') vista.value = 'dias' // primero vuelve a los días
    else cerrar()
  }
}

const valorDia = (d: number) => aIso(anio.value, mes.value, d)
</script>

<template>
  <div ref="raiz" class="campo-fecha" @keydown="teclaEnCalendario">
    <div class="entrada" :class="{ invalido }">
      <input
        :id="id"
        v-model="texto"
        placeholder="dd/mm/aaaa"
        inputmode="numeric"
        autocomplete="off"
        :required="requerido"
        :aria-invalid="invalido"
        @input="alEscribir"
        @blur="alSalir"
        @keydown.down.prevent="abrir"
      />
      <button
        type="button"
        class="abrir"
        :aria-expanded="abierto"
        aria-label="Abrir calendario"
        title="Elegir en el calendario"
        @click="abierto ? cerrar() : abrir()"
      >
        <svg viewBox="0 0 20 20" width="18" height="18" aria-hidden="true">
          <rect x="2.5" y="4" width="15" height="13.5" rx="2.5" fill="none" stroke="currentColor" stroke-width="1.6" />
          <path d="M2.5 8.5h15M6.5 2v4M13.5 2v4" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" />
          <rect x="6" y="11" width="3" height="3" rx="0.6" fill="currentColor" />
        </svg>
      </button>
    </div>
    <small v-if="invalido" class="error-fecha">Escribe la fecha como dd/mm/aaaa (por ejemplo 03/04/2010).</small>

    <div
      v-if="abierto"
      class="calendario"
      :class="{ 'hacia-izquierda': haciaIzquierda, 'hacia-arriba': haciaArriba }"
      role="dialog"
      aria-label="Calendario"
    >
      <div class="cabecera">
        <button
          type="button"
          class="titulo-mes"
          :aria-expanded="vista !== 'dias'"
          title="Elegir año y mes"
          @click="alternarVista"
        >
          {{ vista === 'anios' ? 'Año' : vista === 'meses' ? anio : `${MESES[mes]} ${anio}` }}
          <svg viewBox="0 0 12 12" width="12" height="12" aria-hidden="true" :class="{ girada: vista !== 'dias' }">
            <path d="M2.5 4.5 6 8l3.5-3.5" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" />
          </svg>
        </button>
        <template v-if="vista === 'dias'">
          <button type="button" class="flecha" aria-label="Mes anterior" @click="moverMes(-1)">‹</button>
          <button type="button" class="flecha" aria-label="Mes siguiente" @click="moverMes(1)">›</button>
        </template>
      </div>

      <!-- años en cuadrícula (como en Google): al elegir uno salen los meses -->
      <div v-if="vista === 'anios'" ref="rejillaAnios" class="anios">
        <button
          v-for="a in anios"
          :key="a"
          type="button"
          class="anio"
          :class="{ elegido: a === anioElegido, hoy: a === anioActual, 'actual-vista': a === anio }"
          :disabled="anioFuera(a)"
          @click="elegirAnio(a)"
        >
          {{ a }}
        </button>
      </div>

      <!-- meses del año elegido -->
      <div v-else-if="vista === 'meses'" class="meses">
        <button
          v-for="(nombre, i) in MESES_CORTOS"
          :key="nombre"
          type="button"
          class="mes"
          :class="{ elegido: i === mesElegido, 'actual-vista': i === mes }"
          :disabled="mesFuera(i)"
          @click="elegirMes(i)"
        >
          {{ nombre }}
        </button>
      </div>

      <template v-else>
        <div class="dias-semana">
          <span v-for="d in DIAS" :key="d">{{ d }}</span>
        </div>
        <div class="dias">
          <template v-for="(d, i) in casillas" :key="i">
            <span v-if="d === null" />
            <button
              v-else
              type="button"
              class="dia"
              :class="{ elegido: valorDia(d) === modelValue, hoy: valorDia(d) === hoyIso }"
              :disabled="fueraDeRango(valorDia(d))"
              @click="elegir(d)"
            >
              {{ d }}
            </button>
          </template>
        </div>
      </template>

      <div class="pie">
        <button type="button" class="enlace" @click="borrar">Borrar</button>
        <button type="button" class="enlace" :disabled="fueraDeRango(hoyIso)" @click="elegirHoy">Hoy</button>
      </div>
    </div>
  </div>
</template>

<style scoped src="../estilos/componentes/campo-fecha.css"></style>

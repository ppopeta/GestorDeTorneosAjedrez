<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { ErrorApi } from '../../api/cliente'
import { obtenerConfiguracion } from '../../api/configuracion'
import { actualizarTorneo, crearTorneo, obtenerOpcionesTorneo, obtenerTorneo } from '../../api/torneos'
import CampoFecha from '../../componentes/CampoFecha.vue'
import { usarEsc } from '../../composables/teclaEsc'
import type { RitmosPorDefecto } from '../../tipos/Configuracion'
import type { OpcionesTorneo, TorneoFormulario } from '../../tipos/Torneo'
import { hoyIso } from '../../utilidades/formatos'

/**
 * Crear (/torneos/nuevo, sin id) o editar (/torneos/:id/editar) un torneo.
 */
const props = defineProps<{ id?: string }>()
const router = useRouter()
const editando = computed(() => props.id !== undefined)

const opciones = ref<OpcionesTorneo | null>(null)
const editable = ref(true) // false si el torneo ya empezó
const errores = ref<string[]>([])
const guardando = ref(false)

usarEsc(() => router.push('/torneos')) // Esc = Cancelar

// Valores iniciales de un torneo nuevo
const datos = reactive<TorneoFormulario>({
  nombre: '',
  lugar: '',
  fechaInicio: hoyIso(),
  fechaFin: '',
  sistema: 'SUIZO',
  modalidad: 'RAPIDO',
  ritmo: '15+10',
  rondas: 7,
  valederoElo: true,
  victoria: 1,
  tablas: 0.5,
  derrota: 0,
  bye: 1,
  desempates: [],
})

// ---- ritmo: el de la modalidad, como está en Configuración (blitz 3+2, rápido 15+10, clásico 45+30)
const ritmos = ref<RitmosPorDefecto>({ clasico: '45+30', rapido: '15+10', blitz: '3+2' })
let cargado = false // los cambios de modalidad al cargar un torneo no tocan su ritmo
const ritmoDe = (modalidad: string) => ritmos.value[modalidad.toLowerCase() as keyof RitmosPorDefecto] ?? ''

/** Al cambiar de modalidad se pone su ritmo, si el que había era el de la otra modalidad (o vacío) */
watch(
  () => datos.modalidad,
  (nueva, anterior) => {
    if (cargado && datos.ritmo.trim() === '' || datos.ritmo === ritmoDe(anterior)) datos.ritmo = ritmoDe(nueva)
  },
)

// ---- sistema
const DESCRIPCIONES: Record<string, string> = {
  SUIZO: 'Rivales de puntaje similar en cada ronda. Ideal para 10 o más jugadores.',
  DOBLE_SUIZO: 'Cada emparejamiento se juega a dos partidas, una con cada color.',
  ROUND_ROBIN: 'Todos contra todos. Ideal para grupos de 4 a 12 jugadores.',
  DOBLE_ROUND_ROBIN: 'Todos contra todos dos veces, alternando colores.',
}
const sistemaElegido = computed(() => opciones.value?.sistemas.find((s) => s.codigo === datos.sistema))
const esRoundRobin = computed(() => sistemaElegido.value?.roundRobin ?? false)

/** Al cambiar de sistema se sugieren sus desempates (los de suizo no sirven en round robin y viceversa) */
function elegirSistema(codigo: string) {
  if (!editable.value) return
  const antes = esRoundRobin.value
  datos.sistema = codigo
  if (esRoundRobin.value !== antes || datos.desempates.length === 0) {
    datos.desempates = [...sistemaElegido.value!.porDefecto]
  }
}

// ---- puntuación: dos atajos y la opción de escribirla a mano
const PUNTUACIONES = [
  { nombre: 'Clásica 1 · ½ · 0', victoria: 1, tablas: 0.5, derrota: 0, bye: 1 },
  { nombre: 'Infantil 3 · 2 · 1', victoria: 3, tablas: 2, derrota: 1, bye: 3 },
]
function usarPuntuacion(p: (typeof PUNTUACIONES)[number]) {
  Object.assign(datos, { victoria: p.victoria, tablas: p.tablas, derrota: p.derrota, bye: p.bye })
}
function esPuntuacion(p: (typeof PUNTUACIONES)[number]) {
  return datos.victoria === p.victoria && datos.tablas === p.tablas && datos.derrota === p.derrota && datos.bye === p.bye
}

// ---- desempates
const nombreDesempate = (codigo: string) => opciones.value?.desempates.find((d) => d.codigo === codigo)?.nombre ?? codigo
// Los que todavía no están en la lista, para "+ Agregar"
const disponibles = computed(() => opciones.value?.desempates.filter((d) => !datos.desempates.includes(d.codigo)) ?? [])
const aAgregar = ref('')

/** Intercambia el desempate i con el de al lado (−1 = subir, +1 = bajar) */
function mover(i: number, paso: -1 | 1) {
  const j = i + paso
  if (j < 0 || j >= datos.desempates.length) return
  const lista = datos.desempates
  ;[lista[i], lista[j]] = [lista[j], lista[i]]
}
function quitar(i: number) {
  datos.desempates.splice(i, 1)
}
function agregar() {
  if (aAgregar.value) datos.desempates.push(aAgregar.value)
  aAgregar.value = ''
}

// ---- cargar y guardar
onMounted(async () => {
  try {
    opciones.value = await obtenerOpcionesTorneo()
    if (props.id) {
      const t = await obtenerTorneo(props.id)
      Object.assign(datos, t.datos, { lugar: t.datos.lugar ?? '', fechaFin: t.datos.fechaFin ?? '', ritmo: t.datos.ritmo ?? '' })
      editable.value = t.editable
    } else {
      datos.desempates = [...sistemaElegido.value!.porDefecto]
      ritmos.value = (await obtenerConfiguracion()).ritmos
      datos.ritmo = ritmoDe(datos.modalidad)
    }
  } catch (e) {
    errores.value = [(e as Error).message]
  }
  await nextTick()
  cargado = true
})

async function guardar() {
  errores.value = []
  guardando.value = true
  try {
    if (props.id) await actualizarTorneo(props.id, datos)
    else {
      // recién creado: lo siguiente es inscribir a los jugadores
      const nuevo = await crearTorneo(datos)
      router.push(`/torneos/${nuevo.id}/inscritos`)
      return
    }
    router.push('/torneos')
  } catch (e) {
    errores.value = e instanceof ErrorApi ? e.errores : [(e as Error).message]
  } finally {
    guardando.value = false
  }
}
</script>

<template>
  <div>
    <RouterLink to="/torneos" class="volver">← Torneos</RouterLink>
    <h1 class="titulo">{{ editando ? 'Editar torneo' : 'Nuevo torneo' }}</h1>
  </div>

  <form v-if="opciones" class="formulario" @submit.prevent="guardar">
    <p v-if="!editable" class="aviso info">
      El torneo ya empezó: el sistema, la modalidad, la puntuación y si es valedero quedan fijos.
    </p>

    <!-- ======== datos generales ======== -->
    <section class="tarjeta">
      <h2 class="titulo-seccion">Datos generales</h2>
      <div class="fila">
        <label class="campo ancho">
          Nombre *
          <input v-model="datos.nombre" required maxlength="100" placeholder="Abierto Juvenil Diciembre 2026" />
        </label>
        <label class="campo">
          Lugar
          <input v-model="datos.lugar" placeholder="Sede del club" />
        </label>
      </div>
      <div class="fila">
        <div class="campo">
          <label for="fecha-inicio">Fecha de inicio *</label>
          <CampoFecha id="fecha-inicio" v-model="datos.fechaInicio" requerido :anio-desde="2020" />
        </div>
        <div class="campo">
          <label for="fecha-fin">Fecha de fin</label>
          <CampoFecha id="fecha-fin" v-model="datos.fechaFin" :min="datos.fechaInicio" :anio-desde="2020" />
        </div>
      </div>
    </section>

    <div class="columnas">
      <!-- ======== sistema y reglas ======== -->
      <section class="tarjeta reglas">
        <h2 class="titulo-seccion">Sistema de juego</h2>
        <div class="sistemas">
          <button
            v-for="s in opciones.sistemas"
            :key="s.codigo"
            type="button"
            class="sistema"
            :class="{ elegido: s.codigo === datos.sistema }"
            :aria-pressed="s.codigo === datos.sistema"
            :disabled="!editable"
            @click="elegirSistema(s.codigo)"
          >
            <strong>{{ s.nombre }}</strong>
            <span>{{ DESCRIPCIONES[s.codigo] ?? '' }}</span>
          </button>
        </div>

        <div class="fila">
          <label class="campo">
            Número de rondas
            <input
              v-if="!esRoundRobin"
              v-model.number="datos.rondas"
              type="number"
              min="1"
              :max="opciones.maxRondasSuizo"
              required
            />
            <input v-else value="Automático" disabled />
            <small>{{ esRoundRobin ? 'Se calcula al iniciar según los jugadores' : `Entre 1 y ${opciones.maxRondasSuizo}` }}</small>
          </label>
          <label class="campo">
            Modalidad
            <select v-model="datos.modalidad" :disabled="!editable">
              <option v-for="m in opciones.modalidades" :key="m.codigo" :value="m.codigo">{{ m.nombre }}</option>
            </select>
          </label>
          <label class="campo">
            Ritmo de juego
            <input v-model="datos.ritmo" :placeholder="ritmoDe(datos.modalidad)" />
            <small>Minutos + segundos por jugada (por defecto en Configuración)</small>
          </label>
        </div>

        <label class="casilla">
          <input v-model="datos.valederoElo" type="checkbox" :disabled="!editable" />
          <span>
            <strong>Valedero para el Elo del club</strong>
            <small>Al cerrar el torneo se calcula y guarda el cambio de Elo de cada jugador.</small>
          </span>
        </label>

        <fieldset class="puntuacion" :disabled="!editable">
          <legend class="titulo-seccion">Puntuación</legend>
          <div class="atajos">
            <button
              v-for="p in PUNTUACIONES"
              :key="p.nombre"
              type="button"
              class="atajo"
              :class="{ elegido: esPuntuacion(p) }"
              @click="usarPuntuacion(p)"
            >
              {{ p.nombre }}
            </button>
          </div>
          <div class="fila">
            <label class="campo">Victoria <input v-model.number="datos.victoria" type="number" step="0.5" min="0" /></label>
            <label class="campo">Tablas <input v-model.number="datos.tablas" type="number" step="0.5" min="0" /></label>
            <label class="campo">Derrota <input v-model.number="datos.derrota" type="number" step="0.5" min="0" /></label>
            <label class="campo">Bye automático <input v-model.number="datos.bye" type="number" step="0.5" min="0" /></label>
          </div>
        </fieldset>
      </section>

      <!-- ======== desempates ======== -->
      <section class="tarjeta desempates">
        <h2 class="titulo-seccion">Desempates (en orden)</h2>
        <p class="ayuda">Se aplican de arriba hacia abajo cuando dos jugadores empatan en puntos.</p>
        <ol>
          <li v-for="(d, i) in datos.desempates" :key="d">
            <span class="n">{{ i + 1 }}</span>
            <span class="nombre">{{ nombreDesempate(d) }}</span>
            <button type="button" class="mini" aria-label="Subir" :disabled="i === 0" @click="mover(i, -1)">↑</button>
            <button
              type="button"
              class="mini"
              aria-label="Bajar"
              :disabled="i === datos.desempates.length - 1"
              @click="mover(i, 1)"
            >
              ↓
            </button>
            <button type="button" class="mini" aria-label="Quitar" @click="quitar(i)">✕</button>
          </li>
        </ol>
        <div v-if="disponibles.length > 0" class="agregar">
          <select v-model="aAgregar" aria-label="Desempate para agregar">
            <option value="">Elegir desempate…</option>
            <option v-for="d in disponibles" :key="d.codigo" :value="d.codigo">{{ d.nombre }}</option>
          </select>
          <button type="button" class="boton boton-neutro" :disabled="!aAgregar" @click="agregar">+ Agregar</button>
        </div>
      </section>
    </div>

    <ul v-if="errores.length > 0" class="aviso error" role="alert">
      <li v-for="e in errores" :key="e">{{ e }}</li>
    </ul>

    <div class="botones">
      <RouterLink to="/torneos" class="boton boton-neutro">Cancelar</RouterLink>
      <button type="submit" class="boton boton-primario" :disabled="guardando">
        {{ guardando ? 'Guardando…' : editando ? 'Guardar cambios' : 'Crear torneo' }}
      </button>
    </div>
  </form>

  <ul v-else-if="errores.length > 0" class="aviso error" role="alert">
    <li v-for="e in errores" :key="e">{{ e }}</li>
  </ul>
  <p v-else class="suave">Cargando…</p>
</template>

<style scoped src="../../estilos/vistas/torneo-formulario.css"></style>
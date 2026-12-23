<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ErrorApi } from '../../api/cliente'
import { obtenerConfiguracion } from '../../api/configuracion'
import {
  entrarTarde,
  inscribir,
  listarDisponibles,
  listarInscritos,
  marcarPresente,
  marcarTodos,
  quitarInscrito,
  reincorporarJugador,
  retirarJugador,
} from '../../api/inscripciones'
import { iniciarTorneo, obtenerRondas } from '../../api/rondas'
import BotonConfirmar from '../../componentes/BotonConfirmar.vue'
import FormularioJugador from '../../componentes/FormularioJugador.vue'
import { usarTorneoActual } from '../../composables/torneoActual'
import type { JugadorDetalle, JugadorResumen } from '../../tipos/Jugador'
import type { Inscrito } from '../../tipos/Torneo'
import { puntos } from '../../utilidades/formatos'
import { normalizar } from '../../utilidades/texto'

/**
 * Pestaña "Inscritos": quién juega, quién llegó (asistencia), inscribir a más jugadores e iniciar
 * el torneo. Con el torneo en curso: retirar y reincorporar jugadores (también sirve para «pausar» a
 * alguien) y, en el suizo, agregar a quien llegó tarde.
 */
const props = defineProps<{ id: string }>()
const { torneo, recargar } = usarTorneoActual()
const router = useRouter()

const inscritos = ref<Inscrito[]>([])
const disponibles = ref<JugadorResumen[]>([])
const errores = ref<string[]>([])
const ocupado = ref(false) // mientras una acción está en camino, los botones se desactivan

// Solo en borrador se inscribe, se quita y se marca asistencia; en curso se retira y reincorpora
const enBorrador = computed(() => torneo.value?.estadoCodigo === 'BORRADOR')
const enCurso = computed(() => torneo.value?.estadoCodigo === 'EN_CURSO')
const presentes = computed(() => inscritos.value.filter((i) => i.presente).length)
const ausentes = computed(() => inscritos.value.length - presentes.value)
const aviso = ref('') // mensaje verde tras una acción (p. ej. al retirar)

// En un suizo en curso se puede agregar a quien llegó tarde (en round robin el calendario ya está hecho)
const esRoundRobin = computed(() => normalizar(torneo.value?.sistema).includes('round'))
const agregaTarde = computed(() => enCurso.value && !esRoundRobin.value)
const rondasCerradas = ref(0)
const maximoPorRonda = ref(1) // lo que da ganar una ronda (en los dobles, dos partidas)
const puntosTarde = ref(0) // los que se le dan por las rondas cerradas que se perdió
const valoresTarde = computed(() => {
  const lista: number[] = []
  for (let v = 0; v <= rondasCerradas.value * maximoPorRonda.value + 1e-9; v += 0.5) lista.push(v)
  return lista
})

async function cargar() {
  inscritos.value = await listarInscritos(props.id)
  disponibles.value = enBorrador.value || agregaTarde.value ? await listarDisponibles(props.id) : []
  if (agregaTarde.value) {
    const r = await obtenerRondas(props.id)
    rondasCerradas.value = r.rondas.filter((x) => x.cerrada).length
    maximoPorRonda.value = r.maximoBye
  }
}

/**
 * Hace una acción que devuelve la lista nueva de inscritos, muestra los errores si los hay
 * y actualiza la cabecera ("Inscritos (n)") y los disponibles.
 */
async function hacer(accion: () => Promise<Inscrito[]>, cambiaElNumero = false) {
  errores.value = []
  ocupado.value = true
  try {
    inscritos.value = await accion()
    if (cambiaElNumero) {
      disponibles.value = await listarDisponibles(props.id)
      await recargar()
    }
  } catch (e) {
    errores.value = e instanceof ErrorApi ? e.errores : [(e as Error).message]
  } finally {
    ocupado.value = false
  }
}

// ---- iniciar el torneo
const sortear = ref(false)

async function iniciar() {
  errores.value = []
  ocupado.value = true
  try {
    await iniciarTorneo(props.id, sortear.value)
    await recargar() // la cabecera pasa a "En curso"
    router.push(`/torneos/${props.id}/rondas`)
  } catch (e) {
    errores.value = e instanceof ErrorApi ? e.errores : [(e as Error).message]
  } finally {
    ocupado.value = false
  }
}

// ---- retiros (torneo en curso)
async function retirar(jugadorId: number, nombre: string) {
  errores.value = []
  aviso.value = ''
  ocupado.value = true
  try {
    const r = await retirarJugador(props.id, jugadorId)
    inscritos.value = r.inscritos
    aviso.value =
      r.partidasPerdidas === 0
        ? `${nombre} quedó retirado.`
        : `${nombre} quedó retirado. Se le dieron por perdidas ${r.partidasPerdidas} partidas pendientes.`
  } catch (e) {
    errores.value = e instanceof ErrorApi ? e.errores : [(e as Error).message]
  } finally {
    ocupado.value = false
  }
}

async function reincorporar(jugadorId: number, nombre: string) {
  errores.value = []
  aviso.value = ''
  ocupado.value = true
  try {
    inscritos.value = (await reincorporarJugador(props.id, jugadorId)).inscritos
    aviso.value = `${nombre} vuelve al torneo. Si tenía partidas dadas por perdidas en la ronda en juego, corrígelas en Rondas.`
  } catch (e) {
    errores.value = e instanceof ErrorApi ? e.errores : [(e as Error).message]
  } finally {
    ocupado.value = false
  }
}

// ---- agregar a quien llegó tarde (suizo en curso)
async function agregarTarde(j: { id: number; nombre: string }) {
  errores.value = []
  aviso.value = ''
  ocupado.value = true
  try {
    inscritos.value = await entrarTarde(props.id, j.id, puntosTarde.value)
    disponibles.value = await listarDisponibles(props.id)
    await recargar()
    const conPuntos = puntosTarde.value > 0 ? ` con ${puntos(puntosTarde.value)} por las rondas que se perdió` : ''
    aviso.value =
      `${j.nombre} entró al torneo${conPuntos}. Se empareja desde la próxima ronda; ` +
      'si alcanza a jugar la ronda en juego, dale un bye en Rondas.'
    puntosTarde.value = 0
  } catch (e) {
    errores.value = e instanceof ErrorApi ? e.errores : [(e as Error).message]
  } finally {
    ocupado.value = false
  }
}

// ---- jugador que todavía no existe: se crea aquí mismo y queda inscrito (o agregado, si ya empezó)
const creando = ref(false)

async function alCrearJugador(ficha: JugadorDetalle) {
  creando.value = false
  busqueda.value = ''
  if (enBorrador.value) {
    await hacer(() => inscribir(props.id, ficha.id), true)
    if (errores.value.length === 0) aviso.value = `${ficha.nombre} quedó creado e inscrito.`
  } else {
    await agregarTarde(ficha)
  }
}

// ---- buscador de jugadores para inscribir
const busqueda = ref('')
/** El Elo en la modalidad del torneo ("Rápido" → j.rapido) */
function eloEnModalidad(j: JugadorResumen): number | null {
  const m = normalizar(torneo.value?.modalidad)
  if (m.startsWith('clas')) return j.clasico
  if (m.startsWith('blitz')) return j.blitz
  return j.rapido
}
// ---- filtros del buscador: club, categoría, nivel y rango de Elo (en la modalidad del torneo)
const filtroClub = ref('')
const filtroCategoria = ref('')
const filtroNivel = ref('')
const eloDesde = ref<number | ''>('')
const eloHasta = ref<number | ''>('')
const ORDEN_CATEGORIAS = ['Sub-8', 'Sub-10', 'Sub-12', 'Sub-14', 'Sub-16', 'Sub-18', 'Libre']
const clubes = computed(() =>
  [...new Set(disponibles.value.map((j) => j.club ?? ''))].sort((a, b) => a.localeCompare(b, 'es')),
)
const categorias = computed(() => ORDEN_CATEGORIAS.filter((c) => disponibles.value.some((j) => j.categoria === c)))
// Niveles: los de Configuración (en su orden) y, por si acaso, cualquiera que tenga un jugador
const nivelesConfig = ref<string[]>([])
const niveles = computed(() => {
  const extra = disponibles.value.map((j) => j.nivel).filter((n): n is string => !!n && !nivelesConfig.value.includes(n))
  return [...nivelesConfig.value, ...new Set(extra)]
})
const hayFiltros = computed(
  () =>
    filtroClub.value !== '' ||
    filtroCategoria.value !== '' ||
    filtroNivel.value !== '' ||
    eloDesde.value !== '' ||
    eloHasta.value !== '',
)
function limpiarFiltros() {
  filtroClub.value = ''
  filtroCategoria.value = ''
  filtroNivel.value = ''
  eloDesde.value = ''
  eloHasta.value = ''
}

/** Todos los que cumplen la búsqueda y los filtros, de mayor a menor Elo */
const coinciden = computed(() => {
  const texto = normalizar(busqueda.value)
  return disponibles.value
    .filter(
      (j) =>
        texto === '' ||
        normalizar(j.nombre).includes(texto) ||
        normalizar(j.documento).includes(texto) ||
        normalizar(j.club).includes(texto),
    )
    .filter((j) => filtroClub.value === '' || (j.club ?? '') === filtroClub.value)
    .filter((j) => filtroCategoria.value === '' || j.categoria === filtroCategoria.value)
    .filter((j) => filtroNivel.value === '' || (filtroNivel.value === '-' ? !j.nivel : j.nivel === filtroNivel.value))
    .filter((j) => {
      if (eloDesde.value === '' && eloHasta.value === '') return true
      const e = eloEnModalidad(j)
      return e !== null && (eloDesde.value === '' || e >= eloDesde.value) && (eloHasta.value === '' || e <= eloHasta.value)
    })
    .sort((a, b) => (eloEnModalidad(b) ?? -1) - (eloEnModalidad(a) ?? -1))
})
// Sin buscar ni filtrar se ven los 8 más fuertes; al buscar o filtrar, todos los que coinciden
const resultados = computed(() =>
  busqueda.value.trim() !== '' || hayFiltros.value ? coinciden.value : coinciden.value.slice(0, 8),
)

/** Inscribe de una vez a todos los que muestra el filtro (p. ej. toda la Sub-10 del club) */
async function inscribirTodos() {
  const lista = [...coinciden.value]
  for (const j of lista) {
    await hacer(() => inscribir(props.id, j.id))
    if (errores.value.length > 0) break
  }
  disponibles.value = await listarDisponibles(props.id)
  await recargar()
  if (errores.value.length === 0) aviso.value = `Se inscribieron ${lista.length} jugadores.`
}

onMounted(async () => {
  try {
    await cargar()
    nivelesConfig.value = (await obtenerConfiguracion()).niveles
  } catch (e) {
    errores.value = [(e as Error).message]
  }
})
</script>

<template>
  <ul v-if="errores.length > 0" class="aviso error" role="alert">
    <li v-for="e in errores" :key="e">{{ e }}</li>
  </ul>
  <p v-if="aviso" class="aviso ok" role="status">{{ aviso }}</p>

  <!-- ======== iniciar ======== -->
  <section v-if="enBorrador && inscritos.length > 0" class="tarjeta iniciar" aria-labelledby="titulo-iniciar">
    <div>
      <h2 id="titulo-iniciar" class="titulo-seccion">Iniciar torneo</h2>
      <p class="suave">
        Se jugará con <strong>{{ presentes }}</strong> {{ presentes === 1 ? 'jugador presente' : 'jugadores presentes' }}.
        <template v-if="ausentes > 0">
          {{ ausentes }} sin marcar {{ ausentes === 1 ? 'saldrá' : 'saldrán' }} del torneo.
        </template>
      </p>
      <label class="casilla">
        <input v-model="sortear" type="checkbox" />
        Sortear los números de salida (si no, se ordenan por Elo)
      </label>
    </div>
    <BotonConfirmar
      texto="Iniciar torneo"
      :pregunta="`¿Iniciar con ${presentes} jugadores?`"
      confirmar="Sí, iniciar"
      :deshabilitado="ocupado || presentes < 2"
      @confirmado="iniciar"
    />
  </section>

  <div class="columnas">
    <!-- ======== inscritos ======== -->
    <section class="tarjeta lista" aria-labelledby="titulo-inscritos">
      <div class="cabecera-lista">
        <div>
          <h2 id="titulo-inscritos" class="titulo-seccion">Jugadores inscritos</h2>
          <p v-if="enBorrador" class="suave">{{ presentes }} de {{ inscritos.length }} presentes</p>
        </div>
        <div v-if="enBorrador && inscritos.length > 0" class="acciones">
          <button class="boton boton-neutro pequeno" :disabled="ocupado" @click="hacer(() => marcarTodos(id, true))">
            Todos presentes
          </button>
          <button class="boton boton-neutro pequeno" :disabled="ocupado" @click="hacer(() => marcarTodos(id, false))">
            Ninguno
          </button>
        </div>
      </div>

      <p v-if="enBorrador" class="ayuda">
        Marca la asistencia el día del torneo: al iniciar, los que no estén presentes salen del torneo.
      </p>
      <p v-if="enCurso" class="ayuda">
        Retirar da por perdidas sus partidas pendientes y ya no se le empareja. Para <strong>pausar</strong> a
        alguien (falta a una ronda y vuelve), retíralo y después dale «Reincorporar»: se le empareja desde la
        siguiente ronda.
      </p>

      <p v-if="inscritos.length === 0" class="suave">Todavía no hay jugadores inscritos.</p>
      <div v-else class="tabla-contenedor">
        <table>
          <thead>
            <tr>
              <th class="num">N.º</th>
              <th>Jugador</th>
              <th>Club</th>
              <th>Cat.</th>
              <th class="num">Elo</th>
              <th>{{ enBorrador ? 'Presente' : '' }}</th>
              <th v-if="enBorrador"><span class="solo-lector">Quitar</span></th>
              <th v-if="enCurso"><span class="solo-lector">Retiro</span></th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="i in inscritos"
              :key="i.jugadorId"
              :class="{ ausente: (enBorrador && !i.presente) || i.retirado }"
            >
              <td class="num">{{ i.numero ?? '—' }}</td>
              <td class="nombre">{{ i.nombre }}</td>
              <td class="suave">{{ i.club ?? '—' }}</td>
              <td class="cat">{{ i.categoria }}</td>
              <td class="num">{{ i.elo ?? '—' }}</td>
              <td>
                <input
                  v-if="enBorrador"
                  type="checkbox"
                  :checked="i.presente"
                  :disabled="ocupado"
                  :aria-label="`${i.nombre} presente`"
                  @change="hacer(() => marcarPresente(id, i.jugadorId, !i.presente))"
                />
                <span v-else-if="i.retirado" class="pildora">Retirado</span>
              </td>
              <td v-if="enBorrador">
                <button
                  class="quitar"
                  :disabled="ocupado"
                  :aria-label="`Quitar a ${i.nombre}`"
                  title="Quitar del torneo"
                  @click="hacer(() => quitarInscrito(id, i.jugadorId), true)"
                >
                  ✕
                </button>
              </td>
              <td v-if="enCurso" class="retiro">
                <button
                  v-if="i.retirado"
                  class="boton boton-neutro pequeno"
                  :disabled="ocupado"
                  @click="reincorporar(i.jugadorId, i.nombre)"
                >
                  Reincorporar
                </button>
                <BotonConfirmar
                  v-else
                  texto="Retirar o pausar"
                  :pregunta="`¿Retirar a ${i.nombre}?`"
                  confirmar="Retirar"
                  clase="boton-neutro pequeno"
                  :deshabilitado="ocupado"
                  @confirmado="retirar(i.jugadorId, i.nombre)"
                />
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <!-- ======== inscribir (borrador) o agregar a quien llegó tarde (suizo en curso) ======== -->
    <aside v-if="enBorrador || agregaTarde" class="tarjeta agregar" aria-labelledby="titulo-inscribir">
      <h2 v-show="!creando" id="titulo-inscribir" class="titulo-seccion">{{ enBorrador ? 'Inscribir jugadores' : 'Agregar bye a jugadores nuevos' }}</h2>

      <div v-if="agregaTarde" class="tarde">
        <p class="suave">
          Entra con el siguiente número de salida y se empareja desde la próxima ronda. También sirve para quien
          se marcó ausente al iniciar.
        </p>
        <label v-if="rondasCerradas > 0">
          Puntos por {{ rondasCerradas === 1 ? 'la ronda que se perdió' : `las ${rondasCerradas} rondas que se perdió` }}
          <select v-model.number="puntosTarde">
            <option v-for="v in valoresTarde" :key="v" :value="v">{{ puntos(v) }}</option>
          </select>
        </label>
      </div>
      <!-- Jugador nuevo (no está en la lista de jugadores): se crea aquí sin ir a la pantalla Jugadores -->
      <FormularioJugador v-if="creando" :jugador="null" @guardado="alCrearJugador" @cancelar="creando = false" />
      <template v-else>
        <div class="buscar-o-crear">
          <input v-model="busqueda" type="search" placeholder="Buscar jugador" title="Por nombre, documento o club" aria-label="Buscar jugador" />
          <button type="button" class="boton boton-neutro pequeno" :disabled="ocupado" @click="creando = true">
            + Jugador nuevo
          </button>
        </div>
        <div v-if="disponibles.length > 0" class="filtros">
          <label>
            Club
            <select v-model="filtroClub">
              <option value="">Todos</option>
              <option v-for="c in clubes" :key="c" :value="c">{{ c || 'Sin club' }}</option>
            </select>
          </label>
          <label>
            Categoría
            <select v-model="filtroCategoria">
              <option value="">Todas</option>
              <option v-for="c in categorias" :key="c" :value="c">{{ c }}</option>
            </select>
          </label>
          <label>
            Nivel
            <select v-model="filtroNivel">
              <option value="">Todos</option>
              <option v-for="n in niveles" :key="n" :value="n">{{ n }}</option>
              <option value="-">Sin nivel</option>
            </select>
          </label>
          <div class="rango">
            <span id="elo-inscribir">Elo {{ torneo?.modalidad?.toLowerCase() }}</span>
            <div role="group" aria-labelledby="elo-inscribir">
              <input v-model.number="eloDesde" type="number" min="0" max="3000" step="50" placeholder="mín." aria-label="Elo desde" />
              <span>–</span>
              <input v-model.number="eloHasta" type="number" min="0" max="3000" step="50" placeholder="máx." aria-label="Elo hasta" />
            </div>
          </div>
        </div>
        <div v-if="disponibles.length > 0" class="resumen-filtro">
          <span class="suave">
            <template v-if="busqueda.trim() !== '' || hayFiltros">
              {{ coinciden.length }} {{ coinciden.length === 1 ? 'coincide' : 'coinciden' }}
            </template>
            <template v-else>Los 8 de mayor Elo · busca o filtra para ver más</template>
          </span>
          <button v-if="hayFiltros" type="button" class="enlace" @click="limpiarFiltros">Quitar filtros</button>
          <BotonConfirmar
            v-if="enBorrador && hayFiltros && coinciden.length > 1"
            :texto="`+ Inscribir los ${coinciden.length}`"
            :pregunta="`¿Inscribir a los ${coinciden.length}?`"
            confirmar="Sí, inscribir"
            clase="boton-secundario pequeno"
            :deshabilitado="ocupado"
            @confirmado="inscribirTodos"
          />
        </div>
        <p v-if="disponibles.length === 0" class="suave">Todos los jugadores activos ya están inscritos.</p>
        <p v-else-if="resultados.length === 0" class="suave">Nadie coincide con la búsqueda.</p>
        <ul v-else class="resultados">
          <li v-for="j in resultados" :key="j.id">
            <div>
              <strong>{{ j.nombre }}</strong>
              <span class="suave">{{ j.club ?? 'Sin club' }} · {{ j.categoria }}<template v-if="j.nivel"> · Nivel {{ j.nivel }}</template></span>
            </div>
            <span class="elo">{{ eloEnModalidad(j) ?? 'Sin rating' }}</span>
            <button
              v-if="enBorrador"
              class="boton boton-secundario pequeno"
              :disabled="ocupado"
              @click="hacer(() => inscribir(id, j.id), true)"
            >
              + Inscribir
            </button>
            <BotonConfirmar
              v-else
              texto="+ Agregar"
              :pregunta="`¿Agregar con ${puntos(puntosTarde)} ${puntosTarde === 1 ? 'punto' : 'puntos'}?`"
              confirmar="Sí, agregar"
              clase="boton-secundario pequeno"
              :deshabilitado="ocupado"
              @confirmado="agregarTarde(j)"
            />
          </li>
        </ul>
      </template>
    </aside>
  </div>
</template>

<style scoped src="../../estilos/vistas/inscritos.css"></style>
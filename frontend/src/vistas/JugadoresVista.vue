<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ErrorApi } from '../api/cliente'
import { cambiarActivo, eliminarJugador, importarJugadores, listarJugadores, obtenerJugador } from '../api/jugadores'
import BotonConfirmar from '../componentes/BotonConfirmar.vue'
import GraficaElo from '../componentes/GraficaElo.vue'
import FormularioJugador from '../componentes/FormularioJugador.vue'
import ResumenImportacion from '../componentes/ResumenImportacion.vue'
import type { ResultadoImportacion } from '../tipos/Importacion'
import type { JugadorDetalle, JugadorResumen, ModalidadCodigo } from '../tipos/Jugador'
import { descargarPlantillaJugadores } from '../utilidades/escritorio'
import { mesAnio, puntos, variacion } from '../utilidades/formatos'
import { normalizar } from '../utilidades/texto'

// useRoute() se llama aquí arriba (no dentro de onMounted después de un await: ahí Vue ya no sabe de qué componente es)
const ruta = useRoute()

const jugadores = ref<JugadorResumen[]>([])
const error = ref('')
const cargando = ref(true)

// ---- filtros
const busqueda = ref('')
const categoria = ref('') // '' = todas
const nivel = ref('') // '' = todos; '-' = sin nivel
const eloDesde = ref<number | ''>('') // '' = sin límite
const eloHasta = ref<number | ''>('')
const modalidad = ref<ModalidadCodigo>('RAPIDO')
const verInactivos = ref(false) // los desactivados no salen, salvo que se pida (para reactivarlos)

async function cargarLista() {
  jugadores.value = await listarJugadores(verInactivos.value)
}
watch(verInactivos, cargarLista)

const MODALIDADES: { codigo: ModalidadCodigo; texto: string }[] = [
  { codigo: 'CLASICO', texto: 'Clásico' },
  { codigo: 'RAPIDO', texto: 'Rápido' },
  { codigo: 'BLITZ', texto: 'Blitz' },
]

/** El Elo del jugador en la modalidad elegida: RAPIDO → j.rapido */
function elo(j: JugadorResumen): number | null {
  return j[modalidad.value.toLowerCase() as 'clasico' | 'rapido' | 'blitz']
}

// Las categorías que existen entre los jugadores, en el orden en que aparecen las edades
const ORDEN_CATEGORIAS = ['Sub-8', 'Sub-10', 'Sub-12', 'Sub-14', 'Sub-16', 'Sub-18', 'Libre']
const categorias = computed(() =>
  ORDEN_CATEGORIAS.filter((c) => jugadores.value.some((j) => j.categoria === c)),
)

// Los niveles que tienen los jugadores (A, B, C… los define el árbitro en Configuración)
const niveles = computed(() =>
  [...new Set(jugadores.value.map((j) => j.nivel).filter((n): n is string => !!n))].sort((a, b) =>
    a.localeCompare(b, 'es', { numeric: true }),
  ),
)
const hayNiveles = computed(() => niveles.value.length > 0)

/** Elo entre «desde» y «hasta» (en la modalidad elegida). Con un límite puesto, los sin rating no salen. */
function enRangoElo(j: JugadorResumen): boolean {
  if (eloDesde.value === '' && eloHasta.value === '') return true
  const e = elo(j)
  if (e === null) return false
  return (eloDesde.value === '' || e >= eloDesde.value) && (eloHasta.value === '' || e <= eloHasta.value)
}

const visibles = computed(() => {
  const texto = normalizar(busqueda.value)
  return jugadores.value
    .filter((j) => categoria.value === '' || j.categoria === categoria.value)
    .filter((j) => nivel.value === '' || (nivel.value === '-' ? !j.nivel : j.nivel === nivel.value))
    .filter(enRangoElo)
    .filter(
      (j) =>
        texto === '' ||
        normalizar(j.nombre).includes(texto) ||
        normalizar(j.documento).includes(texto) ||
        normalizar(j.club).includes(texto),
    )
    .sort((a, b) => {
      // Más Elo primero; los sin rating al final; empates por nombre
      const ea = elo(a) ?? -1
      const eb = elo(b) ?? -1
      return eb - ea || a.nombre.localeCompare(b.nombre)
    })
})

const activos = computed(() => jugadores.value.filter((j) => j.activo))
const sinRating = computed(() => activos.value.filter((j) => elo(j) === null).length)

// ---- ficha del jugador seleccionado
const seleccionado = ref<JugadorDetalle | null>(null)
const errorFicha = ref('')

// ---- qué muestra la columna derecha: la ficha o el formulario
const modo = ref<'ficha' | 'nuevo' | 'editar'>('ficha')

/** Al guardar: recarga la lista (el nombre o el Elo pudieron cambiar) y muestra la ficha guardada */
async function alGuardar(ficha: JugadorDetalle) {
  await cargarLista()
  seleccionado.value = ficha
  modo.value = 'ficha'
}

async function seleccionar(id: number) {
  try {
    errorFicha.value = ''
    errorAccion.value = ''
    avisoAccion.value = ''
    modo.value = 'ficha' // si estaba editando a otro, se cancela
    seleccionado.value = await obtenerJugador(id)
  } catch (e) {
    errorFicha.value = (e as Error).message
  }
}

// Historial solo de la modalidad elegida, del más antiguo al más reciente (así se dibuja)
const historialModalidad = computed(() =>
  (seleccionado.value?.historial ?? []).filter((h) => h.modalidadCodigo === modalidad.value).reverse(),
)
// Todos sus torneos de la modalidad: el Elo antes del primero y el Elo después de cada uno
const valoresGrafica = computed(() => {
  const h = historialModalidad.value
  if (h.length === 0) return []
  return [h[0].eloAntes ?? h[0].eloDespues, ...h.map((r) => r.eloDespues)]
})
const ultimosTorneos = computed(() => historialModalidad.value.slice(-3).reverse())
const nombreModalidad = computed(() => MODALIDADES.find((m) => m.codigo === modalidad.value)!.texto)

// ---- importar desde CSV (la plantilla se descarga con el botón "Plantilla CSV")
const importacion = ref<{ resultado: ResultadoImportacion; archivo: string } | null>(null)
const erroresImportacion = ref<string[]>([])
const importando = ref(false)

async function importar(evento: Event) {
  const input = evento.target as HTMLInputElement
  const archivo = input.files?.[0]
  input.value = '' // así se puede volver a elegir el mismo archivo después de corregirlo
  if (!archivo) return
  importacion.value = null
  erroresImportacion.value = []
  importando.value = true
  try {
    const resultado = await importarJugadores(archivo)
    importacion.value = { resultado, archivo: archivo.name }
    await cargarLista()
    if (!seleccionado.value && visibles.value.length > 0) await seleccionar(visibles.value[0].id)
  } catch (e) {
    erroresImportacion.value = e instanceof ErrorApi ? e.errores : [(e as Error).message]
  } finally {
    importando.value = false
  }
}

// ---- activar / eliminar desde la ficha
const errorAccion = ref('')
const avisoAccion = ref('')

async function activar(activo: boolean) {
  const j = seleccionado.value!
  errorAccion.value = ''
  try {
    seleccionado.value = await cambiarActivo(j.id, activo)
    await cargarLista()
  } catch (e) {
    errorAccion.value = e instanceof ErrorApi ? e.errores.join(' ') : (e as Error).message
  }
}

async function eliminar() {
  const j = seleccionado.value!
  errorAccion.value = ''
  try {
    await eliminarJugador(j.id)
    avisoAccion.value = `Se eliminó a ${j.nombre}.`
    seleccionado.value = null
    await cargarLista()
    if (visibles.value.length > 0) await seleccionar(visibles.value[0].id)
  } catch (e) {
    errorAccion.value = e instanceof ErrorApi ? e.errores.join(' ') : (e as Error).message
  }
}

onMounted(async () => {
  try {
    await cargarLista()
    // /jugadores?jugador=5 (p. ej. desde el Ranking) abre la ficha de ese jugador; si no, la del primero
    const pedido = Number(ruta.query.jugador)
    if (pedido) await seleccionar(pedido)
    else if (visibles.value.length > 0) await seleccionar(visibles.value[0].id)
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    cargando.value = false
  }
})
</script>

<template>
  <div class="encabezado">
    <div>
      <h1>Jugadores</h1>
      <p v-if="!cargando && !error">
        {{ activos.length }} activos · {{ sinRating }} sin rating en {{ nombreModalidad.toLowerCase() }}
      </p>
    </div>
    <div class="acciones">
      <button type="button" class="boton boton-neutro" @click="descargarPlantillaJugadores">Plantilla CSV</button>
      <!-- El input de archivo va escondido dentro de un label con aspecto de botón (como el logo) -->
      <label class="boton boton-neutro" :class="{ ocupado: importando }">
        {{ importando ? 'Importando…' : 'Importar CSV' }}
        <input type="file" accept=".csv,text/csv" class="solo-lector" :disabled="importando" @change="importar" />
      </label>
      <button class="boton boton-primario" :disabled="modo !== 'ficha'" @click="modo = 'nuevo'">+ Nuevo jugador</button>
    </div>
  </div>

  <ul v-if="erroresImportacion.length > 0" class="aviso-importacion" role="alert">
    <li v-for="e in erroresImportacion" :key="e">{{ e }}</li>
  </ul>
  <ResumenImportacion
    v-if="importacion"
    :resultado="importacion.resultado"
    :archivo="importacion.archivo"
    @cerrar="importacion = null"
  />

  <p v-if="error" class="error">{{ error }}</p>

  <div v-else class="columnas">
    <!-- ======== lista ======== -->
    <section class="tarjeta lista" aria-label="Lista de jugadores">
      <div class="filtros">
        <label class="campo buscar">
          Buscar
          <input v-model="busqueda" type="search" placeholder="Nombre, documento o club" />
        </label>
        <label class="campo">
          Categoría
          <select v-model="categoria">
            <option value="">Todas</option>
            <option v-for="c in categorias" :key="c" :value="c">{{ c }}</option>
          </select>
        </label>
        <label v-if="hayNiveles" class="campo corto">
          Nivel
          <select v-model="nivel">
            <option value="">Todos</option>
            <option v-for="n in niveles" :key="n" :value="n">{{ n }}</option>
            <option value="-">Sin nivel</option>
          </select>
        </label>
        <label class="campo">
          Elo de
          <select v-model="modalidad">
            <option v-for="m in MODALIDADES" :key="m.codigo" :value="m.codigo">{{ m.texto }}</option>
          </select>
        </label>
        <div class="campo rango">
          <span id="rango-elo">Elo entre</span>
          <div class="rango-campos" role="group" aria-labelledby="rango-elo">
            <input v-model.number="eloDesde" type="number" min="0" max="3000" step="50" placeholder="mín." aria-label="Elo desde" />
            <span>–</span>
            <input v-model.number="eloHasta" type="number" min="0" max="3000" step="50" placeholder="máx." aria-label="Elo hasta" />
          </div>
        </div>
        <label class="casilla">
          <input v-model="verInactivos" type="checkbox" />
          Ver inactivos
        </label>
      </div>

      <p v-if="cargando" class="suave">Cargando…</p>
      <p v-else-if="jugadores.length === 0" class="suave vacio">
        Todavía no hay jugadores. Descarga la <strong>Plantilla CSV</strong>, llénala en Excel y usa
        <strong>Importar CSV</strong>, o créalos uno a uno con <strong>+ Nuevo jugador</strong>.
      </p>
      <p v-else-if="visibles.length === 0" class="suave">Ningún jugador coincide con la búsqueda.</p>

      <div v-else class="tabla-contenedor">
        <table>
          <thead>
            <tr>
              <th>Nombre</th>
              <th>Club</th>
              <th>Cat.</th>
              <th v-if="hayNiveles">Nivel</th>
              <th class="num">Elo</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="j in visibles"
              :key="j.id"
              :class="{ elegido: seleccionado?.id === j.id, inactivo: !j.activo }"
            >
              <td>
                <!-- Un botón (y no un clic en la fila) para que también funcione con el teclado -->
                <button type="button" class="nombre" @click="seleccionar(j.id)">{{ j.nombre }}</button>
                <span v-if="!j.activo" class="pildora">Inactivo</span>
              </td>
              <td class="suave">{{ j.club ?? '—' }}</td>
              <td>{{ j.categoria }}</td>
              <td v-if="hayNiveles">{{ j.nivel ?? '—' }}</td>
              <td class="num elo" :class="{ suave: elo(j) === null }">{{ elo(j) ?? 'Sin rating' }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <!-- ======== ficha ======== -->
    <aside class="tarjeta ficha" aria-label="Ficha del jugador">
      <!-- :key hace que el formulario se cree de nuevo (vacío o con otros datos) cada vez que se abre -->
      <FormularioJugador
        v-if="modo !== 'ficha'"
        :key="modo + (seleccionado?.id ?? '')"
        :jugador="modo === 'editar' ? seleccionado : null"
        @guardado="alGuardar"
        @cancelar="modo = 'ficha'"
      />

      <p v-else-if="errorFicha" class="error">{{ errorFicha }}</p>
      <p v-else-if="!seleccionado" class="suave">{{ avisoAccion || 'Elige un jugador de la lista.' }}</p>

      <template v-else>
        <div class="ficha-cabecera">
          <div>
            <h2>{{ seleccionado.nombre }}</h2>
            <p class="suave">
              {{ seleccionado.club ?? 'Sin club' }} · {{ seleccionado.categoria }}<template v-if="seleccionado.nivel"> · Nivel {{ seleccionado.nivel }}</template>
              <template v-if="seleccionado.edad !== null"> · {{ seleccionado.edad }} años</template>
            </p>
          </div>
          <button class="boton boton-neutro pequeno" @click="modo = 'editar'">Editar</button>
        </div>

        <div v-if="!seleccionado.activo" class="inactivo-aviso">
          <span>Está <strong>inactivo</strong>: no sale en la lista ni se puede inscribir en torneos.</span>
          <button type="button" class="boton boton-primario pequeno" @click="activar(true)">Reactivar</button>
        </div>

        <div class="ratings">
          <!-- Clic en una tarjeta = cambiar "Elo de" (la lista, la gráfica y los torneos cambian con ella) -->
          <button
            v-for="r in seleccionado.ratings"
            :key="r.modalidadCodigo"
            type="button"
            class="rating"
            :class="{ activo: r.modalidadCodigo === modalidad }"
            :aria-pressed="r.modalidadCodigo === modalidad"
            :title="`Ver el Elo ${r.modalidad.toLowerCase()}`"
            @click="modalidad = r.modalidadCodigo"
          >
            <span>{{ r.modalidad }}</span>
            <strong>{{ r.elo ?? 'Sin rating' }}</strong>
          </button>
        </div>

        <div class="bloque">
          <h3>
            Evolución Elo {{ nombreModalidad.toLowerCase() }}
            <template v-if="historialModalidad.length > 0">
              ({{ historialModalidad.length }} {{ historialModalidad.length === 1 ? 'torneo' : 'torneos' }})
            </template>
          </h3>
          <template v-if="valoresGrafica.length >= 2">
            <GraficaElo
              :valores="valoresGrafica"
              :descripcion="`Evolución del Elo ${nombreModalidad.toLowerCase()} de ${seleccionado.nombre}`"
            />
            <!-- Debajo de cada punta: la fecha y el Elo (el primero es el que traía antes de su primer torneo) -->
            <div class="extremos suave">
              <span>{{ mesAnio(historialModalidad[0].fecha) }} · {{ valoresGrafica[0] }}</span>
              <span>
                {{ mesAnio(historialModalidad[historialModalidad.length - 1].fecha) }} ·
                <strong>{{ valoresGrafica[valoresGrafica.length - 1] }}</strong>
              </span>
            </div>
          </template>
          <p v-else class="suave">Aún no ha jugado torneos valederos en esta modalidad.</p>
        </div>

        <div v-if="ultimosTorneos.length > 0" class="bloque">
          <h3>Últimos torneos</h3>
          <div v-for="h in ultimosTorneos" :key="h.torneoId" class="torneo">
            <span>{{ h.torneo }}</span>
            <span class="suave">
              {{ puntos(h.puntos) }} pts ·
              <strong :class="{ sube: h.variacion > 0, baja: h.variacion < 0 }">{{ variacion(h.variacion) }}</strong>
            </span>
          </div>
        </div>

        <!-- Eliminar solo a quien nunca estuvo en un torneo (p. ej. creado o importado por error) -->
        <div class="pie-ficha">
          <p v-if="errorAccion" class="error">{{ errorAccion }}</p>
          <BotonConfirmar
            v-if="seleccionado.sePuedeEliminar"
            texto="Eliminar jugador"
            :pregunta="`¿Eliminar a ${seleccionado.nombre}? No se puede deshacer.`"
            confirmar="Sí, eliminar"
            clase="boton-neutro"
            @confirmado="eliminar"
          />
          <button
            v-else-if="seleccionado.activo"
            type="button"
            class="enlace"
            title="Ya está en torneos: no se puede eliminar, pero se puede desactivar"
            @click="activar(false)"
          >
            Desactivar jugador
          </button>
        </div>
      </template>
    </aside>
  </div>
</template>

<style scoped src="../estilos/vistas/jugadores.css"></style>
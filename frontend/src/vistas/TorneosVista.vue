<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { obtenerResumen } from '../api/resumen'
import { eliminarTorneo, listarTorneos } from '../api/torneos'
import BotonConfirmar from '../componentes/BotonConfirmar.vue'
import EtiquetaEstado from '../componentes/EtiquetaEstado.vue'
import TorneoEnCursoTarjeta from '../componentes/TorneoEnCursoTarjeta.vue'
import type { Resumen } from '../tipos/Resumen'
import type { EstadoCodigo, TorneoResumen } from '../tipos/Torneo'
import { entero, rangoFechas, sistemaConRondas } from '../utilidades/formatos'

const torneos = ref<TorneoResumen[]>([])
const resumen = ref<Resumen | null>(null)
const error = ref('')
const cargando = ref(true)

// Filtro por año: los años que tienen torneos, del más reciente al más antiguo
const anio = ref<number | null>(null)
const anios = computed(() =>
  [...new Set(torneos.value.map((t) => Number(t.fechaInicio.slice(0, 4))))].sort((a, b) => b - a),
)
const visibles = computed(() =>
  anio.value === null ? torneos.value : torneos.value.filter((t) => t.fechaInicio.startsWith(String(anio.value))),
)

// Qué invita a hacer cada estado y adónde lleva
const acciones: Record<EstadoCodigo, { texto: string; ruta: (id: number) => string }> = {
  BORRADOR: { texto: 'Inscribir', ruta: (id) => `/torneos/${id}/inscritos` },
  EN_CURSO: { texto: 'Abrir', ruta: (id) => `/torneos/${id}/rondas` },
  FINALIZADO: { texto: 'Aplicar Elo', ruta: (id) => `/torneos/${id}/elo` },
  ELO_APLICADO: { texto: 'Ver', ruta: (id) => `/torneos/${id}/clasificacion` },
}

// Un torneo en borrador se puede eliminar (todavía no tiene partidas ni Elo)
const eliminando = ref(false)
async function eliminar(t: TorneoResumen) {
  error.value = ''
  eliminando.value = true
  try {
    await eliminarTorneo(t.id)
    torneos.value = torneos.value.filter((x) => x.id !== t.id)
    if (anio.value !== null && !anios.value.includes(anio.value)) anio.value = anios.value[0] ?? null
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    eliminando.value = false
  }
}

onMounted(async () => {
  try {
    // Las dos peticiones salen a la vez y se espera a que lleguen ambas
    const [lista, cifras] = await Promise.all([listarTorneos(), obtenerResumen()])
    torneos.value = lista
    resumen.value = cifras
    anio.value = anios.value[0] ?? null // arranca en el año más reciente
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
      <h1>Torneos</h1>
      <p>Crea, continúa o cierra los torneos del club.</p>
    </div>
    <RouterLink to="/torneos/nuevo" class="boton boton-primario">+ Nuevo torneo</RouterLink>
  </div>

  <div v-if="resumen" class="cifras">
    <div class="tarjeta cifra">
      <span>Jugadores activos</span>
      <strong>{{ entero(resumen.jugadoresActivos) }}</strong>
    </div>
    <div class="tarjeta cifra">
      <span>Torneos en {{ resumen.anio }}</span>
      <strong>{{ entero(resumen.torneosDelAnio) }}</strong>
    </div>
    <div class="tarjeta cifra">
      <span>Partidas valederas para Elo</span>
      <strong>{{ entero(resumen.partidasElo) }}</strong>
    </div>
  </div>

  <TorneoEnCursoTarjeta v-if="resumen?.enCurso" :torneo="resumen.enCurso" />

  <section class="tarjeta" aria-labelledby="todos">
    <div class="cabecera-tabla">
      <h2 id="todos" class="titulo-seccion">Todos los torneos</h2>
      <label v-if="anios.length > 1" class="filtro">
        Año
        <select v-model="anio">
          <option v-for="a in anios" :key="a" :value="a">{{ a }}</option>
        </select>
      </label>
    </div>

    <p v-if="error" class="error">{{ error }}</p>
    <p v-else-if="cargando" class="suave">Cargando…</p>
    <p v-else-if="torneos.length === 0" class="suave">No hay torneos todavía.</p>

    <div v-else class="tabla-contenedor">
      <table>
        <thead>
          <tr>
            <th>Torneo</th>
            <th>Fecha</th>
            <th>Sistema</th>
            <th>Modalidad</th>
            <th class="num">Jugadores</th>
            <th>Estado</th>
            <th><span class="solo-lector">Acción</span></th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="t in visibles" :key="t.id">
            <td class="nombre">
              <RouterLink :to="`/torneos/${t.id}`">{{ t.nombre }}</RouterLink>
            </td>
            <td class="suave fecha">{{ rangoFechas(t.fechaInicio, t.fechaFin) }}</td>
            <td class="sistema">{{ sistemaConRondas(t.sistema, t.rondas) }}</td>
            <td>{{ t.modalidad }}</td>
            <td class="num">{{ t.jugadores }}</td>
            <td><EtiquetaEstado :codigo="t.estadoCodigo" /></td>
            <td class="accion">
              <RouterLink :to="acciones[t.estadoCodigo].ruta(t.id)">{{ acciones[t.estadoCodigo].texto }}</RouterLink>
              <BotonConfirmar
                v-if="t.estadoCodigo === 'BORRADOR'"
                texto="Eliminar"
                pregunta="¿Eliminar este torneo?"
                confirmar="Sí, eliminar"
                clase="boton-neutro"
                :deshabilitado="eliminando"
                @confirmado="eliminar(t)"
              />
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
</template>

<style scoped src="../estilos/vistas/torneos.css"></style>
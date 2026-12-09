<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { listarTorneos } from '../api/torneos'
import EtiquetaEstado from '../componentes/EtiquetaEstado.vue'
import type { EstadoCodigo, TorneoResumen } from '../tipos/Torneo'
import { rangoFechas, sistemaConRondas } from '../utilidades/formatos'

const torneos = ref<TorneoResumen[]>([])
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

// Qué invita a hacer cada estado. Por ahora todas llevan a la clasificación:
// en el sprint 6 cada una abrirá su pantalla (rondas, aplicar Elo, editar).
const acciones: Record<EstadoCodigo, string> = {
  BORRADOR: 'Editar',
  EN_CURSO: 'Abrir',
  FINALIZADO: 'Aplicar Elo',
  ELO_APLICADO: 'Ver',
}

onMounted(async () => {
  try {
    torneos.value = await listarTorneos()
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
      <p>Crea, continúa o cierra los torneos de la fundación.</p>
    </div>
    <button class="boton boton-primario" disabled title="Llega con la pantalla de nuevo torneo">
      + Nuevo torneo
    </button>
  </div>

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
            <td class="nombre">{{ t.nombre }}</td>
            <td class="suave fecha">{{ rangoFechas(t.fechaInicio, t.fechaFin) }}</td>
            <td>{{ sistemaConRondas(t.sistema, t.rondas) }}</td>
            <td>{{ t.modalidad }}</td>
            <td class="num">{{ t.jugadores }}</td>
            <td><EtiquetaEstado :codigo="t.estadoCodigo" /></td>
            <td class="accion">
              <RouterLink :to="`/torneos/${t.id}/clasificacion`">{{ acciones[t.estadoCodigo] }}</RouterLink>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
</template>

<style scoped src="../estilos/vistas/torneos.css"></style>
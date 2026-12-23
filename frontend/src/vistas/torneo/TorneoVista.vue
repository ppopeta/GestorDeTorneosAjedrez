<script setup lang="ts">
import { computed, provide, ref, watch } from 'vue'
import { RouterLink, RouterView, useRouter } from 'vue-router'
import { eliminarTorneo, obtenerResumenTorneo } from '../../api/torneos'
import BotonConfirmar from '../../componentes/BotonConfirmar.vue'
import EtiquetaEstado from '../../componentes/EtiquetaEstado.vue'
import { TORNEO_ACTUAL } from '../../composables/torneoActual'
import type { TorneoResumen } from '../../tipos/Torneo'
import { sistemaConRondas } from '../../utilidades/formatos'

/**
 * La página de un torneo: cabecera + pestañas. Cada pestaña es una ruta hija
 * (/torneos/5/inscritos, /torneos/5/clasificacion…) que se dibuja en el <RouterView /> de abajo.
 */
const props = defineProps<{ id: string }>()

const torneo = ref<TorneoResumen | null>(null)
const error = ref('')

async function recargar() {
  try {
    error.value = ''
    torneo.value = await obtenerResumenTorneo(props.id)
  } catch (e) {
    error.value = (e as Error).message
  }
}
watch(() => props.id, recargar, { immediate: true })

// Las pestañas reciben la cabecera y la función para recargarla
provide(TORNEO_ACTUAL, { torneo, recargar })

// Un torneo en borrador (sin partidas ni Elo) se puede eliminar desde aquí
const router = useRouter()
async function eliminar() {
  try {
    await eliminarTorneo(Number(props.id))
    router.push('/torneos')
  } catch (e) {
    error.value = (e as Error).message
  }
}

// "Suizo · 7 r. · Rápido 15+10 · Sede del club · Valedero para Elo"
const detalle = computed(() => {
  const t = torneo.value
  if (!t) return ''
  return [
    sistemaConRondas(t.sistema, t.rondas),
    [t.modalidad, t.ritmo].filter(Boolean).join(' '),
    t.lugar,
    t.valederoElo ? 'Valedero para Elo' : 'No valedero para Elo',
  ]
    .filter(Boolean)
    .join(' · ')
})

const pestanas = computed(() => [
  { ruta: 'inscritos', texto: `Inscritos (${torneo.value?.jugadores ?? 0})` },
  { ruta: 'rondas', texto: 'Rondas' },
  { ruta: 'clasificacion', texto: 'Clasificación' },
  { ruta: 'elo', texto: 'Cierre y Elo' },
])
</script>

<template>
  <div class="cabecera no-imprimir">
    <RouterLink to="/torneos" class="volver">← Torneos</RouterLink>
    <p v-if="error" class="error">{{ error }}</p>
    <template v-if="torneo">
      <div class="titulo">
        <h1>{{ torneo.nombre }}</h1>
        <EtiquetaEstado :codigo="torneo.estadoCodigo" />
      </div>
      <div class="detalle">
        <span class="suave">{{ detalle }}</span>
        <RouterLink :to="`/torneos/${id}/editar`" class="editar">Editar datos</RouterLink>
        <BotonConfirmar
          v-if="torneo.estadoCodigo === 'BORRADOR'"
          texto="Eliminar torneo"
          pregunta="¿Eliminar este torneo y sus inscripciones? Los jugadores no se borran."
          confirmar="Sí, eliminar"
          clase="eliminar"
          @confirmado="eliminar"
        />
      </div>
    </template>
  </div>

  <nav v-if="torneo" class="pestanas no-imprimir" aria-label="Secciones del torneo">
    <!-- RouterLink pone la clase "router-link-active" sola cuando la ruta coincide -->
    <RouterLink v-for="p in pestanas" :key="p.ruta" :to="`/torneos/${id}/${p.ruta}`">{{ p.texto }}</RouterLink>
  </nav>

  <!-- Aquí se dibuja la pestaña elegida -->
  <!-- :key = al pasar de un torneo a otro, la pestaña se crea de nuevo y carga los datos del nuevo -->
  <RouterView v-if="torneo" :key="id" />
</template>

<style scoped src="../../estilos/vistas/torneo.css"></style>
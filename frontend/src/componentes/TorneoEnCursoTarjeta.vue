<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import type { TorneoEnCurso } from '../tipos/Resumen'

/** La tarjeta "En curso" de la pantalla Torneos: qué torneo se está jugando y cómo va la ronda. */
const props = defineProps<{ torneo: TorneoEnCurso }>()

// "Suizo · 7 rondas · Rápido 15+10 · 24 jugadores · Sede Fundación" (sin los datos que falten)
const detalle = computed(() => {
  const t = props.torneo
  return [
    t.sistema,
    `${t.rondas} rondas`,
    [t.modalidad, t.ritmo].filter(Boolean).join(' '),
    `${t.jugadores} jugadores`,
    t.lugar,
  ]
    .filter(Boolean)
    .join(' · ')
})

// Porcentaje de resultados registrados en la ronda actual (para la barra)
const porcentaje = computed(() =>
  props.torneo.partidas === 0 ? 0 : Math.round((props.torneo.resultados / props.torneo.partidas) * 100),
)
</script>

<template>
  <section class="tarjeta en-curso" aria-labelledby="en-curso-titulo">
    <div class="datos">
      <span class="pildora en-curso-pildora">En curso</span>
      <h2 id="en-curso-titulo">{{ torneo.nombre }}</h2>
      <p class="suave">{{ detalle }}</p>
    </div>

    <div v-if="torneo.rondaActual > 0" class="progreso">
      <div class="progreso-textos">
        <span>Ronda {{ torneo.rondaActual }} de {{ torneo.rondas }}</span>
        <span class="suave">{{ torneo.resultados }} de {{ torneo.partidas }} resultados</span>
      </div>
      <!-- role="progressbar" para que un lector de pantalla diga el porcentaje -->
      <div
        class="barra"
        role="progressbar"
        :aria-valuenow="porcentaje"
        aria-valuemin="0"
        aria-valuemax="100"
        :aria-label="`Resultados de la ronda ${torneo.rondaActual}`"
      >
        <div class="relleno" :style="{ width: `${porcentaje}%` }"></div>
      </div>
    </div>

    <!-- En el sprint 6 llevará a la pantalla de la ronda; por ahora, a la clasificación -->
    <RouterLink :to="`/torneos/${torneo.id}/clasificacion`" class="boton boton-secundario">
      {{ torneo.rondaActual > 0 ? `Continuar ronda ${torneo.rondaActual}` : 'Abrir torneo' }}
    </RouterLink>
  </section>
</template>

<style scoped src="../estilos/componentes/torneo-en-curso.css"></style>
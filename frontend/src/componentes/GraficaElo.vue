<script setup lang="ts">
import { computed } from 'vue'

/**
 * Línea de evolución del Elo. Recibe los valores en orden (del más antiguo al más reciente)
 * y los dibuja en un SVG de 320 × 90 que se estira a todo el ancho disponible.
 */
const props = defineProps<{ valores: number[]; descripcion: string }>()

const ANCHO = 320
const ALTO = 90
const MARGEN = 10 // para que la línea no toque los bordes

// "x1,y1 x2,y2 ..." para <polyline>
const puntos = computed(() => {
  const v = props.valores
  if (v.length < 2) return ''
  // Un poco de aire arriba y abajo; y si todos son iguales, evita dividir por cero
  const min = Math.min(...v) - 10
  const max = Math.max(...v) + 10
  return v
    .map((valor, i) => {
      const x = (i * ANCHO) / (v.length - 1)
      // En SVG la y crece hacia abajo: el Elo más alto va con la y más pequeña
      const y = ALTO - MARGEN - ((valor - min) / (max - min)) * (ALTO - 2 * MARGEN)
      return `${x.toFixed(1)},${y.toFixed(1)}`
    })
    .join(' ')
})
</script>

<template>
  <!-- preserveAspectRatio="none": la línea se estira a todo el ancho de la tarjeta (sin esto queda
       centrada y más corta cuando la tarjeta es más ancha que 320) -->
  <svg
    :viewBox="`0 0 ${ANCHO} ${ALTO}`"
    preserveAspectRatio="none"
    class="grafica"
    role="img"
    :aria-label="descripcion"
  >
    <line x1="0" :y1="ALTO - 1" :x2="ANCHO" :y2="ALTO - 1" class="base" />
    <polyline v-if="puntos" :points="puntos" class="linea" />
  </svg>
</template>

<style scoped src="../estilos/componentes/grafica-elo.css"></style>
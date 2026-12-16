<script setup lang="ts">
import { imprimir } from '../utilidades/escritorio'

/** Botón "Imprimir" de los reportes. No sale en lo impreso (clase no-imprimir). */
</script>

<template>
  <button type="button" class="boton boton-neutro imprimir no-imprimir" @click="imprimir">
    <svg width="16" height="16" viewBox="0 0 24 24" aria-hidden="true">
      <path
        d="M6 9V3h12v6M6 18H4a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-2M6 14h12v7H6z"
        fill="none"
        stroke="currentColor"
        stroke-width="2"
        stroke-linejoin="round"
      />
    </svg>
    Imprimir
  </button>
</template>

<style scoped src="../estilos/componentes/boton-imprimir.css"></style>

<script setup lang="ts">
// Pantalla provisional para lo que todavía está en JavaFX.
// Sin título cuando se usa como pestaña (la página del torneo ya tiene el suyo)
defineProps<{ titulo?: string }>()
</script>

<template>
  <div v-if="titulo" class="encabezado">
    <h1>{{ titulo }}</h1>
  </div>
  <section class="tarjeta proximamente">
    <p>Esta sección todavía está en la versión de escritorio. Llega a la web en los próximos pasos.</p>
  </section>
</template>

<style scoped src="../estilos/vistas/proximamente.css"></style>
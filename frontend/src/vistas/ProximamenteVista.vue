<script setup lang="ts">
// Pantalla provisional para las secciones del menú que todavía están en JavaFX
defineProps<{ titulo: string }>()
</script>

<template>
  <div class="encabezado">
    <h1>{{ titulo }}</h1>
  </div>
  <section class="tarjeta proximamente">
    <p>Esta sección todavía está en la versión de escritorio. Llega a la web en los próximos pasos.</p>
  </section>
</template>

<style scoped src="../estilos/vistas/proximamente.css"></style>
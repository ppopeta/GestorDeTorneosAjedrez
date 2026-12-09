<script setup lang="ts">
import { RouterLink, RouterView, useRoute } from 'vue-router'

// La ruta actual: sirve para marcar en el menú la sección en la que estamos
const ruta = useRoute()
</script>

<template>
  <div class="pagina">
    <nav class="menu">
      <h1>Ajedrez Fundación</h1>
      <!-- Activo también en /torneos/3/clasificacion: todo lo que empieza por /torneos -->
      <RouterLink to="/torneos" :class="{ activo: ruta.path.startsWith('/torneos') }">Torneos</RouterLink>
    </nav>
    <main class="contenido">
      <RouterView />
    </main>
  </div>
</template>

<style scoped src="./estilos/app.css"></style>
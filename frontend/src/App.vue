<script setup lang="ts">
import { RouterLink, RouterView, useRoute } from 'vue-router'

// La ruta actual: sirve para marcar en el menú la sección en la que estamos
const ruta = useRoute()

// Las secciones del menú. "activo" también en subrutas: /torneos/3/clasificacion → Torneos
const secciones = [
  { ruta: '/torneos', texto: 'Torneos' },
  { ruta: '/jugadores', texto: 'Jugadores' },
  { ruta: '/ranking', texto: 'Ranking Elo' },
  { ruta: '/configuracion', texto: 'Configuración' },
]
</script>

<template>
  <div class="pagina">
    <nav class="menu" aria-label="Menú principal">
      <div class="marca">Ajedrez Fundación</div>
      <RouterLink
        v-for="s in secciones"
        :key="s.ruta"
        :to="s.ruta"
        :class="{ activo: ruta.path.startsWith(s.ruta) }"
      >
        {{ s.texto }}
      </RouterLink>
      <div class="espacio"></div>
      <div class="pie">Funciona sin internet</div>
    </nav>
    <main class="contenido">
      <RouterView />
    </main>
  </div>
</template>

<style scoped src="./estilos/app.css"></style>
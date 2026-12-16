<script setup lang="ts">
import { onMounted, watch } from 'vue'
import { RouterLink, RouterView, useRoute } from 'vue-router'
import isotipoOscuro from './assets/marca/isotipo-oscuro.png'
import { usarFundacion } from './composables/fundacion'
import { usarUltimaCopia } from './composables/ultimaCopia'
import { cuando } from './utilidades/formatos'

// La ruta actual: sirve para marcar en el menú la sección en la que estamos
const ruta = useRoute()

// Nombre y logo de la fundación (se cambian en Configuración)
const { fundacion, cargarFundacion } = usarFundacion()
onMounted(cargarFundacion)

// La última copia de seguridad (pie del menú). Se vuelve a pedir al cambiar de pantalla, porque
// cerrar una ronda o aplicar el Elo crean una copia nueva.
const { ultimaCopia, cargarUltimaCopia } = usarUltimaCopia()
watch(() => ruta.path, cargarUltimaCopia, { immediate: true })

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
      <div class="marca">
        <img v-if="fundacion.logo" :src="fundacion.logo" alt="" class="logo" />
        <img v-else :src="isotipoOscuro" alt="" class="isotipo" />
        <span>{{ fundacion.nombre }}</span>
      </div>
      <RouterLink
        v-for="s in secciones"
        :key="s.ruta"
        :to="s.ruta"
        :class="{ activo: ruta.path.startsWith(s.ruta) }"
      >
        {{ s.texto }}
      </RouterLink>
      <div class="espacio"></div>
      <div v-if="ultimaCopia" class="pie">Última copia: {{ cuando(ultimaCopia.fecha) }}</div>
    </nav>
    <main class="contenido">
      <RouterView />
    </main>
  </div>
</template>

<style scoped src="./estilos/app.css"></style>

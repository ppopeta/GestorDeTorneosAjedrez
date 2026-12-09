<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { listarTorneos } from '../api/torneos'
import type { TorneoResumen } from '../tipos/Torneo'

const torneos = ref<TorneoResumen[]>([])
const error = ref('')

onMounted(async () => {
  try {
    torneos.value = await listarTorneos()
  } catch (e) {
    error.value = (e as Error).message
  }
})
</script>

<template>
  <h2>Torneos</h2>
  <p v-if="error" class="error">{{ error }}</p>
  <p v-else-if="torneos.length === 0" class="suave">No hay torneos todavía.</p>
  <div class="lista">
    <RouterLink v-for="t in torneos" :key="t.id" :to="`/torneos/${t.id}/clasificacion`" class="tarjeta torneo">
      <strong>{{ t.nombre }}</strong>
      <span class="suave">{{ t.sistema }}</span>
      <span class="pildora">{{ t.estado }}</span>
    </RouterLink>
  </div>
</template>

<style scoped src="../estilos/vistas/torneos.css"></style>
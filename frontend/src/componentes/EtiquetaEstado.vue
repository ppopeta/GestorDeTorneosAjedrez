<script setup lang="ts">
import { computed } from 'vue'
import type { EstadoCodigo } from '../tipos/Torneo'

const props = defineProps<{ codigo: EstadoCodigo }>()

// El texto lo decide la pantalla (como en el prototipo): "Finalizado" sin Elo aplicado
// es justo lo que el organizador tiene que notar, por eso lo dice explícito.
const textos: Record<EstadoCodigo, string> = {
  BORRADOR: 'Borrador',
  EN_CURSO: 'En curso',
  FINALIZADO: 'Finalizado · Elo pendiente',
  ELO_APLICADO: 'Finalizado',
}

// EN_CURSO → clase "en-curso" (el CSS elige el color con ella)
const clase = computed(() => props.codigo.toLowerCase().replace('_', '-'))
</script>

<template>
  <span class="pildora" :class="clase">{{ textos[codigo] }}</span>
</template>

<style scoped src="../estilos/componentes/etiqueta-estado.css"></style>
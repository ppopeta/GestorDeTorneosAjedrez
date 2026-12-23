<script setup lang="ts">
import { ref } from 'vue'
import { usarEscMientras } from '../composables/teclaEsc'

/**
 * Botón de dos pasos para acciones que no se deshacen fácil (iniciar, cerrar, aplicar Elo, retirar).
 * El primer clic pregunta "¿Seguro?" en el mismo lugar; el segundo confirma.
 *
 * No se usa window.confirm(): dentro de la ventana de la app (WebView de JavaFX) ese cuadro
 * no aparece y siempre responde "no".
 */
const props = withDefaults(
  defineProps<{
    texto: string
    pregunta?: string
    confirmar?: string
    clase?: string // clases del botón: 'boton-primario', 'boton-neutro'...
    deshabilitado?: boolean
  }>(),
  { pregunta: '¿Seguro?', confirmar: 'Sí', clase: 'boton-primario', deshabilitado: false },
)
const emit = defineEmits<{ confirmado: [] }>()

const preguntando = ref(false)
usarEscMientras(preguntando, () => (preguntando.value = false)) // Esc = «No»

function si() {
  preguntando.value = false
  emit('confirmado')
}
</script>

<template>
  <button
    v-if="!preguntando"
    type="button"
    class="boton"
    :class="props.clase"
    :disabled="deshabilitado"
    @click="preguntando = true"
  >
    {{ texto }}
  </button>
  <span v-else class="confirmacion" role="group" :aria-label="pregunta">
    <span class="pregunta">{{ pregunta }}</span>
    <button type="button" class="boton boton-neutro" @click="preguntando = false">No</button>
    <button type="button" class="boton" :class="props.clase" @click="si">{{ confirmar }}</button>
  </span>
</template>

<style scoped src="../estilos/componentes/boton-confirmar.css"></style>

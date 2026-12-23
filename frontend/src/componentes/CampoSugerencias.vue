<script setup lang="ts">
import { computed, ref } from 'vue'
import { normalizar } from '../utilidades/texto'

/**
 * Campo de texto que sugiere lo que ya está escrito en otros registros (los clubes de los jugadores,
 * por ejemplo). Se puede escribir cualquier cosa: las sugerencias solo ayudan a no escribir el mismo
 * club de tres formas. No se usa <datalist> porque en la ventana de la app no se ve bien.
 *
 * Flechas para moverse, Enter o Tab para elegir, Esc para cerrar la lista.
 */
const props = withDefaults(
  defineProps<{ modelValue: string; opciones: string[]; maximo?: number; id?: string }>(),
  { maximo: 8, id: undefined },
)
const emit = defineEmits<{ 'update:modelValue': [valor: string] }>()

const abierta = ref(false)
const marcada = ref(0)

const filtradas = computed(() => {
  const t = normalizar(props.modelValue)
  return props.opciones
    .filter((o) => o !== props.modelValue && (t === '' || normalizar(o).includes(t)))
    .sort((a, b) => {
      // primero las que empiezan por lo escrito
      const ea = normalizar(a).startsWith(t) ? 0 : 1
      const eb = normalizar(b).startsWith(t) ? 0 : 1
      return ea - eb || a.localeCompare(b, 'es')
    })
    .slice(0, props.maximo)
})
const visible = computed(() => abierta.value && filtradas.value.length > 0)

function alEscribir(e: Event) {
  emit('update:modelValue', (e.target as HTMLInputElement).value)
  abierta.value = true
  marcada.value = 0
}

function elegir(opcion: string) {
  emit('update:modelValue', opcion)
  abierta.value = false
}

function tecla(e: KeyboardEvent) {
  if (e.key === 'ArrowDown') {
    e.preventDefault()
    if (!abierta.value) abierta.value = true
    else marcada.value = Math.min(marcada.value + 1, filtradas.value.length - 1)
  } else if (e.key === 'ArrowUp') {
    e.preventDefault()
    marcada.value = Math.max(marcada.value - 1, 0)
  } else if ((e.key === 'Enter' || e.key === 'Tab') && visible.value) {
    if (e.key === 'Enter') e.preventDefault() // que Enter elija, no que guarde el formulario
    elegir(filtradas.value[marcada.value])
  } else if (e.key === 'Escape' && visible.value) {
    e.stopPropagation() // cierra solo la lista, no la pantalla
    abierta.value = false
  }
}
</script>

<template>
  <div class="campo-sugerencias">
    <input
      :id="id"
      :value="modelValue"
      autocomplete="off"
      role="combobox"
      :aria-expanded="visible"
      @input="alEscribir"
      @focus="abierta = true"
      @blur="abierta = false"
      @keydown="tecla"
    />
    <ul v-if="visible" class="sugerencias" role="listbox">
      <!-- mousedown.prevent: elegir antes de que el campo pierda el foco y cierre la lista -->
      <li
        v-for="(o, i) in filtradas"
        :key="o"
        role="option"
        :aria-selected="i === marcada"
        :class="{ marcada: i === marcada }"
        @mousedown.prevent="elegir(o)"
        @mouseenter="marcada = i"
      >
        {{ o }}
      </li>
    </ul>
  </div>
</template>

<style scoped src="../estilos/componentes/campo-sugerencias.css"></style>

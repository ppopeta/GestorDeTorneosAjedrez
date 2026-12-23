<script setup lang="ts">
import { usarEsc } from '../composables/teclaEsc'
import type { ResultadoImportacion } from '../tipos/Importacion'

/** Lo que pasó al importar un CSV: cuántos entraron, cuáles se saltaron y por qué. */
defineProps<{ resultado: ResultadoImportacion; archivo: string }>()
const emit = defineEmits<{ cerrar: [] }>()
usarEsc(() => emit('cerrar')) // Esc = Cerrar
</script>

<template>
  <section class="tarjeta resumen" aria-label="Resultado de la importación" role="status">
    <div class="cabecera">
      <div>
        <h2 class="titulo-seccion">
          {{ resultado.importados === 1 ? 'Se importó 1 jugador' : `Se importaron ${resultado.importados} jugadores` }}
        </h2>
        <p class="suave">Desde {{ archivo }}</p>
      </div>
      <button type="button" class="boton boton-neutro cerrar" @click="$emit('cerrar')">Cerrar</button>
    </div>

    <div v-if="resultado.conErrores.length > 0" class="grupo errores">
      <h3>
        {{ resultado.conErrores.length }} {{ resultado.conErrores.length === 1 ? 'fila tiene' : 'filas tienen' }}
        errores y no se importaron
      </h3>
      <p class="ayuda">
        Corrígelas en el archivo y vuelve a importarlo: los que ya entraron se saltan solos, no se duplican.
      </p>
      <ul>
        <li v-for="f in resultado.conErrores" :key="f.fila">
          <span class="fila">Fila {{ f.fila }}</span>
          <strong>{{ f.nombre }}</strong> — {{ f.motivo }}
        </li>
      </ul>
    </div>

    <div v-if="resultado.repetidos.length > 0" class="grupo repetidos">
      <h3>
        {{ resultado.repetidos.length }} {{ resultado.repetidos.length === 1 ? 'ya existía' : 'ya existían' }} y no se
        tocaron
      </h3>
      <ul>
        <li v-for="f in resultado.repetidos" :key="f.fila">
          <span class="fila">Fila {{ f.fila }}</span>
          <strong>{{ f.nombre }}</strong> — {{ f.motivo }}
        </li>
      </ul>
    </div>

    <p v-if="resultado.columnasIgnoradas.length > 0" class="ayuda">
      Columnas que no se reconocieron y se ignoraron:
      <code v-for="c in resultado.columnasIgnoradas" :key="c">{{ c }}</code>
    </p>
  </section>
</template>

<style scoped src="../estilos/componentes/resumen-importacion.css"></style>

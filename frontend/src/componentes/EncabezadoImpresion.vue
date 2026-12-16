<script setup lang="ts">
import isotipo from '../assets/marca/isotipo-claro.png'
import { usarFundacion } from '../composables/fundacion'
import { cuando } from '../utilidades/formatos'

/**
 * Encabezado de los reportes impresos: logo, nombre y ciudad de la fundación, título y fecha.
 * En la pantalla no se ve (clase solo-impresion): solo aparece en el papel o el PDF.
 */
defineProps<{ titulo: string; subtitulo?: string }>()

const { fundacion } = usarFundacion()
// Se calcula al dibujar la pantalla; suficiente para la fecha de impresión
const impreso = cuando(new Date()).replace(/^Hoy, /, 'hoy, ')
</script>

<template>
  <header class="solo-impresion encabezado-impresion">
    <div class="fundacion">
      <!-- Sin logo propio en Configuración: el isotipo del club -->
      <img :src="fundacion.logo ?? isotipo" alt="" class="logo" />
      <div>
        <strong>{{ fundacion.nombre }}</strong>
        <span v-if="fundacion.ciudad">{{ fundacion.ciudad }}</span>
      </div>
    </div>
    <div class="reporte">
      <h1>{{ titulo }}</h1>
      <p v-if="subtitulo">{{ subtitulo }}</p>
      <small>Impreso {{ impreso }}</small>
    </div>
  </header>
</template>

<style scoped src="../estilos/componentes/encabezado-impresion.css"></style>

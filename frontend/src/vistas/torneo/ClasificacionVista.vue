<script setup lang="ts">
import { ref, watch } from 'vue'
import { obtenerClasificacion } from '../../api/torneos'
import BotonImprimir from '../../componentes/BotonImprimir.vue'
import EncabezadoImpresion from '../../componentes/EncabezadoImpresion.vue'
import { usarTorneoActual } from '../../composables/torneoActual'
import type { Clasificacion } from '../../tipos/Torneo'
import { puntos } from '../../utilidades/formatos'

// Pestaña "Clasificación" de la página del torneo. El :id llega de la ruta (props: true en router.ts)
const props = defineProps<{ id: string }>()
const { torneo } = usarTorneoActual() // para el encabezado de la hoja impresa

const datos = ref<Clasificacion | null>(null)
const error = ref('')

async function cargar() {
  try {
    error.value = ''
    datos.value = await obtenerClasificacion(props.id)
  } catch (e) {
    error.value = (e as Error).message
  }
}

// immediate: carga al abrir; y vuelve a cargar si cambia el id en la URL
watch(() => props.id, cargar, { immediate: true })
</script>

<template>
  <p v-if="error" class="error">{{ error }}</p>

  <template v-if="datos">
    <EncabezadoImpresion
      :titulo="torneo?.nombre ?? 'Clasificación'"
      :subtitulo="datos.rondasCerradas > 0 ? `Clasificación tras la ronda ${datos.rondasCerradas}` : 'Clasificación'"
    />
    <div class="barra no-imprimir">
      <!-- La ronda en juego no cuenta hasta cerrarse: así un bye o un resultado a medias no mueve la tabla -->
      <p v-if="datos.estado !== 'Borrador'" class="suave tras">
        {{ datos.rondasCerradas > 0 ? `Tras la ronda ${datos.rondasCerradas}` : 'Todavía no hay rondas cerradas' }}
        · la ronda en juego cuenta al cerrarla
      </p>
      <BotonImprimir v-if="datos.filas.length > 0" />
    </div>

    <section class="tarjeta">
      <p v-if="datos.filas.length === 0" class="suave">Sin jugadores.</p>
      <div v-else class="tabla-contenedor">
        <table>
          <thead>
            <tr>
              <th>Pos.</th>
              <th>Jugador</th>
              <th class="num">Pts</th>
              <th v-for="d in datos.desempates" :key="d.codigo" class="num" :title="d.nombre">
                {{ d.abreviatura }}
              </th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="f in datos.filas" :key="f.jugadorId" :class="{ retirado: f.retirado }">
              <td>{{ f.posicion }}</td>
              <td>
                <strong>{{ f.nombre }}</strong> ({{ f.elo ?? '—' }})
                <span v-if="f.retirado" class="suave"> · retirado</span>
              </td>
              <td class="num"><strong>{{ puntos(f.puntos) }}</strong></td>
              <td v-for="d in datos.desempates" :key="d.codigo" class="num">
                {{ puntos(f.desempates[d.codigo] ?? 0) }}
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <p class="suave leyenda">
        Desempates en este orden:
        <span v-for="(d, i) in datos.desempates" :key="d.codigo">
          {{ d.abreviatura }} = {{ d.nombre }}<template v-if="i < datos.desempates.length - 1"> · </template>
        </span>
      </p>
    </section>
  </template>
</template>

<style scoped src="../../estilos/vistas/clasificacion.css"></style>
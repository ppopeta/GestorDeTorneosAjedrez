<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ErrorApi } from '../../api/cliente'
import { aplicarElo, obtenerCierreElo } from '../../api/elo'
import BotonConfirmar from '../../componentes/BotonConfirmar.vue'
import BotonImprimir from '../../componentes/BotonImprimir.vue'
import EncabezadoImpresion from '../../componentes/EncabezadoImpresion.vue'
import { usarTorneoActual } from '../../composables/torneoActual'
import type { CierreElo } from '../../tipos/Rondas'
import { entero, puntos, variacion } from '../../utilidades/formatos'

/**
 * Pestaña "Cierre y Elo": cuánto gana o pierde cada jugador con los resultados del torneo y el
 * botón para aplicarlo (una sola vez, con el torneo terminado).
 */
const props = defineProps<{ id: string }>()
const { torneo, recargar } = usarTorneoActual()

const datos = ref<CierreElo | null>(null)
const errores = ref<string[]>([])
const ocupado = ref(false)

async function cargar(accion: () => Promise<CierreElo>) {
  errores.value = []
  ocupado.value = true
  try {
    const antes = datos.value?.estadoCodigo
    datos.value = await accion()
    if (antes && datos.value.estadoCodigo !== antes) await recargar() // la cabecera pasa a "Finalizado"
  } catch (e) {
    errores.value = e instanceof ErrorApi ? e.errores : [(e as Error).message]
  } finally {
    ocupado.value = false
  }
}

onMounted(() => cargar(() => obtenerCierreElo(props.id)))

// Solo cambian el Elo quienes jugaron al menos una partida valedera
const conPartidas = computed(() => datos.value?.cambios.filter((c) => c.partidas > 0) ?? [])
const suben = computed(() => conPartidas.value.filter((c) => c.variacion > 0).length)
const bajan = computed(() => conPartidas.value.filter((c) => c.variacion < 0).length)

/** 2.456 → "2,46" */
const decimal = (n: number) => n.toFixed(2).replace('.', ',')
</script>

<template>
  <ul v-if="errores.length > 0" class="aviso error" role="alert">
    <li v-for="e in errores" :key="e">{{ e }}</li>
  </ul>

  <template v-if="datos">
    <EncabezadoImpresion
      :titulo="torneo?.nombre ?? 'Cierre y Elo'"
      :subtitulo="datos.estadoCodigo === 'ELO_APLICADO' ? 'Cambios de Elo aplicados' : 'Cambios de Elo (vista previa)'"
    />
    <div v-if="datos.cambios.length > 0" class="barra no-imprimir">
      <BotonImprimir />
    </div>

    <!-- ======== en qué punto está ======== -->
    <p v-if="datos.estadoCodigo === 'BORRADOR'" class="aviso info">
      El torneo todavía no ha empezado: aquí verás el cambio de Elo de cada jugador cuando haya resultados.
    </p>
    <p v-else-if="datos.estadoCodigo === 'ELO_APLICADO'" class="aviso hecho" role="status">
      <strong>Elo aplicado.</strong> {{ conPartidas.length }} jugadores actualizados; el ranking y las fichas ya
      reflejan los cambios.
    </p>
    <p v-else-if="!datos.valederoElo" class="aviso info">
      Este torneo <strong>no es valedero</strong> para el Elo de la fundación: la tabla es solo informativa.
    </p>
    <p v-else-if="datos.provisional" class="aviso previa">
      <strong>Vista provisional.</strong> Los cambios se recalculan con cada resultado. El Elo se aplica cuando
      termine el torneo.
    </p>
    <p v-else class="aviso previa">
      <strong>Vista previa.</strong> Revisa los cambios antes de aplicarlos. Los byes y las partidas por
      incomparecencia no cuentan para el Elo.
    </p>

    <template v-if="datos.cambios.length > 0">
      <!-- ======== cifras ======== -->
      <div class="cifras">
        <div class="tarjeta cifra">
          <span>Partidas valederas</span>
          <strong>{{ entero(datos.partidasValederas) }}</strong>
        </div>
        <div class="tarjeta cifra">
          <span>Jugadores con partidas</span>
          <strong>{{ conPartidas.length }}</strong>
        </div>
        <div class="tarjeta cifra">
          <span>Suben</span>
          <strong class="sube">{{ suben }}</strong>
        </div>
        <div class="tarjeta cifra">
          <span>Bajan</span>
          <strong class="baja">{{ bajan }}</strong>
        </div>
      </div>

      <!-- ======== tabla ======== -->
      <section class="tarjeta tabla" aria-label="Cambios de Elo">
        <div class="tabla-contenedor">
          <table>
            <thead>
              <tr>
                <th class="izq">Jugador</th>
                <th>Elo antes</th>
                <th>Partidas</th>
                <th>Puntos</th>
                <th>Esperado</th>
                <th>K</th>
                <th>Cambio</th>
                <th class="fuerte">Elo después</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="c in datos.cambios" :key="c.jugadorId" :class="{ sinPartidas: c.partidas === 0 }">
                <td class="izq nombre">{{ c.nombre }}</td>
                <td class="suave">{{ c.eloAntes }}</td>
                <td>{{ c.partidas }}</td>
                <td>{{ puntos(c.puntos) }}</td>
                <td>{{ c.partidas > 0 ? decimal(c.esperado) : '—' }}</td>
                <td class="suave">{{ c.k }}</td>
                <td class="fuerte" :class="{ sube: c.variacion > 0, baja: c.variacion < 0 }">
                  {{ c.partidas > 0 ? variacion(c.variacion) : 'Sin partidas' }}
                </td>
                <td class="fuerte">{{ c.eloDespues }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <p class="nota suave">
          Cambio = K × (puntos − esperado). Los puntos son de ajedrez (1 · ½ · 0), aunque el torneo use
          otra puntuación.
        </p>
      </section>
    </template>

    <div v-if="datos.puedeAplicar" class="acciones">
      <BotonConfirmar
        :texto="`Aplicar Elo a ${conPartidas.length} jugadores`"
        pregunta="Se aplica una sola vez y no se puede deshacer desde aquí. ¿Aplicar?"
        confirmar="Sí, aplicar"
        :deshabilitado="ocupado"
        @confirmado="cargar(() => aplicarElo(id))"
      />
    </div>
  </template>

  <p v-else-if="!errores.length" class="suave">Cargando…</p>
</template>

<style scoped src="../../estilos/vistas/cierre-elo.css"></style>

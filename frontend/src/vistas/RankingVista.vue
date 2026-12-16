<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { obtenerRanking } from '../api/ranking'
import BotonImprimir from '../componentes/BotonImprimir.vue'
import EncabezadoImpresion from '../componentes/EncabezadoImpresion.vue'
import type { ModalidadCodigo } from '../tipos/Jugador'
import type { Ranking } from '../tipos/Ranking'
import { variacion } from '../utilidades/formatos'

/** Ranking Elo de la fundación por modalidad, con filtros de categoría, sexo y club. */
const MODALIDADES: { codigo: ModalidadCodigo; texto: string }[] = [
  { codigo: 'CLASICO', texto: 'Clásico' },
  { codigo: 'RAPIDO', texto: 'Rápido' },
  { codigo: 'BLITZ', texto: 'Blitz' },
]
// Los códigos son los del enum Categoria de Java
const CATEGORIAS = [
  { codigo: 'SUB_8', texto: 'Sub-8' },
  { codigo: 'SUB_10', texto: 'Sub-10' },
  { codigo: 'SUB_12', texto: 'Sub-12' },
  { codigo: 'SUB_14', texto: 'Sub-14' },
  { codigo: 'SUB_16', texto: 'Sub-16' },
  { codigo: 'SUB_18', texto: 'Sub-18' },
  { codigo: 'MAYORES', texto: 'Mayores' },
]

const modalidad = ref<ModalidadCodigo>('RAPIDO')
const categoria = ref('') // '' = todas
const sexo = ref('') // '' = todos
const soloConPartidas = ref(true) // así no sale una lista larga de jugadores con el Elo inicial
const club = ref('') // este filtro se hace aquí, sin volver a pedir al servidor

const datos = ref<Ranking | null>(null)
const error = ref('')
const cargando = ref(false)

async function cargar() {
  cargando.value = true
  error.value = ''
  try {
    datos.value = await obtenerRanking(modalidad.value, categoria.value, sexo.value, soloConPartidas.value)
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    cargando.value = false
  }
}

onMounted(cargar)
// Cualquier filtro que cambie (menos el club) vuelve a pedir el ranking
watch([modalidad, categoria, sexo, soloConPartidas], cargar)

const clubes = computed(() =>
  [...new Set((datos.value?.filas ?? []).map((f) => f.club).filter((c): c is string => !!c))].sort(),
)
// Lo que sale debajo del título en la hoja impresa: "Rápido · Sub-14 · Femenino · Club X"
const subtituloImpresion = computed(() => {
  const partes = [MODALIDADES.find((m) => m.codigo === modalidad.value)?.texto ?? '']
  if (categoria.value) partes.push(CATEGORIAS.find((c) => c.codigo === categoria.value)?.texto ?? categoria.value)
  if (sexo.value) partes.push(sexo.value === 'F' ? 'Femenino' : 'Masculino')
  if (club.value) partes.push(club.value)
  return partes.join(' · ')
})

const filas = computed(() => (datos.value?.filas ?? []).filter((f) => club.value === '' || f.club === club.value))
</script>

<template>
  <EncabezadoImpresion titulo="Ranking Elo" :subtitulo="subtituloImpresion" />

  <div class="encabezado no-imprimir">
    <div>
      <h1>Ranking Elo</h1>
      <p>
        <template v-if="datos?.actualizadoCon">Actualizado con el {{ datos.actualizadoCon }} · </template>
        solo jugadores activos con rating
      </p>
    </div>
    <BotonImprimir v-if="filas.length > 0" />
  </div>

  <div class="filtros no-imprimir">
    <div class="modalidades" role="tablist" aria-label="Modalidad">
      <button
        v-for="m in MODALIDADES"
        :key="m.codigo"
        type="button"
        role="tab"
        :aria-selected="modalidad === m.codigo"
        :class="{ elegida: modalidad === m.codigo }"
        @click="modalidad = m.codigo"
      >
        {{ m.texto }}
      </button>
    </div>

    <div class="selects">
      <label class="campo">
        Categoría
        <select v-model="categoria">
          <option value="">Todas</option>
          <option v-for="c in CATEGORIAS" :key="c.codigo" :value="c.codigo">{{ c.texto }}</option>
        </select>
      </label>
      <label class="campo">
        Sexo
        <select v-model="sexo">
          <option value="">Todos</option>
          <option value="F">Femenino</option>
          <option value="M">Masculino</option>
        </select>
      </label>
      <label class="campo">
        Club
        <select v-model="club">
          <option value="">Todos</option>
          <option v-for="c in clubes" :key="c" :value="c">{{ c }}</option>
        </select>
      </label>
      <label class="casilla">
        <input v-model="soloConPartidas" type="checkbox" />
        Solo quienes ya jugaron torneos valederos
      </label>
    </div>
  </div>

  <p v-if="error" class="error">{{ error }}</p>

  <section class="tarjeta tabla" aria-label="Tabla de ranking">
    <p v-if="cargando && !datos" class="suave">Cargando…</p>
    <p v-else-if="filas.length === 0" class="suave">
      Nadie cumple los filtros.
      <template v-if="soloConPartidas">Prueba quitando «Solo quienes ya jugaron torneos valederos».</template>
    </p>
    <div v-else class="tabla-contenedor">
      <table>
        <thead>
          <tr>
            <th class="izq pos">#</th>
            <th class="izq">Jugador</th>
            <th class="izq">Club</th>
            <th class="izq">Cat.</th>
            <th class="fuerte">Elo</th>
            <th>Último torneo</th>
            <th>Partidas</th>
            <th>Máximo</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="f in filas" :key="f.jugadorId">
            <td class="izq pos">{{ f.posicion }}</td>
            <td class="izq">
              <RouterLink :to="{ path: '/jugadores', query: { jugador: f.jugadorId } }" class="nombre">
                {{ f.nombre }}
              </RouterLink>
            </td>
            <td class="izq suave">{{ f.club ?? '—' }}</td>
            <td class="izq suave">{{ f.categoria }}</td>
            <td class="elo">{{ f.elo }}</td>
            <td
              :class="{ sube: (f.ultimaVariacion ?? 0) > 0, baja: (f.ultimaVariacion ?? 0) < 0, suave: !f.ultimaVariacion }"
              :title="f.ultimoTorneo ?? 'Aún no ha jugado torneos valederos'"
              class="variacion"
            >
              {{ f.ultimaVariacion === null ? '—' : variacion(f.ultimaVariacion) }}
            </td>
            <td class="suave">{{ f.partidas }}</td>
            <td class="suave">{{ f.eloMaximo ?? '—' }}</td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
</template>

<style scoped src="../estilos/vistas/ranking.css"></style>

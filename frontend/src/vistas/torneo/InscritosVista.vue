<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ErrorApi } from '../../api/cliente'
import {
  inscribir,
  listarDisponibles,
  listarInscritos,
  marcarPresente,
  marcarTodos,
  quitarInscrito,
} from '../../api/inscripciones'
import { usarTorneoActual } from '../../composables/torneoActual'
import type { JugadorResumen } from '../../tipos/Jugador'
import type { Inscrito } from '../../tipos/Torneo'
import { normalizar } from '../../utilidades/texto'

/** Pestaña "Inscritos": quién juega, quién llegó (asistencia) e inscribir a más jugadores. */
const props = defineProps<{ id: string }>()
const { torneo, recargar } = usarTorneoActual()

const inscritos = ref<Inscrito[]>([])
const disponibles = ref<JugadorResumen[]>([])
const errores = ref<string[]>([])
const ocupado = ref(false) // mientras una acción está en camino, los botones se desactivan

// Solo en borrador se inscribe, se quita y se marca asistencia
const enBorrador = computed(() => torneo.value?.estadoCodigo === 'BORRADOR')
const presentes = computed(() => inscritos.value.filter((i) => i.presente).length)

async function cargar() {
  inscritos.value = await listarInscritos(props.id)
  disponibles.value = enBorrador.value ? await listarDisponibles(props.id) : []
}

/**
 * Hace una acción que devuelve la lista nueva de inscritos, muestra los errores si los hay
 * y actualiza la cabecera ("Inscritos (n)") y los disponibles.
 */
async function hacer(accion: () => Promise<Inscrito[]>, cambiaElNumero = false) {
  errores.value = []
  ocupado.value = true
  try {
    inscritos.value = await accion()
    if (cambiaElNumero) {
      disponibles.value = await listarDisponibles(props.id)
      await recargar()
    }
  } catch (e) {
    errores.value = e instanceof ErrorApi ? e.errores : [(e as Error).message]
  } finally {
    ocupado.value = false
  }
}

// ---- buscador de jugadores para inscribir
const busqueda = ref('')
/** El Elo en la modalidad del torneo ("Rápido" → j.rapido) */
function eloEnModalidad(j: JugadorResumen): number | null {
  const m = normalizar(torneo.value?.modalidad)
  if (m.startsWith('clas')) return j.clasico
  if (m.startsWith('blitz')) return j.blitz
  return j.rapido
}
const resultados = computed(() => {
  const texto = normalizar(busqueda.value)
  return disponibles.value
    .filter(
      (j) =>
        texto === '' ||
        normalizar(j.nombre).includes(texto) ||
        normalizar(j.documento).includes(texto) ||
        normalizar(j.club).includes(texto),
    )
    .sort((a, b) => (eloEnModalidad(b) ?? -1) - (eloEnModalidad(a) ?? -1))
    .slice(0, 8) // los 8 primeros: si busca, encuentra; si no, ve los más fuertes
})

onMounted(async () => {
  try {
    await cargar()
  } catch (e) {
    errores.value = [(e as Error).message]
  }
})
</script>

<template>
  <ul v-if="errores.length > 0" class="aviso error" role="alert">
    <li v-for="e in errores" :key="e">{{ e }}</li>
  </ul>

  <div class="columnas">
    <!-- ======== inscritos ======== -->
    <section class="tarjeta lista" aria-labelledby="titulo-inscritos">
      <div class="cabecera-lista">
        <div>
          <h2 id="titulo-inscritos" class="titulo-seccion">Jugadores inscritos</h2>
          <p v-if="enBorrador" class="suave">{{ presentes }} de {{ inscritos.length }} presentes</p>
        </div>
        <div v-if="enBorrador && inscritos.length > 0" class="acciones">
          <button class="boton boton-neutro pequeno" :disabled="ocupado" @click="hacer(() => marcarTodos(id, true))">
            Todos presentes
          </button>
          <button class="boton boton-neutro pequeno" :disabled="ocupado" @click="hacer(() => marcarTodos(id, false))">
            Ninguno
          </button>
        </div>
      </div>

      <p v-if="enBorrador" class="ayuda">
        Marca la asistencia el día del torneo: al iniciar, los que no estén presentes salen del torneo.
      </p>

      <p v-if="inscritos.length === 0" class="suave">Todavía no hay jugadores inscritos.</p>
      <div v-else class="tabla-contenedor">
        <table>
          <thead>
            <tr>
              <th class="num">N.º</th>
              <th>Jugador</th>
              <th>Club</th>
              <th>Cat.</th>
              <th class="num">Elo</th>
              <th>{{ enBorrador ? 'Presente' : '' }}</th>
              <th v-if="enBorrador"><span class="solo-lector">Quitar</span></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="i in inscritos" :key="i.jugadorId" :class="{ ausente: enBorrador && !i.presente }">
              <td class="num">{{ i.numero ?? '—' }}</td>
              <td class="nombre">{{ i.nombre }}</td>
              <td class="suave">{{ i.club ?? '—' }}</td>
              <td class="cat">{{ i.categoria }}</td>
              <td class="num">{{ i.elo ?? '—' }}</td>
              <td>
                <input
                  v-if="enBorrador"
                  type="checkbox"
                  :checked="i.presente"
                  :disabled="ocupado"
                  :aria-label="`${i.nombre} presente`"
                  @change="hacer(() => marcarPresente(id, i.jugadorId, !i.presente))"
                />
                <span v-else-if="i.retirado" class="pildora">Retirado</span>
              </td>
              <td v-if="enBorrador">
                <button
                  class="quitar"
                  :disabled="ocupado"
                  :aria-label="`Quitar a ${i.nombre}`"
                  title="Quitar del torneo"
                  @click="hacer(() => quitarInscrito(id, i.jugadorId), true)"
                >
                  ✕
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>

    <!-- ======== inscribir ======== -->
    <aside v-if="enBorrador" class="tarjeta agregar" aria-labelledby="titulo-inscribir">
      <h2 id="titulo-inscribir" class="titulo-seccion">Inscribir jugadores</h2>
      <input v-model="busqueda" type="search" placeholder="Nombre, documento o club" aria-label="Buscar jugador" />
      <p v-if="disponibles.length === 0" class="suave">Todos los jugadores activos ya están inscritos.</p>
      <p v-else-if="resultados.length === 0" class="suave">Nadie coincide con la búsqueda.</p>
      <ul v-else class="resultados">
        <li v-for="j in resultados" :key="j.id">
          <div>
            <strong>{{ j.nombre }}</strong>
            <span class="suave">{{ j.club ?? 'Sin club' }} · {{ j.categoria }}</span>
          </div>
          <span class="elo">{{ eloEnModalidad(j) ?? 'Sin rating' }}</span>
          <button
            class="boton boton-secundario pequeno"
            :disabled="ocupado"
            @click="hacer(() => inscribir(id, j.id), true)"
          >
            + Inscribir
          </button>
        </li>
      </ul>
    </aside>
  </div>
</template>

<style scoped src="../../estilos/vistas/inscritos.css"></style>
<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { actualizarJugador, buscarDuplicados, crearJugador } from '../api/jugadores'
import { ErrorApi } from '../api/cliente'
import type { Duplicado, JugadorDetalle, JugadorFormulario, ModalidadCodigo } from '../tipos/Jugador'

/**
 * Formulario para crear (jugador = null) o editar un jugador.
 * Avisa al padre con "guardado" (trae la ficha nueva) o "cancelar".
 */
const props = defineProps<{ jugador: JugadorDetalle | null }>()
const emit = defineEmits<{
  guardado: [ficha: JugadorDetalle]
  cancelar: []
}>()

const editando = computed(() => props.jugador !== null)

/** Elo actual de una modalidad en la ficha (o null si es nuevo / sin rating) */
function eloDe(m: ModalidadCodigo): number | null {
  return props.jugador?.ratings.find((r) => r.modalidadCodigo === m)?.elo ?? null
}
/** Con partidas valederas el Elo lo calculan los torneos: no se toca a mano */
function eloBloqueado(m: ModalidadCodigo): boolean {
  return (props.jugador?.ratings.find((r) => r.modalidadCodigo === m)?.partidas ?? 0) > 0
}

// reactive: un objeto cuyos campos Vue vigila (como ref, pero sin .value).
// Arranca con los datos del jugador si se está editando, o vacío si es nuevo.
const j = props.jugador
const datos = reactive<JugadorFormulario>({
  nombres: j?.nombres ?? '',
  apellidos: j?.apellidos ?? '',
  documento: j?.documento ?? '',
  fechaNacimiento: j?.fechaNacimiento ?? '',
  sexo: j?.sexo ?? '',
  club: j?.club ?? '',
  fideId: j?.fideId ?? '',
  telefono: j?.telefono ?? '',
  activo: j?.activo ?? true,
  clasico: eloDe('CLASICO'),
  rapido: eloDe('RAPIDO'),
  blitz: eloDe('BLITZ'),
  confirmarDuplicados: false,
})

const ELOS: { codigo: ModalidadCodigo; campo: 'clasico' | 'rapido' | 'blitz'; texto: string }[] = [
  { codigo: 'CLASICO', campo: 'clasico', texto: 'Clásico' },
  { codigo: 'RAPIDO', campo: 'rapido', texto: 'Rápido' },
  { codigo: 'BLITZ', campo: 'blitz', texto: 'Blitz' },
]

/** Una copia de los datos lista para el servidor: un Elo borrado ("") viaja como null */
function paraEnviar(): JugadorFormulario {
  const elo = (v: number | null) => (typeof v === 'number' ? v : null)
  return { ...datos, clasico: elo(datos.clasico), rapido: elo(datos.rapido), blitz: elo(datos.blitz) }
}

const errores = ref<string[]>([])
const duplicados = ref<Duplicado[]>([]) // advertencias que el usuario debe confirmar
const guardando = ref(false)

async function guardar() {
  errores.value = []
  guardando.value = true
  const cuerpo = paraEnviar()
  try {
    // 1. ¿Se parece a alguien? Solo la primera vez: si ya confirmó, no se vuelve a preguntar
    if (!datos.confirmarDuplicados) {
      const encontrados = await buscarDuplicados(props.jugador?.id ?? null, cuerpo)
      const bloqueantes = encontrados.filter((d) => d.bloqueante)
      if (bloqueantes.length > 0) {
        errores.value = bloqueantes.map((d) => `${d.motivo}: ${d.nombre}. Ese jugador ya está registrado.`)
        return
      }
      if (encontrados.length > 0) {
        duplicados.value = encontrados // se muestra el aviso y se espera a "Es otra persona, guardar"
        return
      }
    }
    // 2. Guardar
    const ficha = editando.value ? await actualizarJugador(props.jugador!.id, cuerpo) : await crearJugador(cuerpo)
    emit('guardado', ficha)
  } catch (e) {
    errores.value = e instanceof ErrorApi ? e.errores : [(e as Error).message]
  } finally {
    guardando.value = false
  }
}

function confirmarYGuardar() {
  datos.confirmarDuplicados = true
  duplicados.value = []
  guardar()
}

function revisarDatos() {
  duplicados.value = []
}
</script>

<template>
  <!-- @submit.prevent: Enter también guarda, y el navegador no recarga la página -->
  <form class="formulario" @submit.prevent="guardar">
    <h2>{{ editando ? 'Editar jugador' : 'Nuevo jugador' }}</h2>

    <div class="fila">
      <label class="campo">
        Nombres *
        <input v-model="datos.nombres" required autofocus />
      </label>
      <label class="campo">
        Apellidos *
        <input v-model="datos.apellidos" required />
      </label>
    </div>

    <div class="fila">
      <label class="campo">
        Documento
        <input v-model="datos.documento" inputmode="numeric" />
      </label>
      <label class="campo">
        Fecha de nacimiento
        <input v-model="datos.fechaNacimiento" type="date" />
      </label>
      <label class="campo corto">
        Sexo
        <select v-model="datos.sexo">
          <option value="">—</option>
          <option value="F">Femenino</option>
          <option value="M">Masculino</option>
        </select>
      </label>
    </div>

    <div class="fila">
      <label class="campo">
        Club
        <input v-model="datos.club" />
      </label>
      <label class="campo">
        Teléfono
        <input v-model="datos.telefono" type="tel" />
      </label>
      <label class="campo">
        FIDE ID
        <input v-model="datos.fideId" inputmode="numeric" />
      </label>
    </div>

    <fieldset class="elos">
      <legend>Elo inicial</legend>
      <p class="ayuda">Vacío = el Elo inicial de la fundación. Si tiene Elo FIDE, escríbelo.</p>
      <div class="fila">
        <label v-for="e in ELOS" :key="e.codigo" class="campo">
          {{ e.texto }}
          <!-- v-model.number: guarda un número; si se borra queda "" (paraEnviar lo vuelve null) -->
          <input
            v-model.number="datos[e.campo]"
            type="number"
            min="100"
            max="3000"
            :disabled="eloBloqueado(e.codigo)"
          />
          <small v-if="eloBloqueado(e.codigo)">Se calcula con los torneos</small>
        </label>
      </div>
    </fieldset>

    <label v-if="editando" class="casilla">
      <input v-model="datos.activo" type="checkbox" />
      Activo (los inactivos no aparecen en la lista ni se pueden inscribir)
    </label>

    <!-- Avisos -->
    <ul v-if="errores.length > 0" class="aviso error" role="alert">
      <li v-for="e in errores" :key="e">{{ e }}</li>
    </ul>

    <div v-if="duplicados.length > 0" class="aviso advertencia" role="alert">
      <p>Puede que este jugador ya esté registrado:</p>
      <ul>
        <li v-for="d in duplicados" :key="d.id">
          <strong>{{ d.nombre }}</strong> — {{ d.motivo }}
        </li>
      </ul>
      <div class="botones">
        <button type="button" class="boton boton-neutro" @click="revisarDatos">Revisar datos</button>
        <button type="button" class="boton boton-primario" @click="confirmarYGuardar">
          Es otra persona, guardar
        </button>
      </div>
    </div>

    <div v-else class="botones">
      <button type="button" class="boton boton-neutro" @click="emit('cancelar')">Cancelar</button>
      <button type="submit" class="boton boton-primario" :disabled="guardando">
        {{ guardando ? 'Guardando…' : 'Guardar' }}
      </button>
    </div>
  </form>
</template>

<style scoped src="../estilos/componentes/formulario-jugador.css"></style>
<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { actualizarJugador, buscarDuplicados, crearJugador, listarClubes } from '../api/jugadores'
import { obtenerConfiguracion } from '../api/configuracion'
import { ErrorApi } from '../api/cliente'
import { usarFundacion } from '../composables/fundacion'
import type { Duplicado, JugadorDetalle, JugadorFormulario, ModalidadCodigo } from '../tipos/Jugador'
import { usarEsc } from '../composables/teclaEsc'
import CampoFecha from './CampoFecha.vue'
import CampoSugerencias from './CampoSugerencias.vue'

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
usarEsc(() => emit('cancelar')) // Esc = Cancelar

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
const { fundacion } = usarFundacion()
const datos = reactive<JugadorFormulario>({
  nombres: j?.nombres ?? '',
  apellidos: j?.apellidos ?? '',
  documento: j?.documento ?? '',
  fechaNacimiento: j?.fechaNacimiento ?? '',
  sexo: j?.sexo ?? '',
  club: j ? (j.club ?? '') : fundacion.value.nombre, // nuevo: casi todos son del club
  nivel: j?.nivel ?? '',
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

// Sugerencias para el club y la lista de niveles (los define el árbitro en Configuración)
const clubes = ref<string[]>([])
const niveles = ref<string[]>([])
const hoy = new Date().toISOString().slice(0, 10)
onMounted(async () => {
  try {
    const [lista, config] = await Promise.all([listarClubes(), obtenerConfiguracion()])
    clubes.value = [...new Set([fundacion.value.nombre, ...lista])]
    // un nivel que ya no existe en la lista se sigue mostrando para no perderlo al guardar
    niveles.value = datos.nivel && !config.niveles.includes(datos.nivel) ? [...config.niveles, datos.nivel] : config.niveles
  } catch {
    // sin sugerencias se puede escribir igual
  }
})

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
      <div class="campo">
        <label for="fecha-nacimiento">Fecha de nacimiento</label>
        <CampoFecha id="fecha-nacimiento" v-model="datos.fechaNacimiento" :max="hoy" :anio-desde="1920" />
      </div>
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
      <div class="campo">
        <label for="club">Club</label>
        <CampoSugerencias id="club" v-model="datos.club" :opciones="clubes" />
      </div>
      <label class="campo corto">
        Nivel
        <select v-model="datos.nivel">
          <option value="">—</option>
          <option v-for="n in niveles" :key="n" :value="n">{{ n }}</option>
        </select>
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
      <p class="ayuda">Vacío = el Elo inicial del club. Si tiene Elo FIDE, escríbelo.</p>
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
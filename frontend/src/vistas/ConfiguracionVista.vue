<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ErrorApi } from '../api/cliente'
import { guardarFundacion, guardarReglasElo, obtenerConfiguracion } from '../api/configuracion'
import { crearRespaldo, obtenerRespaldos, restaurarRespaldo } from '../api/respaldos'
import isotipo from '../assets/marca/isotipo-claro.png'
import BotonConfirmar from '../componentes/BotonConfirmar.vue'
import { usarFundacion } from '../composables/fundacion'
import { usarUltimaCopia } from '../composables/ultimaCopia'
import type { Configuracion, Fundacion, ReglasElo } from '../tipos/Configuracion'
import type { Respaldos } from '../tipos/Respaldos'
import { abrirCarpetaRespaldos, enEscritorio } from '../utilidades/escritorio'
import { cuando, tamano } from '../utilidades/formatos'

/**
 * Configuración: las reglas del Elo, los datos de la fundación (nombre, ciudad y logo) y las
 * copias de seguridad. Cada tarjeta funciona por separado.
 */
const { cargarFundacion } = usarFundacion()

const cargado = ref(false)
const errorCarga = ref('')

// Una copia editable de cada parte; se llena al cargar
const elo = reactive<ReglasElo>({
  eloInicial: 1600,
  kBajo: 40,
  kMedio: 20,
  kAlto: 10,
  umbralMedio: 1800,
  umbralAlto: 2000,
  piso: 600,
  reglaDe400: true,
})
const fundacion = reactive<Fundacion>({ nombre: '', ciudad: '', logo: null })

/** Estado de cada tarjeta: errores, mensaje de "guardado" y si está guardando */
function estadoTarjeta() {
  return reactive({ errores: [] as string[], ok: '', guardando: false })
}
const estadoElo = estadoTarjeta()
const estadoFundacion = estadoTarjeta()

function llenar(c: Configuracion) {
  Object.assign(elo, c.elo)
  Object.assign(fundacion, c.fundacion, { ciudad: c.fundacion.ciudad ?? '' })
}

onMounted(async () => {
  try {
    llenar(await obtenerConfiguracion())
    cargado.value = true
  } catch (e) {
    errorCarga.value = (e as Error).message
  }
})

/** Guarda una tarjeta: muestra errores o "Guardado" y vuelve a llenar con lo que quedó guardado */
async function guardar(estado: ReturnType<typeof estadoTarjeta>, accion: () => Promise<Configuracion>) {
  estado.errores = []
  estado.ok = ''
  estado.guardando = true
  try {
    llenar(await accion())
    estado.ok = 'Guardado.'
  } catch (e) {
    estado.errores = e instanceof ErrorApi ? e.errores : [(e as Error).message]
  } finally {
    estado.guardando = false
  }
}

function guardarElo() {
  guardar(estadoElo, () => guardarReglasElo({ ...elo }))
}

async function guardarDatos() {
  await guardar(estadoFundacion, () => guardarFundacion({ ...fundacion }))
  await cargarFundacion() // el menú muestra el nombre y el logo nuevos
}

// ---- logo: el archivo se lee aquí y se guarda como texto (data URL) en la configuración
const MAX_BYTES = 500 * 1024

function elegirLogo(evento: Event) {
  const archivo = (evento.target as HTMLInputElement).files?.[0]
  if (!archivo) return
  estadoFundacion.errores = []
  if (!archivo.type.startsWith('image/')) {
    estadoFundacion.errores = ['Elige una imagen (PNG, JPG o SVG).']
    return
  }
  if (archivo.size > MAX_BYTES) {
    estadoFundacion.errores = ['El logo es muy grande: usa una imagen de menos de 500 KB.']
    return
  }
  const lector = new FileReader()
  lector.onload = () => {
    fundacion.logo = lector.result as string // "data:image/png;base64,..."
  }
  lector.readAsDataURL(archivo)
}

// ---- copias de seguridad
const { cargarUltimaCopia } = usarUltimaCopia()
const respaldos = ref<Respaldos | null>(null)
const estadoCopias = estadoTarjeta()
const VISIBLES = 5
const verTodas = ref(false)
const copiasVisibles = computed(() =>
  verTodas.value ? (respaldos.value?.copias ?? []) : (respaldos.value?.copias ?? []).slice(0, VISIBLES),
)
// "Abrir carpeta" solo funciona dentro de la app de escritorio (en el navegador no hay puente)
const puedeAbrirCarpeta = enEscritorio()

onMounted(async () => {
  try {
    respaldos.value = await obtenerRespaldos()
  } catch (e) {
    estadoCopias.errores = [(e as Error).message]
  }
})

async function crearCopia() {
  estadoCopias.errores = []
  estadoCopias.ok = ''
  estadoCopias.guardando = true
  try {
    respaldos.value = await crearRespaldo()
    estadoCopias.ok = 'Copia creada.'
    await cargarUltimaCopia() // el pie del menú
  } catch (e) {
    estadoCopias.errores = e instanceof ErrorApi ? e.errores : [(e as Error).message]
  } finally {
    estadoCopias.guardando = false
  }
}

async function restaurar(archivo: string) {
  estadoCopias.errores = []
  estadoCopias.ok = ''
  estadoCopias.guardando = true
  try {
    await restaurarRespaldo(archivo)
    // Cambió toda la base de datos: se recarga la app entera para no mostrar datos viejos
    window.location.reload()
  } catch (e) {
    estadoCopias.errores = e instanceof ErrorApi ? e.errores : [(e as Error).message]
    estadoCopias.guardando = false
  }
}
</script>

<template>
  <div class="encabezado">
    <div>
      <h1>Configuración</h1>
      <p>Reglas del Elo y datos de la fundación.</p>
    </div>
  </div>

  <p v-if="errorCarga" class="error">{{ errorCarga }}</p>

  <div v-if="cargado" class="columnas">
    <!-- ======== reglas del Elo ======== -->
    <form class="tarjeta" aria-labelledby="titulo-elo" @submit.prevent="guardarElo">
      <h2 id="titulo-elo" class="titulo-seccion">Reglas del Elo</h2>
      <p class="ayuda">
        Valen desde el próximo cálculo: la vista previa de los torneos en curso y el Elo de los jugadores
        nuevos. Lo que ya se aplicó no cambia.
      </p>

      <div class="rejilla">
        <label class="campo">
          Elo inicial
          <input v-model.number="elo.eloInicial" type="number" min="100" max="3000" required />
          <small>Para quien no tiene Elo FIDE</small>
        </label>
        <label class="campo">
          Piso
          <input v-model.number="elo.piso" type="number" min="100" required />
          <small>Nadie baja de este valor</small>
        </label>
      </div>

      <fieldset class="tramos">
        <legend>Factor K según el Elo</legend>
        <div class="rejilla">
          <label class="campo">
            K por debajo de {{ elo.umbralMedio }}
            <input v-model.number="elo.kBajo" type="number" min="1" max="100" required />
          </label>
          <label class="campo">
            K medio desde
            <input v-model.number="elo.umbralMedio" type="number" min="100" required />
          </label>
          <label class="campo">
            K medio
            <input v-model.number="elo.kMedio" type="number" min="1" max="100" required />
          </label>
          <label class="campo">
            K alto desde
            <input v-model.number="elo.umbralAlto" type="number" min="100" required />
          </label>
          <label class="campo">
            K alto
            <input v-model.number="elo.kAlto" type="number" min="1" max="100" required />
          </label>
        </div>
        <p class="resumen">
          K {{ elo.kBajo }} hasta {{ elo.umbralMedio - 1 }} · K {{ elo.kMedio }} de {{ elo.umbralMedio }} a
          {{ elo.umbralAlto - 1 }} · K {{ elo.kAlto }} desde {{ elo.umbralAlto }}
        </p>
      </fieldset>

      <label class="casilla">
        <input v-model="elo.reglaDe400" type="checkbox" />
        Regla de los 400 puntos (una diferencia mayor cuenta como 400)
      </label>

      <ul v-if="estadoElo.errores.length > 0" class="aviso error" role="alert">
        <li v-for="e in estadoElo.errores" :key="e">{{ e }}</li>
      </ul>
      <div class="pie">
        <span v-if="estadoElo.ok" class="ok" role="status">{{ estadoElo.ok }}</span>
        <button type="submit" class="boton boton-primario" :disabled="estadoElo.guardando">
          {{ estadoElo.guardando ? 'Guardando…' : 'Guardar reglas' }}
        </button>
      </div>
    </form>

    <div class="lado">
      <!-- ======== datos de la fundación ======== -->
      <form class="tarjeta" aria-labelledby="titulo-fundacion" @submit.prevent="guardarDatos">
        <h2 id="titulo-fundacion" class="titulo-seccion">Datos de la fundación</h2>
        <p class="ayuda">Salen en el menú y saldrán en los reportes impresos.</p>

        <label class="campo">
          Nombre *
          <input v-model="fundacion.nombre" required maxlength="80" />
        </label>
        <label class="campo">
          Ciudad
          <input v-model="fundacion.ciudad" placeholder="Popayán" />
        </label>

        <div class="logo-fila">
          <div class="logo-cuadro">
            <img v-if="fundacion.logo" :src="fundacion.logo" alt="Logo de la fundación" />
            <img v-else :src="isotipo" alt="Isotipo del club (por defecto)" class="por-defecto" />
          </div>
          <div class="logo-botones">
            <!-- El input de archivo va escondido dentro de un label con aspecto de botón -->
            <label class="boton boton-neutro pequeno">
              {{ fundacion.logo ? 'Cambiar logo' : 'Subir logo' }}
              <input type="file" accept="image/*" class="solo-lector" @change="elegirLogo" />
            </label>
            <button v-if="fundacion.logo" type="button" class="boton boton-neutro pequeno" @click="fundacion.logo = null">
              Quitar
            </button>
            <small v-if="!fundacion.logo" class="suave">Sin logo propio se usa el isotipo del club.</small>
          </div>
        </div>

        <ul v-if="estadoFundacion.errores.length > 0" class="aviso error" role="alert">
          <li v-for="e in estadoFundacion.errores" :key="e">{{ e }}</li>
        </ul>
        <div class="pie">
          <span v-if="estadoFundacion.ok" class="ok" role="status">{{ estadoFundacion.ok }}</span>
          <button type="submit" class="boton boton-primario" :disabled="estadoFundacion.guardando">
            {{ estadoFundacion.guardando ? 'Guardando…' : 'Guardar datos' }}
          </button>
        </div>
      </form>

      <!-- ======== copias de seguridad ======== -->
      <section class="tarjeta" aria-labelledby="titulo-copias">
        <h2 id="titulo-copias" class="titulo-seccion">Copias de seguridad</h2>
        <p class="ayuda">
          Se hacen solas al cerrar cada ronda, antes de aplicar el Elo y al cerrar la app. Se guardan las
          últimas 20.
        </p>

        <ul v-if="respaldos && respaldos.copias.length > 0" class="copias">
          <li v-for="c in copiasVisibles" :key="c.archivo">
            <div class="copia-datos">
              <strong>{{ cuando(c.fecha) }}</strong>
              <span class="suave">{{ c.motivo }} · {{ tamano(c.bytes) }}</span>
            </div>
            <BotonConfirmar
              texto="Restaurar"
              pregunta="¿Volver a esta copia? Lo de después se pierde (antes se guarda una copia de cómo está ahora)."
              confirmar="Sí, restaurar"
              clase="boton-neutro"
              :deshabilitado="estadoCopias.guardando"
              @confirmado="restaurar(c.archivo)"
            />
          </li>
        </ul>
        <p v-else-if="respaldos" class="suave">Todavía no hay copias.</p>
        <button
          v-if="respaldos && respaldos.copias.length > VISIBLES"
          type="button"
          class="enlace"
          @click="verTodas = !verTodas"
        >
          {{ verTodas ? 'Ver menos' : `Ver las ${respaldos.copias.length}` }}
        </button>

        <p v-if="respaldos" class="ubicacion">
          <span class="suave">Están en</span> <code>{{ respaldos.carpeta }}</code>
          <button v-if="puedeAbrirCarpeta" type="button" class="enlace" @click="abrirCarpetaRespaldos">
            Abrir carpeta
          </button>
        </p>

        <ul v-if="estadoCopias.errores.length > 0" class="aviso error" role="alert">
          <li v-for="e in estadoCopias.errores" :key="e">{{ e }}</li>
        </ul>
        <div class="pie">
          <span v-if="estadoCopias.ok" class="ok" role="status">{{ estadoCopias.ok }}</span>
          <button type="button" class="boton boton-primario" :disabled="estadoCopias.guardando" @click="crearCopia">
            {{ estadoCopias.guardando ? 'Un momento…' : 'Crear copia ahora' }}
          </button>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped src="../estilos/vistas/configuracion.css"></style>

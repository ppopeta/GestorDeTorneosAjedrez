import { createRouter, createWebHashHistory } from 'vue-router'
import TorneosVista from './vistas/TorneosVista.vue'
import ClasificacionVista from './vistas/torneo/ClasificacionVista.vue'
import ProximamenteVista from './vistas/ProximamenteVista.vue'
import JugadoresVista from './vistas/JugadoresVista.vue'
import TorneoFormularioVista from './vistas/torneo/TorneoFormularioVista.vue'

/**
 * Las pantallas de la app. Modo "hash" (/#/torneos): el servidor solo sirve index.html
 * y Vue decide qué mostrar, sin configurar nada en Javalin.
 */
export const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/', redirect: '/torneos' },
    { path: '/torneos', component: TorneosVista },
    // "nuevo" va antes que ":id": si no, /torneos/nuevo se leería como el torneo con id "nuevo"
    { path: '/torneos/nuevo', component: TorneoFormularioVista },
    { path: '/torneos/:id/editar', component: TorneoFormularioVista, props: true },
    // props: true → el :id de la ruta llega como prop "id" a la vista
    { path: '/torneos/:id/clasificacion', component: ClasificacionVista, props: true },
    { path: '/jugadores', component: JugadoresVista },
    // Secciones que aún no existen en la web: props fijas → la misma vista con otro título
    { path: '/ranking', component: ProximamenteVista, props: { titulo: 'Ranking Elo' } },
    { path: '/configuracion', component: ProximamenteVista, props: { titulo: 'Configuración' } },
  ],
})
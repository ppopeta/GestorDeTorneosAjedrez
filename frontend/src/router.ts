import { createRouter, createWebHashHistory } from 'vue-router'
import JugadoresVista from './vistas/JugadoresVista.vue'
import ProximamenteVista from './vistas/ProximamenteVista.vue'
import TorneosVista from './vistas/TorneosVista.vue'
import CierreEloVista from './vistas/torneo/CierreEloVista.vue'
import ClasificacionVista from './vistas/torneo/ClasificacionVista.vue'
import InscritosVista from './vistas/torneo/InscritosVista.vue'
import RondasVista from './vistas/torneo/RondasVista.vue'
import TorneoFormularioVista from './vistas/torneo/TorneoFormularioVista.vue'
import TorneoVista from './vistas/torneo/TorneoVista.vue'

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

    // La página del torneo: cabecera + pestañas. Cada pestaña es una ruta HIJA que se dibuja
    // dentro del <RouterView /> de TorneoVista. props: true → el :id llega como prop a cada una.
    {
      path: '/torneos/:id',
      component: TorneoVista,
      props: true,
      children: [
        { path: '', redirect: (ruta) => `/torneos/${ruta.params.id}/inscritos` },
        { path: 'inscritos', component: InscritosVista, props: true },
        { path: 'rondas', component: RondasVista, props: true },
        { path: 'clasificacion', component: ClasificacionVista, props: true },
        { path: 'elo', component: CierreEloVista, props: true },
      ],
    },

    { path: '/jugadores', component: JugadoresVista },

    // Secciones que aún no existen en la web: props fijas → la misma vista con otro título
    { path: '/ranking', component: ProximamenteVista, props: { titulo: 'Ranking Elo' } },
    { path: '/configuracion', component: ProximamenteVista, props: { titulo: 'Configuración' } },
  ],
})
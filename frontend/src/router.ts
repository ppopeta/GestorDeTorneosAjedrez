import { createRouter, createWebHashHistory } from 'vue-router'
import TorneosVista from './vistas/TorneosVista.vue'
import ClasificacionVista from './vistas/torneo/ClasificacionVista.vue'

/**
 * Las pantallas de la app. Modo "hash" (/#/torneos): el servidor solo sirve index.html
 * y Vue decide qué mostrar, sin configurar nada en Javalin.
 */
export const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/', redirect: '/torneos' },
    { path: '/torneos', component: TorneosVista },
    // props: true → el :id de la ruta llega como prop "id" a la vista
    { path: '/torneos/:id/clasificacion', component: ClasificacionVista, props: true },
  ],
})
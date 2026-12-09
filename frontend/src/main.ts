import { createApp } from 'vue'
import App from './App.vue'
import { router } from './router'

// Fuentes empaquetadas con la app (no se descargan de internet). Solo el alfabeto latino
// (incluye tildes y ñ) y solo los grosores que usa el diseño.
import '@fontsource/inter/latin-400.css'
import '@fontsource/inter/latin-500.css'
import '@fontsource/inter/latin-600.css'
import '@fontsource/inter/latin-700.css'
import '@fontsource/space-grotesk/latin-500.css'
import '@fontsource/space-grotesk/latin-700.css'

import './estilos/variables.css'
import './estilos/base.css'

createApp(App).use(router).mount('#app')
import { createApp } from 'vue'
import App from './App.vue'
import { router } from './router'
import './estilos/variables.css'
import './estilos/base.css'

createApp(App).use(router).mount('#app')
import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [vue()],
  // Rutas relativas: así funciona igual servido por Javalin que abierto desde cualquier carpeta
  base: './',
  build: {
    // Lo que compila Vite va a los recursos de Java, y de ahí dentro del .jar
    outDir: '../src/main/resources/web',
    emptyOutDir: true,
    // JavaScript que entienda también una WebView no tan nueva
    target: 'es2020',
  },
  server: {
    // En desarrollo (npm run dev), las llamadas a /api se mandan al Java que corre en el puerto 7070
    proxy: { '/api': 'http://127.0.0.1:7070' },
  },
})
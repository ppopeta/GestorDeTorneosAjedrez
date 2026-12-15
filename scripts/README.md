# Scripts

## `poblar-demo.mjs`: datos de prueba

Llena una base de datos **vacía** con 36 jugadores y 8 torneos (uno en cada estado: borrador,
en curso con una ronda a medias, finalizado con el Elo pendiente y varios con el Elo aplicado,
en clásico, rápido y blitz, con puntuación infantil, doble suizo y un retiro). Sirve para ver
todas las pantallas con contenido.

Usa la API de la app, así que todo pasa por las mismas reglas que la interfaz y el Elo se calcula
de verdad. Los resultados salen al azar pero con semilla fija: siempre son los mismos.

**1. Arranca la app con una base aparte** (así no se mezcla con tus datos) y el puerto fijo:

```powershell
mvn javafx:run "-Dmain.class=co.fundacion.ajedrez.escritorio.PruebaWebLauncher" "-Dajedrez.puerto=7070" "-Dajedrez.home=D:\proyectos\ajedrez-demo"
```

**2. En otra terminal, desde la raíz del proyecto:**

```powershell
node scripts/poblar-demo.mjs
```

**3.** En la ventana de la app, ve a otra sección y vuelve (o presiona F5 en el navegador).

Para empezar de cero, cierra la app y borra la carpeta `D:\proyectos\ajedrez-demo`.
Para volver a tus datos de siempre, arranca la app sin `-Dajedrez.home`.

Si la base ya tiene torneos, el script no hace nada.

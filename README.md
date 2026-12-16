# Ajedrez Para Todos

Aplicación de escritorio para que el **Club Deportivo Ajedrez Para Todos** (Popayán) organice torneos de ajedrez y lleve el **Elo propio** de sus jugadores (clásico, rápido y blitz). Funciona sin internet: todo se guarda en una base SQLite local.

📘 **Manual de uso:** [`docs/manual/MANUAL.md`](docs/manual/MANUAL.md) · Identidad del club (colores y logos): [`docs/marca/`](docs/marca/README.md)

Stack: **Java 25 · JavaFX 25 (solo la ventana y el WebView) · Javalin · SQLite · Vue 3 + TypeScript + Vite · Maven · JUnit 5**.

## Cómo funciona

La app es una ventana de escritorio (JavaFX) que muestra una interfaz web. Al abrirse:

1. `App` arranca un servidor local (Javalin) en `127.0.0.1`, en un puerto libre. No es accesible desde otros computadores.
2. La ventana carga la interfaz (Vue, ya compilada dentro del `.jar`), y esta le pide los datos a la API (`/api/...`).
3. La lógica (Elo, emparejamientos, desempates) está toda en Java y tiene pruebas. La interfaz solo muestra y envía datos.

## Requisitos

| Herramienta | Versión | Para qué |
| --- | --- | --- |
| JDK | 25 (Temurin) | Compilar y ejecutar |
| Maven | 3.9+ | Dependencias y build |
| Node.js | 22+ | Solo para trabajar en la interfaz (`npm run dev`) |
| VS Code | cualquiera reciente | Editor (extensiones de Java y Vue) |

## Cómo ejecutarlo

```powershell
git clone https://github.com/ppopeta/GestorDeTorneosAjedrez
cd GestorDeTorneosAjedrez
mvn test                                 # pruebas de Java
cd frontend; npm install; npm run build; cd ..
mvn javafx:run                           # abre la aplicación
```

### Trabajar en la interfaz (recarga al guardar)

```powershell
# Terminal 1: el Java en un puerto fijo
mvn javafx:run "-Dajedrez.puerto=7070"
# Terminal 2: Vite manda las llamadas /api al 7070
cd frontend; npm run dev
```

Y se abre en el navegador la dirección que muestra Vite. Para que la ventana de la app muestre los cambios hay que volver a hacer `npm run build`.

### Datos

La primera vez crea la base de datos en:

- Windows: `%APPDATA%\AjedrezFundacion\ajedrez.db`
- Linux/macOS: `~/.ajedrez-fundacion/ajedrez.db`

Las copias de seguridad quedan en la carpeta `backups` de esa misma carpeta: al cerrar cada ronda, antes de aplicar el Elo, al cerrar la app y desde Configuración. Se guardan las últimas 20.

Para usar otra carpeta (por ejemplo, datos de prueba): `-Dajedrez.home=D:\proyectos\ajedrez-demo`. Para llenarla con datos de ejemplo, ver `scripts/README.md`.

## Estructura

```text
src/main/java/co/fundacion/ajedrez/
├── Launcher.java / App.java     arranque: servidor local + ventana con WebView
├── escritorio/                  lo que la página le pide a la app (imprimir, abrir carpeta)
├── web/                         ServidorWeb (rutas), api/ (una clase por pantalla), dto/
├── service/                     casos de uso y validaciones
├── domain/                      reglas puras, sin JavaFX ni SQL
│   ├── model/                   Jugador, Torneo, Partida, Modalidad, Categoria...
│   ├── elo/                     EloCalculator, KFactorPolicy, EloConfig
│   └── ...                      emparejamientos (round robin, suizo) y desempates
├── repository/                  SQL
└── infra/                       base de datos, migraciones, rutas, AppContext
src/main/resources/
├── db/migration/                V1__esquema_inicial.sql... + migraciones.txt
└── web/                         la interfaz compilada (la genera npm run build, no se edita)
frontend/src/
├── vistas/                      una pantalla por archivo .vue
├── componentes/                 piezas reutilizables (BotonConfirmar, GraficaElo...)
├── estilos/                     todo el CSS (los .vue solo lo enlazan)
├── api/ · tipos/                llamadas a /api y sus tipos
└── composables/ · utilidades/   estado compartido y formatos
```

Reglas de oro:

- **`domain` no importa nada de `repository`, `web` ni JavaFX.** Así la lógica de ajedrez se prueba con tests rápidos.
- **La lógica va en Java, no en Vue.** Las clases de `web/api` son Java puro y tienen pruebas; `ServidorWeb` solo conecta rutas.
- **El CSS va en `frontend/src/estilos/`**, nunca dentro de los `.vue`.

## Base de datos y migraciones

Al arrancar, `Migrador` ejecuta los scripts de `db/migration/` que falten, en el orden de `migraciones.txt`, y los anota en la tabla `schema_version`.

Para cambiar el esquema:

1. Crear `V<n>__descripcion.sql` (nunca editar uno que ya existe: puede estar en el PC de la fundación).
2. Agregarlo al final de `migraciones.txt`.

## Estado

- [x] Sprints 0–1: proyecto base, base de datos con migraciones, jugadores, Elo de la fundación
- [x] Sprint 2: torneos, inscripción, round robin, resultados
- [x] Sprint 3: suizo y doble suizo, editor de emparejamientos, resultados especiales
- [x] Sprint 4: clasificación con desempates, cierre de torneo y Elo
- [x] Sprint 5: interfaz web (Vue) dentro de la app
- [x] Sprint 6: torneo completo en la web, ranking y configuración
- [x] Sprint 7: imprimir/PDF, copias de seguridad, importar CSV, corregir resultados, instalador `.msi`, identidad del club y manual

## Flujo de trabajo con Git

```powershell
git checkout develop
git checkout -b feature/nombre     # una rama por funcionalidad
# ...cambios...
mvn test
git commit -m "Descripción del cambio"
git push -u origin feature/nombre  # Pull Request hacia develop
```

`main` solo recibe versiones (merge de `develop`). GitHub Actions compila y corre las pruebas en cada push (`.github/workflows/build.yml`).
# Ajedrez Fundación

Aplicación de escritorio para que una fundación local organice torneos de ajedrez y lleve el **Elo propio** de sus jugadores (clásico, rápido y blitz). Funciona sin internet: todo se guarda en una base SQLite local.

Stack: **Java 25 · JavaFX 25 (FXML) · SQLite · Maven · JUnit 5**.

## Requisitos

| Herramienta | Versión | Para qué |
| --- | --- | --- |
| JDK | 25 (Temurin u Oracle) | Compilar y ejecutar |
| Maven | 3.9+ (IntelliJ ya lo trae) | Dependencias y build |
| IntelliJ IDEA Community | cualquiera reciente | IDE recomendado |
| Scene Builder (Gluon) | 23+ | Editar los `.fxml` visualmente |

## Cómo ejecutarlo

```bash
git clone [https://github.com/ppopeta/GestorDeTorneosAjedrez>](https://github.com/ppopeta/GestorDeTorneosAjedrez)
cd ajedrez-fundacion
mvn javafx:run        # abre la aplicación
mvn test              # corre las pruebas
```

En IntelliJ: *File → Open* → carpeta del proyecto → en la pestaña Maven, `Plugins → javafx → javafx:run`.

La primera vez crea la base de datos en:

- Windows: `%APPDATA%\AjedrezFundacion\ajedrez.db`
- Linux/macOS: `~/.ajedrez-fundacion/ajedrez.db`

Para usar otra carpeta (por ejemplo, datos de prueba), agrega la opción de VM `-Dajedrez.home=C:\temp\ajedrez` en la configuración de ejecución de IntelliJ.

## Estructura

```text
src/main/java/co/fundacion/ajedrez/
├── Launcher.java / App.java     arranque
├── ui/                          controladores JavaFX (una carpeta por pantalla)
│   └── jugadores/
├── service/                     casos de uso y validaciones (JugadorService)
├── domain/                      reglas puras, sin JavaFX ni SQL
│   ├── model/                   Jugador, Rating, Modalidad, Categoria...
│   └── elo/                     EloCalculator, KFactorPolicy, EloConfig
├── repository/                  SQL (JugadorRepository)
└── infra/                       base de datos, migraciones, rutas, AppContext
src/main/resources/
├── fxml/                        vistas
├── css/app.css                  estilos
└── db/migration/                V1__esquema_inicial.sql + migraciones.txt
```

Regla de oro: **`domain` no importa nada de `ui`, `repository` ni JavaFX**. Así la lógica de ajedrez se prueba con tests rápidos.

## Base de datos y migraciones

Al arrancar, `Migrador` ejecuta los scripts de `db/migration/` que falten, en el orden de `migraciones.txt`, y los anota en la tabla `schema_version`.

Para cambiar el esquema:

1. Crear `V2__descripcion.sql` (nunca editar `V1`, que ya puede estar en el PC de la fundación).
2. Agregarlo al final de `migraciones.txt`.

## Estado (sprint 0–1)

- [x] Proyecto base, menú lateral y estilos
- [x] Base de datos SQLite con migraciones
- [x] Jugadores: lista, búsqueda, filtros, ficha, crear y editar (RF-01, RF-02)
- [x] Detección de duplicados por documento o nombre + fecha (RF-25)
- [x] Elo de la fundación: inicial 1600 (o el Elo FIDE), K = 40 / 20 / 10 según 1800 y 2000, regla de los 400; categorías por edad. Con pruebas
- [ ] Sprint 2: torneos, inscripción y asistencia, round robin, resultados
- [ ] Sprint 3: suizo / doble suizo, editor de emparejamientos, resultados especiales
- [ ] Sprint 4: clasificación con desempates, cierre de torneo, Elo y ranking
- [ ] Sprint 5: reportes PDF, respaldos, instalador `.msi`

## Flujo de trabajo con Git

```bash
git checkout -b feature/torneos     # una rama por funcionalidad
# ...cambios...
mvn test
git commit -m "Torneos: crear y listar"
git push -u origin feature/torneos  # y abrir un Pull Request
```

GitHub Actions compila y corre las pruebas en cada push (`.github/workflows/build.yml`).

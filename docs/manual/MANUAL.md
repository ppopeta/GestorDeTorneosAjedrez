# Manual de uso — Ajedrez Para Todos

Versión 1.0.0 · diciembre de 2026 · Club Deportivo Ajedrez Para Todos, Popayán

## Introducción

Ajedrez Para Todos 1.0.0 es la aplicación de escritorio del Club Deportivo Ajedrez Para Todos (Popayán) para organizar torneos y llevar el Elo propio del club en clásico, rápido y blitz. Funciona sin internet: todos los datos quedan en el computador donde se instala.

Este manual es para quien dirige los torneos del club. Da por conocidos los sistemas de juego, los desempates y el cálculo de Elo, y cierra con una referencia técnica para quien mantenga la aplicación.

| Qué | Detalle |
| --- | --- |
| Sistemas de juego | Round robin, doble round robin, suizo y doble suizo (ida y vuelta en la misma ronda) |
| Puntuación | Clásica 1 · ½ · 0, o infantil 3 · 2 · 1 (bye = 3). Los desempates siempre se calculan con la clásica |
| Elo | Propio del club, por modalidad. Inicial 1600; K 40 / 20 / 10 según el Elo; piso 600; regla de los 400 puntos. Todo se puede cambiar en Configuración |
| Requisitos | Windows 10 u 11 de 64 bits, unos 250 MB libres. No necesita Java ni internet: el instalador trae todo |
| Datos | `%APPDATA%\AjedrezFundacion\ajedrez.db`, con copias automáticas en la carpeta `backups` |

## Instalación y primer arranque

Se instala con un solo archivo, `Ajedrez Para Todos-1.0.0.msi`, y queda en el menú Inicio. La primera vez abre vacía, en la pantalla de Torneos.

1. Doble clic en el `.msi` → **Siguiente** → **Instalar**. Se instala en `C:\Program Files\Ajedrez Para Todos` y pide permiso de administrador.
2. El instalador pregunta si se quiere un acceso directo en el escritorio.
3. Abrir **Ajedrez Para Todos** desde el menú Inicio. La app crea su base de datos en `%APPDATA%\AjedrezFundacion`.
4. Ir a **Configuración** y revisar los datos del club y las reglas de Elo antes del primer torneo.
5. Ir a **Jugadores** y cargar la lista con la plantilla CSV.

**Actualizar a una versión nueva:** instalar el `.msi` nuevo encima. Reemplaza al anterior y conserva los datos.

**Desinstalar:** Configuración de Windows → Aplicaciones. La base de datos y las copias no se borran, porque están en `%APPDATA%`.

La ventana se puede recargar con **F5** si algo se ve mal. Al cerrarla se guarda una copia de seguridad.

![Pantalla Torneos](img/torneos.png)

&#91;image: Pantalla Torneos: torneo en curso arriba y lista de torneos del año\]

## Configuración

Configuración guarda las reglas de Elo del club, los datos que salen en el menú y en lo impreso, y las copias de seguridad. Cada tarjeta se guarda por separado.

**Reglas del Elo**

| Campo | Por defecto | Efecto |
| --- | --- | --- |
| Elo inicial | 1600 | Elo de un jugador nuevo sin Elo FIDE en esa modalidad |
| Piso | 600 | Ningún Elo baja de este valor |
| K por debajo de 1800 | 40 | Factor K para Elo menor que el umbral medio |
| K medio desde 1800 | 20 | Factor K entre el umbral medio y el alto |
| K alto desde 2000 | 10 | Factor K desde el umbral alto |
| Regla de los 400 puntos | Activa | Una diferencia mayor de 400 se calcula como 400 |

Los cambios valen desde el próximo cálculo: la vista previa de los torneos en curso y los jugadores nuevos. El Elo que ya se aplicó no se recalcula.

**Datos del club**

Nombre (obligatorio), ciudad y logo. El nombre sale en el menú, en el título de la ventana y en el encabezado de lo impreso. El logo debe pesar menos de 500 KB; sin logo propio se usa el isotipo del club.

![Configuración](img/configuracion.png)

&#91;image: Configuración: reglas del Elo, datos del club y copias de seguridad\]

## Jugadores

La lista muestra los jugadores activos con su club, categoría y Elo en la modalidad elegida en «Elo de». Al elegir uno se abre su ficha: Elo en clásico, rápido y blitz (clic en una tarjeta para cambiar de modalidad), la gráfica de evolución con todos sus torneos y su historial.

![Jugadores](img/jugadores.png)

&#91;image: Jugadores: lista con filtros y ficha del jugador\]

La categoría (Sub-8, Sub-10, Sub-12, Sub-14, Sub-16, Sub-18, Mayores) se calcula sola con la fecha de nacimiento.

**Crear uno a uno:** **+ Nuevo jugador**. Si ya existe alguien con el mismo documento, no se deja crear; con el mismo nombre, avisa y pide confirmar.

**Importar desde CSV**

1. **Plantilla CSV** guarda la plantilla vacía. Se llena en Excel y se guarda como «CSV (delimitado por comas)» o «CSV UTF-8».
2. **Importar CSV** y elegir el archivo. Se importa de una y luego se muestra el resumen.

| Columna | Formato | Notas |
| --- | --- | --- |
| `nombres`, `apellidos` | Texto | Únicas obligatorias |
| `documento` | Texto | Sirve para detectar repetidos |
| `fecha_nacimiento` | `14/03/2011` o `2011-03-14` | Define la categoría |
| `sexo` | `F` / `M` (o Femenino / Masculino) |  |
| `club`, `fide_id`, `telefono` | Texto |  |
| `elo_fide_clasico`, `elo_fide_rapido`, `elo_fide_blitz` | Número | Vacío = Elo inicial del club |

Acepta separador `;` o `,` y archivos en UTF-8 o en la codificación de Excel en español. Las filas con errores se listan con su número de fila y el motivo; las buenas entran igual. Los que ya existen (mismo documento, o mismo nombre y fecha) se saltan sin modificarlos, así que corregir el archivo y volver a importarlo no duplica a nadie.

![Resumen de una importación](img/importar-csv.png)

&#91;image: Resumen de una importación: una fila con errores y un jugador que ya existía\]

**Inactivos:** un jugador inactivo no sale en la lista ni se puede inscribir, pero conserva su Elo e historial. Se desactiva desde su ficha («Desactivar jugador») o con Editar. Para verlos, la casilla **Ver inactivos**; para volverlo a activar, **Reactivar** en su ficha.

**Eliminar:** solo se puede eliminar a quien nunca ha estado en un torneo (por ejemplo, creado o importado por error). Quien ya jugó se desactiva, para no dañar clasificaciones ni el historial de Elo de sus rivales.

## Torneos: crear, inscribir e iniciar

Un torneo pasa por cuatro estados: **Borrador** (se inscribe gente) → **En curso** (se juegan rondas) → **Finalizado · Elo pendiente** → **Finalizado** (Elo aplicado). La pantalla Torneos muestra el torneo en curso arriba y la lista por año, con la acción que toca en cada uno.

**Crear (+ Nuevo torneo)**

| Campo | Opciones |
| --- | --- |
| Datos generales | Nombre, lugar, fechas de inicio y fin |
| Sistema | Suizo · Doble suizo · Round robin · Doble round robin |
| Rondas | Solo en suizo (en round robin salen de la cantidad de jugadores) |
| Modalidad y ritmo | Clásico, rápido o blitz; minutos + segundos por jugada |
| Valedero para Elo | Si está marcado, al cerrar se aplica el Elo del club |
| Puntuación | Clásica 1 · ½ · 0 o infantil 3 · 2 · 1; valores editables, incluido el bye |
| Desempates (en orden) | Buchholz corte 1, Buchholz, Sonneborn-Berger, Progresivo, Encuentro directo, Número de victorias |

Al cambiar de sistema se proponen sus desempates: suizo Bu-1 → Bu → SB → Progresivo; round robin SB → Encuentro directo → Victorias. Se reordenan con las flechas. Una vez iniciado, el sistema, la modalidad, la puntuación y si es valedero quedan fijos.

![Nuevo torneo](img/nuevo-torneo.png)

&#91;image: Formulario de nuevo torneo: sistema, puntuación y desempates\]

**Inscribir:** en la pestaña Inscritos, buscar a la derecha y **+ Inscribir**. Solo aparecen jugadores activos.

**Iniciar:** el día del torneo se marca la asistencia (**Todos presentes** / **Ninguno** y casillas). Al **Iniciar torneo**, los ausentes salen del torneo. Los números de salida se ordenan por Elo o, con la casilla marcada, se sortean; después se empareja la ronda 1.

![Inscritos](img/inscritos.png)

&#91;image: Inscritos de un torneo en borrador: asistencia e Iniciar torneo\]

## Rondas

La pestaña Rondas muestra una ronda a la vez (R1, R2…; el punto dorado marca la ronda abierta). Cada resultado se guarda al hacer clic; un segundo clic sobre el mismo lo borra.

**Resultados**

| Botón | Significado |
| --- | --- |
| 1-0 · ½-½ · 0-1 | Partida jugada |
| Sin jugar → +/− | No se presentó el de negras (o B) |
| Sin jugar → −/+ | No se presentó el de blancas (o A) |
| Sin jugar → −/− | No se presentó ninguno |

Las partidas sin jugar y los byes no cuentan para el Elo (criterio FIDE). Cuando están todos los resultados, **Cerrar ronda N y emparejar la siguiente**. Al cerrar cada ronda se hace una copia de seguridad.

![Ronda de un suizo](img/rondas.png)

&#91;image: Ronda de un suizo con resultados a medio registrar\]

**Emparejamiento suizo:** versión simplificada del sistema holandés de FIDE. Grupos de puntaje, mitad de arriba contra mitad de abajo, flotantes, bye al último, alternancia de colores y nunca una revancha. En round robin se usan las tablas de Berger.

**Doble suizo y doble round robin:** cada mesa juega ida y vuelta en la misma ronda. Se muestra una fila por mesa: Jugador A (blancas en la ida), Jugador B y los dos resultados, IDA y VUELTA. Los botones se leen siempre como A – B: 1-0 en la vuelta significa que ganó A, aunque allí llevara negras.

![Doble suizo: ida y vuelta](img/rondas-doble.png)

&#91;image: Doble suizo: una fila por mesa con ida y vuelta\]

**Editar emparejamientos** (solo suizo, antes de anotar resultados en esa ronda): se eligen dos jugadores y se intercambian. La app avisa si el cambio produce una revancha o un segundo bye, pero el árbitro decide.

**Retirar y reincorporar:** en Inscritos, con el torneo en curso. Retirar da por perdidas sus partidas pendientes y en el suizo ya no se le empareja.

**Corregir un resultado de una ronda cerrada:** **Corregir un resultado** → clic en el resultado correcto → la app muestra el cambio (por ejemplo, «Mesa 2 (vuelta): pasa de ½-½ a 1-0») → **Sí, corregir**.

- La clasificación se recalcula sola; las rondas que ya se emparejaron no cambian.
- Si el Elo ya se aplicó, a los dos jugadores se les suma o resta solo la diferencia, y su línea del historial de ese torneo queda corregida.
- Antes de corregir se guarda una copia de seguridad.

![Corregir un resultado](img/corregir-resultado.png)

&#91;image: Corregir un resultado: confirmación del cambio\]

## Clasificación, cierre y Elo

**Clasificación:** posición, puntos con la puntuación del torneo y una columna por desempate, en el orden elegido al crear el torneo. Los desempates se calculan siempre con puntos clásicos (1 · ½ · 0), aunque el torneo use la infantil. Los retirados aparecen marcados.

![Clasificación](img/clasificacion.png)

&#91;image: Clasificación con Buchholz corte 1, Buchholz, Sonneborn-Berger y progresivo\]

**Cierre y Elo:** al cerrar la última ronda el torneo queda en **Finalizado · Elo pendiente**. La pestaña Cierre y Elo muestra, por jugador: Elo antes, partidas valederas, puntos, esperado, K, cambio y Elo después.

- Con el torneo en curso es una vista provisional que se recalcula con cada resultado.
- El cálculo es por torneo, con el Elo que cada uno tenía al inscribirse: cambio = K × (puntos − esperado), redondeado, sin bajar del piso.
- Byes e incomparecencias no cuentan. Un torneo no valedero muestra la tabla solo como información.
- **Aplicar Elo** guarda el cambio en cada jugador y en su historial. Antes de aplicar se hace una copia de seguridad. Después, un resultado corregido ajusta solo la diferencia (sección Rondas).

![Cierre y Elo](img/cierre-elo.png)

&#91;image: Cierre y Elo: vista previa antes de aplicar\]

## Ranking, imprimir y PDF

**Ranking Elo:** lista de jugadores activos por Elo en Clásico, Rápido o Blitz, con el cambio del último torneo, las partidas jugadas y el Elo máximo. Se filtra por categoría, sexo y club. La casilla «Solo quienes ya jugaron torneos valederos» deja fuera a quien solo tiene el Elo inicial; por eso una modalidad con pocos torneos muestra menos jugadores.

![Ranking Elo](img/ranking.png)

&#91;image: Ranking Elo en rápido\]

**Imprimir:** el botón **Imprimir** está en Rondas, Clasificación, Cierre y Elo, y Ranking. La hoja sale sin menú ni botones, con un encabezado: logo, nombre y ciudad del club, título, subtítulo (ronda, filtros) y fecha de impresión.

- La ronda impresa lleva una línea en blanco en cada resultado pendiente, para pegarla en la sala y anotar a mano.
- **Para un PDF:** en el cuadro de impresión elegir la impresora **Microsoft Print to PDF**. Si el computador no tiene ninguna impresora, la app lo avisa.

![Ronda impresa](img/ronda-impresa.png)

&#91;image: Ronda impresa: encabezado del club y línea en blanco en los resultados pendientes\]

## Copias de seguridad

La app guarda copias completas de la base de datos en `%APPDATA%\AjedrezFundacion\backups` y conserva las últimas 20. El pie del menú dice cuándo se hizo la última.

| Cuándo se hace una copia | Nombre del motivo |
| --- | --- |
| Al cerrar cada ronda | Cierre de ronda N · torneo |
| Antes de aplicar el Elo | Antes de aplicar Elo · torneo |
| Antes de corregir un resultado | Antes de corregir un resultado · torneo |
| Al cerrar la app | Cierre de la app |
| A mano, en Configuración | Copia manual |
| Antes de restaurar otra | Antes de restaurar |

Cada copia es un archivo `.db` con la fecha y el motivo en el nombre, por ejemplo `2026-12-16 17.42.10 - Cierre de ronda 3 · Abierto Juvenil.db`.

**Restaurar:** Configuración → Copias de seguridad → **Restaurar** en la copia elegida → confirmar. La base vuelve a ese momento y la app se recarga. Lo hecho después se pierde, pero antes se guarda una copia del estado actual, así que el paso se puede deshacer.

**Copia fuera del computador:** **Abrir carpeta** abre la carpeta en el Explorador para copiar los `.db` a una USB o a la nube. Se recomienda hacerlo después de cada torneo.

![Copias de seguridad](img/copias.png)

&#91;image: Tarjeta de copias de seguridad en Configuración\]

## Referencia técnica

Código en [github.com/ppopeta/GestorDeTorneosAjedrez](https://github.com/ppopeta/GestorDeTorneosAjedrez). Java 25, JavaFX 25 (solo ventana y WebView), Javalin, SQLite, Vue 3 + TypeScript + Vite, Maven, JUnit 5.

**Cómo está armada**

1. `App` (JavaFX) arranca un servidor Javalin en `127.0.0.1`, en un puerto libre; no es accesible desde otros equipos.
2. Un `WebView` carga la interfaz Vue, compilada dentro del `.jar`.
3. La interfaz llama a la API `/api/...`. Las clases de `web/api` traducen a los servicios, que aplican las reglas.
4. `domain` tiene la lógica pura (emparejamientos, desempates, Elo) sin JavaFX ni SQL; `repository` habla con SQLite.
5. Imprimir y abrir la carpeta de copias pasan por `window.escritorio` (`PuenteEscritorio.java`), porque el WebView no imprime ni descarga por sí solo.

| Tarea | Comando |
| --- | --- |
| Pruebas (207) | `mvn test` |
| Compilar la interfaz | `cd frontend; npm install; npm run build` |
| Abrir la app | `mvn javafx:run` |
| Interfaz con recarga | `mvn javafx:run "-Dajedrez.puerto=7070"` + `cd frontend; npm run dev` |
| Datos en otra carpeta | `-Dajedrez.home=D:\ruta` |
| Datos de ejemplo | `node scripts/poblar-demo.mjs` (ver `scripts/README.md`) |
| Instalador `.msi` | `.\scripts\empaquetar.ps1` (necesita WiX Toolset 3.14) |

El esquema de la base cambia solo con migraciones nuevas: `src/main/resources/db/migration/V<n>__descripcion.sql`, agregadas a `migraciones.txt`. Nunca se edita una que ya existe. Los colores y logos del club están en `docs/marca/README.md`.

## Preguntas frecuentes

| Situación | Qué hacer |
| --- | --- |
| Un resultado quedó mal en una ronda cerrada | Rondas → Corregir un resultado |
| Un jugador se retira a mitad del torneo | Inscritos → Retirar (se puede reincorporar) |
| Se importó un jugador repetido | Si no ha jugado, Eliminar en su ficha; si jugó, Desactivar |
| El suizo propone un emparejamiento que no conviene | Editar emparejamientos antes de anotar resultados |
| Se dañó algo o se borró por error | Configuración → Copias de seguridad → Restaurar |
| Cambiar de computador | Instalar la app en el nuevo y copiar `%APPDATA%\AjedrezFundacion\ajedrez.db` |
| La ventana se ve en blanco o rara | F5 para recargar |
| No aparece la impresora PDF | Activar «Microsoft Print to PDF» en Configuración de Windows → Impresoras |

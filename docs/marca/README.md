# Marca — Club Deportivo Ajedrez Para Todos

Archivos de la identidad del club que usa la aplicación. Los originales completos (flyer, papelería,
uniformes, iconos de valores) los tiene el club; aquí solo está lo que la app y el manual necesitan.

## Colores institucionales

| Color | HEX | RGB | Uso | En la app (`frontend/src/estilos/variables.css`) |
| --- | --- | --- | --- | --- |
| Azul institucional | `#0A2B50` | 10, 43, 80 | Títulos, encabezados, nombres y texto destacado | `--primario`, `--titulos`, `--menu` |
| Dorado institucional | `#D9A21B` | 217, 162, 27 | Líneas divisorias, detalles, subtítulos y acentos | `--acento` (menú activo, línea del encabezado impreso, ronda abierta) |
| Gris oscuro | `#333333` | 51, 51, 51 | Cuerpo de los documentos y textos extensos | `--texto` |

El verde y el rojo de la app (`--positivo`, `--rojo`) no son de marca: solo dicen si el Elo sube o baja.

## Archivos

| Archivo | Qué es | Dónde se usa |
| --- | --- | --- |
| `logo-principal.svg` / `.png` | Logo completo (isotipo + "Ajedrez Para Todos · Club deportivo"), para fondo claro. El PNG es sin fondo | Portada del manual, documentos |
| `logo-fondo-oscuro.png` | Logo completo para fondo oscuro, sin fondo | Material sobre azul |
| `logo-monocromo.svg` | Logo en un solo color (negro) | Sellos, impresión a una tinta |
| `isotipo.svg` | Solo el caballo con las órbitas (con fondo blanco) | Fuente para generar los PNG |
| `isotipo-claro.png` | Isotipo sin fondo, para fondo claro | Encabezado de lo impreso y Configuración, si no se sube otro logo (copia reducida en `frontend/src/assets/marca/`) |
| `isotipo-oscuro.png` | Isotipo sin fondo, para fondo oscuro | Menú lateral de la app (copia reducida en `frontend/src/assets/marca/`) |
| `icono-app.png` | Ícono de la aplicación (apretón de manos con peón), 900×900 sin fondo | Fuente de `scripts/icono.ico` (instalador y acceso directo), `src/main/resources/icono/` (ventana) y `frontend/public/favicon.png` |

## Si cambia el ícono o el logo

1. Reemplazar el archivo aquí.
2. Volver a generar las copias reducidas (el `.ico` debe tener los tamaños 16, 24, 32, 48, 64, 128 y 256).
3. `.\scripts\empaquetar.ps1` para que el instalador tome el ícono nuevo.

<#
  Crea el instalador de Windows de la app.

  Uso, desde la raíz del proyecto:
    .\scripts\empaquetar.ps1                   instalador .msi (necesita WiX Toolset)
    .\scripts\empaquetar.ps1 -Tipo app-image   solo la carpeta con el .exe (para probar, sin WiX)
    .\scripts\empaquetar.ps1 -SinPruebas       más rápido: no corre las pruebas

  El resultado queda en target\instalador.
#>
param(
    [ValidateSet('msi', 'exe', 'app-image')]
    [string]$Tipo = 'msi',
    [switch]$SinPruebas
)

$ErrorActionPreference = 'Stop'
# Siempre desde la raíz del proyecto, aunque el script se llame desde otra carpeta
Set-Location (Split-Path -Parent $PSScriptRoot)

# ---- Datos de la app
# Sin tilde: el nombre termina en carpetas y en el instalador de Windows
$nombre = 'Ajedrez Para Todos'
# La versión se lee del pom.xml (así hay un solo lugar donde cambiarla)
$version = ([xml](Get-Content pom.xml)).project.version
$jar = "ajedrez-fundacion-$version.jar"
# Le dice a Windows "esta es la misma app": con el mismo UUID, instalar una versión nueva
# reemplaza a la anterior en vez de quedar dos instaladas. NO se cambia nunca.
$uuidActualizacion = '5a67ee4e-3327-4df8-8a76-30b97e5325db'

# Si algo de target\ está abierto (la app de una prueba anterior), Windows no deja borrarlo
# y "mvn clean" falla
$abiertos = Get-Process | Where-Object { $_.Path -like "*$((Get-Location).Path)\target*" }
if ($abiertos) {
    $abiertos | Select-Object Id, ProcessName | Format-Table | Out-Host
    throw "Cierra estos programas (o Stop-Process -Id <Id>) y vuelve a intentar."
}

# ---- 1. Compilar todo: Java, la interfaz (Vue) y copiar las librerías a target\libs
Write-Host "== 1/3 Compilando $nombre $version" -ForegroundColor Cyan
$argumentos = @('-B', 'clean', 'package')
if ($SinPruebas) { $argumentos += '-DskipTests' }
mvn @argumentos
if ($LASTEXITCODE -ne 0) { throw 'mvn package falló: revisa el error de arriba.' }

# ---- 2. Juntar en una carpeta lo que va dentro del paquete: el .jar y sus librerías
Write-Host '== 2/3 Preparando archivos' -ForegroundColor Cyan
$entrada = 'target\entrada'
New-Item -ItemType Directory -Path "$entrada\libs" -Force | Out-Null
Copy-Item "target\$jar" $entrada
Copy-Item 'target\libs\*' "$entrada\libs"

# ---- 3. Crear el paquete
Write-Host "== 3/3 Creando el paquete ($Tipo)" -ForegroundColor Cyan
$opciones = @(
    '--type', $Tipo,
    '--name', $nombre,
    '--app-version', $version,
    '--vendor', 'Club Deportivo Ajedrez Para Todos',
    '--description', 'Torneos de ajedrez y Elo de la fundacion',
    '--input', $entrada,
    '--main-jar', $jar,
    '--main-class', 'co.fundacion.ajedrez.Launcher',
    '--java-options', '--enable-native-access=ALL-UNNAMED',
    '--dest', 'target\instalador'
)
# El ícono es opcional: si existe scripts\icono.ico, se usa
if (Test-Path 'scripts\icono.ico') { $opciones += @('--icon', 'scripts\icono.ico') }
# Solo el instalador lleva menú Inicio, acceso directo y elegir carpeta
if ($Tipo -ne 'app-image') {
    $opciones += @(
        '--win-menu', '--win-menu-group', $nombre,
        '--win-shortcut', '--win-shortcut-prompt',
        '--win-upgrade-uuid', $uuidActualizacion
    )
}
jpackage @opciones
if ($LASTEXITCODE -ne 0) { throw 'jpackage falló: revisa el error de arriba.' }

Write-Host "Listo: target\instalador" -ForegroundColor Green
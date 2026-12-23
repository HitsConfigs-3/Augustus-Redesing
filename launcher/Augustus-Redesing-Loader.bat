@echo off
setlocal EnableExtensions DisableDelayedExpansion
for /f "tokens=2 delims=:." %%A in ('chcp') do set "AR_PREV_CP=%%A"
chcp 65001 >nul
cd /d "%~dp0"
title Augustus Redesing Loader
set "AUGUSTUS_LOADER_SELF=%~f0"
set "AUGUSTUS_LOADER_ARG=%~1"
set "AR_PS=%SystemRoot%\Sysnative\WindowsPowerShell\v1.0\powershell.exe"
if not exist "%AR_PS%" set "AR_PS=%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe"
if not exist "%AR_PS%" set "AR_PS=powershell.exe"
"%AR_PS%" -NoLogo -NoProfile -ExecutionPolicy Bypass -Command "try { if ($PSVersionTable.PSVersion.Major -lt 3) { throw 'Se requiere Windows PowerShell 3.0 o superior.' }; $c=[IO.File]::ReadAllText($env:AUGUSTUS_LOADER_SELF,[Text.Encoding]::UTF8); $m='#'+':PS_START'; $i=$c.IndexOf($m); if($i -lt 0){ throw 'El archivo del loader esta danado. Descargalo de nuevo.' }; . ([ScriptBlock]::Create($c.Substring($i+$m.Length))) } catch { Write-Host ''; Write-Host ('  Augustus Redesing Loader no pudo iniciar: ' + $_.Exception.Message); exit 90 }"
set "AR_EXIT=%errorlevel%"
if defined AR_PREV_CP chcp %AR_PREV_CP% >nul 2>&1
if not "%AR_EXIT%"=="0" if not "%AR_EXIT%"=="1" (
   echo.
   if "%AR_EXIT%"=="9009" echo   No se encontro Windows PowerShell en este equipo.
   echo   Augustus Redesing Loader termino con codigo %AR_EXIT%.
   pause
)
exit /b %AR_EXIT%
#:PS_START
$ErrorActionPreference = 'Stop'
try { [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12 } catch { }

$Repo = 'HitsConfigs-3/Augustus-Redesing'
$Headers = @{ 'User-Agent' = 'Augustus-Redesing-Loader'; 'Accept' = 'application/vnd.github+json' }
$LoaderDir = Split-Path -Parent $env:AUGUSTUS_LOADER_SELF
if (-not $LoaderDir) { $LoaderDir = (Get-Location).Path }
$LocalAppData = $env:LOCALAPPDATA
if (-not $LocalAppData) { $LocalAppData = Join-Path $env:USERPROFILE 'AppData\Local' }
$DataDir = Join-Path $LocalAppData 'AugustusRedesing'
$JavaRoot = Join-Path $DataDir 'jre8'
$ConfigPath = Join-Path $DataDir 'loader.json'
$StatePath = Join-Path $DataDir 'client.json'
if (-not (Test-Path $DataDir)) { [void](New-Item -ItemType Directory -Path $DataDir -Force) }

function Write-Title([string]$text) { Write-Host ''; Write-Host ('  ' + $text) -ForegroundColor Magenta }
function Write-Step([string]$text) { Write-Host ('  ' + $text) -ForegroundColor Gray }
function Write-Ok([string]$text) { Write-Host ('  ' + $text) -ForegroundColor Green }
function Write-Warn2([string]$text) { Write-Host ('  ' + $text) -ForegroundColor Yellow }
function Write-Bad([string]$text) { Write-Host ('  ' + $text) -ForegroundColor Red }

function Get-Sha256([string]$path) {
   try {
      return (Get-FileHash -LiteralPath $path -Algorithm SHA256 -ErrorAction Stop).Hash.ToLowerInvariant()
   } catch {
      $sha = New-Object Security.Cryptography.SHA256CryptoServiceProvider
      $stream = [IO.File]::OpenRead($path)
      try { return ([BitConverter]::ToString($sha.ComputeHash($stream)) -replace '-', '').ToLowerInvariant() }
      finally { $stream.Dispose(); $sha.Dispose() }
   }
}

$script:Config = @{ ram = '2G'; java = ''; channel = 'latest' }
if (Test-Path $ConfigPath) {
   try {
      $raw = Get-Content -LiteralPath $ConfigPath -Raw -Encoding UTF8 | ConvertFrom-Json
      if ($raw.ram) { $script:Config.ram = [string]$raw.ram }
      if ($raw.java) { $script:Config.java = [string]$raw.java }
      if ($raw.channel) { $script:Config.channel = [string]$raw.channel }
   } catch { }
}
function Save-Config {
   try {
      $script:Config | ConvertTo-Json | Set-Content -LiteralPath $ConfigPath -Encoding UTF8
   } catch { }
}

$script:State = @{ tag = ''; asset = ''; digest = ''; updated = '' }
if (Test-Path $StatePath) {
   try {
      $raw = Get-Content -LiteralPath $StatePath -Raw -Encoding UTF8 | ConvertFrom-Json
      if ($raw.tag) { $script:State.tag = [string]$raw.tag }
      if ($raw.asset) { $script:State.asset = [string]$raw.asset }
      if ($raw.digest) { $script:State.digest = [string]$raw.digest }
      if ($raw.updated) { $script:State.updated = [string]$raw.updated }
   } catch { }
}
function Save-State {
   try {
      $script:State | ConvertTo-Json | Set-Content -LiteralPath $StatePath -Encoding UTF8
   } catch { }
}

function Get-Release([string]$channel) {
   $url = if (-not $channel -or $channel -eq 'latest') {
      "https://api.github.com/repos/$Repo/releases/latest"
   } else {
      "https://api.github.com/repos/$Repo/releases/tags/$([uri]::EscapeDataString($channel))"
   }
   $rel = Invoke-RestMethod -Uri $url -Headers $Headers -UseBasicParsing -TimeoutSec 25
   $asset = $rel.assets | Where-Object { $_.name -match '^augustus-redesing-.*-all\.jar$' } | Select-Object -First 1
   if (-not $asset) { $asset = $rel.assets | Where-Object { $_.name -like '*.jar' } | Select-Object -First 1 }
   if (-not $asset) { throw "El release $($rel.tag_name) no contiene un JAR del cliente." }
   return [pscustomobject]@{
      Tag = [string]$rel.tag_name
      Name = [string]$rel.name
      AssetName = [string]$asset.name
      Url = [string]$asset.browser_download_url
      Size = [int64]$asset.size
      Digest = [string]$asset.digest
      Updated = [string]$asset.updated_at
   }
}

function Get-ReleaseList {
   $list = Invoke-RestMethod -Uri "https://api.github.com/repos/$Repo/releases?per_page=20" -Headers $Headers -UseBasicParsing -TimeoutSec 25
   $out = @()
   foreach ($rel in $list) {
      if ($rel.draft) { continue }
      $asset = $rel.assets | Where-Object { $_.name -match '^augustus-redesing-.*-all\.jar$' } | Select-Object -First 1
      if (-not $asset) { $asset = $rel.assets | Where-Object { $_.name -like '*.jar' } | Select-Object -First 1 }
      if ($asset) {
         $out += [pscustomobject]@{
            Tag = [string]$rel.tag_name
            Name = [string]$rel.name
            AssetName = [string]$asset.name
            Url = [string]$asset.browser_download_url
            Size = [int64]$asset.size
            Digest = [string]$asset.digest
            Updated = [string]$asset.updated_at
         }
      }
   }
   return $out
}

function Find-LocalClient {
   if ($script:State.asset) {
      $candidate = Join-Path $LoaderDir $script:State.asset
      if (Test-Path -LiteralPath $candidate) { return $candidate }
   }
   $jars = @(Get-ChildItem -LiteralPath $LoaderDir -File -ErrorAction SilentlyContinue |
      Where-Object { $_.Name -like 'augustus-redesing-*-all.jar' -or $_.Name -like 'augustus-redesing*.jar' } |
      Sort-Object LastWriteTime -Descending)
   if ($jars.Count -gt 0) { return $jars[0].FullName }
   return $null
}

function Test-ClientFile([string]$path, $rel) {
   if (-not (Test-Path -LiteralPath $path)) { return $false }
   if ($script:State.tag -eq $rel.Tag -and $script:State.asset -eq $rel.AssetName -and
       $script:State.digest -eq $rel.Digest -and $script:State.updated -eq $rel.Updated) {
      return $true
   }
   if ($rel.Digest -and $rel.Digest -match '^sha256:([0-9a-fA-F]+)$') {
      return ((Get-Sha256 $path) -eq $Matches[1].ToLowerInvariant())
   }
   try { return ((Get-Item -LiteralPath $path).Length -eq $rel.Size) } catch { return $false }
}

function Download-Client($rel) {
   $target = Join-Path $LoaderDir $rel.AssetName
   $tmp = Join-Path $LoaderDir ($rel.AssetName + '.download')
   $mb = [Math]::Round($rel.Size / 1MB, 1)
   Write-Step "Descargando cliente $($rel.Tag) ($mb MB)..."
   try {
      if (Test-Path -LiteralPath $tmp) { Remove-Item -LiteralPath $tmp -Force -ErrorAction SilentlyContinue }
      $wc = New-Object Net.WebClient
      $wc.Headers.Add('User-Agent', 'Augustus-Redesing-Loader')
      $wc.DownloadFile($rel.Url, $tmp)
      if ($rel.Digest -and $rel.Digest -match '^sha256:([0-9a-fA-F]+)$') {
         if ((Get-Sha256 $tmp) -ne $Matches[1].ToLowerInvariant()) {
            throw 'La verificacion SHA-256 del cliente fallo.'
         }
      }
      if (Test-Path -LiteralPath $target) { Remove-Item -LiteralPath $target -Force }
      Move-Item -LiteralPath $tmp -Destination $target -Force
      Get-ChildItem -LiteralPath $LoaderDir -File -Filter 'augustus-redesing-*-all.jar' -ErrorAction SilentlyContinue |
         Where-Object { $_.FullName -ne $target } | Remove-Item -Force -ErrorAction SilentlyContinue
      $script:State.tag = $rel.Tag
      $script:State.asset = $rel.AssetName
      $script:State.digest = $rel.Digest
      $script:State.updated = $rel.Updated
      Save-State
      Write-Ok "Cliente $($rel.Tag) listo."
      return $target
   } catch {
      Write-Bad "No se pudo descargar el cliente: $($_.Exception.Message)"
      throw
   } finally {
      if (Test-Path -LiteralPath $tmp) { Remove-Item -LiteralPath $tmp -Force -ErrorAction SilentlyContinue }
   }
}

function Sync-Client {
   $rel = Get-Release $script:Config.channel
   $path = Join-Path $LoaderDir $rel.AssetName
   if (Test-ClientFile $path $rel) {
      if ($script:State.tag -ne $rel.Tag -or $script:State.asset -ne $rel.AssetName -or
          $script:State.digest -ne $rel.Digest -or $script:State.updated -ne $rel.Updated) {
         $script:State.tag = $rel.Tag
         $script:State.asset = $rel.AssetName
         $script:State.digest = $rel.Digest
         $script:State.updated = $rel.Updated
         Save-State
      }
      return $path
   }
   if (Test-Path -LiteralPath $path) {
      Write-Step "Actualizacion disponible: $($rel.Tag)"
   } else {
      Write-Step "Cliente no encontrado. Descargando $($rel.Tag)..."
   }
   return (Download-Client $rel)
}

function Resolve-JavaExe([string]$value) {
   if (-not $value) { return $null }
   try {
      if (Test-Path -LiteralPath $value -PathType Leaf) {
         if ([IO.Path]::GetFileName($value).ToLowerInvariant() -in @('java.exe', 'javaw.exe')) { return $value }
         return $null
      }
      if (Test-Path -LiteralPath $value -PathType Container) {
         foreach ($rel in @('bin\java.exe', 'java.exe', 'jre\bin\java.exe')) {
            $candidate = Join-Path $value $rel
            if (Test-Path -LiteralPath $candidate) { return $candidate }
         }
      }
   } catch { }
   return $null
}

function Test-Java8Exe([string]$exe) {
   if (-not $exe -or -not (Test-Path -LiteralPath $exe)) { return $false }
   $previous = $ErrorActionPreference
   $ErrorActionPreference = 'Continue'
   try {
      $output = (& $exe -version 2>&1 | Out-String)
      return ($output -match 'version "1\.8\.')
   } catch { return $false }
   finally { $ErrorActionPreference = $previous }
}

function Find-Java8 {
   $seen = @{}
   $candidates = @()
   if ($script:Config.java) {
      $custom = Resolve-JavaExe $script:Config.java
      if ($custom) { $candidates += $custom }
   }
   if (Test-Path -LiteralPath $JavaRoot) {
      $candidates += @(Get-ChildItem -LiteralPath $JavaRoot -Recurse -Filter 'java.exe' -File -ErrorAction SilentlyContinue |
         Where-Object { $_.DirectoryName -like '*\bin' } | ForEach-Object { $_.FullName })
   }
   if ($env:JAVA_HOME) {
      $c = Join-Path $env:JAVA_HOME 'bin\java.exe'
      if (Test-Path -LiteralPath $c) { $candidates += $c }
   }
   $roots = @(
      'C:\Program Files\Java',
      'C:\Program Files\Eclipse Adoptium',
      'C:\Program Files\Zulu',
      'C:\Program Files\BellSoft',
      'C:\Program Files\Microsoft',
      'C:\Program Files (x86)\Java',
      (Join-Path $env:LOCALAPPDATA 'Programs\Eclipse Adoptium')
   )
   foreach ($root in $roots) {
      if (-not (Test-Path -LiteralPath $root)) { continue }
      foreach ($dir in @(Get-ChildItem -LiteralPath $root -Directory -ErrorAction SilentlyContinue)) {
         foreach ($rel in @('bin\java.exe', 'jre\bin\java.exe')) {
            $c = Join-Path $dir.FullName $rel
            if (Test-Path -LiteralPath $c) { $candidates += $c }
         }
      }
   }
   $onPath = Get-Command java -ErrorAction SilentlyContinue
   if ($onPath -and $onPath.Source) { $candidates += $onPath.Source }
   foreach ($candidate in $candidates) {
      $key = $candidate.ToLowerInvariant()
      if ($seen.ContainsKey($key)) { continue }
      $seen[$key] = $true
      if (Test-Java8Exe $candidate) { return $candidate }
   }
   return $null
}

function Install-Java8 {
   Write-Step 'Java 8 no encontrado. Descargando Temurin 8 (64-bit)...'
   $ProgressPreference = 'SilentlyContinue'
   $url = $null; $sha = $null; $fileName = 'temurin8.zip'
   try {
      $assets = Invoke-RestMethod -Uri 'https://api.adoptium.net/v3/assets/latest/8/hotspot?architecture=x64&image_type=jdk&os=windows&vendor=eclipse' -Headers @{ 'User-Agent' = 'Augustus-Redesing-Loader' } -UseBasicParsing -TimeoutSec 30
      $pkg = $assets[0].binary.package
      if ($pkg.link) { $url = [string]$pkg.link; $sha = [string]$pkg.checksum; $fileName = [string]$pkg.name }
   } catch { }
   if (-not $url) {
      $url = 'https://api.adoptium.net/v3/binary/latest/8/ga/windows/x64/jdk/hotspot/normal/eclipse?archive_type=zip'
   }
   $zip = Join-Path $env:TEMP $fileName
   if (Test-Path -LiteralPath $zip) { Remove-Item -LiteralPath $zip -Force -ErrorAction SilentlyContinue }
   try {
      Write-Step 'Descargando Java 8...'
      $wc = New-Object Net.WebClient
      $wc.Headers.Add('User-Agent', 'Augustus-Redesing-Loader')
      $wc.DownloadFile($url, $zip)
      if ($sha -and (Get-Sha256 $zip) -ne $sha.ToLowerInvariant()) {
         throw 'La verificacion SHA-256 de Java fallo.'
      }
      if (Test-Path -LiteralPath $JavaRoot) { Remove-Item -LiteralPath $JavaRoot -Recurse -Force }
      [void](New-Item -ItemType Directory -Path $JavaRoot -Force)
      Add-Type -AssemblyName System.IO.Compression.FileSystem
      [IO.Compression.ZipFile]::ExtractToDirectory($zip, $JavaRoot)
      $java = Get-ChildItem -LiteralPath $JavaRoot -Recurse -Filter 'java.exe' -File -ErrorAction SilentlyContinue |
         Where-Object { $_.DirectoryName -like '*\bin' } | Select-Object -First 1
      if (-not $java -or -not (Test-Java8Exe $java.FullName)) {
         throw 'La instalacion de Java 8 no se completo correctamente.'
      }
      Write-Ok "Java 8 instalado: $($java.FullName)"
      return $java.FullName
   } finally {
      if (Test-Path -LiteralPath $zip) { Remove-Item -LiteralPath $zip -Force -ErrorAction SilentlyContinue }
   }
}

function Ensure-Java8 {
   $java = Find-Java8
   if ($java) { return $java }
   return (Install-Java8)
}

function Get-NativesDir([string]$jarPath) {
   $candidates = @(
      (Join-Path $LoaderDir 'natives'),
      (Join-Path $LoaderDir 'build\natives'),
      (Join-Path (Split-Path -Parent $LoaderDir) 'build\natives')
   )
   foreach ($dir in $candidates) {
      if ($dir -and (Test-Path -LiteralPath (Join-Path $dir 'lwjgl64.dll'))) { return $dir }
   }
   $dir = Join-Path $LoaderDir 'natives'
   try {
      [void](New-Item -ItemType Directory -Path $dir -Force)
      Add-Type -AssemblyName System.IO.Compression.FileSystem
      $zip = [IO.Compression.ZipFile]::OpenRead($jarPath)
      try {
         foreach ($entry in $zip.Entries) {
            if ($entry.FullName -match '[/\\]') { continue }
            if ($entry.Name -match '^(?i)(lwjgl|lwjgl64|OpenAL32|OpenAL64|jinput.*)\.dll$') {
               $dest = Join-Path $dir $entry.Name
               [IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $dest, $true)
            }
         }
      } finally { $zip.Dispose() }
      if (Test-Path -LiteralPath (Join-Path $dir 'lwjgl64.dll')) { return $dir }
   } catch { }
   return $null
}

function Show-Banner {
   Write-Host ''
   Write-Host '  ==================================================' -ForegroundColor Magenta
   Write-Host '     AUGUSTUS REDESING  -  Minecraft 1.8.9' -ForegroundColor Magenta
   Write-Host '     Loader con actualizaciones y Java automatico' -ForegroundColor Magenta
   Write-Host '  ==================================================' -ForegroundColor Magenta
   Write-Host ''
}

function Show-Status($clientPath, $javaPath) {
   if ($clientPath) {
      $name = Split-Path -Leaf $clientPath
      $ver = if ($script:State.tag) { " ($($script:State.tag))" } else { '' }
      Write-Ok "Cliente: $name$ver"
   } else {
      Write-Warn2 'Cliente: no descargado'
   }
   if ($javaPath) {
      Write-Ok "Java 8: $javaPath"
   } else {
      Write-Warn2 'Java 8: no encontrado (se instalara automaticamente al jugar)'
   }
   $verText = if ($script:Config.channel -eq 'latest') { 'ultima version (automatico)' } else { "fijada: $($script:Config.channel)" }
   Write-Step "Canal: $verText  |  RAM: $($script:Config.ram)"
}

function Start-Client([string]$clientPath, [string]$javaPath) {
   $natives = Get-NativesDir $clientPath
   $argsList = @()
   if ($natives) {
      $argsList += "-Djava.library.path=$natives"
      $argsList += "-Dorg.lwjgl.librarypath=$natives"
      $argsList += "-Dnet.java.games.input.librarypath=$natives"
   } else {
      Write-Warn2 'No se encontraron los nativos de LWJGL; el cliente podria fallar al iniciar.'
   }
   $argsList += '-Xms512m'
   $argsList += "-Xmx$($script:Config.ram)"
   $argsList += '-jar'
   $argsList += $clientPath
   Write-Step 'Iniciando Augustus Redesing...'
   Write-Host ''
   $previous = $ErrorActionPreference
   $ErrorActionPreference = 'Continue'
   Push-Location -LiteralPath $LoaderDir
   try {
      & $javaPath @argsList
      return $LASTEXITCODE
   } finally {
      Pop-Location
      $ErrorActionPreference = $previous
   }
}

function Menu-GameSettings {
   while ($true) {
      Write-Title 'CONFIGURACION DEL JUEGO'
      Write-Step "RAM asignada actualmente: $($script:Config.ram)"
      Write-Host ''
      Write-Host '  1) 1 GB'
      Write-Host '  2) 2 GB (recomendado)'
      Write-Host '  3) 3 GB'
      Write-Host '  4) 4 GB'
      Write-Host '  5) Escribir otro valor (ejemplo: 2G o 1536M)'
      Write-Host '  0) Volver'
      Write-Host ''
      $choice = Read-Host '  Elige una opcion'
      switch ($choice) {
         '1' { $script:Config.ram = '1G'; Save-Config; Write-Ok 'RAM guardada: 1G' }
         '2' { $script:Config.ram = '2G'; Save-Config; Write-Ok 'RAM guardada: 2G' }
         '3' { $script:Config.ram = '3G'; Save-Config; Write-Ok 'RAM guardada: 3G' }
         '4' { $script:Config.ram = '4G'; Save-Config; Write-Ok 'RAM guardada: 4G' }
         '5' {
            $value = (Read-Host '  Nueva RAM (ejemplo: 2G o 1536M)').Trim().ToUpperInvariant()
            if ($value -match '^[1-9][0-9]*[GM]$') {
               $script:Config.ram = $value
               Save-Config
               Write-Ok "RAM guardada: $value"
            } else {
               Write-Bad 'Valor no valido. Usa por ejemplo 2G o 1536M.'
            }
         }
         '0' { return }
         default { Write-Warn2 'Opcion no valida.' }
      }
   }
}

function Menu-LoaderSettings {
   while ($true) {
      Write-Title 'AJUSTES DEL LOADER'
      Write-Step ("Java actual: " + $(if ($script:Config.java) { $script:Config.java } else { 'automatico' }))
      Write-Step ("Version actual: " + $(if ($script:Config.channel -eq 'latest') { 'ultima disponible (automatico)' } else { $script:Config.channel }))
      Write-Host ''
      Write-Host '  1) Elegir Java manualmente'
      Write-Host '  2) Usar Java automatico / instalado por el loader'
      Write-Host '  3) Cambiar version del cliente (ultima o una anterior)'
      Write-Host '  4) Buscar actualizaciones ahora'
      Write-Host '  0) Volver'
      Write-Host ''
      $choice = Read-Host '  Elige una opcion'
      switch ($choice) {
         '1' {
            $path = (Read-Host '  Ruta de java.exe o carpeta de Java 8 (vacio para cancelar)').Trim().Trim('"')
            if (-not $path) { continue }
            $exe = Resolve-JavaExe $path
            if (-not $exe) { Write-Bad 'No se encontro java.exe en esa ruta.'; continue }
            if (-not (Test-Java8Exe $exe)) { Write-Bad 'Ese Java no es Java 8. El cliente necesita Java 8.'; continue }
            $script:Config.java = $exe
            Save-Config
            Write-Ok "Java guardado: $exe"
         }
         '2' {
            $script:Config.java = ''
            Save-Config
            Write-Ok 'Se usara el Java automatico del loader.'
         }
         '3' {
            try {
               $releases = @(Get-ReleaseList)
               if ($releases.Count -eq 0) { Write-Warn2 'No se encontraron releases en GitHub.'; continue }
               Write-Host ''
               Write-Host '  0) Ultima version disponible (automatico)'
               for ($i = 0; $i -lt $releases.Count; $i++) {
                  $mark = if ($script:Config.channel -eq $releases[$i].Tag) { ' *' } else { '' }
                  Write-Host ("  {0}) {1} - {2}{3}" -f ($i + 1), $releases[$i].Tag, $releases[$i].Name, $mark)
               }
               Write-Host ''
               $pick = Read-Host '  Elige una version (numero, etiqueta o vacio para cancelar)'
               if (-not $pick) { continue }
               if ($pick -eq '0') {
                  $script:Config.channel = 'latest'
                  Save-Config
                  Write-Ok 'Canal cambiado a la ultima version disponible.'
               } else {
                  $chosen = $null
                  if ($pick -match '^[0-9]+$' -and [int]$pick -ge 1 -and [int]$pick -le $releases.Count) {
                     $chosen = $releases[[int]$pick - 1].Tag
                  } else {
                     foreach ($r in $releases) { if ($r.Tag -eq $pick) { $chosen = $r.Tag; break } }
                  }
                  if (-not $chosen) { Write-Bad 'Version no encontrada.'; continue }
                  $script:Config.channel = $chosen
                  Save-Config
                  Write-Ok "Version fijada: $chosen"
               }
            } catch {
               Write-Bad "No se pudieron consultar las versiones: $($_.Exception.Message)"
            }
         }
         '4' {
            try {
               $client = Sync-Client
               $java = Find-Java8
               $script:StatusClient = $client
               Write-Ok "Cliente listo: $client"
            } catch {
               Write-Warn2 "No se pudo actualizar ahora: $($_.Exception.Message)"
            }
         }
         '0' { return }
         default { Write-Warn2 'Opcion no valida.' }
      }
   }
}

function Open-ConfigsFolder {
   $mcDir = Join-Path $env:APPDATA '.minecraft'
   $gameDir = if (Test-Path -LiteralPath $mcDir) { $mcDir } else { $LoaderDir }
   $augustusDir = Join-Path $gameDir 'augustus'
   $configsDir = Join-Path $augustusDir 'configs'
   if (-not (Test-Path -LiteralPath $configsDir)) {
      [void](New-Item -ItemType Directory -Path $configsDir -Force)
   }
   Start-Process explorer.exe -ArgumentList ('"' + $configsDir + '"')
}

Show-Banner
$script:StatusClient = $null
$startupWarning = $null
try {
   $script:StatusClient = Sync-Client
} catch {
   $startupWarning = $_.Exception.Message
   $script:StatusClient = Find-LocalClient
}
$startupJava = Find-Java8

if ($env:AUGUSTUS_LOADER_ARG -eq '--install-java') {
   try {
      $java = Ensure-Java8
      Write-Ok "Java 8 listo: $java"
      exit 0
   } catch {
      Write-Bad "No se pudo instalar Java 8: $($_.Exception.Message)"
      exit 1
   }
}

if ($env:AUGUSTUS_LOADER_ARG -eq '--dry-run') {
   if ($startupWarning) { Write-Warn2 "Aviso: $startupWarning" }
   Show-Status $script:StatusClient $startupJava
   if ($script:StatusClient) { Write-Ok "Cliente listo: $($script:StatusClient)" }
   Write-Ok 'DryRun: no se inicia el cliente.'
   exit 0
}

if ($startupWarning) {
   Write-Warn2 "No se pudo comprobar GitHub: $startupWarning"
   if ($script:StatusClient) {
      Write-Step 'Se usara el cliente local disponible sin conexion.'
   } else {
      Write-Bad 'No hay conexion y tampoco existe un cliente descargado junto al loader.'
   }
}

while ($true) {
   Write-Host ''
   Show-Status $script:StatusClient $startupJava
   Write-Host ''
   Write-Host '  1) Jugar'
   Write-Host '  2) Configuracion del juego (RAM)'
   Write-Host '  3) Ajustes del loader (Java, version, actualizar)'
   Write-Host '  4) Abrir carpeta de configs'
   Write-Host '  5) Salir'
   Write-Host ''
   $choice = Read-Host '  Elige una opcion [1]'
   if (-not $choice) { $choice = '1' }
   switch ($choice) {
      '1' {
         try {
            if (-not $script:StatusClient) {
               Write-Warn2 'No hay cliente local. Intentando descargarlo...'
               $script:StatusClient = Sync-Client
            } else {
               try { $script:StatusClient = Sync-Client } catch {
                  Write-Warn2 "No se pudo comprobar una actualizacion; se usara el cliente local. ($($_.Exception.Message))"
               }
            }
            $java = Ensure-Java8
            $startupJava = $java
            $code = Start-Client $script:StatusClient $java
            exit $code
         } catch {
            Write-Bad "No se pudo iniciar el cliente: $($_.Exception.Message)"
            Write-Host ''
            Read-Host '  Pulsa Enter para volver al menu' | Out-Null
         }
      }
      '2' { Menu-GameSettings }
      '3' {
         Menu-LoaderSettings
         $startupJava = Find-Java8
         if (-not $script:StatusClient) { $script:StatusClient = Find-LocalClient }
      }
      '4' { Open-ConfigsFolder; Write-Ok 'Carpeta de configs abierta.' }
      '5' { exit 0 }
      default { Write-Warn2 'Opcion no valida.' }
   }
}

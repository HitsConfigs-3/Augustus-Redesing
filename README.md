# Augustus Redesing

Rediseño visual del cliente **Augustus** para **Minecraft 1.8.9**, hecho por **Dream Visuals**.

Esta build mantiene **Java 8, Minecraft 1.8.9 y LWJGL 2** exactamente como el cliente original, pero
reemplaza toda la capa de presentación por una interfaz de cristal sólido: paneles oscuros, superficies
con desenfoque real, tipografía MSDF e iconos vectoriales.

<!-- Jerarquía de créditos: 1) Dream Visuals (autor del rediseño), 2) HitsConfigs (patrocinio) -->
<p align="center">
  <img src="assets/branding/dream-visuals.jpg" alt="Dream Visuals" width="200" />
  &nbsp;&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;
  <img src="assets/branding/hitsconfigs.jpg" alt="HitsConfigs" width="160" />
</p>

<p align="center">
  <b>Rediseñado por Dream Visuals</b>
  &nbsp;&nbsp;·&nbsp;&nbsp;
  <b>Patrocinado por HitsConfigs</b>
</p>

---

## Créditos

### 1. Rediseño — Dream Visuals

**Dream Visuals** es el autor principal de todo lo que ves aquí: la interfaz de cristal sólido, el
desenfoque gaussiano multipaso real, la tipografía MSDF, los iconos Tabler y las animaciones.

### 2. Patrocinio — HitsConfigs

Esta build se publica **con el patrocinio de HitsConfigs**.

Minecraft es una marca de Mojang Studios. Este proyecto no está afiliado ni respaldado por Mojang.

---

## Requisitos

| Uso | Necesitas |
| --- | --- |
| **Loader de escritorio** (recomendado) | Windows 10 / 11 con **WebView2** (incluido en Windows 11; en Windows 10 se instala con Edge) + internet la primera vez. Descarga y actualiza el cliente solo; si falta Java 8, lo instala automáticamente. |
| **Loader de consola `.bat`** | Windows 10 / 11 + PowerShell + internet la primera vez. Misma autoactualización con menú de RAM, Java y versión. |
| **Lanzador local del ZIP** | Windows + **Java 8** (1.8.0_xxx) + el JAR y los nativos ya descargados. |
| **Ejecutar desde el código** | **JDK 21 o 17** para el wrapper de Gradle (8.14.3) + un **JDK 8** para la toolchain que compila y ejecuta el cliente + internet la primera vez |
| **Compilar** | Lo mismo que arriba |

Gradle usa una *toolchain* de **Java 8** para compilar y **ejecutar** el cliente: Minecraft 1.8.9 no
funciona en JVM modernas. El JDK 21 que uses para Gradle es solo el motor del build.

---

## Cómo ejecutar Augustus Redesing

### Opción 1 — Loader de escritorio Tauri (recomendado)

El release incluye **`Augustus-Redesing-Loader.exe`**: un loader nativo con la misma base técnica y
el mismo flujo visual que el loader de Timewarp (**Tauri 2 + HTML/CSS/JS + Rust**, ventana transparente
sin bordes de 492 × 292), adaptado a la identidad de Augustus Redesing: logo hexagonal, paleta
violeta/lavanda, tipografía Inter, barra de progreso real y pantallas de créditos.

1. Descarga **`Augustus-Redesing-Loader.exe`** del release y ponlo en una carpeta propia
   (por ejemplo `C:\AugustusRedesing`).
2. Doble clic en el `.exe`.
3. El loader muestra el logo de Augustus Redesing y el progreso de cada fase:
   - Busca la última release en GitHub (`HitsConfigs-3/Augustus-Redesing`).
   - Si no existe el cliente o hay una versión nueva, descarga el `augustus-redesing-*-all.jar`
     mostrando MB, velocidad y porcentaje, y verifica su **SHA-256**. **No hace falta volver a bajar
     el JAR a mano.**
   - Si no encuentra Java 8, descarga e instala **Temurin 8 JRE (64-bit)** en
     `%LOCALAPPDATA%\AugustusRedesing\jre8` (también con barra de progreso).
   - Extrae los nativos de LWJGL/OpenAL/JInput del propio JAR a `natives\`.
   - Arranca el cliente y, al terminar, muestra las pantallas de créditos de **Dream Visuals** y
     **HitsConfigs** antes de cerrarse.
4. Vuelve a abrir el `.exe` cuando quieras: si el cliente ya está actualizado, no lo descarga otra vez.

El loader comparte la configuración con el `.bat` en
`%LOCALAPPDATA%\AugustusRedesing\loader.json`:

- `ram`: RAM asignada (`2G`, `4G`, `1536M`, etc.).
- `java`: ruta a un `java.exe` de Java 8 (vacío = detección automática).
- `channel`: `latest` o una etiqueta como `v3.1.0` para fijar una versión anterior.

Si GitHub no responde pero ya existe un JAR junto al loader, arranca ese cliente en modo offline.
Los estados quedan registrados en `%LOCALAPPDATA%\AugustusRedesing\loader.log` y `client.log`.

> Requiere Windows 10 / 11 con WebView2. Para los assets de Minecraft 1.8.9, inicia vanilla 1.8.9 una
> vez (o ten una carpeta `assets\` de 1.8 junto al cliente). Si haces clic durante una carga se cierra
> el loader; si hay un error, el clic reintenta la carga y `ESC` cierra.

### Opción 2 — Loader de consola `.bat` (alternativa con menú)

El release también incluye **`Augustus-Redesing-Loader.bat`**, con la misma autoactualización y
Java automático, pero en consola y con menú de configuración:

1. Descarga **`Augustus-Redesing-Loader.bat`** del release y ponlo en una carpeta propia.
2. Doble clic en el `.bat`.
3. El loader comprueba en GitHub la última release y:
   - Descarga y verifica el `augustus-redesing-*-all.jar` si falta o hay una versión nueva.
   - Instala **Temurin 8 (64-bit)** en `%LOCALAPPDATA%\AugustusRedesing\jre8` si no hay Java 8.
   - Extrae los nativos de LWJGL del JAR a `natives\` si no están ya presentes.
   - Arranca el cliente con la RAM configurada.

Menú del loader:

- **Jugar**: actualiza el cliente si hace falta, prepara Java 8 y arranca.
- **Configuración del juego**: elige la RAM asignada (1G, 2G, 3G, 4G u otra).
- **Ajustes del loader**: elige un Java 8 manual, vuelve al Java automático, fija una versión
  anterior del cliente o vuelve a la última, y busca actualizaciones.
- **Abrir carpeta de configs**: abre `augustus\configs` dentro de `.minecraft`.

### Opción 3 — Lanzador local incluido (sin autoactualización)

En el repositorio también está `Iniciar-Augustus-Redesing.bat` (dentro de `launcher/`), pensado para
usar el cliente descargado localmente sin conexión a GitHub:

1. Descarga el ZIP del release y descomprímelo (por ejemplo en `C:\AugustusRedesing`).
2. Doble clic en **`Iniciar-Augustus-Redesing.bat`**.
3. El lanzador busca Java 8, avisa qué modo va a usar y arranca el cliente.

El lanzador funciona en dos modos y elige solo:

- **Modo jar**: si encuentra `augustus-redesing-*-all.jar` junto a él (o en `build/libs/`), lo ejecuta con los
  nativos en `-Djava.library.path`.
- **Modo código fuente**: si encuentra `gradlew.bat` cerca, ejecuta `gradlew runClient`, que extrae los
  nativos y descarga los assets de Minecraft 1.8 automáticamente.

### Opción 4 — Desde el código fuente (lo que se usa en desarrollo)

```powershell
git clone https://github.com/HitsConfigs-3/Augustus-Redesing.git
cd Augustus-Redesing
.\gradlew.bat runClient
```

Eso crea `run/`, extrae los nativos de LWJGL/OpenAL y descarga los assets de Minecraft 1.8 la primera vez.

¿Prefieres usar tu propio `.minecraft` (tus opciones, tus assets, tu cuenta ya configurada)?

```powershell
.\gradlew.bat runClientMinecraftDir
```

### Opción 5 — Con el jar ya compilado

```powershell
# El fat jar trae todas las dependencias; necesita los nativos y una carpeta con assets de 1.8
java "-Djava.library.path=natives" "-Dorg.lwjgl.librarypath=natives" ^
     "-Dnet.java.games.input.librarypath=natives" -Xms512m -Xmx2g ^
     -jar augustus-redesing-b4.23.4-all.jar
```

La clase `Start` del fat jar resuelve los assets en este orden: `assets/`, luego `run/assets/`, luego el
`.minecraft` del sistema.

### Opción 6 — Desde un IDE

Ejecuta directamente `src/main/java/Start.java` (o `StartMinecraftDirectory.java` para usar tu
`.minecraft`). Recuerda añadir `build/natives` a los *VM options* como `java.library.path`.

---

## Abrir la ClickGUI en el juego

- **RSHIFT** abre el menú flotante QuickMenu (lanzador y editor HUD).
- **RSHIFT otra vez** mientras el QuickMenu está abierto abre la **ClickGUI completa de módulos**.
- **ESC** o la **X** cierran el menú o la ClickGUI con su animación de salida.
- El conmutador de escala de la interfaz está dentro de la propia GUI: `ClickGui → General → GUI Scale`.

---

## Comparar perfiles de vídeo

En **Opciones → Vídeo → Rendimiento** puedes elegir Ligero (4 chunks), Equilibrado
(8) o Alta calidad (12). **Personalizado** recupera la distancia, los gráficos,
las partículas, las sombras de entidades y la oclusión ambiental que tenías antes
del primer cambio. La copia se guarda en `augustus/settings/custom-video.properties`
dentro de la carpeta del juego hasta que la restaures.

En un mundo, pulsa **Probar 30 s**. Tras 3 segundos de preparación se miden 30
segundos de juego activo. Los menús y la pérdida de foco pausan la prueba.
Puedes cancelarla en la misma pestaña. Allí verás las dos últimas mediciones
de la sesión: FPS medios, `1% low` y tiempo medio por fotograma en milisegundos.
El `1% low` se calcula a partir del tiempo medio del 1% de fotogramas más lentos.
Repite el mismo recorrido con la misma resolución, límite de FPS y sincronización
vertical para comparar perfiles.

## Novedades v3.1.0 (b4.23.4)

- **Loader nuevo**:
  - **`Augustus-Redesing-Loader.exe`**: loader de escritorio en **Tauri 2 + HTML/CSS/JS + Rust**,
    con el mismo diseño de carga que Timewarp adaptado a Augustus Redesing (logo, barra de progreso
    real, estados, créditos). Autoactualiza el cliente desde GitHub, verifica SHA-256, instala Java 8
    si falta y extrae los nativos.
  - **`Augustus-Redesing-Loader.bat`**: alternativa de consola con menú para RAM, Java manual,
    versión del cliente y apertura de configs. Comparte `loader.json` con el loader de escritorio.
- **ClickGUI**:
  - Eliminada la capa oscura detrás de la lista de módulos y de las opciones de los módulos.
  - Las filas y componentes en hover usan el resaltado blanco/gris con texto oscuro.
- **QuickMenu / Modules**:
  - En módulos sin sheet (por ejemplo Cosmetics) el clic derecho abre una vista de ajustes
    **dentro del mismo panel**, con el estilo visual de las sheets.
  - En módulos con sheet (elementos HUD) el clic derecho **activa el módulo automáticamente**
    antes de abrir su hoja.
  - **RSHIFT** con el QuickMenu abierto abre la ClickGUI de módulos en lugar de cerrar el menú.
- **Estilos de pestañas**:
  - Options: pestañas superiores redondeadas con activa blanca; subtabs inferiores con texto e
    indicador rojo en la activa.
  - Menús con pestañas superiores inclinadas; subtabs con activa en rectángulo blanco afilado y
    las inactivas como enlaces de texto.
- **Sombras**: eliminadas las sombras oscuras de paneles, tarjetas, filas, sheets y
  componentes, conservando únicamente glows de acento.
- **ArrayList**: corregido el bajón de FPS cuando `FontSize` tenía decimales, que obligaba a
  recalcular y reordenar los módulos en cada frame.

---

## Cómo compilar

```powershell
# desde la raíz del repositorio clonado
.\gradlew.bat clean build      # build/libs/openaugustus-b4.23.4.jar
.\gradlew.bat fatJar           # build/libs/augustus-redesing-b4.23.4-all.jar  (todo incluido, es el del release)
.\gradlew.bat compatibilityJar # variante para JRE 8 con políticas JCE restringidas

# loader de escritorio Tauri 2 (frontend estático, no necesita Node)
cargo build --release --manifest-path loader/src-tauri/Cargo.toml
# salida: loader/src-tauri/target/release/Augustus-Redesing-Loader.exe
```

---

## Qué cambia respecto al cliente original

En la capa de presentación:

- **Cristal sólido**: superficies oscuras con desenfoque **gaussiano multipaso real** (pirámide Kawase)
  sobre *framebuffers*, no una transparencia falsa.
- **Composición con framebuffer**: las regiones con scroll se capturan fuera de pantalla y se componen
  con una máscara de desvanecido, para que el degradado sea correcto a resolución nativa.
- **Tipografía MSDF** (inter) e **iconos Tabler** cargados como SVG y subidos a textura dinámica.
- **Una sola ventana**: el sidebar es una zona interna del mismo contenedor, no un panel independiente.
- **Animaciones de apertura y cierre** con envolvente exponencial, sin saltos ni parpadeos.
- **Escala de GUI** como zoom interno del contenido, con recorte y scroll correctos.

El rediseño mantiene las claves de posición y tamaño persistidas (`X`, `Y`, `Width`, `Height`,
`WindowX`, `WindowY`, `WindowWidth`, `WindowHeight`, `Visible`, `FullScreen`).

---

## Estructura

```
Augustus-Redesing/
├── launcher/          # Augustus-Redesing-Loader.bat + lanzador local (Iniciar-Augustus-Redesing.bat + launcher.ps1)
├── loader/            # loader de escritorio Tauri 2 (src/ HTML/CSS/JS + src-tauri/ Rust)
├── src/main/java/     # código del cliente (net/augustus/** es el cliente; net/minecraft/** la base 1.8.9)
├── tools/             # scripts de verificación usados durante el desarrollo
└── build.gradle       # tareas: runClient, runClientMinecraftDir, fatJar, compatibilityJar
```

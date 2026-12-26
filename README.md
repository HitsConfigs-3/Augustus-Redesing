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
| **Lanzador local del ZIP** | Windows + **Java 8** (1.8.0_xxx) + el JAR y los nativos ya descargados. |
| **Ejecutar desde el código** | **JDK 21 o 17** para el wrapper de Gradle (8.14.3) + un **JDK 8** para la toolchain que compila y ejecuta el cliente + internet la primera vez |
| **Compilar** | Lo mismo que arriba |

Gradle usa una *toolchain* de **Java 8** para compilar y **ejecutar** el cliente: Minecraft 1.8.9 no
funciona en JVM modernas. El JDK 21 que uses para Gradle es solo el motor del build.

---

## Cómo ejecutar Augustus Redesing

### Opción 1 — Loader de escritorio (recomendado)

El release incluye **`Augustus-Redesing-Loader.exe`**: un loader nativo para Windows con una ventana
transparente sin bordes de 492 × 292 y la identidad visual de Augustus Redesing: logo hexagonal, paleta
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

El loader lee su configuración de `%LOCALAPPDATA%\AugustusRedesing\loader.json`:

- `ram`: RAM asignada (`2G`, `4G`, `1536M`, etc.).
- `java`: ruta a un `java.exe` de Java 8 (vacío = detección automática).
- `channel`: `latest` o una etiqueta como `v3.4.5` para fijar una versión anterior.

Si GitHub no responde pero ya existe un JAR junto al loader, arranca ese cliente en modo offline.
Los estados quedan registrados en `%LOCALAPPDATA%\AugustusRedesing\loader.log` y `client.log`.

> Requiere Windows 10 / 11 con WebView2. Para los assets de Minecraft 1.8.9, inicia vanilla 1.8.9 una
> vez (o ten una carpeta `assets\` de 1.8 junto al cliente). Si haces clic durante una carga se cierra
> el loader; si hay un error, el clic reintenta la carga y `ESC` cierra.

### Opción 2 — Desde el código fuente (lo que se usa en desarrollo)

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

### Opción 3 — Con el jar ya compilado

```powershell
# El fat jar trae todas las dependencias; necesita los nativos y una carpeta con assets de 1.8
java "-Djava.library.path=natives" "-Dorg.lwjgl.librarypath=natives" ^
     "-Dnet.java.games.input.librarypath=natives" -Xms512m -Xmx2g ^
     -jar augustus-redesing-b4.23.9-all.jar
```

La clase `Start` del fat jar resuelve los assets en este orden: `assets/`, luego `run/assets/`, luego el
`.minecraft` del sistema.

### Opción 4 — Desde un IDE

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

## Novedades v3.4.5 (b4.23.9)

- **Configs**: nueva barra lateral de opciones con todas las acciones del perfil y pestañas subrayadas para `Local Configs` y `Online Configs`.
- **ClickGUI**: nuevo estilo `Liquid Glass` con los temas `Dark`, `Light`, `Liquid Glass` y `Tinted Glass`.
- **TimeManipulation**: eliminado el ajuste `Tolerance`, que no se utilizaba.
- **Velocity (Legit)**: `Fail jump` ahora respeta su interruptor y `CheckFallDamage` vuelve a comprobar la distancia de caída.
- **Base**: actualizada a b4.23.9 con las correcciones seleccionadas de b4.23.8 y b4.23.9.

## Novedades v3.3.0 (b4.23.7)

- **ClickGUI**: nuevo ajuste `Language` (English / German / Russian) que sustituye a `GermanMode`, con nombres y valores de ajustes traducidos.
- **Online Configs**: nueva lista de configs online en el men? de configs con acci?n `Refresh`/`Download`.
- **HUD**: nuevo modo `Redesing` con p?ldoras de informaci?n (nombre, versi?n, ping, FPS, cabeza, nickname y hora) y ajustes `Elements`, `Font`, `InfoColor` y `RoundFactor`.
- **TimerRangeV3 / TimeManipulation**: reescritos con simulaci?n de movimiento; nuevos `OnlyWhileKillAura`, `PreAimRange`, `Threshold` y `MaxTargetHurtTime`. `TimerRangeFix` en KillAura tambi?n funciona con TimeManipulation y apunta al hitbox completo.
- **Rendimiento**: mejoras en Blur, Shadow, ESP, StorageESP, BedPlates, 2DItems, nametags, items y texto.
- **Scaffold / bloques**: Scaffold, FastPlace AutoSwap, AutoEagle y AirPlace Fly toman primero el bloque m?s a la derecha de la hotbar; corregido el godbridge diagonal que se desviaba.
- **Velocity (Legit)**: mejor timing de salto tras recibir un golpe.
- **Ping / Start**: movimiento suave del modelo en Ping ESP y correcci?n de sonidos cuando faltaba una carpeta de assets incompleta.
- **Interfaz**: nuevo estilo de ClickGui `Solid` con superficies opacas r?pidas y sin blur; iconos de cristal PNG personalizados; iconos m?s grandes en el navegador de HUD; superficies s?lidas en QuickMenu, LauncherBar y paneles.

## Novedades v3.2.5 (b4.23.6)

- **Base actualizada** a b4.23.6 con todas las correcciones de b4.23.5 y b4.23.6.
- **ClickGUI**: nuevo ajuste `Style` con opciones `Modern` (interfaz de cristal de Augustus Redesing) y `Classic` (aspecto clásico de Augustus).
- **TimerRangeV3** (experimental) y renombrado de `TimerRangeV2Fix` a `TimerRangeFix` en KillAura, compatible con TimerRangeV2 y TimerRangeV3.
- **MoreKB**: mejora en la detección de tiempos de golpe.
- **Discord RPC**: reconexión más fiable y direcciones de servidor reales; `NoDiscordRPC` ahora detiene Rich Presence correctamente.
- **Scaffold**: corregido el inicio desde bloques parciales y la puntería en bordes de slabs.
- **Comandos del cliente**: ya no los bloquea Baritone ni se envían al chat público cuando fallan.
- **Configs**: corregido el reinicio aleatorio de la configuración seleccionada.
- **MotionBlur**: corregido el congelado al 100 % y el reinicio al cambiar de perspectiva.
- **Shadow / Tracers**: mejor alineación de sombras, y Tracers sin cierres inesperados, iniciando desde la mira y respetando Blur/Shadow.
- **ArrayList**: nuevo ajuste `RoundFactor` para esquinas redondeadas.
- **CustomCape**: añadida la capa `LouF`.
- **Changelog**: corregida la carga y visualización del registro de cambios.
- **Limpieza**: eliminada la pestaña de Créditos del menú del cliente, el botón de Altshop de Fernan y el contador de módulos/ajustes del menú principal.

---

## Cómo compilar

```powershell
# desde la raíz del repositorio clonado
.\gradlew.bat clean build      # build/libs/openaugustus-b4.23.9.jar
.\gradlew.bat fatJar           # build/libs/augustus-redesing-b4.23.9-all.jar  (todo incluido, es el del release)
.\gradlew.bat compatibilityJar # variante para JRE 8 con políticas JCE restringidas

# compilar el loader de escritorio (solo necesario si modificas el loader)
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
├── loader/            # loader de escritorio (interfaz en src/ y backend en src-tauri/)
├── src/main/java/     # código del cliente (net/augustus/** es el cliente; net/minecraft/** la base 1.8.9)
├── tools/             # scripts de verificación usados durante el desarrollo
└── build.gradle       # tareas: runClient, runClientMinecraftDir, fatJar, compatibilityJar
```

---

<sub>*Créditos a [OpenAugustus+](https://github.com/hexwhited/OpenAugustus-Plus/) por parte de estas mejoras.*</sub>

# Augustus Redesing

Rediseño visual del cliente **Augustus** para **Minecraft 1.8.9**, hecho por **Dream Visuals**.

Esta build mantiene **Java 8, Minecraft 1.8.9 y LWJGL 2** exactamente como el cliente original, pero
reemplaza toda la capa de presentación por una interfaz de cristal sólido: paneles oscuros, superficies
con desenfoque real, tipografía MSDF e iconos vectoriales.

<!-- Jerarquía de créditos: 1) Dream Visuals (autor del rediseño), 2) HitsConfigs (patrocinio), 3) el cliente de Skid Solutions -->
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

### 3. Cliente — Skid Solutions / OpenAugustus

<p align="center">
  <img src="assets/ss.png" alt="Skid Solutions" width="420" />
</p>

El cliente **Augustus** no es de este rediseño: viene de
**[Skid-Technology/OpenAugustus](https://github.com/Skid-Technology/OpenAugustus)** (Skid Solutions), que
es la base directa sobre la que está hecho todo esto. Todo el mérito del cliente original (módulos,
sistema de configuración, gestión de eventos, hacks) es de su autor y colaboradores.

- **Origen directo de esta build:** [Skid-Technology/OpenAugustus](https://github.com/Skid-Technology/OpenAugustus) (Skid Solutions)
- **Origen original del cliente Augustus:** [yxzeroo/openaugustus](https://github.com/yxzeroo/openaugustus) (así lo acredita el README de OpenAugustus)
- Comunidad del cliente: https://discord.gg/skidsolutions

Este repositorio es un **derivado** de OpenAugustus. La beta incluye el rediseño visual, perfiles
de vídeo, una prueba de rendimiento y ajustes de sonido para bloqueos.

Minecraft es una marca de Mojang Studios. Este proyecto no está afiliado ni respaldado por Mojang.

---

## Requisitos

| Uso | Necesitas |
| --- | --- |
| **Lanzador del release** (recomendado) | Windows + **Java 8** (1.8.0_xxx). Nada más. |
| **Ejecutar desde el código** | **JDK 21 o 17** para el wrapper de Gradle (8.14.3) + un **JDK 8** para la toolchain que compila y ejecuta el cliente + internet la primera vez |
| **Compilar** | Lo mismo que arriba |

Gradle usa una *toolchain* de **Java 8** para compilar y **ejecutar** el cliente: Minecraft 1.8.9 no
funciona en JVM modernas. El JDK 21 que uses para Gradle es solo el motor del build.

---

## Cómo ejecutar Augustus Redesing

### Opción 1 — Lanzador incluido (un clic)

El release trae un ZIP con el lanzador, los nativos de LWJGL y el cliente ya compilado:

1. Descarga el ZIP del release y descomprímelo (por ejemplo en `C:\AugustusRedesing`).
2. Doble clic en **`Iniciar-Augustus-Redesing.bat`**.
3. El lanzador busca Java 8, avisa qué modo va a usar y arranca el cliente.

El lanzador funciona en dos modos y elige solo:

- **Modo jar**: si encuentra `augustus-redesing-*-all.jar` junto a él (o en `build/libs/`), lo ejecuta con los
  nativos en `-Djava.library.path`.
- **Modo código fuente**: si encuentra `gradlew.bat` cerca, ejecuta `gradlew runClient`, que extrae los
  nativos y descarga los assets de Minecraft 1.8 automáticamente.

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
     -jar augustus-redesing-b4.23.3-all.jar
```

La clase `Start` del fat jar resuelve los assets en este orden: `assets/`, luego `run/assets/`, luego el
`.minecraft` del sistema.

### Opción 4 — Desde un IDE

Ejecuta directamente `src/main/java/Start.java` (o `StartMinecraftDirectory.java` para usar tu
`.minecraft`). Recuerda añadir `build/natives` a los *VM options* como `java.library.path`.

---

## Abrir la ClickGUI en el juego

- **RSHIFT** abre la ClickGUI (es el keybind por defecto del módulo `ClickGui`).
- **RSHIFT otra vez**, **ESC** o la **X** de la barra de título la cierran, con su animación de salida.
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

## Cómo compilar

```powershell
# desde la raíz del repositorio clonado
.\gradlew.bat clean build      # build/libs/openaugustus-b4.23.3.jar
.\gradlew.bat fatJar           # build/libs/augustus-redesing-b4.23.3-all.jar  (todo incluido, es el del release)
.\gradlew.bat compatibilityJar # variante para JRE 8 con políticas JCE restringidas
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
├── launcher/          # lanzador de Windows (Iniciar-Augustus-Redesing.bat + launcher.ps1)
├── src/main/java/     # código del cliente (net/augustus/** es el cliente; net/minecraft/** la base 1.8.9)
├── tools/             # scripts de verificación usados durante el desarrollo
└── build.gradle       # tareas: runClient, runClientMinecraftDir, fatJar, compatibilityJar
```

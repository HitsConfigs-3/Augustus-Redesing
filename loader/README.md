# Augustus Redesing Loader (Tauri 2)

Loader de escritorio para Windows con la misma base técnica y flujo que el loader de Timewarp:

- **Tauri 2 + Rust** como backend y contenedor nativo.
- **HTML + CSS + JavaScript sin framework** como frontend estático (no requiere Node ni bundler).
- Ventana transparente, sin bordes, `492 × 292`, centrada y siempre encima.
- Logo, barra de progreso real, estados, reintento y pantallas de créditos.

## Qué hace al abrirse

1. Consulta la última release de `HitsConfigs-3/Augustus-Redesing` en GitHub.
2. Descarga o actualiza `augustus-redesing-*-all.jar` junto al `.exe` y verifica su SHA-256.
3. Detecta Java 8; si no existe, instala Temurin 8 JRE x64 en
   `%LOCALAPPDATA%\AugustusRedesing\jre8`.
4. Extrae los nativos de LWJGL/OpenAL/JInput del JAR a `natives\`.
5. Lanza el cliente y muestra los créditos de Dream Visuals e HitsConfigs antes de cerrarse.

Comparte `%LOCALAPPDATA%\AugustusRedesing\loader.json` con `launcher/Augustus-Redesing-Loader.bat`:

```json
{
  "ram": "2G",
  "java": "",
  "channel": "latest"
}
```

- `ram`: RAM asignada (`2G`, `4G`, `1536M`…).
- `java`: ruta a un `java.exe` de Java 8 (vacío = automático).
- `channel`: `latest` o una etiqueta como `v3.1.0`.

## Compilar

Requiere Rust estable y WebView2 (incluido en Windows 11):

```powershell
cargo build --release --manifest-path loader/src-tauri/Cargo.toml
# loader/src-tauri/target/release/Augustus-Redesing-Loader.exe
```

El frontend se incrusta desde `loader/src`, así que no hace falta compilar nada aparte.

## Estructura

```text
loader/
├── src/                  # frontend estático
│   ├── index.html        # loader + pantallas de créditos
│   ├── styles.css        # tema de cristal violeta/lavanda
│   ├── app.js            # animación, progreso, reintento y créditos
│   └── assets/           # logo, fuentes Inter y logos de créditos
└── src-tauri/
    ├── Cargo.toml
    ├── tauri.conf.json
    ├── capabilities/
    └── src/
        ├── main.rs       # ventana Tauri y comandos
        └── engine.rs     # GitHub, descarga, SHA-256, Java 8, nativos y lanzamiento
```

## Pruebas y diagnóstico

- `cargo test --manifest-path loader/src-tauri/Cargo.toml`: pruebas de parseo de releases,
  checksums, RAM y paquetes de Adoptium.
- `AUGUSTUS_LOADER_HOME=<carpeta>` aísla configuración, JAR, Java y nativos en esa carpeta.
- `AUGUSTUS_LOADER_NO_LAUNCH=1` hace todo el proceso pero no abre Minecraft.
- `AUGUSTUS_LOADER_SKIP_SYSTEM_JAVA=1` ignora los Java del sistema para probar la instalación
  automática de Temurin 8.
- Abrir `src/index.html?demo=1` en un navegador muestra la animación completa con datos simulados,
  útil para revisar el diseño sin lanzar el backend.

Logs: `%LOCALAPPDATA%\AugustusRedesing\loader.log` y `client.log`.

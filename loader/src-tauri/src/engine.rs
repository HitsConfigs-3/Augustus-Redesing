use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use std::collections::HashSet;
use std::env;
use std::fs::{self, File, OpenOptions};
use std::io::{Read, Write};
use std::path::{Path, PathBuf};
use std::process::{Command, Stdio};
use std::sync::{Arc, Mutex};
use std::thread;
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};

const REPO_DEFAULT: &str = "HitsConfigs-3/Augustus-Redesing";
const API_DEFAULT: &str = "https://api.github.com";
const ADOPTIUM_JRE8: &str = "https://api.adoptium.net/v3/assets/latest/8/hotspot?architecture=x64&image_type=jre&os=windows&vendor=eclipse";
const NATIVE_FILES: [&str; 7] = [
    "lwjgl.dll",
    "lwjgl64.dll",
    "OpenAL32.dll",
    "OpenAL64.dll",
    "jinput-dx8_64.dll",
    "jinput-raw_64.dll",
    "jinput-wintab.dll",
];
const MB: f64 = 1024.0 * 1024.0;

#[derive(Clone, Serialize)]
pub struct LoaderState {
    pub phase: String,
    pub title: String,
    pub detail: String,
    pub progress: f64,
    pub step: u8,
    pub done: bool,
    pub error: Option<String>,
    pub tag: Option<String>,
}

impl Default for LoaderState {
    fn default() -> Self {
        Self {
            phase: "idle".into(),
            title: "Iniciando interfaz...".into(),
            detail: "Preparando el entorno".into(),
            progress: 0.0,
            step: 0,
            done: false,
            error: None,
            tag: None,
        }
    }
}

#[derive(Clone)]
pub struct Reporter {
    state: Arc<Mutex<LoaderState>>,
}

impl Reporter {
    pub fn new(state: Arc<Mutex<LoaderState>>) -> Self {
        Self { state }
    }

    pub fn update(
        &self,
        phase: &str,
        step: u8,
        title: impl Into<String>,
        detail: impl Into<String>,
        progress: f64,
    ) {
        if let Ok(mut current) = self.state.lock() {
            current.phase = phase.to_string();
            current.step = step;
            current.title = title.into();
            current.detail = detail.into();
            current.progress = progress.clamp(0.0, 1.0);
            current.done = false;
            current.error = None;
        }
    }

    pub fn set_detail(&self, detail: impl Into<String>) {
        if let Ok(mut current) = self.state.lock() {
            current.detail = detail.into();
        }
    }

    pub fn set_progress(&self, progress: f64) {
        if let Ok(mut current) = self.state.lock() {
            current.progress = progress.clamp(0.0, 1.0);
        }
    }

    pub fn set_tag(&self, tag: &str) {
        if let Ok(mut current) = self.state.lock() {
            current.tag = Some(tag.to_string());
        }
    }

    pub fn fail(&self, message: &str) {
        if let Ok(mut current) = self.state.lock() {
            current.phase = "error".into();
            current.title = "No se pudo iniciar".into();
            current.detail = message.to_string();
            current.done = false;
            current.error = Some(message.to_string());
        }
    }

    pub fn finish(&self, detail: impl Into<String>) {
        if let Ok(mut current) = self.state.lock() {
            current.phase = "done".into();
            current.title = "Listo".into();
            current.detail = detail.into();
            current.progress = 1.0;
            current.step = 4;
            current.done = true;
            current.error = None;
        }
    }
}

#[derive(Clone)]
struct Paths {
    data_dir: PathBuf,
    client_dir: PathBuf,
    config_path: PathBuf,
    state_path: PathBuf,
    java_root: PathBuf,
    log_path: PathBuf,
    client_log: PathBuf,
}

impl Paths {
    fn resolve() -> Self {
        let (data_dir, client_dir) = if let Some(home) = env::var_os("AUGUSTUS_LOADER_HOME") {
            if !home.is_empty() {
                let folder = PathBuf::from(home);
                (folder.clone(), folder)
            } else {
                default_dirs()
            }
        } else {
            default_dirs()
        };
        let _ = fs::create_dir_all(&data_dir);
        let _ = fs::create_dir_all(&client_dir);
        Self {
            config_path: data_dir.join("loader.json"),
            state_path: data_dir.join("client.json"),
            java_root: data_dir.join("jre8"),
            log_path: data_dir.join("loader.log"),
            client_log: data_dir.join("client.log"),
            data_dir,
            client_dir,
        }
    }
}

fn default_dirs() -> (PathBuf, PathBuf) {
    let base = env::var_os("LOCALAPPDATA")
        .filter(|value| !value.is_empty())
        .map(PathBuf::from)
        .unwrap_or_else(env::temp_dir);
    let data_dir = base.join("AugustusRedesing");
    let client_dir = env::current_exe()
        .ok()
        .and_then(|exe| exe.parent().map(Path::to_path_buf))
        .filter(|dir| is_writable_dir(dir))
        .unwrap_or_else(|| data_dir.join("client"));
    (data_dir, client_dir)
}

fn is_writable_dir(dir: &Path) -> bool {
    let probe = dir.join(format!(".augustus-write-{}.tmp", std::process::id()));
    match OpenOptions::new().write(true).create_new(true).open(&probe) {
        Ok(mut file) => {
            let _ = file.write_all(b"ok");
            let _ = fs::remove_file(&probe);
            true
        }
        Err(_) => false,
    }
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
enum LogLevel {
    Info,
    Error,
}

fn log_line(paths: &Paths, message: &str, level: LogLevel) {
    let _ = fs::create_dir_all(&paths.data_dir);
    if let Ok(mut file) = OpenOptions::new()
        .create(true)
        .append(true)
        .open(&paths.log_path)
    {
        let secs = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .map(|duration| duration.as_secs())
            .unwrap_or(0);
        let prefix = if level == LogLevel::Error { "ERROR" } else { "INFO " };
        let _ = writeln!(file, "[{secs}] {prefix} {message}");
    }
}

fn log_info(paths: &Paths, message: &str) {
    log_line(paths, message, LogLevel::Info);
}

fn log_error(paths: &Paths, message: &str) {
    log_line(paths, message, LogLevel::Error);
}

#[cfg(windows)]
fn hide_console(cmd: &mut Command) {
    use std::os::windows::process::CommandExt;
    const CREATE_NO_WINDOW: u32 = 0x0800_0000;
    cmd.creation_flags(CREATE_NO_WINDOW);
}

#[cfg(not(windows))]
fn hide_console(_cmd: &mut Command) {}

#[derive(Clone, Deserialize, Serialize)]
struct Config {
    #[serde(default)]
    ram: String,
    #[serde(default)]
    java: String,
    #[serde(default)]
    channel: String,
}

impl Default for Config {
    fn default() -> Self {
        Self {
            ram: "2G".into(),
            java: String::new(),
            channel: "latest".into(),
        }
    }
}

fn load_config(paths: &Paths) -> Config {
    let mut config: Config = fs::read_to_string(&paths.config_path)
        .ok()
        .and_then(|raw| serde_json::from_str(&raw).ok())
        .unwrap_or_default();
    if config.ram.trim().is_empty() {
        config.ram = "2G".into();
    }
    if config.channel.trim().is_empty() {
        config.channel = "latest".into();
    }
    config
}

#[derive(Clone, Default, Deserialize, Serialize)]
struct ClientState {
    #[serde(default)]
    tag: String,
    #[serde(default)]
    asset: String,
    #[serde(default)]
    digest: String,
    #[serde(default)]
    updated: String,
}

impl ClientState {
    fn matches(&self, release: &Release) -> bool {
        self.tag == release.tag
            && self.asset == release.asset
            && self.digest == release.digest
            && self.updated == release.updated
    }

    fn from_release(release: &Release) -> Self {
        Self {
            tag: release.tag.clone(),
            asset: release.asset.clone(),
            digest: release.digest.clone(),
            updated: release.updated.clone(),
        }
    }
}

fn load_client_state(paths: &Paths) -> ClientState {
    fs::read_to_string(&paths.state_path)
        .ok()
        .and_then(|raw| serde_json::from_str(&raw).ok())
        .unwrap_or_default()
}

fn save_client_state(paths: &Paths, release: &Release) -> Result<(), String> {
    let state = ClientState::from_release(release);
    let raw = serde_json::to_string_pretty(&state)
        .map_err(|error| format!("No se pudo guardar el estado del cliente: {error}"))?;
    fs::write(&paths.state_path, raw)
        .map_err(|error| format!("No se pudo guardar el estado del cliente: {error}"))
}

fn valid_hash(value: &str) -> bool {
    value.len() == 64 && value.bytes().all(|byte| byte.is_ascii_hexdigit())
}

fn normalize_digest(raw: &str) -> String {
    let lower = raw.trim().to_ascii_lowercase();
    if let Some(hex) = lower.strip_prefix("sha256:") {
        if valid_hash(hex) {
            return format!("sha256:{hex}");
        }
        return String::new();
    }
    if valid_hash(&lower) {
        return format!("sha256:{lower}");
    }
    String::new()
}

fn digest_hex(digest: &str) -> Option<&str> {
    digest.strip_prefix("sha256:").filter(|hex| valid_hash(hex))
}

fn api_base() -> String {
    env::var("AUGUSTUS_LOADER_API")
        .unwrap_or_else(|_| API_DEFAULT.to_string())
        .trim_end_matches('/')
        .to_string()
}

fn repo() -> String {
    env::var("AUGUSTUS_LOADER_REPO").unwrap_or_else(|_| REPO_DEFAULT.to_string())
}

fn encode_segment(value: &str) -> String {
    let mut output = String::new();
    for byte in value.bytes() {
        let safe = byte.is_ascii_alphanumeric() || matches!(byte, b'-' | b'_' | b'.' | b'~');
        if safe {
            output.push(byte as char);
        } else {
            output.push_str(&format!("%{byte:02X}"));
        }
    }
    output
}

#[derive(Debug, Clone)]
struct Release {
    tag: String,
    asset: String,
    url: String,
    size: u64,
    digest: String,
    updated: String,
}

#[derive(Deserialize)]
struct GhData {
    tag_name: String,
    name: Option<String>,
    assets: Vec<GhDataAsset>,
}

#[derive(Deserialize)]
struct GhDataAsset {
    name: String,
    size: u64,
    browser_download_url: String,
    digest: Option<String>,
    updated_at: Option<String>,
}

struct GhAsset {
    name: String,
    size: u64,
    browser_download_url: String,
    digest: Option<String>,
    updated_at: Option<String>,
}

impl From<GhDataAsset> for GhAsset {
    fn from(value: GhDataAsset) -> Self {
        Self {
            name: value.name,
            size: value.size,
            browser_download_url: value.browser_download_url,
            digest: value.digest,
            updated_at: value.updated_at,
        }
    }
}

fn parse_release(bytes: &[u8]) -> Result<Release, String> {
    let release: GhData = serde_json::from_slice(bytes)
        .map_err(|_| "GitHub devolvio una respuesta que no se pudo leer.".to_string())?;
    if release.tag_name.trim().is_empty() {
        return Err("El release de GitHub no tiene version.".into());
    }
    let assets: Vec<GhAsset> = release.assets.into_iter().map(Into::into).collect();
    let preferred = assets.iter().find(|asset| {
        asset.name.starts_with("augustus-redesing-") && asset.name.ends_with("-all.jar")
    });
    let fallback = assets.iter().find(|asset| asset.name.ends_with(".jar"));
    let asset = preferred.or(fallback).ok_or_else(|| {
        "El release no contiene un JAR del cliente. Prueba mas tarde.".to_string()
    })?;
    if asset.browser_download_url.trim().is_empty() {
        return Err("El JAR del release no tiene enlace de descarga.".into());
    }
    let _release_name = release.name.unwrap_or_default();
    Ok(Release {
        tag: release.tag_name,
        asset: asset.name.clone(),
        url: asset.browser_download_url.clone(),
        size: asset.size,
        digest: normalize_digest(asset.digest.as_deref().unwrap_or("")),
        updated: asset.updated_at.clone().unwrap_or_default(),
    })
}

fn curl_command() -> Command {
    let mut cmd = Command::new("curl.exe");
    hide_console(&mut cmd);
    cmd.args([
        "-q",
        "-fsSL",
        "--proto",
        "=https",
        "--proto-redir",
        "=https",
        "--connect-timeout",
        "12",
    ]);
    cmd
}

fn curl_text(url: &str, headers: &[(&str, &str)], max_bytes: &str) -> Result<Vec<u8>, String> {
    let mut cmd = curl_command();
    cmd.args(["--max-time", "30", "--max-filesize", max_bytes]);
    for (key, value) in headers {
        cmd.arg("-H").arg(format!("{key}: {value}"));
    }
    cmd.arg("--").arg(url);
    let output = cmd
        .output()
        .map_err(|error| format!("No se pudo ejecutar curl: {error}"))?;
    if !output.status.success() {
        let detail = String::from_utf8_lossy(&output.stderr).trim().to_string();
        if detail.is_empty() {
            return Err(format!(
                "La peticion HTTP fallo (codigo {}).",
                output
                    .status
                    .code()
                    .map(|code| code.to_string())
                    .unwrap_or_else(|| "desconocido".into())
            ));
        }
        return Err(detail);
    }
    Ok(output.stdout)
}

fn fetch_release(channel: &str) -> Result<Release, String> {
    let base = format!("{}/repos/{}/releases", api_base(), repo());
    let url = if channel.is_empty() || channel.eq_ignore_ascii_case("latest") {
        format!("{base}/latest")
    } else {
        format!("{base}/tags/{}", encode_segment(channel))
    };
    let bytes = curl_text(
        &url,
        &[
            ("User-Agent", "Augustus-Redesing-Loader"),
            ("Accept", "application/vnd.github+json"),
        ],
        "4194304",
    )
    .map_err(|error| {
        if error.contains("404") {
            format!("No se encontro el release {channel} en GitHub.")
        } else {
            "No se pudo conectar con GitHub. Revisa tu conexion a internet.".to_string()
        }
    })?;
    parse_release(&bytes)
}

fn find_local_client(paths: &Paths) -> Option<PathBuf> {
    let state = load_client_state(paths);
    let mut dirs = vec![paths.client_dir.clone()];
    if let Ok(exe) = env::current_exe() {
        if let Some(parent) = exe.parent() {
            let folder = parent.to_path_buf();
            if !dirs.contains(&folder) {
                dirs.push(folder);
            }
        }
    }
    let fallback = paths.data_dir.join("client");
    if !dirs.contains(&fallback) {
        dirs.push(fallback);
    }

    if !state.asset.is_empty() {
        for dir in &dirs {
            let candidate = dir.join(&state.asset);
            if candidate.is_file() {
                return Some(candidate);
            }
        }
    }

    for dir in dirs {
        let Ok(entries) = fs::read_dir(&dir) else {
            continue;
        };
        let mut jars: Vec<(SystemTime, PathBuf)> = entries
            .flatten()
            .filter_map(|entry| {
                let path = entry.path();
                let name = entry.file_name().to_string_lossy().to_string();
                if path.is_file()
                    && name.starts_with("augustus-redesing-")
                    && name.ends_with(".jar")
                {
                    let modified = entry
                        .metadata()
                        .ok()
                        .and_then(|meta| meta.modified().ok())
                        .unwrap_or(UNIX_EPOCH);
                    Some((modified, path))
                } else {
                    None
                }
            })
            .collect();
        jars.sort_by_key(|(modified, _)| *modified);
        if let Some((_, path)) = jars.pop() {
            return Some(path);
        }
    }
    None
}

fn client_is_current(paths: &Paths, target: &Path, release: &Release) -> bool {
    if !target.is_file() {
        return false;
    }
    let state = load_client_state(paths);
    if !release.digest.is_empty() && state.matches(release) {
        return true;
    }
    if let Some(expected) = digest_hex(&release.digest) {
        return sha256_file(target, &mut |_| {})
            .map(|actual| actual.eq_ignore_ascii_case(expected))
            .unwrap_or(false);
    }
    fs::metadata(target)
        .map(|meta| release.size == 0 || meta.len() == release.size)
        .unwrap_or(false)
}

fn sync_client(paths: &Paths, config: &Config, reporter: &Reporter) -> Result<PathBuf, String> {
    let release = fetch_release(config.channel.trim())?;
    reporter.set_tag(&release.tag);
    fs::create_dir_all(&paths.client_dir)
        .map_err(|error| format!("No se pudo crear la carpeta del cliente: {error}"))?;
    let target = paths.client_dir.join(&release.asset);

    log_info(
        paths,
        &format!(
            "release {} asset {} ({} MB)",
            release.tag,
            release.asset,
            (release.size as f64 / MB).round()
        ),
    );

    if client_is_current(paths, &target, &release) {
        let state = load_client_state(paths);
        if !state.matches(&release) {
            save_client_state(paths, &release)?;
        }
        reporter.update(
            "client",
            1,
            "Cliente actualizado",
            format!("{} · {}", release.tag, release.asset),
            0.72,
        );
        thread::sleep(Duration::from_millis(280));
        return Ok(target);
    }

    let tmp = paths.client_dir.join(format!("{}.download", release.asset));
    let _ = fs::remove_file(&tmp);
    let total_mb = release.size as f64 / MB;
    reporter.update(
        "download",
        1,
        format!("Descargando cliente {}", release.tag),
        format!("0.0 / {total_mb:.1} MB"),
        0.06,
    );

    let result = (|| -> Result<(), String> {
        let mut on_progress = |bytes: u64, speed: f64| {
            let fraction = if release.size > 0 {
                (bytes as f64 / release.size as f64).clamp(0.0, 1.0)
            } else {
                0.0
            };
            reporter.set_detail(format!(
                "{:.1} / {:.1} MB · {:.1} MB/s",
                bytes as f64 / MB,
                total_mb,
                speed.max(0.0) / MB
            ));
            reporter.set_progress(0.06 + fraction * 0.60);
        };
        curl_download(&release.url, &tmp, release.size, &mut on_progress)
    })();

    if let Err(error) = result {
        let _ = fs::remove_file(&tmp);
        return Err(format!("No se pudo descargar el cliente: {error}"));
    }

    reporter.update(
        "verifying",
        1,
        "Verificando integridad",
        "SHA-256 del cliente",
        0.67,
    );
    if let Some(expected) = digest_hex(&release.digest) {
        let mut last_tick = Instant::now();
        let actual = sha256_file(&tmp, &mut |read_bytes| {
            if last_tick.elapsed() >= Duration::from_millis(120) {
                let fraction = if release.size > 0 {
                    (read_bytes as f64 / release.size as f64).clamp(0.0, 1.0)
                } else {
                    0.0
                };
                reporter.set_progress(0.67 + fraction * 0.07);
                last_tick = Instant::now();
            }
        })?;
        if !actual.eq_ignore_ascii_case(expected) {
            let _ = fs::remove_file(&tmp);
            return Err("La verificacion SHA-256 del cliente fallo. Descarga descartada.".into());
        }
    } else if release.size > 0 {
        let len = fs::metadata(&tmp).map(|meta| meta.len()).unwrap_or(0);
        if len != release.size {
            let _ = fs::remove_file(&tmp);
            return Err("El tamano del cliente descargado no coincide.".into());
        }
    }

    if target.exists() {
        fs::remove_file(&target)
            .map_err(|error| format!("No se pudo reemplazar el cliente anterior: {error}"))?;
    }
    fs::rename(&tmp, &target)
        .map_err(|error| format!("No se pudo guardar el cliente descargado: {error}"))?;
    if let Ok(entries) = fs::read_dir(&paths.client_dir) {
        for entry in entries.flatten() {
            let path = entry.path();
            let name = entry.file_name().to_string_lossy().to_string();
            if path != target
                && name.starts_with("augustus-redesing-")
                && name.ends_with("-all.jar")
            {
                let _ = fs::remove_file(path);
            }
        }
    }
    save_client_state(paths, &release)?;
    reporter.update(
        "client",
        1,
        "Cliente actualizado",
        format!("{} · listo", release.tag),
        0.74,
    );
    log_info(paths, &format!("client updated: {} {}", release.tag, release.asset));
    thread::sleep(Duration::from_millis(220));
    Ok(target)
}

fn curl_download(
    url: &str,
    dest: &Path,
    size: u64,
    on_progress: &mut dyn FnMut(u64, f64),
) -> Result<(), String> {
    if let Some(parent) = dest.parent() {
        fs::create_dir_all(parent)
            .map_err(|error| format!("No se pudo crear la carpeta de descarga: {error}"))?;
    }
    let _ = fs::remove_file(dest);

    let mut cmd = curl_command();
    cmd.args(["--retry", "2", "--max-time", "900"]);
    if size > 0 {
        cmd.arg("--max-filesize").arg(size.to_string());
    }
    cmd.arg("-o").arg(dest).arg("--").arg(url);
    cmd.stdout(Stdio::null()).stderr(Stdio::piped());

    let mut child = cmd
        .spawn()
        .map_err(|error| format!("No se pudo ejecutar curl: {error}"))?;
    let started = Instant::now();
    let mut last_tick = Instant::now();
    let mut last_bytes = 0u64;

    loop {
        match child.try_wait() {
            Ok(Some(_)) => break,
            Ok(None) => {
                let bytes = fs::metadata(dest).map(|meta| meta.len()).unwrap_or(0);
                if last_tick.elapsed() >= Duration::from_millis(120) {
                    let elapsed = last_tick.elapsed().as_secs_f64().max(0.001);
                    let speed = bytes.saturating_sub(last_bytes) as f64 / elapsed;
                    on_progress(bytes, speed);
                    last_tick = Instant::now();
                    last_bytes = bytes;
                }
                thread::sleep(Duration::from_millis(70));
            }
            Err(error) => {
                let _ = child.kill();
                let _ = fs::remove_file(dest);
                return Err(format!("Error esperando la descarga: {error}"));
            }
        }
    }

    let output = child
        .wait_with_output()
        .map_err(|error| format!("Error esperando la descarga: {error}"))?;
    if !output.status.success() {
        let _ = fs::remove_file(dest);
        let detail = String::from_utf8_lossy(&output.stderr).trim().to_string();
        if detail.is_empty() {
            return Err(format!(
                "curl termino con codigo {}.",
                output
                    .status
                    .code()
                    .map(|code| code.to_string())
                    .unwrap_or_else(|| "desconocido".into())
            ));
        }
        return Err(detail);
    }

    let final_len = fs::metadata(dest).map(|meta| meta.len()).unwrap_or(0);
    if size > 0 && final_len != size {
        let _ = fs::remove_file(dest);
        return Err("El archivo descargado esta incompleto.".into());
    }
    let elapsed = started.elapsed().as_secs_f64().max(0.001);
    on_progress(final_len, final_len as f64 / elapsed);
    Ok(())
}

fn sha256_file(path: &Path, on_bytes: &mut dyn FnMut(u64)) -> Result<String, String> {
    let mut file =
        File::open(path).map_err(|error| format!("No se pudo abrir {}: {error}", path.display()))?;
    let mut hasher = Sha256::new();
    let mut buffer = vec![0u8; 1024 * 1024];
    let mut total = 0u64;
    loop {
        let read = file
            .read(&mut buffer)
            .map_err(|error| format!("No se pudo leer {}: {error}", path.display()))?;
        if read == 0 {
            break;
        }
        hasher.update(&buffer[..read]);
        total += read as u64;
        on_bytes(total);
    }
    Ok(format!("{:x}", hasher.finalize()))
}

#[derive(Deserialize)]
struct AdoptiumAsset {
    binary: AdoptiumBinary,
}

#[derive(Deserialize)]
struct AdoptiumBinary {
    package: AdoptiumPackage,
}

#[derive(Clone, Debug, Deserialize)]
struct AdoptiumPackage {
    name: String,
    link: String,
    checksum: String,
    size: u64,
}

fn parse_adoptium(bytes: &[u8]) -> Result<AdoptiumPackage, String> {
    let assets: Vec<AdoptiumAsset> = serde_json::from_slice(bytes)
        .map_err(|_| "Adoptium devolvio una respuesta invalida.".to_string())?;
    assets
        .into_iter()
        .map(|asset| asset.binary.package)
        .find(|pkg| {
            pkg.link
                .starts_with("https://github.com/adoptium/temurin8-binaries/releases/download/")
                && pkg.link.ends_with(".zip")
                && pkg.size > 5_000_000
                && pkg.size < 150_000_000
                && valid_hash(pkg.checksum.trim().to_ascii_lowercase().as_str())
        })
        .map(|mut pkg| {
            pkg.checksum = pkg.checksum.trim().to_ascii_lowercase();
            pkg
        })
        .ok_or_else(|| {
            "Adoptium no ofrecio un paquete de Java 8 x64 valido. Prueba mas tarde.".to_string()
        })
}

fn tar_executable() -> PathBuf {
    if let Some(root) = env::var_os("SystemRoot") {
        let candidate = PathBuf::from(root).join("System32").join("tar.exe");
        if candidate.is_file() {
            return candidate;
        }
    }
    PathBuf::from("tar.exe")
}

fn run_tar(args: &[&std::ffi::OsStr]) -> Result<(), String> {
    let mut cmd = Command::new(tar_executable());
    hide_console(&mut cmd);
    cmd.args(args);
    let output = cmd
        .output()
        .map_err(|error| format!("No se pudo ejecutar tar.exe: {error}"))?;
    if !output.status.success() {
        let detail = String::from_utf8_lossy(&output.stderr).trim().to_string();
        return Err(if detail.is_empty() {
            "tar.exe termino con error.".to_string()
        } else {
            detail
        });
    }
    Ok(())
}

fn resolve_java_exe(value: &str) -> Option<PathBuf> {
    let trimmed = value.trim().trim_matches('"');
    if trimmed.is_empty() {
        return None;
    }
    let path = PathBuf::from(trimmed);
    if path.is_file() {
        let name = path
            .file_name()
            .map(|name| name.to_string_lossy().to_ascii_lowercase())
            .unwrap_or_default();
        if name == "javaw.exe" {
            let java = path.with_file_name("java.exe");
            return if java.is_file() { Some(java) } else { Some(path) };
        }
        if name == "java.exe" {
            return Some(path);
        }
        return None;
    }
    if path.is_dir() {
        for rel in ["bin/java.exe", "java.exe", "jre/bin/java.exe"] {
            let candidate = path.join(rel);
            if candidate.is_file() {
                return Some(candidate);
            }
        }
    }
    None
}

fn find_java_in_dir(dir: &Path, depth: u8, out: &mut Vec<PathBuf>) {
    if depth == 0 {
        return;
    }
    let Ok(entries) = fs::read_dir(dir) else {
        return;
    };
    for entry in entries.flatten() {
        let path = entry.path();
        if !path.is_dir() {
            continue;
        }
        let is_bin = path
            .file_name()
            .map(|name| name.eq_ignore_ascii_case("bin"))
            .unwrap_or(false);
        if is_bin {
            let candidate = path.join("java.exe");
            if candidate.is_file() {
                out.push(candidate);
            }
        } else {
            find_java_in_dir(&path, depth - 1, out);
        }
    }
}

fn is_java8_x64(exe: &Path) -> bool {
    if !exe.is_file() {
        return false;
    }
    let mut cmd = Command::new(exe);
    hide_console(&mut cmd);
    cmd.args(["-XshowSettings:properties", "-version"]);
    let Ok(output) = cmd.output() else {
        return false;
    };
    let text = format!(
        "{}\n{}",
        String::from_utf8_lossy(&output.stdout),
        String::from_utf8_lossy(&output.stderr)
    );
    let property = |key: &str| -> Option<String> {
        text.lines().find_map(|line| {
            let (name, value) = line.split_once('=')?;
            (name.trim() == key).then(|| value.trim().to_string())
        })
    };
    let version_ok = property("java.version")
        .map(|value| value.starts_with("1.8."))
        .unwrap_or(false);
    let arch_ok = property("sun.arch.data.model")
        .map(|value| value == "64")
        .unwrap_or(false);
    version_ok && arch_ok
}

fn find_java8(paths: &Paths, config: &Config) -> Option<PathBuf> {
    let mut candidates = Vec::new();
    if let Some(custom) = resolve_java_exe(&config.java) {
        candidates.push(custom);
    }
    if paths.java_root.is_dir() {
        find_java_in_dir(&paths.java_root, 4, &mut candidates);
    }
    if env::var_os("AUGUSTUS_LOADER_SKIP_SYSTEM_JAVA").is_some() {
        return candidates.into_iter().find(|candidate| is_java8_x64(candidate));
    }
    if let Some(java_home) = env::var_os("JAVA_HOME") {
        let candidate = PathBuf::from(java_home).join("bin").join("java.exe");
        if candidate.is_file() {
            candidates.push(candidate);
        }
    }
    let roots = [
        r"C:\Program Files\Java",
        r"C:\Program Files\Eclipse Adoptium",
        r"C:\Program Files\Zulu",
        r"C:\Program Files\BellSoft",
        r"C:\Program Files\Microsoft",
        r"C:\Program Files (x86)\Java",
    ];
    for root in roots {
        let Ok(entries) = fs::read_dir(root) else {
            continue;
        };
        for entry in entries.flatten() {
            let path = entry.path();
            if !path.is_dir() {
                continue;
            }
            for rel in ["bin/java.exe", "jre/bin/java.exe"] {
                let candidate = path.join(rel);
                if candidate.is_file() {
                    candidates.push(candidate);
                }
            }
        }
    }
    if let Some(local) = env::var_os("LOCALAPPDATA") {
        let root = PathBuf::from(local)
            .join("Programs")
            .join("Eclipse Adoptium");
        if let Ok(entries) = fs::read_dir(root) {
            for entry in entries.flatten() {
                let candidate = entry.path().join("bin").join("java.exe");
                if candidate.is_file() {
                    candidates.push(candidate);
                }
            }
        }
    }
    if let Some(path_var) = env::var_os("PATH") {
        for dir in env::split_paths(&path_var) {
            let candidate = dir.join("java.exe");
            if candidate.is_file() {
                candidates.push(candidate);
            }
        }
    }

    let mut seen = HashSet::new();
    for candidate in candidates {
        let key = candidate.to_string_lossy().to_ascii_lowercase();
        if !seen.insert(key) {
            continue;
        }
        if is_java8_x64(&candidate) {
            return Some(candidate);
        }
    }
    None
}

fn install_java8(paths: &Paths, reporter: &Reporter) -> Result<PathBuf, String> {
    reporter.update(
        "java",
        2,
        "Instalando Java 8",
        "Consultando Adoptium",
        0.76,
    );
    let bytes = curl_text(
        ADOPTIUM_JRE8,
        &[("User-Agent", "Augustus-Redesing-Loader")],
        "2097152",
    )
    .map_err(|_| "No se pudo consultar Adoptium para descargar Java 8.".to_string())?;
    let package = parse_adoptium(&bytes)?;

    fs::create_dir_all(&paths.data_dir)
        .map_err(|error| format!("No se pudo preparar la carpeta de datos: {error}"))?;
    let stage = paths
        .data_dir
        .join(format!(".jre8-stage-{}", std::process::id()));
    if stage.exists() {
        let _ = fs::remove_dir_all(&stage);
    }
    fs::create_dir_all(&stage)
        .map_err(|error| format!("No se pudo preparar la instalacion de Java 8: {error}"))?;

    let result = (|| -> Result<PathBuf, String> {
        let archive = stage.join("jre.zip");
        let total_mb = package.size as f64 / MB;
        reporter.update(
            "java",
            2,
            "Instalando Java 8",
            format!("Temurin 8 JRE · 0.0 / {total_mb:.1} MB"),
            0.78,
        );

        let mut on_progress = |bytes: u64, speed: f64| {
            let fraction = (bytes as f64 / package.size as f64).clamp(0.0, 1.0);
            reporter.set_detail(format!(
                "{:.1} / {:.1} MB · {:.1} MB/s",
                bytes as f64 / MB,
                total_mb,
                speed.max(0.0) / MB
            ));
            reporter.set_progress(0.78 + fraction * 0.10);
        };
        curl_download(&package.link, &archive, package.size, &mut on_progress)
            .map_err(|error| format!("No se pudo descargar Java 8: {error}"))?;

        let actual = sha256_file(&archive, &mut |_| {})?;
        if !actual.eq_ignore_ascii_case(&package.checksum) {
            return Err("La verificacion SHA-256 de Java 8 fallo.".into());
        }

        reporter.update(
            "java",
            2,
            "Instalando Java 8",
            "Extrayendo Temurin 8",
            0.90,
        );
        let extracted = stage.join("jre");
        fs::create_dir_all(&extracted)
            .map_err(|error| format!("No se pudo preparar Java 8: {error}"))?;
        let archive_os = archive.as_os_str();
        let extracted_os = extracted.as_os_str();
        let strip = std::ffi::OsStr::new("--strip-components=1");
        let folder = std::ffi::OsStr::new("-C");
        let extract = std::ffi::OsStr::new("-xf");
        run_tar(&[extract, archive_os, folder, extracted_os, strip])
            .map_err(|error| format!("No se pudo extraer Java 8: {error}"))?;

        let extracted_exe = extracted.join("bin").join("java.exe");
        if !is_java8_x64(&extracted_exe) {
            return Err("Java 8 no paso la comprobacion de version.".into());
        }

        let dest = &paths.java_root;
        let old = stage.join("previous");
        if dest.exists() {
            fs::rename(dest, &old)
                .map_err(|error| format!("La carpeta de Java 8 esta en uso: {error}"))?;
        }
        if let Err(error) = fs::rename(&extracted, dest) {
            if old.exists() {
                let _ = fs::rename(&old, dest);
            }
            return Err(format!("No se pudo instalar Java 8: {error}"));
        }

        let installed = dest.join("bin").join("java.exe");
        if !is_java8_x64(&installed) {
            return Err("La instalacion de Java 8 no se completo correctamente.".into());
        }
        log_info(
            paths,
            &format!("installed Java 8: {} ({})", installed.display(), package.name),
        );
        reporter.update(
            "java",
            2,
            "Java 8 listo",
            format!("{} · 64-bit", package.name),
            0.93,
        );
        thread::sleep(Duration::from_millis(220));
        Ok(installed)
    })();

    let _ = fs::remove_dir_all(&stage);
    result
}

fn ensure_natives(
    jar_dir: &Path,
    jar: &Path,
    reporter: &Reporter,
) -> Result<PathBuf, String> {
    let dir = jar_dir.join("natives");
    let all_present = NATIVE_FILES
        .iter()
        .all(|name| dir.join(name).is_file());
    reporter.update(
        "natives",
        3,
        "Extrayendo nativos",
        "LWJGL · OpenAL · JInput",
        0.95,
    );
    fs::create_dir_all(&dir)
        .map_err(|error| format!("No se pudo crear la carpeta de nativos: {error}"))?;

    let extract = std::ffi::OsStr::new("-xf");
    let folder = std::ffi::OsStr::new("-C");
    let mut args: Vec<&std::ffi::OsStr> = vec![extract, jar.as_os_str(), folder, dir.as_os_str()];
    for name in NATIVE_FILES {
        args.push(std::ffi::OsStr::new(name));
    }
    let extracted = run_tar(&args).is_ok() && dir.join("lwjgl64.dll").is_file();
    if !extracted && !all_present {
        return Err("No se pudieron extraer los nativos de LWJGL del cliente.".into());
    }
    thread::sleep(Duration::from_millis(200));
    Ok(dir)
}

fn parse_ram_mb(raw: &str) -> u32 {
    let value = raw.trim().to_ascii_uppercase();
    if value.is_empty() {
        return 2048;
    }
    let (number, multiplier) = if let Some(number) = value.strip_suffix("GB") {
        (number, 1024.0)
    } else if let Some(number) = value.strip_suffix('G') {
        (number, 1024.0)
    } else if let Some(number) = value.strip_suffix("MB") {
        (number, 1.0)
    } else if let Some(number) = value.strip_suffix('M') {
        (number, 1.0)
    } else {
        (value.as_str(), 1024.0)
    };
    number
        .trim()
        .parse::<f64>()
        .ok()
        .map(|amount| (amount * multiplier).round() as u32)
        .unwrap_or(2048)
        .clamp(512, 65_536)
}

fn launch_client(
    paths: &Paths,
    jar_dir: &Path,
    jar: &Path,
    java: &Path,
    natives: &Path,
    config: &Config,
    reporter: &Reporter,
) -> Result<(), String> {
    let ram_mb = parse_ram_mb(&config.ram);
    reporter.update(
        "launching",
        4,
        "Iniciando Augustus Redesing",
        "Minecraft 1.8.9 · Java 8",
        0.99,
    );

    if env::var_os("AUGUSTUS_LOADER_NO_LAUNCH").is_some() {
        log_info(paths, "AUGUSTUS_LOADER_NO_LAUNCH set; skipping game process");
        thread::sleep(Duration::from_millis(450));
        return Ok(());
    }

    let javaw = java.with_file_name("javaw.exe");
    let executable = if javaw.is_file() { javaw } else { java.to_path_buf() };
    let tmp = jar_dir.join("tmp");
    let _ = fs::create_dir_all(&tmp);
    let natives_str = natives.to_string_lossy().to_string();
    let tmp_str = tmp.to_string_lossy().to_string();

    let mut cmd = Command::new(&executable);
    cmd.arg(format!("-Djava.library.path={natives_str}"));
    cmd.arg(format!("-Dorg.lwjgl.librarypath={natives_str}"));
    cmd.arg(format!("-Dnet.java.games.input.librarypath={natives_str}"));
    cmd.arg(format!("-Djna.tmpdir={tmp_str}"));
    cmd.arg(format!("-Djava.io.tmpdir={tmp_str}"));
    cmd.arg("-Xms512m");
    cmd.arg(format!("-Xmx{ram_mb}m"));
    cmd.arg("-jar").arg(jar);
    cmd.current_dir(jar_dir);
    cmd.stdin(Stdio::null());

    let log = OpenOptions::new()
        .create(true)
        .append(true)
        .open(&paths.client_log)
        .ok();
    if let Some(file) = log {
        let errors = file.try_clone().ok();
        cmd.stdout(Stdio::from(file));
        if let Some(errors) = errors {
            cmd.stderr(Stdio::from(errors));
        }
    } else {
        cmd.stdout(Stdio::null()).stderr(Stdio::null());
    }
    hide_console(&mut cmd);

    let mut child = cmd
        .spawn()
        .map_err(|error| format!("No se pudo iniciar Java 8: {error}"))?;
    thread::sleep(Duration::from_millis(1100));
    if let Ok(Some(status)) = child.try_wait() {
        let code = status
            .code()
            .map(|value| value.to_string())
            .unwrap_or_else(|| "desconocido".into());
        return Err(format!(
            "El cliente se cerro al iniciar (codigo {code}). Revisa client.log."
        ));
    }

    log_info(
        paths,
        &format!(
            "launched pid {}: {} -Xmx{}m -jar {}",
            child.id(),
            executable.display(),
            ram_mb,
            jar.display()
        ),
    );
    Ok(())
}

fn run_inner(paths: &Paths, reporter: &Reporter) -> Result<(), String> {
    let config = load_config(paths);
    log_info(
        paths,
        &format!(
            "--- loader start (ram={}, channel={}, java={}) ---",
            config.ram, config.channel, config.java
        ),
    );

    reporter.update(
        "checking",
        0,
        "Buscando actualizaciones",
        "Conectando con GitHub",
        0.03,
    );
    thread::sleep(Duration::from_millis(260));

    let jar = match sync_client(paths, &config, reporter) {
        Ok(jar) => jar,
        Err(error) => {
            log_error(paths, &format!("sync failed: {error}"));
            if let Some(local) = find_local_client(paths) {
                let state = load_client_state(paths);
                if !state.tag.is_empty() {
                    reporter.set_tag(&state.tag);
                }
                let name = local
                    .file_name()
                    .map(|value| value.to_string_lossy().to_string())
                    .unwrap_or_else(|| "cliente local".into());
                reporter.update(
                    "offline",
                    1,
                    "Sin conexion · usando cliente local",
                    name,
                    0.74,
                );
                thread::sleep(Duration::from_millis(420));
                local
            } else {
                return Err(error);
            }
        }
    };

    reporter.update("java", 2, "Buscando Java 8", "Comprobando instalacion", 0.76);
    thread::sleep(Duration::from_millis(160));
    let java = match find_java8(paths, &config) {
        Some(java) => {
            log_info(paths, &format!("using Java 8: {}", java.display()));
            reporter.update("java", 2, "Java 8 listo", "Temurin / sistema · 64-bit", 0.92);
            thread::sleep(Duration::from_millis(220));
            java
        }
        None => install_java8(paths, reporter)?,
    };

    let jar_dir = jar
        .parent()
        .map(Path::to_path_buf)
        .unwrap_or_else(|| paths.client_dir.clone());
    let natives = ensure_natives(&jar_dir, &jar, reporter)?;

    launch_client(paths, &jar_dir, &jar, &java, &natives, &config, reporter)?;

    let state = load_client_state(paths);
    let detail = if state.tag.is_empty() {
        "Minecraft 1.8.9 · Java 8".to_string()
    } else {
        format!("{} · Minecraft 1.8.9", state.tag)
    };
    thread::sleep(Duration::from_millis(300));
    reporter.finish(detail);
    log_info(paths, "loader finished");
    Ok(())
}

pub fn run(reporter: Reporter) {
    let paths = Paths::resolve();
    if let Err(error) = run_inner(&paths, &reporter) {
        log_error(&paths, &error);
        reporter.fail(&error);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn picks_the_full_client_jar() {
        let json = br#"{
            "tag_name": "v3.1.0",
            "name": "Augustus Redesing b4.23.4 - v3.1.0",
            "assets": [
                {"name":"Augustus-Redesing-Loader.bat","size":25963,"browser_download_url":"https://example.test/loader.bat","digest":"sha256:187d184d71777a74c03b86b48800518db3b6c62cea4c2049a1635edb53eb4a64","updated_at":"2026-12-23T00:00:00Z"},
                {"name":"augustus-redesing-b4.23.4-all.jar","size":317081945,"browser_download_url":"https://example.test/client.jar","digest":"sha256:c78cb350c1a03f3f693a8130591de96df9c473931a07f46c68d6ddb13d8d99d2","updated_at":"2026-12-23T00:00:00Z"}
            ]
        }"#;
        let release = parse_release(json).expect("release should parse");
        assert_eq!(release.tag, "v3.1.0");
        assert_eq!(release.asset, "augustus-redesing-b4.23.4-all.jar");
        assert_eq!(
            release.digest,
            "sha256:c78cb350c1a03f3f693a8130591de96df9c473931a07f46c68d6ddb13d8d99d2"
        );
        assert_eq!(release.size, 317081945);
    }

    #[test]
    fn rejects_releases_without_a_jar() {
        let json = br#"{"tag_name":"v1","assets":[]}"#;
        assert!(parse_release(json).is_err());
    }

    #[test]
    fn normalizes_digests() {
        let hex = "c78cb350c1a03f3f693a8130591de96df9c473931a07f46c68d6ddb13d8d99d2";
        assert_eq!(normalize_digest(hex), format!("sha256:{hex}"));
        assert_eq!(normalize_digest(&format!("SHA256:{hex}")), format!("sha256:{hex}"));
        assert!(normalize_digest("not-a-digest").is_empty());
        assert_eq!(digest_hex(&format!("sha256:{hex}")), Some(hex));
    }

    #[test]
    fn reads_ram_values() {
        assert_eq!(parse_ram_mb("2G"), 2048);
        assert_eq!(parse_ram_mb("1536M"), 1536);
        assert_eq!(parse_ram_mb("4GB"), 4096);
        assert_eq!(parse_ram_mb(""), 2048);
        assert_eq!(parse_ram_mb("16"), 16384);
        assert_eq!(parse_ram_mb("1M"), 512);
    }

    #[test]
    fn selects_a_verified_temurin_package() {
        let json = br#"[{
            "binary": {"package": {
                "name": "OpenJDK8U-jre_x64_windows_hotspot_8u514b01.zip",
                "link": "https://github.com/adoptium/temurin8-binaries/releases/download/jdk8u514-b01/OpenJDK8U-jre_x64_windows_hotspot_8u514b01.zip",
                "checksum": "24c1162da5716dc261a57544a9a97ab302f5b3bd425ebea68769a39a29af3efe",
                "size": 40149424
            }}
        }]"#;
        let package = parse_adoptium(json).expect("package should parse");
        assert_eq!(package.size, 40149424);
        assert!(package.link.ends_with(".zip"));
    }

    #[test]
    fn encodes_release_tags() {
        assert_eq!(encode_segment("v3.1.0"), "v3.1.0");
        assert_eq!(encode_segment("v3.1.0 beta"), "v3.1.0%20beta");
    }
}

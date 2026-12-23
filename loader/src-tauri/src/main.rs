#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

mod engine;

use engine::{LoaderState, Reporter};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Mutex};
use tauri::{State, Window};

struct AppState {
    state: Arc<Mutex<LoaderState>>,
    running: Arc<AtomicBool>,
}

impl AppState {
    fn new() -> Self {
        Self {
            state: Arc::new(Mutex::new(LoaderState::default())),
            running: Arc::new(AtomicBool::new(false)),
        }
    }
}

fn current_state(state: &AppState) -> LoaderState {
    state
        .state
        .lock()
        .map(|current| current.clone())
        .unwrap_or_default()
}

/// Starts the real loader work on a background thread. Calling it again while a run is in
/// progress is a no-op; after an error the UI can call it again to retry.
#[tauri::command]
fn start_loader(state: State<'_, AppState>) -> LoaderState {
    if state.running.swap(true, Ordering::SeqCst) {
        return current_state(state.inner());
    }
    if let Ok(mut current) = state.state.lock() {
        *current = LoaderState::default();
    } else {
        state.running.store(false, Ordering::SeqCst);
        return LoaderState::default();
    }

    let reporter = Reporter::new(state.state.clone());
    let running = state.running.clone();
    std::thread::spawn(move || {
        engine::run(reporter);
        running.store(false, Ordering::SeqCst);
    });
    current_state(state.inner())
}

#[tauri::command]
fn get_loader_state(state: State<'_, AppState>) -> LoaderState {
    current_state(state.inner())
}

#[tauri::command]
fn close_loader(window: Window) {
    let _ = window.close();
}

fn main() {
    tauri::Builder::default()
        .manage(AppState::new())
        .invoke_handler(tauri::generate_handler![
            start_loader,
            get_loader_state,
            close_loader
        ])
        .run(tauri::generate_context!())
        .expect("error al iniciar Augustus Redesing Loader");
}

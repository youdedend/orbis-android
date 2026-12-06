//! JNI bridge exposing `orbis-cli` and `orbis-pkg` to the Orbis Android application.
//!
//! Progress is tracked purely in Rust atomics/mutexes (`OpState`) and polled from Kotlin
//! via `nativePollProgress`, so Rayon worker threads never attach to the JVM or allocate
//! JNI local references. Every JNI entrypoint is wrapped in `catch_unwind`.

use jni::{
    JNIEnv,
    objects::{JClass, JString},
    sys::{jboolean, jbyteArray, jlong, jstring},
};
use orbis_cli::{
    ExtractError, ExtractOptions, ExtractProgress, ExtractionScope, MappedPackage, PkgExtractor,
    SelectedPackageFile, install,
};
use orbis_integrity::Status as IntegrityStatus;
use orbis_pkg::{
    EntryDataError, ParamSfoError,
    entry::EntryId,
    passcode::ENTRY_KEY_COUNT,
    sfo::{Sfo, Value},
};
use serde::Serialize;
use std::{
    collections::{BTreeMap, BTreeSet, HashMap},
    error::Error,
    panic::{self, AssertUnwindSafe},
    path::{Path, PathBuf},
    sync::{
        Arc, Mutex, OnceLock,
        atomic::{AtomicBool, AtomicU64, Ordering},
    },
    time::SystemTime,
};
use zeroize::Zeroizing;

type AnyResult<T> = std::result::Result<T, Box<dyn Error + Send + Sync>>;

struct OpState {
    cancelled: AtomicBool,
    bytes_total: AtomicU64,
    bytes_done: AtomicU64,
    phase: Mutex<String>,
    current_item: Mutex<String>,
}

impl OpState {
    fn new() -> Self {
        Self {
            cancelled: AtomicBool::new(false),
            bytes_total: AtomicU64::new(0),
            bytes_done: AtomicU64::new(0),
            phase: Mutex::new(String::new()),
            current_item: Mutex::new(String::new()),
        }
    }
}

static ACTIVE_OPS: OnceLock<Mutex<HashMap<i64, Arc<OpState>>>> = OnceLock::new();

fn active_ops() -> &'static Mutex<HashMap<i64, Arc<OpState>>> {
    ACTIVE_OPS.get_or_init(|| Mutex::new(HashMap::new()))
}

struct OpGuard {
    op_id: i64,
    state: Arc<OpState>,
}

impl OpGuard {
    fn register(op_id: i64) -> Self {
        let state = Arc::new(OpState::new());
        if op_id > 0
            && let Ok(mut map) = active_ops().lock()
        {
            map.insert(op_id, Arc::clone(&state));
        }
        Self { op_id, state }
    }
}

impl Drop for OpGuard {
    fn drop(&mut self) {
        if self.op_id > 0
            && let Ok(mut map) = active_ops().lock()
        {
            map.remove(&self.op_id);
        }
    }
}

static RAYON_INIT: OnceLock<()> = OnceLock::new();

fn ensure_rayon_pool() {
    RAYON_INIT.get_or_init(|| {
        // Cap worker threads on mobile so multi-GB extractions saturate UFS
        // without flooding dirty page cache or triggering Android lmkd SIGKILL.
        let _ = rayon::ThreadPoolBuilder::new().num_threads(3).build_global();
    });
}

const EVICT_INTERVAL_BYTES: u64 = 128 * 1024 * 1024; // 128 MiB

struct AtomicProgress {
    state: Arc<OpState>,
    mmap_ptr: AtomicU64,
    mmap_len: AtomicU64,
    last_evicted: AtomicU64,
}

impl AtomicProgress {
    fn new(state: Arc<OpState>) -> Self {
        Self {
            state,
            mmap_ptr: AtomicU64::new(0),
            mmap_len: AtomicU64::new(0),
            last_evicted: AtomicU64::new(0),
        }
    }

    /// Attach a read-only `Mmap` range so clean file-backed pages are periodically
    /// released with `MADV_DONTNEED`, preventing Android `lmkd` from killing the app
    /// on multi-dozen-GB PS4 PKG files.
    fn attach_mmap(&self, pkg: &MappedPackage) {
        let slice = pkg.raw().as_ref();
        self.mmap_ptr.store(slice.as_ptr() as usize as u64, Ordering::Release);
        self.mmap_len.store(slice.len() as u64, Ordering::Release);
    }

    fn detach_mmap(&self) {
        self.mmap_ptr.store(0, Ordering::Release);
        self.mmap_len.store(0, Ordering::Release);
    }

    fn maybe_evict_mmap(&self, total_done: u64) {
        let len = self.mmap_len.load(Ordering::Acquire);
        let ptr = self.mmap_ptr.load(Ordering::Acquire);
        if ptr == 0 || len == 0 {
            return;
        }
        let prev = self.last_evicted.load(Ordering::Relaxed);
        if total_done.saturating_sub(prev) >= EVICT_INTERVAL_BYTES
            && self
                .last_evicted
                .compare_exchange(prev, total_done, Ordering::AcqRel, Ordering::Relaxed)
                .is_ok()
        {
            #[cfg(unix)]
            unsafe {
                libc::madvise(
                    ptr as usize as *mut libc::c_void,
                    len as usize,
                    libc::MADV_DONTNEED,
                );
            }
        }
    }
}

impl ExtractProgress for AtomicProgress {
    fn phase(&self, name: &str) {
        if let Ok(mut p) = self.state.phase.lock() {
            *p = name.to_owned();
        }
    }

    fn bytes_total(&self, bytes: u64) {
        self.state.bytes_total.store(bytes, Ordering::Relaxed);
    }

    fn bytes_processed(&self, bytes: u64) {
        let done = self.state.bytes_done.fetch_add(bytes, Ordering::Relaxed) + bytes;
        self.maybe_evict_mmap(done);
    }

    fn is_cancelled(&self) -> bool {
        self.state.cancelled.load(Ordering::Relaxed)
    }

    fn entry_start(&self, path: &Path, _current: usize, _total: usize) {
        if let Ok(mut item) = self.state.current_item.lock() {
            *item = path.to_string_lossy().into_owned();
        }
    }

    fn pfs_file(&self, path: &Path, _size: u64) {
        if let Ok(mut item) = self.state.current_item.lock() {
            *item = path.to_string_lossy().into_owned();
        }
    }
}

#[derive(Serialize)]
struct ProgressSnapshotDto {
    phase: String,
    current_item: String,
    bytes_done: u64,
    bytes_total: u64,
}

#[derive(Serialize)]
struct ApiResponse<T: Serialize> {
    ok: bool,
    cancelled: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    data: Option<T>,
    #[serde(skip_serializing_if = "Option::is_none")]
    error: Option<String>,
}

fn error_details(error: &(dyn Error + 'static)) -> (bool, String) {
    let mut parts = Vec::new();
    let mut current = Some(error);
    let mut cancelled = false;
    while let Some(err) = current {
        cancelled |= err
            .downcast_ref::<std::io::Error>()
            .is_some_and(|e| e.kind() == std::io::ErrorKind::Interrupted);
        cancelled |= matches!(err.downcast_ref::<ExtractError>(), Some(ExtractError::Cancelled));
        let msg = err.to_string();
        if parts.last() != Some(&msg) {
            parts.push(msg);
        }
        current = err.source();
    }
    (cancelled, parts.join("\n"))
}

fn to_jstring_response<T: Serialize>(env: &mut JNIEnv<'_>, result: AnyResult<T>) -> jstring {
    let json = match result {
        Ok(data) => serde_json::to_string(&ApiResponse {
            ok: true,
            cancelled: false,
            data: Some(data),
            error: None,
        })
        .unwrap_or_else(|e| format!(r#"{{"ok":false,"cancelled":false,"error":"{e}"}}"#)),
        Err(err) => {
            let (cancelled, details) = error_details(err.as_ref());
            serde_json::to_string(&ApiResponse::<()> {
                ok: false,
                cancelled,
                data: None,
                error: Some(details),
            })
            .unwrap_or_else(|e| format!(r#"{{"ok":false,"cancelled":false,"error":"{e}"}}"#))
        }
    };
    env.new_string(json)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

fn run_safe_jni<T: Serialize>(
    env: &mut JNIEnv<'_>,
    f: impl FnOnce(&mut JNIEnv<'_>) -> AnyResult<T>,
) -> jstring {
    let result = match panic::catch_unwind(AssertUnwindSafe(|| f(env))) {
        Ok(res) => res,
        Err(payload) => {
            let msg = if let Some(s) = payload.downcast_ref::<&str>() {
                (*s).to_owned()
            } else if let Some(s) = payload.downcast_ref::<String>() {
                s.clone()
            } else {
                "Unknown native panic".to_owned()
            };
            Err(format!("Native Rust panic: {msg}").into())
        }
    };
    to_jstring_response(env, result)
}

fn read_jstring(env: &mut JNIEnv<'_>, input: &JString<'_>) -> AnyResult<String> {
    if input.is_null() {
        return Err("null string argument".into());
    }
    Ok(env.get_string(input)?.into())
}

fn read_optional_jstring(env: &mut JNIEnv<'_>, input: &JString<'_>) -> AnyResult<Option<String>> {
    if input.is_null() {
        return Ok(None);
    }
    let s: String = env.get_string(input)?.into();
    if s.is_empty() {
        Ok(None)
    } else {
        Ok(Some(s))
    }
}

fn parse_passcode(raw: Option<String>) -> AnyResult<Option<Zeroizing<[u8; 32]>>> {
    let Some(text) = raw else {
        return Ok(None);
    };
    let trimmed = text.trim();
    if trimmed.is_empty() {
        return Ok(None);
    }
    let bytes = trimmed.as_bytes();
    if bytes.len() != 32 {
        return Err("Passcode must be exactly 32 ASCII characters.".into());
    }
    let mut arr = Zeroizing::new([0u8; 32]);
    arr.copy_from_slice(bytes);
    Ok(Some(arr))
}

fn open_package(path: &Path, passcode: Option<&[u8; 32]>) -> AnyResult<MappedPackage> {
    let selected = SelectedPackageFile::open(path)?;
    let mut pkg = unsafe { selected.inspect()? };
    if let Some(code) = passcode {
        pkg.load_passcode_with_diagnostics(code)?;
    }
    let _ = pkg.load_entry_keys();
    Ok(pkg)
}

fn content_region(service: &str) -> Option<&'static str> {
    match service {
        "UP" => Some("North America"),
        "EP" => Some("Europe"),
        "JP" => Some("Japan"),
        "HP" => Some("Asia"),
        _ => None,
    }
}

fn passcode_supplies_key(error: &EntryDataError) -> bool {
    matches!(error, EntryDataError::NoDecryptionKey { key_index } if *key_index < ENTRY_KEY_COUNT)
}

#[derive(Serialize)]
struct PackageInfoDto {
    path: String,
    title: String,
    title_id: String,
    version: Option<String>,
    package_version: Option<String>,
    required_system: Option<String>,
    content_id: String,
    region: Option<String>,
    metadata_entries: usize,
    kind: String,
    size: u64,
    can_unlock_details: bool,
    has_icon: bool,
    is_update: bool,
    update_readable: bool,
    suggested_folder: String,
    warnings: Vec<String>,
}

fn inspect_pkg_impl(path: &Path, passcode: Option<&[u8; 32]>) -> AnyResult<PackageInfoDto> {
    let pkg = open_package(path, passcode)?;
    let header = pkg.header();
    let mut title = path
        .file_name()
        .unwrap_or_default()
        .to_string_lossy()
        .into_owned();
    let title_id = header.content_id().title_id().to_owned();
    let mut version = None;
    let mut package_version = None;
    let mut required_system = None;
    let mut kind = header.content_type_name().to_owned();
    let mut warnings = Vec::new();
    let mut locked_details = false;

    match pkg.param_sfo_data() {
        Ok(Some(data)) => match Sfo::parse(&data) {
            Ok(sfo) => {
                if let Ok(t) = sfo.string("TITLE") {
                    title = t.to_owned();
                }
                version = sfo.string("APP_VER").ok().map(str::to_owned);
                package_version = sfo.string("VERSION").ok().map(str::to_owned);
                required_system = match sfo.get("SYSTEM_VER") {
                    Some(Value::Integer(value)) => {
                        Some(format!("{:x}.{:02x}", value >> 24, (value >> 16) & 0xff))
                    }
                    _ => None,
                };
                match sfo.string("CATEGORY").unwrap_or("") {
                    "gd" => kind = "Base game".into(),
                    "gde" => kind = "Application".into(),
                    "gp" => kind = "Game update".into(),
                    "ac" => kind = "Add-on".into(),
                    _ => {}
                }
            }
            Err(e) => warnings.push(format!("Package details are unavailable: {e}")),
        },
        Ok(None) => warnings.push("This package has no application metadata.".into()),
        Err(e) => {
            if let ParamSfoError::ReadData { source } = &e {
                locked_details = passcode_supplies_key(source);
            }
            warnings.push(format!("Package details are unavailable: {e}"));
        }
    }

    let mut has_icon = false;
    if let Ok((entry, _)) = pkg.find_entry(EntryId::Icon0Png)
        && entry.data_size() <= 4 * 1024 * 1024
    {
        match pkg.entry_data(&entry) {
            Ok(bytes) if !bytes.is_empty() => has_icon = true,
            Err(error) => locked_details |= passcode_supplies_key(&error),
            _ => {}
        }
    }

    let can_unlock_details = locked_details && pkg.check_passcode_metadata().is_ok();
    let update = install::inspect_update(&pkg);
    let is_update = !matches!(update.readiness, install::UpdateReadiness::Rejected(_));
    let update_readable = matches!(update.readiness, install::UpdateReadiness::Ready(_));

    let suggested_folder = if !title_id.is_empty()
        && title_id
            .bytes()
            .all(|b| b.is_ascii_alphanumeric() || b == b'-' || b == b'_')
    {
        title_id.clone()
    } else {
        "extracted-game".into()
    };

    Ok(PackageInfoDto {
        path: path.to_string_lossy().into_owned(),
        title,
        title_id,
        version,
        package_version,
        required_system,
        content_id: header.content_id().as_str().to_owned(),
        region: content_region(header.content_id().service_id()).map(str::to_owned),
        metadata_entries: header.entry_count(),
        kind,
        size: header.pkg_size(),
        can_unlock_details,
        has_icon,
        is_update,
        update_readable,
        suggested_folder,
        warnings,
    })
}

#[derive(Serialize)]
struct ContentItemDto {
    path: String,
    bytes: Option<u64>,
    is_dir: bool,
    scope: &'static str,
}

#[derive(Serialize)]
struct ContentsDto {
    items: Vec<ContentItemDto>,
    warning: Option<String>,
}

fn list_contents_impl(
    path: &Path,
    passcode: Option<&[u8; 32]>,
    progress: &AtomicProgress,
) -> AnyResult<ContentsDto> {
    let mut pkg = open_package(path, passcode)?;
    progress.phase("Reading package metadata");
    let metadata = PkgExtractor::new(&pkg, progress, false)
        .list_entries()
        .map_err(|e| error_details(&e).1);
    if progress.is_cancelled() {
        return Err(ExtractError::Cancelled.into());
    }
    progress.phase("Reading game filesystem");
    let filesystem = (|| -> AnyResult<Vec<orbis_cli::ListedItem>> {
        orbis_cli::prepare_filesystem(&mut pkg)?;
        Ok(PkgExtractor::new(&pkg, progress, false).list_files()?)
    })()
    .map_err(|e| error_details(e.as_ref()).1);
    if progress.is_cancelled() {
        return Err(ExtractError::Cancelled.into());
    }

    let (entries, files, warning) = match (metadata, filesystem) {
        (Ok(e), Ok(f)) => (e, f, None),
        (Err(err), Ok(f)) => (Vec::new(), f, Some(format!("Metadata unavailable: {err}"))),
        (Ok(e), Err(err)) => (e, Vec::new(), Some(format!("Game filesystem unavailable: {err}"))),
        (Err(e1), Err(e2)) => {
            return Err(format!("Package metadata: {e1}\nGame filesystem: {e2}").into());
        }
    };

    let mut dirs = BTreeSet::new();
    let mut items = Vec::new();
    for entry in entries {
        let Some(p) = entry.path else { continue };
        for (end, _) in p.match_indices('/') {
            dirs.insert(p[..end].to_owned());
        }
        items.push(ContentItemDto {
            path: p,
            bytes: Some(entry.size),
            is_dir: false,
            scope: "metadata",
        });
    }
    for d in dirs {
        items.push(ContentItemDto {
            path: d,
            bytes: None,
            is_dir: true,
            scope: "metadata",
        });
    }
    for file in files {
        if progress.is_cancelled() {
            return Err(ExtractError::Cancelled.into());
        }
        let Some(p) = file.path else { continue };
        items.push(ContentItemDto {
            path: p,
            bytes: (!file.is_directory).then_some(file.size),
            is_dir: file.is_directory,
            scope: "filesystem",
        });
    }
    items.sort_unstable_by(|a, b| a.path.cmp(&b.path));
    Ok(ContentsDto { items, warning })
}

#[derive(Serialize)]
struct ExtractResultDto {
    files: usize,
    bytes: u64,
    skipped_count: usize,
    skipped: Vec<SkippedItemDto>,
    incomplete: bool,
    output_dir: String,
    is_base_game: bool,
}

#[derive(Serialize)]
struct SkippedItemDto {
    path: String,
    reason: String,
}

fn extract_impl(
    path: &Path,
    output: &Path,
    passcode: Option<&[u8; 32]>,
    resume: bool,
    scope: ExtractionScope,
    paths: &[String],
    progress: &AtomicProgress,
) -> AnyResult<ExtractResultDto> {
    ensure_rayon_pool();
    let mut pkg = open_package(path, passcode)?;
    progress.attach_mmap(&pkg);
    let result = (|| -> AnyResult<ExtractResultDto> {
        if scope != ExtractionScope::Metadata {
            progress.phase("Preparing PFS filesystem");
            orbis_cli::prepare_filesystem(&mut pkg)?;
        }
        progress.phase("Extracting files");
        let report = PkgExtractor::new(&pkg, progress, false)
            .with_resume(resume)
            .extract_paths(output, scope, paths)?;
        let incomplete = !report.skipped.is_empty();
        let is_base_game = paths.is_empty()
            && !incomplete
            && install::base_metadata(output)
                .is_ok_and(|base| base.content_id == pkg.header().content_id().as_str());
        Ok(ExtractResultDto {
            files: report.files,
            bytes: report.bytes,
            skipped_count: report.skipped.len(),
            skipped: report
                .skipped
                .into_iter()
                .map(|s| SkippedItemDto {
                    path: s.path,
                    reason: s.reason,
                })
                .collect(),
            incomplete,
            output_dir: output.to_string_lossy().into_owned(),
            is_base_game,
        })
    })();
    progress.detach_mmap();
    result
}

#[derive(Serialize)]
struct VerificationReportDto {
    status: &'static str,
    metadata_only: bool,
    digests: usize,
    macs: usize,
    unavailable: usize,
    failed: usize,
    files: usize,
    bytes: u64,
    skipped: Vec<SkippedItemDto>,
    unavailable_reasons: BTreeMap<String, usize>,
    error: Option<String>,
    started_at_unix_seconds: u64,
}

fn verify_pkg_impl(
    path: &Path,
    passcode: Option<&[u8; 32]>,
    metadata_only: bool,
    progress: &AtomicProgress,
) -> VerificationReportDto {
    let mut report = VerificationReportDto {
        status: "failed",
        metadata_only,
        digests: 0,
        macs: 0,
        unavailable: 0,
        failed: 0,
        files: 0,
        bytes: 0,
        skipped: Vec::new(),
        unavailable_reasons: BTreeMap::new(),
        error: None,
        started_at_unix_seconds: SystemTime::now()
            .duration_since(SystemTime::UNIX_EPOCH)
            .unwrap_or_default()
            .as_secs(),
    };

    let result = (|| -> AnyResult<orbis_cli::ExtractionReport> {
        if progress.is_cancelled() {
            return Err(ExtractError::Cancelled.into());
        }
        ensure_rayon_pool();
        progress.phase("Opening package");
        let mut pkg = open_package(path, passcode)?;
        progress.attach_mmap(&pkg);
        let verify_res = (|| -> AnyResult<orbis_cli::ExtractionReport> {
            if !metadata_only {
                let _ = pkg.load_pfs_key();
            }
            progress.phase(if metadata_only {
                "Verifying metadata digests"
            } else {
                "Verifying full package integrity"
            });
            let extractor = PkgExtractor::new(&pkg, progress, false);
            extractor.verify_integrity_with(metadata_only, |layer, check| {
                match check.status {
                    IntegrityStatus::Passed if layer == "pkg" => report.digests += check.count,
                    IntegrityStatus::Passed => report.macs += check.count,
                    IntegrityStatus::Unavailable => {
                        report.unavailable += check.count;
                        let reason = check.reason.map_or("unknown", |r| r.as_str());
                        *report
                            .unavailable_reasons
                            .entry(format!("{layer}: {reason}"))
                            .or_default() += check.count;
                    }
                    IntegrityStatus::Failed => report.failed += check.count,
                    IntegrityStatus::NotApplicable => {}
                }
                Ok(())
            })?;
            Ok(extractor.verify(&ExtractOptions {
                metadata_only,
                paths: Vec::new(),
            })?)
        })();
        progress.detach_mmap();
        verify_res
    })();

    match result {
        Ok(readability) => {
            report.status = if report.unavailable == 0 && readability.skipped.is_empty() {
                "complete"
            } else {
                "incomplete"
            };
            report.files = readability.files;
            report.bytes = readability.bytes;
            report.skipped = readability
                .skipped
                .into_iter()
                .map(|s| SkippedItemDto {
                    path: s.path,
                    reason: s.reason,
                })
                .collect();
        }
        Err(err) => {
            let (cancelled, details) = error_details(err.as_ref());
            report.status = if cancelled { "interrupted" } else { "failed" };
            report.error = Some(details);
        }
    }
    report
}

#[derive(Serialize)]
struct ExportSummaryDto {
    title_id: String,
    complete: bool,
    error: Option<String>,
}

#[derive(Serialize)]
struct GameFolderDto {
    path: String,
    is_export: bool,
    status: Option<install::InstallationStatus>,
    can_rollback_separate: bool,
    rollback_target_version: Option<String>,
    export_summary: Option<ExportSummaryDto>,
}

fn inspect_game_folder_impl(path: &Path, progress: &AtomicProgress) -> AnyResult<GameFolderDto> {
    progress.phase("Inspecting game folder");
    let target = install::GameTarget::open(path.to_owned()).rediscover_export(progress)?;
    if let Some(export_target) = target.export_target() {
        let export_summary = match export_target.opened().summary() {
            Ok(summary) => ExportSummaryDto {
                title_id: summary.title_id.clone(),
                complete: summary.complete,
                error: None,
            },
            Err(err) => ExportSummaryDto {
                title_id: String::new(),
                complete: false,
                error: Some(err.to_string()),
            },
        };
        return Ok(GameFolderDto {
            path: path.to_string_lossy().into_owned(),
            is_export: true,
            status: None,
            can_rollback_separate: false,
            rollback_target_version: None,
            export_summary: Some(export_summary),
        });
    }
    let mut target = target;
    let (status, rollback) = target.refresh_status(progress)?;
    Ok(GameFolderDto {
        path: path.to_string_lossy().into_owned(),
        is_export: false,
        status: Some(status),
        can_rollback_separate: rollback.is_some(),
        rollback_target_version: rollback.map(|r| r.target_version().to_owned()),
        export_summary: None,
    })
}

fn preview_update_impl(
    update_pkg_path: &Path,
    base_dir: &Path,
    passcode: Option<&[u8; 32]>,
    merge: bool,
    progress: &AtomicProgress,
) -> AnyResult<install::InstallPlan> {
    progress.phase("Checking update compatibility");
    let mode = if merge {
        install::InstallMode::Merge
    } else {
        install::InstallMode::Separate
    };
    let mut pkg = open_package(update_pkg_path, passcode)?;
    install::inspect_update(&pkg)
        .readiness
        .require_readable_for(base_dir, mode)?;
    orbis_cli::prepare_filesystem(&mut pkg)?;
    if progress.is_cancelled() {
        return Err(ExtractError::Cancelled.into());
    }
    let plan = install::plan_with_mode(&pkg, base_dir, mode, progress)?;
    Ok(plan)
}

fn install_update_impl(
    update_pkg_path: &Path,
    base_dir: &Path,
    passcode: Option<&[u8; 32]>,
    merge: bool,
    progress: &AtomicProgress,
) -> AnyResult<install::InstallPlan> {
    progress.phase("Preparing update installation");
    let mode = if merge {
        install::InstallMode::Merge
    } else {
        install::InstallMode::Separate
    };
    ensure_rayon_pool();
    let mut pkg = open_package(update_pkg_path, passcode)?;
    progress.attach_mmap(&pkg);
    let res = (|| -> AnyResult<install::InstallPlan> {
        install::inspect_update(&pkg)
            .readiness
            .require_readable_for(base_dir, mode)?;
        orbis_cli::prepare_filesystem(&mut pkg)?;
        if progress.is_cancelled() {
            return Err(ExtractError::Cancelled.into());
        }
        let plan = install::plan_with_mode(&pkg, base_dir, mode, progress)?;
        progress.phase("Installing update");
        let target = install::GameTarget::open(base_dir.to_owned())
            .with_update(*pkg.header().content_id(), progress)?;
        let applied = target.apply_update(&pkg, &plan, progress)?;
        Ok(applied)
    })();
    progress.detach_mmap();
    res
}

#[derive(Serialize)]
struct ActionMessageDto {
    title: String,
    message: String,
}

fn rollback_game_impl(
    base_dir: &Path,
    mode: &str,
    progress: &AtomicProgress,
) -> AnyResult<ActionMessageDto> {
    let mut target = install::GameTarget::open(base_dir.to_owned());
    match mode {
        "separate" => {
            progress.phase("Rolling back separate update");
            let (_, rollback) = target.refresh_status(progress)?;
            let plan = rollback.ok_or("No separate rollback point is available.")?;
            let ver = plan.target_version().to_owned();
            plan.apply(target.path(), progress)?;
            Ok(ActionMessageDto {
                title: "Rollback complete".into(),
                message: format!("Version {ver} is now active."),
            })
        }
        "restore_merged" => {
            progress.phase("Restoring original base files");
            target.restore_merged(progress)?;
            Ok(ActionMessageDto {
                title: "Base restored".into(),
                message: "The original game files have been restored.".into(),
            })
        }
        "recover" => {
            progress.phase("Recovering interrupted merge");
            target.recover(progress)?;
            Ok(ActionMessageDto {
                title: "Recovery complete".into(),
                message: "Recovery finished for this game folder.".into(),
            })
        }
        _ => Err(format!("Unknown rollback mode: {mode}").into()),
    }
}

#[derive(Serialize)]
struct ExportResultDto {
    report: install::ExportReport,
    verification: install::DirectoryReport,
}

fn export_game_impl(
    base_dir: &Path,
    output_dir: &Path,
    resume: bool,
    progress: &AtomicProgress,
) -> AnyResult<ExportResultDto> {
    progress.phase("Planning merged game export");
    let target = install::GameTarget::open(base_dir.to_owned());
    let preview = install::ExportPreview::from_target(target, output_dir, resume, progress)?;
    progress.phase("Exporting merged game");
    let exported = preview.export(progress)?;
    progress.phase("Verifying exported files (SHA-256)");
    let verification = exported.verify(progress)?;
    Ok(ExportResultDto {
        report: exported.into_report(),
        verification,
    })
}

fn verify_export_dir_impl(
    dir_path: &Path,
    progress: &AtomicProgress,
) -> AnyResult<install::DirectoryReport> {
    progress.phase("Verifying exported directory");
    let target = install::GameTarget::open(dir_path.to_owned()).rediscover_export(progress)?;
    let mut export_target = target
        .export_target()
        .ok_or("This folder does not contain a valid .orbis-export.json manifest.")?;
    let report = export_target.verify(progress)?;
    Ok(report)
}

// ---------------------------------------------------------------------------
// JNI Entrypoints (com.orbis.android.nativebridge.OrbisNative)
// ---------------------------------------------------------------------------

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_orbis_android_nativebridge_OrbisNative_nativeCancelOperation(
    _env: JNIEnv<'_>,
    _class: JClass<'_>,
    op_id: jlong,
) {
    let _ = panic::catch_unwind(|| {
        if let Ok(map) = active_ops().lock()
            && let Some(state) = map.get(&op_id)
        {
            state.cancelled.store(true, Ordering::Relaxed);
        }
    });
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_orbis_android_nativebridge_OrbisNative_nativePollProgress(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    op_id: jlong,
) -> jstring {
    run_safe_jni(&mut env, |_| {
        let state = active_ops()
            .lock()
            .ok()
            .and_then(|map| map.get(&op_id).cloned());
        let Some(state) = state else {
            return Ok(None::<ProgressSnapshotDto>);
        };
        let phase = state.phase.lock().map(|s| s.clone()).unwrap_or_default();
        let current_item = state
            .current_item
            .lock()
            .map(|s| s.clone())
            .unwrap_or_default();
        Ok(Some(ProgressSnapshotDto {
            phase,
            current_item,
            bytes_done: state.bytes_done.load(Ordering::Relaxed),
            bytes_total: state.bytes_total.load(Ordering::Relaxed),
        }))
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_orbis_android_nativebridge_OrbisNative_nativeInspectPkg(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    pkg_path: JString<'_>,
    passcode: JString<'_>,
) -> jstring {
    run_safe_jni(&mut env, |env| {
        let path = PathBuf::from(read_jstring(env, &pkg_path)?);
        let code = parse_passcode(read_optional_jstring(env, &passcode)?)?;
        inspect_pkg_impl(&path, code.as_deref())
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_orbis_android_nativebridge_OrbisNative_nativeReadIcon(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    pkg_path: JString<'_>,
    passcode: JString<'_>,
) -> jbyteArray {
    let bytes = panic::catch_unwind(AssertUnwindSafe(|| -> AnyResult<Vec<u8>> {
        let path = PathBuf::from(read_jstring(&mut env, &pkg_path)?);
        let code = parse_passcode(read_optional_jstring(&mut env, &passcode)?)?;
        let pkg = open_package(&path, code.as_deref())?;
        let (entry, _) = pkg.find_entry(EntryId::Icon0Png)?;
        if entry.data_size() > 4 * 1024 * 1024 {
            return Err("Icon too large".into());
        }
        Ok(pkg.entry_data(&entry)?)
    }));

    match bytes {
        Ok(Ok(data)) if !data.is_empty() => env
            .byte_array_from_slice(&data)
            .map(|a| a.into_raw())
            .unwrap_or(std::ptr::null_mut()),
        _ => std::ptr::null_mut(),
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_orbis_android_nativebridge_OrbisNative_nativeListContents(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    op_id: jlong,
    pkg_path: JString<'_>,
    passcode: JString<'_>,
) -> jstring {
    run_safe_jni(&mut env, |env| {
        let guard = OpGuard::register(op_id);
        let progress = AtomicProgress::new(Arc::clone(&guard.state));
        let path = PathBuf::from(read_jstring(env, &pkg_path)?);
        let code = parse_passcode(read_optional_jstring(env, &passcode)?)?;
        list_contents_impl(&path, code.as_deref(), &progress)
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_orbis_android_nativebridge_OrbisNative_nativeExtractPkg(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    op_id: jlong,
    pkg_path: JString<'_>,
    output_dir: JString<'_>,
    passcode: JString<'_>,
    resume: jboolean,
) -> jstring {
    run_safe_jni(&mut env, |env| {
        let guard = OpGuard::register(op_id);
        let progress = AtomicProgress::new(Arc::clone(&guard.state));
        let path = PathBuf::from(read_jstring(env, &pkg_path)?);
        let output = PathBuf::from(read_jstring(env, &output_dir)?);
        let code = parse_passcode(read_optional_jstring(env, &passcode)?)?;
        extract_impl(
            &path,
            &output,
            code.as_deref(),
            resume != 0,
            ExtractionScope::All,
            &[],
            &progress,
        )
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_orbis_android_nativebridge_OrbisNative_nativeExtractSelected(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    op_id: jlong,
    pkg_path: JString<'_>,
    output_dir: JString<'_>,
    passcode: JString<'_>,
    scope_str: JString<'_>,
    paths_json: JString<'_>,
) -> jstring {
    run_safe_jni(&mut env, |env| {
        let guard = OpGuard::register(op_id);
        let progress = AtomicProgress::new(Arc::clone(&guard.state));
        let path = PathBuf::from(read_jstring(env, &pkg_path)?);
        let output = PathBuf::from(read_jstring(env, &output_dir)?);
        let code = parse_passcode(read_optional_jstring(env, &passcode)?)?;
        let scope_raw = read_jstring(env, &scope_str)?;
        let scope = match scope_raw.as_str() {
            "metadata" => ExtractionScope::Metadata,
            "filesystem" => ExtractionScope::Filesystem,
            _ => ExtractionScope::All,
        };
        let paths: Vec<String> = serde_json::from_str(&read_jstring(env, &paths_json)?)?;
        if paths.is_empty() {
            return Err("No paths selected.".into());
        }
        extract_impl(&path, &output, code.as_deref(), true, scope, &paths, &progress)
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_orbis_android_nativebridge_OrbisNative_nativeVerifyPkg(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    op_id: jlong,
    pkg_path: JString<'_>,
    passcode: JString<'_>,
    metadata_only: jboolean,
) -> jstring {
    run_safe_jni(&mut env, |env| {
        let guard = OpGuard::register(op_id);
        let progress = AtomicProgress::new(Arc::clone(&guard.state));
        let path = PathBuf::from(read_jstring(env, &pkg_path)?);
        let code = parse_passcode(read_optional_jstring(env, &passcode)?)?;
        Ok(verify_pkg_impl(&path, code.as_deref(), metadata_only != 0, &progress))
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_orbis_android_nativebridge_OrbisNative_nativeInspectGameFolder(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    op_id: jlong,
    folder_path: JString<'_>,
) -> jstring {
    run_safe_jni(&mut env, |env| {
        let guard = OpGuard::register(op_id);
        let progress = AtomicProgress::new(Arc::clone(&guard.state));
        let path = PathBuf::from(read_jstring(env, &folder_path)?);
        inspect_game_folder_impl(&path, &progress)
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_orbis_android_nativebridge_OrbisNative_nativePreviewUpdate(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    op_id: jlong,
    update_pkg_path: JString<'_>,
    base_dir: JString<'_>,
    passcode: JString<'_>,
    merge: jboolean,
) -> jstring {
    run_safe_jni(&mut env, |env| {
        let guard = OpGuard::register(op_id);
        let progress = AtomicProgress::new(Arc::clone(&guard.state));
        let pkg = PathBuf::from(read_jstring(env, &update_pkg_path)?);
        let base = PathBuf::from(read_jstring(env, &base_dir)?);
        let code = parse_passcode(read_optional_jstring(env, &passcode)?)?;
        preview_update_impl(&pkg, &base, code.as_deref(), merge != 0, &progress)
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_orbis_android_nativebridge_OrbisNative_nativeInstallUpdate(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    op_id: jlong,
    update_pkg_path: JString<'_>,
    base_dir: JString<'_>,
    passcode: JString<'_>,
    merge: jboolean,
) -> jstring {
    run_safe_jni(&mut env, |env| {
        let guard = OpGuard::register(op_id);
        let progress = AtomicProgress::new(Arc::clone(&guard.state));
        let pkg = PathBuf::from(read_jstring(env, &update_pkg_path)?);
        let base = PathBuf::from(read_jstring(env, &base_dir)?);
        let code = parse_passcode(read_optional_jstring(env, &passcode)?)?;
        install_update_impl(&pkg, &base, code.as_deref(), merge != 0, &progress)
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_orbis_android_nativebridge_OrbisNative_nativeRollbackGame(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    op_id: jlong,
    base_dir: JString<'_>,
    mode: JString<'_>,
) -> jstring {
    run_safe_jni(&mut env, |env| {
        let guard = OpGuard::register(op_id);
        let progress = AtomicProgress::new(Arc::clone(&guard.state));
        let base = PathBuf::from(read_jstring(env, &base_dir)?);
        let mode_str = read_jstring(env, &mode)?;
        rollback_game_impl(&base, &mode_str, &progress)
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_orbis_android_nativebridge_OrbisNative_nativeExportGame(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    op_id: jlong,
    base_dir: JString<'_>,
    output_dir: JString<'_>,
    resume: jboolean,
) -> jstring {
    run_safe_jni(&mut env, |env| {
        let guard = OpGuard::register(op_id);
        let progress = AtomicProgress::new(Arc::clone(&guard.state));
        let base = PathBuf::from(read_jstring(env, &base_dir)?);
        let out = PathBuf::from(read_jstring(env, &output_dir)?);
        export_game_impl(&base, &out, resume != 0, &progress)
    })
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_orbis_android_nativebridge_OrbisNative_nativeVerifyExportDir(
    mut env: JNIEnv<'_>,
    _class: JClass<'_>,
    op_id: jlong,
    dir_path: JString<'_>,
) -> jstring {
    run_safe_jni(&mut env, |env| {
        let guard = OpGuard::register(op_id);
        let progress = AtomicProgress::new(Arc::clone(&guard.state));
        let dir = PathBuf::from(read_jstring(env, &dir_path)?);
        verify_export_dir_impl(&dir, &progress)
    })
}

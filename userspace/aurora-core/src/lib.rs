//! KSUYU Aurora core (Rust).
//!
//! 新架构的引擎层：把原来散落在 Kotlin / shell / 多次 JNI 调用里的
//! 「硬件采样、动画时钟、启动打点」收敛为一个零依赖 Rust staticlib，
//! 由 CMake 链进既有 `libkernelsu.so`（不新增 so，不增加冷启动加载开销）。
//!
//! 设计约束：
//!  * 只用 std，无 crates.io 依赖，可被 `-Z build-std` 的 riscv64 链直接构建
//!  * `panic = "abort"`，所有 extern "C" 路径不得 panic（不用 unwrap/index）
//!  * 一次 `aurora_snapshot` 完成全部 sysfs 读取并返回紧凑键值串，
//!    Kotlin 侧只做一次 JNI 调用、一帧 StateFlow 推送，不反复起 su / 不占主线程
//!  * `aurora_clock_nanos` 是单调时钟，供 Compose **draw 阶段**取动画相位，
//!    替代组合阶段解包 animateFloatAsState 造成的每帧重组
//!  * 不写系统分区、不改 SELinux / 温控、不联网、不开线程、不装二进制

use std::ffi::c_char;
use std::fs;
use std::fmt::Write;
use std::os::raw::c_int;
use std::sync::{Mutex, OnceLock};
use std::time::Instant;

/// ABI 版本，Kotlin 侧据此判断静态库是否成功链入。
#[no_mangle]
pub extern "C" fn aurora_core_version() -> u32 {
    1
}

static CLOCK_ORIGIN: OnceLock<Instant> = OnceLock::new();

/// 进程内单调时钟（纳秒）。首次调用建立原点，之后无锁读取。
#[no_mangle]
pub extern "C" fn aurora_clock_nanos() -> u64 {
    let origin = CLOCK_ORIGIN.get_or_init(Instant::now);
    origin.elapsed().as_nanos().min(u64::MAX as u128) as u64
}

// 启动阶段打点：0=Application.onCreate, 1=首帧后, 2=重型初始化完成,
// 3=Activity.onCreate, 4..=保留。用固定数组，无堆分配。
static MARKS: Mutex<[u64; 8]> = Mutex::new([0u64; 8]);

/// 最近一次快照缓存：首页 1s 循环、桌面挂件、看门狗、通知动作可能在同一秒
/// 内多次请求采样；引擎侧按最小间隔复用，避免重复扫 sysfs 与重复 JNI 分配。
/// 缓存是纯数据，无线程、无后台任务，仅在被调用时惰性更新。
static SNAP_CACHE: Mutex<Option<(u64, String)>> = Mutex::new(None);

/// 记录一次启动打点，返回自 phase 0 起的纳秒；phase 越界返回 0。
#[no_mangle]
pub extern "C" fn aurora_startup_mark(phase: c_int) -> u64 {
    if !(0..8).contains(&phase) {
        return 0;
    }
    let now = aurora_clock_nanos();
    let idx = phase as usize;
    if let Ok(mut m) = MARKS.lock() {
        m[idx] = now;
        let base = m[0];
        return now.saturating_sub(base);
    }
    0
}

/// 取回某个阶段的打点（纳秒），供诊断报告使用。
#[no_mangle]
pub extern "C" fn aurora_startup_read(phase: c_int) -> u64 {
    if !(0..8).contains(&phase) {
        return 0;
    }
    MARKS.lock().map(|m| m[phase as usize]).unwrap_or(0)
}

// ---------------- 纯逻辑（可单元测试） ----------------

/// 温度归一：sysfs 常见 毫度°C / 0.1°C / 直接°C 三种量级。
fn normalize_temp(raw: i64) -> Option<f64> {
    if raw <= 0 || raw > 1_000_000 {
        return None;
    }
    let v = if raw > 100_000 {
        raw as f64 / 1000.0
    } else if raw > 1000 {
        raw as f64 / 1000.0
    } else if raw > 100 {
        raw as f64 / 10.0
    } else {
        raw as f64
    };
    if (0.0..=150.0).contains(&v) { Some(v) } else { None }
}

/// 频率归一到 MHz：支持 Hz / kHz / MHz 三种量级。
fn normalize_freq(raw: u64) -> Option<u64> {
    if raw == 0 {
        return None;
    }
    let mhz = if raw > 1_000_000 {
        raw / 1_000_000
    } else if raw > 100_000 {
        raw / 1000
    } else if raw > 1000 {
        raw / 1000
    } else {
        raw
    };
    if (1..=20_000).contains(&mhz) { Some(mhz) } else { None }
}

/// 读一行文本并解析前导整数（容忍 "850000000 Hz"、"freq=850000" 之类）。
fn read_u64(path: &str) -> Option<u64> {
    let s = fs::read_to_string(path).ok()?;
    let mut started = false;
    let mut val: u64 = 0;
    for b in s.bytes() {
        match b {
            b'0'..=b'9' if !started || val < u64::MAX / 10 => {
                started = true;
                val = val.saturating_mul(10).saturating_add((b - b'0') as u64);
            }
            _ if started => break,
            _ => continue,
        }
    }
    if started { Some(val) } else { None }
}

fn read_i64(path: &str) -> Option<i64> {
    let s = fs::read_to_string(path).ok()?;
    let s = s.trim();
    let neg = s.starts_with('-');
    let body = s.trim_start_matches(['-', '+']);
    let mut val: i64 = 0;
    let mut started = false;
    for b in body.bytes() {
        if let b'0'..=b'9' = b {
            started = true;
            val = val.saturating_mul(10).saturating_add((b - b'0') as i64);
        } else if started {
            break;
        }
    }
    if started { Some(if neg { -val } else { val }) } else { None }
}

fn read_label(path: &str) -> Option<String> {
    let s = fs::read_to_string(path).ok()?;
    Some(s.trim().to_ascii_lowercase())
}

fn push_f64(out: &mut String, key: &str, v: Option<f64>) {
    let _ = match v {
        Some(x) => write!(out, "{key}={x:.1};"),
        None => write!(out, "{key}=;"),
    };
}
fn push_u64(out: &mut String, key: &str, v: Option<u64>) {
    let _ = match v {
        Some(x) => write!(out, "{key}={x};"),
        None => write!(out, "{key}=;"),
    };
}

/// 同 max_of，但额外返回「命中值列表」与「最大值命中的节点」，供 UI 展开区
/// 显示 CPU 各核频率 / GPU 命中节点，避免 Kotlin 再走一遍 sysfs 重路径。
fn max_with_hits(
    paths: &[String],
    norm: fn(u64) -> Option<u64>,
) -> (Option<u64>, Vec<u64>, String) {
    let mut best: Option<u64> = None;
    let mut hits = Vec::new();
    let mut node = String::new();
    for p in paths {
        if let Some(v) = read_u64(p).and_then(norm) {
            hits.push(v);
            if best.map_or(true, |b| v > b) {
                best = Some(v);
                // 只保留末两段路径，避免把超长绝对路径塞进快照字符串
                let parts: Vec<&str> = p.split('/').collect();
                let n = parts.len();
                node = if n >= 2 {
                    format!("{}/{}", parts[n - 2], parts[n - 1])
                } else {
                    p.clone()
                };
            }
        }
    }
    (best, hits, node)
}

/// 生成紧凑键值快照（纯逻辑部分，可单测）。
fn build_snapshot() -> String {
    let t0 = aurora_clock_nanos();
    let mut out = String::with_capacity(320);

    // ---- CPU 频率：cpu0..11 与 policy0..11 一次扫完，取最大 ----
    let mut cpu_paths: Vec<String> = Vec::with_capacity(24);
    for i in 0..12 {
        cpu_paths.push(format!("/sys/devices/system/cpu/cpu{i}/cpufreq/scaling_cur_freq"));
        cpu_paths.push(format!("/sys/devices/system/cpu/cpufreq/policy{i}/scaling_cur_freq"));
    }
    let (cpu_mhz, cpu_hits, _) = max_with_hits(&cpu_paths, normalize_freq);
    push_u64(&mut out, "cpu_mhz", cpu_mhz);
    let cores: Vec<String> = cpu_hits.iter().map(|v| v.to_string()).collect();
    let _ = write!(out, "cores={};", cores.join(","));

    // ---- thermal zones：固定索引 0..31 直读，不靠被 SELinux 挡的目录枚举 ----
    let mut cpu_temp: Option<f64> = None;
    let mut gpu_temp: Option<f64> = None;
    let mut skin_temp: Option<f64> = None;
    let mut peak: Option<f64> = None;
    let mut zones = 0u32;
    for i in 0..32 {
        let base = format!("/sys/class/thermal/thermal_zone{i}");
        let raw = match read_i64(&format!("{base}/temp")) {
            Some(v) => v,
            None => continue,
        };
        zones += 1;
        let t = normalize_temp(raw);
        if let Some(t) = t {
            peak = Some(peak.map_or(t, |p: f64| p.max(t)));
            let ty = read_label(&format!("{base}/type")).unwrap_or_default();
            let is_gpu = ty.contains("gpu") || ty.contains("g3d") || ty.contains("mali");
            let is_cpu = ty.contains("cpu") || ty.contains("soc") || ty.contains("tsens")
                || ty.contains("mtk") || ty.contains("big") || ty.contains("little");
            let is_skin = ["skin", "shell", "board", "case", "chg", "usb", "pa_therm", "back"]
                .iter().any(|k| ty.contains(k));
            if is_gpu {
                gpu_temp = Some(gpu_temp.map_or(t, |p: f64| p.max(t)));
            } else if is_cpu {
                cpu_temp = Some(cpu_temp.map_or(t, |p: f64| p.max(t)));
            }
            if is_skin {
                skin_temp = Some(skin_temp.map_or(t, |p: f64| p.max(t)));
            }
        }
    }
    push_f64(&mut out, "cpu_temp", cpu_temp.or(peak));
    push_f64(&mut out, "gpu_temp", gpu_temp.or(cpu_temp).or(peak));
    push_f64(&mut out, "skin_temp", skin_temp);

    // ---- GPU 频率：kgsl / devfreq / GED / proc 节点全量候选 ----
    let mut gpu_paths: Vec<String> = vec![
        "/sys/class/kgsl/kgsl-3d0/gpuclk".into(),
        "/sys/class/kgsl/kgsl-3d0/max_gpuclk".into(),
        "/sys/kernel/ged/hal/custom_boost_gpu_freq".into(),
        "/sys/kernel/ged/hal/gpu_freq".into(),
        "/proc/gpufreq/gpufreq_freq".into(),
        "/sys/class/devfreq/gpufreq/cur_freq".into(),
    ];
    if let Ok(entries) = fs::read_dir("/sys/class/devfreq") {
        for e in entries.flatten() {
            let p = e.path();
            let s = p.to_string_lossy().into_owned();
            gpu_paths.push(format!("{s}/cur_freq"));
            gpu_paths.push(format!("{s}/target_freq"));
        }
    }
    let (gpu_mhz, _, gpu_node) = max_with_hits(&gpu_paths, normalize_freq);
    push_u64(&mut out, "gpu_mhz", gpu_mhz);
    let _ = write!(out, "gpu_node={gpu_node};");

    // ---- 电池：温度 / 电流×电压 → 功率 ----
    push_f64(
        &mut out,
        "batt_temp",
        read_i64("/sys/class/power_supply/battery/temp").and_then(|v| normalize_temp(v.abs())),
    );
    let power = match (
        read_i64("/sys/class/power_supply/battery/current_now"),
        read_u64("/sys/class/power_supply/battery/voltage_now"),
    ) {
        (Some(ua), Some(uv)) => {
            let w = (ua.unsigned_abs() as f64) * (uv as f64) / 1e12;
            if w.is_finite() && w < 200.0 { Some(w) } else { None }
        }
        _ => None,
    };
    push_f64(&mut out, "power_w", power);

    // ---- 内存 / 负载 / 规模 ----
    let mem = fs::read_to_string("/proc/meminfo").ok().and_then(|s| {
        s.lines()
            .find(|l| l.starts_with("MemAvailable:"))
            .and_then(|l| l.split_whitespace().nth(1))
            .and_then(|v| v.parse::<u64>().ok())
    });
    push_u64(&mut out, "mem_kb", mem);
    let load = fs::read_to_string("/proc/loadavg")
        .ok()
        .and_then(|s| s.split_whitespace().next().and_then(|v| v.parse::<f64>().ok()));
    push_f64(&mut out, "load", load);
    let _ = write!(out, "zones={zones};");
    let _ = write!(out, "chan=rust;");
    let elapsed = aurora_clock_nanos().saturating_sub(t0);
    let _ = write!(out, "elapsed_ns={elapsed}");
    out
}

/// 带最小间隔的缓存快照。同一秒内多个调用方共享一帧，返回写入字节数；失败 -1。
/// min_interval_ms 为 0 时强制重算（「立即重新采样」入口用）。
#[no_mangle]
pub extern "C" fn aurora_snapshot_cached(buf: *mut c_char, cap: usize, min_interval_ms: u64) -> c_int {
    if buf.is_null() || cap == 0 {
        return -1;
    }
    let now_ms = aurora_clock_nanos() / 1_000_000;
    let cached = if min_interval_ms == 0 {
        None
    } else if let Ok(guard) = SNAP_CACHE.lock() {
        guard.as_ref().and_then(|(ts, s)| {
            if now_ms.saturating_sub(*ts) < min_interval_ms {
                Some(s.clone())
            } else {
                None
            }
        })
    } else {
        None
    };
    let s = match cached {
        Some(s) => s,
        None => {
            let fresh = build_snapshot();
            if let Ok(mut guard) = SNAP_CACHE.lock() {
                *guard = Some((now_ms, fresh.clone()));
            }
            fresh
        }
    };
    write_cstr(buf, cap, s.as_bytes())
}

/// 把字节串以 NUL 结尾写进调用者缓冲区，返回写入字节数。
fn write_cstr(buf: *mut c_char, cap: usize, bytes: &[u8]) -> c_int {
    let n = bytes.len().min(cap - 1);
    // SAFETY: caller guarantees buf is writable for cap bytes.
    unsafe {
        std::ptr::copy_nonoverlapping(bytes.as_ptr(), buf as *mut u8, n);
        *buf.add(n) = 0;
    }
    n as c_int
}

/// 让 aurora_snapshot 复用同一份写缓冲逻辑。
#[no_mangle]
pub extern "C" fn aurora_snapshot(buf: *mut c_char, cap: usize) -> c_int {
    if buf.is_null() || cap == 0 {
        return -1;
    }
    write_cstr(buf, cap, build_snapshot().as_bytes())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn temp_scales() {
        assert_eq!(normalize_temp(38500), Some(38.5));
        assert_eq!(normalize_temp(385), Some(38.5));
        assert_eq!(normalize_temp(38), Some(38.0));
        assert_eq!(normalize_temp(0), None);
        assert_eq!(normalize_temp(2_000_000), None);
    }

    #[test]
    fn freq_scales() {
        assert_eq!(normalize_freq(850_000_000), Some(850));
        assert_eq!(normalize_freq(850_000), Some(850));
        assert_eq!(normalize_freq(850), Some(850));
        assert_eq!(normalize_freq(0), None);
    }

    #[test]
    fn snapshot_shape() {
        let s = build_snapshot();
        for key in ["cpu_mhz", "cpu_temp", "gpu_mhz", "gpu_temp", "batt_temp",
                    "power_w", "mem_kb", "load", "zones", "chan", "elapsed_ns"] {
            assert!(s.contains(&format!("{key}=")), "missing {key} in {s}");
        }
        assert!(s.ends_with("rust;") || s.contains("chan=rust"));
    }

    #[test]
    fn cached_snapshot_reuses_frame() {
        let mut buf = [0 as c_char; 2048];
        let n = aurora_snapshot_cached(buf.as_mut_ptr(), buf.len(), 60_000);
        assert!(n > 0);
        let mut buf2 = [0 as c_char; 2048];
        let n2 = aurora_snapshot_cached(buf2.as_mut_ptr(), buf2.len(), 60_000);
        assert_eq!(n, n2);
        // 同一间隔内复用，elapsed_ns 应完全一致（不重新扫 sysfs）
        let s1 = unsafe { std::ffi::CStr::from_ptr(buf.as_ptr()) }.to_string_lossy().into_owned();
        let s2 = unsafe { std::ffi::CStr::from_ptr(buf2.as_ptr()) }.to_string_lossy().into_owned();
        assert_eq!(s1, s2);
        assert!(s1.contains("cores="));
        assert!(s1.contains("gpu_node="));
        let n3 = aurora_snapshot_cached(buf2.as_mut_ptr(), buf2.len(), 0);
        assert!(n3 > 0);
    }

    #[test]
    fn clock_is_monotonic() {
        let a = aurora_clock_nanos();
        let b = aurora_clock_nanos();
        assert!(b >= a);
        assert!(aurora_startup_mark(0) < u64::MAX);
        assert!(aurora_startup_mark(9) == 0);
    }
}

# CameraTools for Redmi Note 12 Pro 5G (`ruby`)

An LSPosed / Xposed module that unlocks hidden features in the Xiaomi Camera app on the **Redmi Note 12 Pro 5G (`ruby` / MT6877)** — works on both **Stock MIUI / HyperOS** and **custom ROMs like Evolution X**.

Every feature in this app has been live-tested on real hardware. No fake toggles, no placebo switches.

---

## What It Unlocks (10 Verified Features)

| Feature | Where to Find It in Camera | What It Does |
| :--- | :--- | :--- |
| **Dual-Camera Video** | More → Dual Video | Record with rear and front cameras at the same time in split-screen. Works directly from the app using root — **no separate Magisk module needed**. |
| **100 Mbps Video Bitrate** | Video & Pro Video | Boosts video recording bitrate from stock ~35–42 Mbps up to **~100 Mbps** for noticeably sharper, cleaner footage. |
| **50MP Normal Photo** | Standard Photo mode | Shoots full 50MP sensor resolution directly in regular Photo mode instead of 12MP pixel-binned shots. |
| **Pro Mode RAW (DNG)** | Pro Photo → More → `RAW` | Saves real uncompressed 24 MB `.dng` RAW files to `/DCIM/Camera/RAW/` for editing in Lightroom or Snapseed. |
| **Video Teleprompter** | Video → More → `Teleprompter` | Opens a floating, resizable on-screen script reader while recording video. |
| **Focus Peaking & Zebra Stripes** | Pro Photo & Pro Video → More | Highlights sharp focus edges (`Focus peaking`) and overexposed bright areas (`Exposure verification`), plus live histogram. |
| **AI Motion Tracking Focus** | Photo & Video → Settings | Automatically tracks moving people, faces, and pets — or double-tap any subject to lock focus. |
| **Cinematic Movie Mode (2.39:1)** | Video & Pro Video → More → `Movie frame` | Unlocks wide 2.39:1 theatrical movie framing (especially useful on custom ROM MiuiCamera ports). |
| **Leica UI & Film Watermark** | Settings → Watermark → `Custom film watermark` | Unlocks the Leica-style white film watermark frame with camera specs (focal length, aperture, shutter, ISO) and Leica UI styling. |
| **Thermal Warning & Shutdown Bypass** | Automatic (Background) | Stops the camera app from showing overheat popups or force-closing during long recordings. |

> **Why were 4K 60FPS, Pro Video LOG, and 60s Shutter removed?**
> Real testing on `ruby` hardware proved the Dimensity 1080 (`MT6877`) video encoder caps 4K output at 30fps (even when the preview runs at 60fps), the HAL has no LOG color pipeline, and the IMX766 sensor driver caps manual shutter at 30s (which stock Pro mode already gives you). We removed them so every switch in CameraTools actually does what it says.

---

## Requirements

- **Device:** Xiaomi Redmi Note 12 Pro 5G (`ruby` / `rubypro`)
- **ROM:** Stock MIUI 14 / HyperOS (`5.1.001370.x`) or Custom ROM with MiuiCamera port such as Evolution X (`5.1.001110.x`)
- **Root + LSPosed:** Magisk, KernelSU, or APatch with **LSPosed** (or Vector)

## How to Install

1. Download the APK from [Releases](https://github.com/official-Arvind/CameraTools/releases):
   - **`io.github.official_arvind.cameratools-v1.3.4-beta.apk`** — Recommended (GitHub / LSPosed Repo package)
   - **`com.jigar.cameratools-v1.3.4-beta.apk`** — Legacy package (only if you are updating from an older `com.jigar.cameratools` install)
2. Install the APK and open **LSPosed Manager**.
3. Enable **CameraTools** and tick **Camera (`com.android.camera`)** in the module scope.
4. Open **CameraTools**, turn on the features you want, and tap **Restart Camera**.
5. For **Dual-Camera Video**, grant root permission when prompted — CameraTools automatically patches the camera HAL on your device and keeps it working across reboots.

---

## Support & Issues

Found a bug on Stock HyperOS or Evolution X? Open an issue on [GitHub Issues](https://github.com/official-Arvind/CameraTools/issues) with your ROM name and MiuiCamera version.

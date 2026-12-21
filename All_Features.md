# CameraTools v1.3.4-beta — Feature Guide

Every feature below is live-verified on the **Redmi Note 12 Pro 5G (`ruby`)** on Stock HyperOS and supported on Evolution X MiuiCamera ports.

1. **Dual-Camera Video (Mode 204)**
   - **Where:** Camera → More → Dual Video
   - **Details:** Uses root inside CameraTools to dynamically patch your device's camera HAL libraries (works across Stock MIUI, HyperOS, and Evolution X without needing any separate Magisk module) and persists across reboots.

2. **Ultra High Video Quality (100 Mbps Bitrate)**
   - **Where:** Video & Pro Video (automatic when enabled)
   - **Details:** Raises video recording bitrate from stock ~35–42 Mbps up to ~100 Mbps (verified at ~103 Mbps HEVC) for sharper detail and less compression noise.

3. **50MP Normal Photo**
   - **Where:** Standard Photo mode
   - **Details:** Captures full 50MP sensor resolution (`8192×6144` in 4:3, `8192×4608` in 16:9) in normal Photo mode while keeping Portrait mode untouched so there is no green tint.

4. **Pro RAW (DNG) Capture**
   - **Where:** Pro Photo → More → `RAW`
   - **Details:** Saves genuine uncompressed 24 MB `.dng` RAW files to `/sdcard/DCIM/Camera/RAW/` alongside JPEGs.

5. **Video Teleprompter**
   - **Where:** Video → More → `Teleprompter`
   - **Details:** Opens a floating, draggable, resizable script box with an `Edit text` button so you can read lines while recording.

6. **Focus Peaking & Zebra Stripes**
   - **Where:** Pro Photo / Pro Video → More → `Focus peaking` & `Exposure verification`
   - **Details:** Highlights in-focus edges in color and shows zebra stripes over blown-out highlights, alongside a live histogram.

7. **AI Motion Tracking Focus**
   - **Where:** Photo & Video → More → Settings → `Motion tracking focus`
   - **Details:** Automatically tracks moving people, cats, and dogs, or lets you double-tap any subject to lock continuous autofocus.

8. **Cinematic Movie Mode (2.39:1)**
   - **Where:** Video / Pro Video → More → `Movie frame`
   - **Details:** Enables wide 2.39:1 cinema framing with black bars (especially helpful on custom ROM ports where it may be hidden).

9. **Leica UI & Custom Film Watermark**
   - **Where:** Camera → More → Settings → Watermark → `Custom film watermark`
   - **Details:** Unlocks the Leica-style white photo frame showing focal length, aperture, shutter speed, and ISO, plus Leica UI styling. The non-functional Authentic/Vibrant color switcher button is intentionally hidden since `ruby` has no Leica 3D LUTs.

10. **Thermal Warning & Shutdown Bypass**
    - **Where:** Automatic in background
    - **Details:** Stops MiuiCamera from showing overheating warnings or force-closing during long video sessions.

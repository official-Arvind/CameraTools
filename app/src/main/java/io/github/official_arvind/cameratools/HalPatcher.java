package io.github.official_arvind.cameratools;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Dynamic ELF64 symbol-based MediaTek Camera HAL patcher for Redmi Note 12 Pro 5G (ruby / MT6877).
 *
 * Works across Stock MIUI, HyperOS, and custom AOSP ROMs (Evolution X, LineageOS, crDroid, etc.)
 * by dynamically resolving exported C++ symbols in the device's own vendor HAL libraries instead
 * of relying on hardcoded file offsets or pre-patched blobs:
 *   1. /vendor/lib64/hw/android.hardware.camera.provider@2.6-impl-mediatek.so
 *      - CameraDeviceManagerImpl::onGetMaxNumOfMultiOpenCameras() -> mov w0, #2; ret
 *      - CameraDeviceManagerImpl::onValidateOpenLocked(...)       -> mov w0, #0; ret
 *   2. /vendor/lib64/libmtkcam_device3_hal.so
 *      - CameraDevice3Impl::getResourceCost(...)                  -> cost = 1; return 0
 */
public final class HalPatcher {
    private static final String TAG = "CameraTools_HalPatcher";

    private static final String VENDOR_PROVIDER = "/vendor/lib64/hw/android.hardware.camera.provider@2.6-impl-mediatek.so";
    private static final String VENDOR_DEV3_HAL = "/vendor/lib64/libmtkcam_device3_hal.so";

    private static final String PATCH_DIR = "/data/adb/cameratools";
    private static final String PATCHED_PROVIDER = PATCH_DIR + "/provider_patched.so";
    private static final String PATCHED_DEV3_HAL = PATCH_DIR + "/dev3_hal_patched.so";
    private static final String BOOT_SCRIPT = "/data/adb/service.d/cameratools_dualcam.sh";

    private static final String SYM_MAX_MULTI_OPEN =
            "_ZNK5NSCam23CameraDeviceManagerImpl29onGetMaxNumOfMultiOpenCamerasEv";
    private static final String SYM_VALIDATE_OPEN =
            "_ZNK5NSCam23CameraDeviceManagerImpl20onValidateOpenLockedERKN7android2spINS_20ICameraDeviceManager14IVirtualDeviceEEE";
    private static final String SYM_RESOURCE_COST =
            "_ZN5NSCam17CameraDevice3Impl15getResourceCostERNS_2v318CameraResourceCostE";

    // AArch64 little-endian machine code patches
    // mov w0, #2; ret
    private static final byte[] PATCH_RETURN_2 = new byte[] {
            (byte) 0x40, (byte) 0x00, (byte) 0x80, (byte) 0x52,
            (byte) 0xC0, (byte) 0x03, (byte) 0x5F, (byte) 0xD6
    };
    // mov w0, #0; ret
    private static final byte[] PATCH_RETURN_0 = new byte[] {
            (byte) 0x00, (byte) 0x00, (byte) 0x80, (byte) 0x52,
            (byte) 0xC0, (byte) 0x03, (byte) 0x5F, (byte) 0xD6
    };
    // mov w8, #1; str w8, [x1]; mov w0, #0; ret
    private static final byte[] PATCH_COST_1 = new byte[] {
            (byte) 0x28, (byte) 0x00, (byte) 0x80, (byte) 0x52,
            (byte) 0x28, (byte) 0x00, (byte) 0x00, (byte) 0xB9,
            (byte) 0x00, (byte) 0x00, (byte) 0x80, (byte) 0x52,
            (byte) 0xC0, (byte) 0x03, (byte) 0x5F, (byte) 0xD6
    };

    private HalPatcher() {}

    /**
     * Dynamically patches the device's MediaTek Camera HAL binaries, bind-mounts them,
     * installs a boot persistence script, and restarts camerahalserver.
     *
     * @return true if patched and mounted successfully (or already mounted).
     */
    public static boolean enableDualCamHal(Context ctx, String suPath) {
        if (suPath == null || suPath.isEmpty()) return false;
        try {
            File cacheDir = new File(ctx.getCacheDir(), "hal_patch");
            if (!cacheDir.exists()) cacheDir.mkdirs();
            File tmpProvider = new File(cacheDir, "provider.so");
            File tmpDev3 = new File(cacheDir, "dev3_hal.so");

            // 1. Copy clean original vendor binaries (unmount first if previously mounted so we always read stock)
            String copyCmd =
                    "if [ ! -f '" + VENDOR_PROVIDER + "' ] || [ ! -f '" + VENDOR_DEV3_HAL + "' ]; then exit 2; fi; " +
                    "umount -l '" + VENDOR_PROVIDER + "' 2>/dev/null || true; " +
                    "umount -l '" + VENDOR_DEV3_HAL + "' 2>/dev/null || true; " +
                    "cp '" + VENDOR_PROVIDER + "' '" + tmpProvider.getAbsolutePath() + "' && " +
                    "cp '" + VENDOR_DEV3_HAL + "' '" + tmpDev3.getAbsolutePath() + "' && " +
                    "chmod 666 '" + tmpProvider.getAbsolutePath() + "' '" + tmpDev3.getAbsolutePath() + "'";
            int rc = runSu(suPath, copyCmd);
            if (rc != 0 || !tmpProvider.exists() || !tmpDev3.exists()) {
                Log.w(TAG, "Vendor MTK camera HAL libraries not present or unreadable (rc=" + rc + ")");
                return false;
            }

            // 2. Dynamically locate symbols in ELF64 and patch in-place
            Map<String, byte[]> providerPatches = new HashMap<>();
            providerPatches.put(SYM_MAX_MULTI_OPEN, PATCH_RETURN_2);
            providerPatches.put(SYM_VALIDATE_OPEN, PATCH_RETURN_0);
            int pCount = patchElf64(tmpProvider, providerPatches);

            Map<String, byte[]> dev3Patches = new HashMap<>();
            dev3Patches.put(SYM_RESOURCE_COST, PATCH_COST_1);
            int dCount = patchElf64(tmpDev3, dev3Patches);

            if (pCount < 2 || dCount < 1) {
                Log.e(TAG, "Dynamic ELF symbol resolution incomplete: provider=" + pCount + "/2, dev3=" + dCount + "/1");
                tmpProvider.delete();
                tmpDev3.delete();
                return false;
            }

            // 3. Install to /data/adb/cameratools, match SELinux vendor_file context, bind-mount, write boot script, restart HAL
            String bootContent =
                    "#!/system/bin/sh\n" +
                    "until [ \"$(getprop sys.boot_completed)\" = \"1\" ]; do sleep 2; done\n" +
                    "if [ -f '" + PATCHED_PROVIDER + "' ] && [ -f '" + VENDOR_PROVIDER + "' ]; then\n" +
                    "  chcon u:object_r:vendor_file:s0 '" + PATCHED_PROVIDER + "' 2>/dev/null || true\n" +
                    "  mount -o bind '" + PATCHED_PROVIDER + "' '" + VENDOR_PROVIDER + "'\n" +
                    "fi\n" +
                    "if [ -f '" + PATCHED_DEV3_HAL + "' ] && [ -f '" + VENDOR_DEV3_HAL + "' ]; then\n" +
                    "  chcon u:object_r:vendor_file:s0 '" + PATCHED_DEV3_HAL + "' 2>/dev/null || true\n" +
                    "  mount -o bind '" + PATCHED_DEV3_HAL + "' '" + VENDOR_DEV3_HAL + "'\n" +
                    "fi\n" +
                    "killall -9 camerahalserver cameraserver 2>/dev/null || true\n";

            String installCmd =
                    "mkdir -p '" + PATCH_DIR + "' /data/adb/service.d && " +
                    "cp '" + tmpProvider.getAbsolutePath() + "' '" + PATCHED_PROVIDER + "' && " +
                    "cp '" + tmpDev3.getAbsolutePath() + "' '" + PATCHED_DEV3_HAL + "' && " +
                    "chmod 644 '" + PATCHED_PROVIDER + "' '" + PATCHED_DEV3_HAL + "' && " +
                    "chown 0:0 '" + PATCHED_PROVIDER + "' '" + PATCHED_DEV3_HAL + "' && " +
                    "chcon u:object_r:vendor_file:s0 '" + PATCHED_PROVIDER + "' 2>/dev/null || true; " +
                    "chcon u:object_r:vendor_file:s0 '" + PATCHED_DEV3_HAL + "' 2>/dev/null || true; " +
                    "mount -o bind '" + PATCHED_PROVIDER + "' '" + VENDOR_PROVIDER + "' && " +
                    "mount -o bind '" + PATCHED_DEV3_HAL + "' '" + VENDOR_DEV3_HAL + "' && " +
                    "cat << 'HALEOF' > '" + BOOT_SCRIPT + "'\n" + bootContent + "HALEOF\n" +
                    "chmod 755 '" + BOOT_SCRIPT + "' && " +
                    "killall -9 camerahalserver cameraserver 2>/dev/null || true";

            int irc = runSu(suPath, installCmd);
            tmpProvider.delete();
            tmpDev3.delete();
            Log.i(TAG, "enableDualCamHal finished with rc=" + irc);
            return irc == 0;
        } catch (Throwable t) {
            Log.e(TAG, "enableDualCamHal failed", t);
            return false;
        }
    }

    /**
     * Cleanly unmounts patched HAL binaries, removes boot persistence script, and restarts camerahalserver.
     */
    public static boolean disableDualCamHal(String suPath) {
        if (suPath == null || suPath.isEmpty()) return false;
        try {
            String cmd =
                    "umount -l '" + VENDOR_PROVIDER + "' 2>/dev/null || true; " +
                    "umount -l '" + VENDOR_DEV3_HAL + "' 2>/dev/null || true; " +
                    "rm -f '" + BOOT_SCRIPT + "' '" + PATCHED_PROVIDER + "' '" + PATCHED_DEV3_HAL + "'; " +
                    "killall -9 camerahalserver cameraserver 2>/dev/null || true";
            int rc = runSu(suPath, cmd);
            Log.i(TAG, "disableDualCamHal finished with rc=" + rc);
            return rc == 0;
        } catch (Throwable t) {
            Log.e(TAG, "disableDualCamHal failed", t);
            return false;
        }
    }

    private static int runSu(String suPath, String cmd) throws Exception {
        Process p = Runtime.getRuntime().exec(new String[] { suPath, "-M", "-c", cmd });
        int rc = p.waitFor();
        if (rc != 0) {
            Process p2 = Runtime.getRuntime().exec(new String[] { suPath, "-c", cmd });
            rc = p2.waitFor();
        }
        return rc;
    }

    /**
     * Minimal pure-Java ELF64 little-endian parser: locates exported dynamic symbols in .dynsym/.dynstr,
     * translates virtual address (st_value) to file offset via PT_LOAD program headers, and writes patch bytes.
     */
    static int patchElf64(File elfFile, Map<String, byte[]> symbolPatches) throws Exception {
        int patched = 0;
        try (RandomAccessFile raf = new RandomAccessFile(elfFile, "rw")) {
            byte[] ehdr = new byte[64];
            raf.readFully(ehdr);
            // Verify ELF64 little-endian AArch64 (e_machine == 183)
            if (ehdr[0] != 0x7F || ehdr[1] != 'E' || ehdr[2] != 'L' || ehdr[3] != 'F'
                    || ehdr[4] != 2 || ehdr[5] != 1) {
                throw new IllegalArgumentException("Not a 64-bit little-endian ELF: " + elfFile.getName());
            }
            ByteBuffer eb = ByteBuffer.wrap(ehdr).order(ByteOrder.LITTLE_ENDIAN);
            int eMachine = eb.getShort(18) & 0xFFFF;
            if (eMachine != 183) {
                throw new IllegalArgumentException("Not AArch64 ELF (e_machine=" + eMachine + ")");
            }
            long ePhoff = eb.getLong(32);
            long eShoff = eb.getLong(40);
            int ePhentsize = eb.getShort(54) & 0xFFFF;
            int ePhnum = eb.getShort(56) & 0xFFFF;
            int eShentsize = eb.getShort(58) & 0xFFFF;
            int eShnum = eb.getShort(60) & 0xFFFF;

            // Read PT_LOAD segments for vaddr -> file offset translation
            long[][] loads = new long[ePhnum][3]; // [p_vaddr, p_filesz, p_offset]
            int loadCount = 0;
            byte[] ph = new byte[ePhentsize];
            for (int i = 0; i < ePhnum; i++) {
                raf.seek(ePhoff + (long) i * ePhentsize);
                raf.readFully(ph);
                ByteBuffer pb = ByteBuffer.wrap(ph).order(ByteOrder.LITTLE_ENDIAN);
                int pType = pb.getInt(0);
                if (pType == 1) { // PT_LOAD
                    loads[loadCount][0] = pb.getLong(16); // p_vaddr
                    loads[loadCount][1] = pb.getLong(32); // p_filesz
                    loads[loadCount][2] = pb.getLong(8);  // p_offset
                    loadCount++;
                }
            }

            // Locate SHT_DYNSYM (11) and its linked SHT_STRTAB (.dynstr)
            long dynsymOff = 0, dynsymSize = 0, dynsymEntSize = 24;
            int dynsymLink = -1;
            long[] shOffsets = new long[eShnum];
            long[] shSizes = new long[eShnum];
            byte[] sh = new byte[eShentsize];
            for (int i = 0; i < eShnum; i++) {
                raf.seek(eShoff + (long) i * eShentsize);
                raf.readFully(sh);
                ByteBuffer sb = ByteBuffer.wrap(sh).order(ByteOrder.LITTLE_ENDIAN);
                int shType = sb.getInt(4);
                long shOffset = sb.getLong(24);
                long shSize = sb.getLong(32);
                int shLink = sb.getInt(40);
                long shEntSize = sb.getLong(56);
                shOffsets[i] = shOffset;
                shSizes[i] = shSize;
                if (shType == 11) { // SHT_DYNSYM
                    dynsymOff = shOffset;
                    dynsymSize = shSize;
                    dynsymLink = shLink;
                    if (shEntSize > 0) dynsymEntSize = shEntSize;
                }
            }
            if (dynsymOff == 0 || dynsymLink < 0 || dynsymLink >= eShnum) {
                throw new IllegalStateException("Missing .dynsym in " + elfFile.getName());
            }

            // Load .dynstr into memory
            byte[] dynstr = new byte[(int) shSizes[dynsymLink]];
            raf.seek(shOffsets[dynsymLink]);
            raf.readFully(dynstr);

            // Scan .dynsym entries
            long symCount = dynsymSize / dynsymEntSize;
            byte[] symBuf = new byte[(int) dynsymEntSize];
            for (long i = 0; i < symCount; i++) {
                raf.seek(dynsymOff + i * dynsymEntSize);
                raf.readFully(symBuf);
                ByteBuffer sb = ByteBuffer.wrap(symBuf).order(ByteOrder.LITTLE_ENDIAN);
                int stName = sb.getInt(0);
                long stValue = sb.getLong(8);
                long stSize = sb.getLong(16);
                if (stName <= 0 || stName >= dynstr.length || stValue == 0) continue;

                String name = readCString(dynstr, stName);
                byte[] patch = symbolPatches.get(name);
                if (patch != null) {
                    if (stSize > 0 && patch.length > stSize) {
                        throw new IllegalStateException("Patch larger than symbol " + name + " (" + patch.length + " > " + stSize + ")");
                    }
                    long fileOff = vaddrToFileOffset(stValue, loads, loadCount);
                    if (fileOff < 0) {
                        throw new IllegalStateException("Failed to map vaddr 0x" + Long.toHexString(stValue) + " for " + name);
                    }
                    raf.seek(fileOff);
                    raf.write(patch);
                    patched++;
                    Log.i(TAG, "Patched " + name + " at file offset 0x" + Long.toHexString(fileOff) + " (" + patch.length + " bytes)");
                }
            }
        }
        return patched;
    }

    private static String readCString(byte[] buf, int offset) {
        int end = offset;
        while (end < buf.length && buf[end] != 0) end++;
        return new String(buf, offset, end - offset, StandardCharsets.US_ASCII);
    }

    private static long vaddrToFileOffset(long vaddr, long[][] loads, int count) {
        for (int i = 0; i < count; i++) {
            long start = loads[i][0];
            long size = loads[i][1];
            long off = loads[i][2];
            if (vaddr >= start && vaddr < start + size) {
                return off + (vaddr - start);
            }
        }
        return -1;
    }
}

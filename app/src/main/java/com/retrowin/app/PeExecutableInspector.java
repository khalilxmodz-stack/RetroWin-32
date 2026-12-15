package com.retrowin.app;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

/**
 * Small, bounded PE/COFF header reader. It inspects metadata only; it does not
 * load, execute, or modify Windows executables.
 */
final class PeExecutableInspector {
    private static final long MAX_PE_HEADER_OFFSET = 1024L * 1024L;
    private static final int DOS_HEADER_SIZE = 64;
    private static final int PE_COFF_HEADER_SIZE = 24;

    private PeExecutableInspector() { }

    static PeInfo inspect(InputStream input) throws IOException {
        byte[] dosHeader = new byte[DOS_HEADER_SIZE];
        if (!readFully(input, dosHeader)) {
            return PeInfo.unknown("Truncated DOS header");
        }
        if (dosHeader[0] != 'M' || dosHeader[1] != 'Z') {
            return PeInfo.unknown("Not a Windows PE executable (missing MZ signature)");
        }

        long peOffset = ((long) (dosHeader[0x3f] & 0xff) << 24)
                | ((long) (dosHeader[0x3e] & 0xff) << 16)
                | ((long) (dosHeader[0x3d] & 0xff) << 8)
                | (long) (dosHeader[0x3c] & 0xff);
        if (peOffset < DOS_HEADER_SIZE || peOffset > MAX_PE_HEADER_OFFSET) {
            return PeInfo.unknown("Invalid or unsafe PE header offset");
        }
        if (!skipFully(input, peOffset - DOS_HEADER_SIZE)) {
            return PeInfo.unknown("Truncated data before PE header");
        }

        byte[] coff = new byte[PE_COFF_HEADER_SIZE];
        if (!readFully(input, coff)) {
            return PeInfo.unknown("Truncated PE/COFF header");
        }
        if (coff[0] != 'P' || coff[1] != 'E' || coff[2] != 0 || coff[3] != 0) {
            return PeInfo.unknown("Invalid PE signature");
        }

        int machine = (coff[4] & 0xff) | ((coff[5] & 0xff) << 8);
        int optionalHeaderSize = (coff[20] & 0xff) | ((coff[21] & 0xff) << 8);
        if (optionalHeaderSize < 2) {
            return PeInfo.unknown("Missing PE optional header");
        }

        byte[] optionalMagicBytes = new byte[2];
        if (!readFully(input, optionalMagicBytes)) {
            return PeInfo.unknown("Truncated PE optional header");
        }
        int optionalMagic = (optionalMagicBytes[0] & 0xff)
                | ((optionalMagicBytes[1] & 0xff) << 8);

        switch (machine) {
            case 0x014c:
                return optionalMagic == 0x010b
                        ? new PeInfo("WIN32", "Windows 32-bit / x86", true, false)
                        : PeInfo.unknown("x86 machine does not match PE32 optional header");
            case 0x8664:
                return optionalMagic == 0x020b
                        ? new PeInfo("WIN64", "Windows 64-bit / x64", false, true)
                        : PeInfo.unknown("x64 machine does not match PE32+ optional header");
            case 0x01c0:
            case 0x01c2:
            case 0x01c4:
                return optionalMagic == 0x010b
                        ? new PeInfo("WIN-ARM", "Windows ARM 32-bit", false, false)
                        : PeInfo.unknown("ARM machine does not match PE32 optional header");
            case 0xaa64:
            case 0xa641:
                return optionalMagic == 0x020b
                        ? new PeInfo("WIN-ARM64", "Windows ARM64", false, false)
                        : PeInfo.unknown("ARM64 machine does not match PE32+ optional header");
            default:
                return PeInfo.unknown(String.format(Locale.US,
                        "Unsupported Windows machine type 0x%04X", machine));
        }
    }

    private static boolean readFully(InputStream input, byte[] bytes) throws IOException {
        int offset = 0;
        while (offset < bytes.length) {
            int count = input.read(bytes, offset, bytes.length - offset);
            if (count < 0) return false;
            if (count == 0) {
                int single = input.read();
                if (single < 0) return false;
                bytes[offset++] = (byte) single;
            } else {
                offset += count;
            }
        }
        return true;
    }

    private static boolean skipFully(InputStream input, long bytes) throws IOException {
        long remaining = bytes;
        while (remaining > 0) {
            long skipped = input.skip(remaining);
            if (skipped <= 0) {
                if (input.read() < 0) return false;
                skipped = 1;
            }
            remaining -= skipped;
        }
        return true;
    }

    static final class PeInfo {
        final String badge;
        final String description;
        final boolean isX86;
        final boolean isX64;

        PeInfo(String badge, String description, boolean isX86, boolean isX64) {
            this.badge = badge;
            this.description = description;
            this.isX86 = isX86;
            this.isX64 = isX64;
        }

        static PeInfo unknown(String reason) {
            return new PeInfo("UNKNOWN", reason, false, false);
        }
    }
}

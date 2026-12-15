package com.retrowin.app;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PeExecutableInspectorTest {
    @Test
    public void detects32BitX86Pe32() throws Exception {
        PeExecutableInspector.PeInfo info = inspect(pe(0x014c, 0x010b, 0x80));
        assertTrue(info.isX86);
        assertFalse(info.isX64);
        assertTrue(info.badge.equals("WIN32"));
    }

    @Test
    public void detects64BitX64Pe32Plus() throws Exception {
        PeExecutableInspector.PeInfo info = inspect(pe(0x8664, 0x020b, 0x80));
        assertFalse(info.isX86);
        assertTrue(info.isX64);
        assertTrue(info.badge.equals("WIN64"));
    }

    @Test
    public void identifiesArmAsNotRunnableOnX86Target() throws Exception {
        PeExecutableInspector.PeInfo info = inspect(pe(0x01c4, 0x010b, 0x80));
        assertFalse(info.isX86);
        assertFalse(info.isX64);
        assertTrue(info.badge.equals("WIN-ARM"));
    }

    @Test
    public void rejectsInvalidDosSignature() throws Exception {
        byte[] bytes = pe(0x014c, 0x010b, 0x80);
        bytes[0] = 'N';
        assertFalse(inspect(bytes).isX86);
    }

    @Test
    public void rejectsInvalidPeSignature() throws Exception {
        byte[] bytes = pe(0x014c, 0x010b, 0x80);
        bytes[0x80] = 'X';
        assertFalse(inspect(bytes).isX86);
    }

    @Test
    public void rejectsPe32MagicForX64Machine() throws Exception {
        PeExecutableInspector.PeInfo info = inspect(pe(0x8664, 0x010b, 0x80));
        assertFalse(info.isX64);
        assertTrue(info.description.contains("does not match"));
    }

    @Test
    public void rejectsUnsafeHeaderOffset() throws Exception {
        PeExecutableInspector.PeInfo info = inspect(pe(0x014c, 0x010b, 0x100001));
        assertFalse(info.isX86);
        assertTrue(info.description.contains("offset"));
    }

    @Test
    public void rejectsTruncatedCoffHeader() throws Exception {
        byte[] bytes = new byte[0x84];
        bytes[0] = 'M';
        bytes[1] = 'Z';
        put32(bytes, 0x3c, 0x80);
        bytes[0x80] = 'P';
        bytes[0x81] = 'E';
        PeExecutableInspector.PeInfo info = inspect(bytes);
        assertFalse(info.isX86);
        assertTrue(info.description.contains("Truncated"));
    }

    private PeExecutableInspector.PeInfo inspect(byte[] bytes) throws IOException {
        return PeExecutableInspector.inspect(new ByteArrayInputStream(bytes));
    }

    private byte[] pe(int machine, int optionalMagic, int offset) {
        int size = offset > 0 && offset < 0x100000 ? Math.max(0x100, offset + 26) : 0x100;
        byte[] bytes = new byte[size];
        bytes[0] = 'M';
        bytes[1] = 'Z';
        put32(bytes, 0x3c, offset);
        if (offset >= 0 && offset + 26 <= bytes.length) {
            bytes[offset] = 'P';
            bytes[offset + 1] = 'E';
            bytes[offset + 2] = 0;
            bytes[offset + 3] = 0;
            put16(bytes, offset + 4, machine);
            put16(bytes, offset + 20, optionalMagic == 0x020b ? 240 : 224);
            put16(bytes, offset + 24, optionalMagic);
        }
        return bytes;
    }

    private void put16(byte[] bytes, int offset, int value) {
        bytes[offset] = (byte) (value & 0xff);
        bytes[offset + 1] = (byte) ((value >>> 8) & 0xff);
    }

    private void put32(byte[] bytes, int offset, int value) {
        bytes[offset] = (byte) (value & 0xff);
        bytes[offset + 1] = (byte) ((value >>> 8) & 0xff);
        bytes[offset + 2] = (byte) ((value >>> 16) & 0xff);
        bytes[offset + 3] = (byte) ((value >>> 24) & 0xff);
    }
}

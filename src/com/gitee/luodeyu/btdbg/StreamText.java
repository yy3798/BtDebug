package com.gitee.luodeyu.btdbg;

import java.io.ByteArrayOutputStream;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;

/**
 * 串口 / BLE / TCP 流式文本解码器。
 * 解决中文 UTF-8 被分包截断导致乱码的问题：不完整的多字节字符留到下一包拼接后再解码。
 * 解码顺序：严格 UTF-8 → 严格 GB18030（兼容 GBK/GB2312）；都不是则当二进制（返回 null，只显示 HEX）。
 * 用法：每收到一包字节调用 feed(data)，返回本次可显示的新增文本（可能为 null 或 ""，表示这一包暂时没有完整文字）。
 */
public class StreamText {
    private static final int MAX_BUF = 4096;
    private final ByteArrayOutputStream buf = new ByteArrayOutputStream();

    public synchronized void reset() {
        buf.reset();
    }

    public synchronized String feed(byte[] d) {
        if (d == null || d.length == 0) return null;
        buf.write(d, 0, d.length);
        if (buf.size() > MAX_BUF) buf.reset();
        byte[] all = buf.toByteArray();

        int comp = completeUtf8Prefix(all);
        // 先看已完整的部分是否是可读文本（含非法控制字符则当二进制）
        if (!isTextual(all, comp)) {
            buf.reset();
            return null;
        }
        if (comp == 0) {
            // 整段都是不完整的多字节字符，等下一包补齐
            return "";
        }
        if (comp > 0) {
            String s = decodeStrict(all, comp, "UTF-8");
            if (s != null) {
                keepTail(all, comp);
                return escape(s);
            }
        }
        // 不是 UTF-8：整段按 GB18030 再试（GBK 的汉字两字节，UTF-8 校验一定失败）
        if (isTextual(all, all.length)) {
            String g = decodeStrict(all, all.length, "GB18030");
            if (g != null) {
                buf.reset();
                return escape(g);
            }
        }
        // 二进制或无法识别：清缓存，只显示 HEX
        buf.reset();
        return null;
    }

    private void keepTail(byte[] all, int comp) {
        buf.reset();
        if (comp < all.length) buf.write(all, comp, all.length - comp);
    }

    private static String escape(String s) {
        return s.replace("\r", "\\r").replace("\n", "\\n").replace("\t", "\\t");
    }

    private static boolean isTextual(byte[] d, int len) {
        for (int i = 0; i < len; i++) {
            int v = d[i] & 0xFF;
            if (v < 0x20 && v != '\n' && v != '\r' && v != '\t') return false;
            if (v == 0x7F) return false;
        }
        return true;
    }

    /** 返回「完整 UTF-8 字符」的字节长度；末尾不完整的字符（1~3 字节）不计入 */
    private static int completeUtf8Prefix(byte[] d) {
        int i = 0, n = d.length;
        while (i < n) {
            int v = d[i] & 0xFF;
            if (v < 0x80) {
                i++;
                continue;
            }
            int need;
            if (v >= 0xC2 && v <= 0xDF) need = 1;
            else if (v >= 0xE0 && v <= 0xEF) need = 2;
            else if (v >= 0xF0 && v <= 0xF4) need = 3;
            else return n; // 非法首字节：整段交给严格解码判定失败
            if (i + need >= n) return i; // 尾部不完整，留给下一包
            for (int k = 1; k <= need; k++) {
                int c = d[i + k] & 0xFF;
                if ((c & 0xC0) != 0x80) return n; // 中途非法，不是截断
            }
            i += need + 1;
        }
        return n;
    }

    private static String decodeStrict(byte[] d, int len, String charset) {
        try {
            CharsetDecoder dec = java.nio.charset.Charset.forName(charset).newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);
            return dec.decode(java.nio.ByteBuffer.wrap(d, 0, len)).toString();
        } catch (Exception e) {
            return null;
        }
    }
}
package com.gitee.luodeyu.btdbg;

import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;

/**
 * 回显「按行合并」器：设备回传的一行文字可能被拆成多个包（如 BLE 20 字节分包），
 * 这里把多包拼成完整一行再输出，避免日志里一句中文被拆成两条。
 * 规则：收到换行（\n）就输出一整行；没有换行时，静默 260ms 后也输出当前内容；二进制包（text==null）立即单独输出。
 */
public class RxAssembler {
    public interface Sink {
        void onLine(byte[] data, String text);
    }

    private static final long IDLE_MS = 260;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private final StringBuilder text = new StringBuilder();
    private final Sink sink;
    private boolean partial = false; // 当前缓存只有半截字符，还没有可显示的文本

    private final Runnable idle = new Runnable() {
        @Override
        public void run() {
            flush();
        }
    };

    public RxAssembler(Sink sink) {
        this.sink = sink;
    }

    /**
     * @param data    本包原始字节
     * @param decoded 本包流式解码后的文本（StreamText.feed 的返回值）：null=二进制，""=还差半截字符
     */
    public synchronized void feed(byte[] data, String decoded) {
        if (data == null || data.length == 0) return;
        if (decoded == null) {
            // 二进制：先把之前没发完的文字行发掉，再单独发这一包
            flushLocked();
            sink.onLine(data, null);
            return;
        }
        bytes.write(data, 0, data.length);
        if (decoded.isEmpty()) {
            partial = true;
            return; // 半截汉字：留在缓存里等下一包，不启动超时
        }
        partial = false;
        text.append(decoded.replace("\\r", ""));
        ui.removeCallbacks(idle);
        // 文本里出现换行（解码后被转义成 \n）→ 输出整行
        String s = text.toString();
        int nl;
        while ((nl = s.indexOf("\\n")) >= 0) {
            String line = s.substring(0, nl);
            s = s.substring(nl + 2);
            byte[] all = bytes.toByteArray();
            bytes.reset();
            text.setLength(0);
            emitLocked(all, line);
        }
        text.setLength(0);
        text.append(s);
        if (bytes.size() > 0 || text.length() > 0) {
            ui.postDelayed(idle, IDLE_MS);
        }
    }

    /** 立即把当前累积的内容作为一行输出（断开连接 / 页面关闭 / 超时 时调用） */
    public synchronized void flush() {
        flushLocked();
    }

    private void flushLocked() {
        ui.removeCallbacks(idle);
        if (bytes.size() == 0 && text.length() == 0) return;
        byte[] all = bytes.toByteArray();
        String t = text.toString();
        // 只有半截字符且没有文本：保留，等下一包补齐（断开连接时由调用方 reset）
        if (partial && t.isEmpty()) return;
        bytes.reset();
        text.setLength(0);
        partial = false;
        if (all.length == 0) return;
        emitLocked(all, t.isEmpty() ? null : t);
    }

    private void emitLocked(byte[] all, String lineText) {
        if (sink != null) sink.onLine(all, lineText);
    }

    public synchronized void reset() {
        ui.removeCallbacks(idle);
        bytes.reset();
        text.setLength(0);
        partial = false;
    }
}
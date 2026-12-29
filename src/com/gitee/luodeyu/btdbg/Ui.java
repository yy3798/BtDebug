package com.gitee.luodeyu.btdbg;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 通用 UI 工具：颜色、圆角背景、文字控件 */
public class Ui {
    public static final int BG = 0xFF0B1220;
    public static final int CARD = 0xFF141E33;
    public static final int CARD2 = 0xFF1C2A45;
    public static final int ACCENT = 0xFF22D3EE;
    public static final int ACCENT_DARK = 0xFF0E7490;
    public static final int TEXT = 0xFFE6EDF7;
    public static final int SUB = 0xFF8EA3C4;
    public static final int OK = 0xFF34D399;
    public static final int WARN = 0xFFFBBF24;
    public static final int DANGER = 0xFFF87171;
    public static final int PURPLE = 0xFFA78BFA;

    public static int dp(Context c, float v) {
        return (int) (c.getResources().getDisplayMetrics().density * v + 0.5f);
    }

    public static GradientDrawable round(int color, float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static GradientDrawable roundStroke(int color, float radiusDp, int strokeColor, float strokeDp, Context c) {
        GradientDrawable g = round(color, radiusDp, c);
        g.setStroke(Math.max(1, dp(c, strokeDp)), strokeColor);
        return g;
    }

    public static TextView text(Context c, CharSequence s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    /** 圆角可点击按钮 */
    public static TextView button(Context c, String s, int bgColor, int textColor, float sp) {
        TextView t = text(c, s, sp, textColor, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10));
        GradientDrawable g = round(bgColor, 10, c);
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), g, null));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static android.widget.EditText edit(Context c, String hint, float sp) {
        android.widget.EditText e = new android.widget.EditText(c);
        e.setHint(hint);
        e.setHintTextColor(SUB);
        e.setTextColor(TEXT);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        e.setBackground(roundStroke(CARD2, 10, 0xFF2B3D61, 1, c));
        e.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        e.setSingleLine(true);
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        return e;
    }

    public static android.widget.CheckBox check(Context c, String text) {
        android.widget.CheckBox cb = new android.widget.CheckBox(c);
        cb.setText(text);
        cb.setTextColor(TEXT);
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        cb.setButtonTintList(ColorStateList.valueOf(ACCENT));
        cb.setPadding(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4));
        return cb;
    }

    public static LinearLayout.LayoutParams lpMatchWrap() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    public static LinearLayout.LayoutParams lpMatch(int h) {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, h);
    }

    public static View space(Context c, int hDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, hDp)));
        return v;
    }

    public static View hspace(Context c, int wDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, wDp), 1));
        return v;
    }

    public static String hex(byte[] d) {
        if (d == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < d.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(String.format("%02X", d[i] & 0xFF));
        }
        return sb.toString();
    }

    /** 严格解码：字节序列不符合该编码时返回 null（不会出现乱码问号） */
    public static String decodeStrict(byte[] d, String charset) {
        try {
            java.nio.charset.CharsetDecoder dec = java.nio.charset.Charset.forName(charset).newDecoder()
                    .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                    .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT);
            return dec.decode(java.nio.ByteBuffer.wrap(d)).toString();
        } catch (Exception e) {
            return null;
        }
    }

    /** 判断字节序列是否是「合法 UTF-8 前缀，但末尾多字节字符没发完」 */
    public static boolean isTruncatedUtf8(byte[] d) {
        int i = 0, n = d.length;
        while (i < n) {
            int v = d[i] & 0xFF;
            int need;
            if (v < 0x80) { i++; continue; }
            else if (v >= 0xC2 && v <= 0xDF) need = 1;
            else if (v >= 0xE0 && v <= 0xEF) need = 2;
            else if (v >= 0xF0 && v <= 0xF4) need = 3;
            else return false;
            for (int k = 1; k <= need; k++) {
                if (i + k >= n) return true; // 尾部不完整
                int c = d[i + k] & 0xFF;
                if ((c & 0xC0) != 0x80) return false; // 中途非法，不是截断
            }
            i += need + 1;
        }
        return false;
    }

    /**
     * 尝试把字节按可读文本显示（只含可见字符或常见空白时返回文本，否则返回 null）
     * 编码自动识别顺序：纯 ASCII 直接显示；含高位字节时依次严格校验 UTF-8 → GB18030（兼容 GBK/GB2312），
     * 两者都不是则当作二进制只显示 HEX。
     */
    public static String printable(byte[] d) {
        if (d == null || d.length == 0) return null;
        boolean hasHigh = false;
        for (byte b : d) {
            int v = b & 0xFF;
            if (v >= 0x80) {
                hasHigh = true;
            } else if (v < 0x20 && v != '\n' && v != '\r' && v != '\t') {
                return null;
            } else if (v == 0x7F) {
                return null;
            }
        }
        String s;
        if (!hasHigh) {
            s = new String(d, java.nio.charset.StandardCharsets.ISO_8859_1);
        } else {
            s = decodeStrict(d, "UTF-8");
            if (s == null) {
                // 可能是 UTF-8 中文被分包截断（如 BLE 一次只到 2 个字节），不猜 GBK，只显示 HEX 等下一包
                if (isTruncatedUtf8(d)) return null;
                s = decodeStrict(d, "GB18030");
            }
            if (s == null) s = decodeStrict(d, "GBK");
            if (s == null) return null;
        }
        // 注意：一次性显示的场合请优先用 StreamText（能拼接被分包截断的 UTF-8 中文）
        return s.replace("\r", "\\r").replace("\n", "\\n").replace("\t", "\\t");
    }

    /** 把日志文本追加到 Editable：双引号 "..." 里的回显文字放大 + 加粗 + 亮青色显示 */
    public static void appendStyled(android.text.Editable sb, String msg) {
        if (msg == null || msg.isEmpty()) return;
        final int cMain = 0xFF22D3EE;
        int i = 0;
        while (i < msg.length()) {
            int q1 = msg.indexOf('"', i);
            if (q1 < 0) {
                sb.append(msg, i, msg.length());
                break;
            }
            int q2 = msg.indexOf('"', q1 + 1);
            if (q2 < 0) {
                sb.append(msg, i, msg.length());
                break;
            }
            if (q1 > i) sb.append(msg, i, q1);
            int s = sb.length();
            sb.append(msg, q1, q2 + 1);
            sb.setSpan(new android.text.style.ForegroundColorSpan(cMain), s, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new android.text.style.RelativeSizeSpan(1.45f), s, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), s, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            i = q2 + 1;
        }
    }

    public static String time() {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.US);
        return f.format(new java.util.Date());
    }
}
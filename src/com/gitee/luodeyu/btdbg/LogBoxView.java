package com.gitee.luodeyu.btdbg;

import android.content.Context;
import android.text.Editable;
import android.text.Layout;
import android.text.Spannable;
import android.text.Spanned;
import android.text.method.ScrollingMovementMethod;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

/** 信息文本框：展示收发日志、设备回传信息，可滚动、自动滚到底部 */
public class LogBoxView extends TextView {
    private int maxLinesKeep = 200;
    private boolean showTx = true;

    public LogBoxView(Context c) {
        super(c);
        setBackground(Ui.roundStroke(0xDD0E1828, 12, 0xFF2B3D61, 1, c));
        setTextColor(Ui.TEXT);
        setText("", BufferType.EDITABLE);
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        setTypeface(android.graphics.Typeface.MONOSPACE);
        setGravity(Gravity.BOTTOM | Gravity.START);
        int p = Ui.dp(c, 8);
        setPadding(p, p, p, p);
        setLineSpacing(Ui.dp(c, 1), 1.05f);
        setMovementMethod(ScrollingMovementMethod.getInstance());
        setVerticalScrollBarEnabled(true);
        setTextIsSelectable(false);
        setClickable(true);
        setFocusable(false);
    }

    public void setMaxLinesKeep(int n) {
        maxLinesKeep = Math.max(20, Math.min(2000, n));
    }

    public void setShowTx(boolean v) {
        // 改了之后由 PanelView 决定后续是否继续记录
        this.showTx = v;
    }

    public boolean isShowTx() {
        return showTx;
    }

    public void addLine(String prefix, String msg, int color) {
        Editable e = getEditableText();
        if (e == null) return;
        e.append(Ui.time()).append(' ');
        int s = e.length();
        e.append(prefix).append(' ');
        e.setSpan(new ForegroundColorSpan(color), s, e.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        Ui.appendStyled(e, msg);
        e.append('\n');
        trimAndScroll(e);
    }

    /** 收数据回显行：文字放大加粗着色显示在第一行，字节十六进制小字显示在第二行 */
    public void addRxLine(String prefix, String hexInfo, String text, int prefixColor, int textColor) {
        Editable e = getEditableText();
        if (e == null) return;
        e.append(Ui.time()).append(' ');
        int s = e.length();
        e.append(prefix).append(' ');
        e.setSpan(new ForegroundColorSpan(prefixColor), s, e.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (text != null && !text.isEmpty()) {
            int ts = e.length();
            e.append(text);
            e.setSpan(new ForegroundColorSpan(textColor), ts, e.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            e.setSpan(new android.text.style.RelativeSizeSpan(1.55f), ts, e.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            e.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), ts, e.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            e.append('\n');
            int hs = e.length();
            e.append(hexInfo);
            e.setSpan(new ForegroundColorSpan(Ui.SUB), hs, e.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            e.setSpan(new android.text.style.RelativeSizeSpan(0.9f), hs, e.length(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            e.append('\n');
        } else {
            e.append(hexInfo).append('\n');
        }
        trimAndScroll(e);
    }

    private void trimAndScroll(Editable e) {
        Layout l = getLayout();
        if (l != null && l.getLineCount() > maxLinesKeep + 30) {
            int cut = l.getLineStart(Math.max(0, l.getLineCount() - maxLinesKeep));
            if (cut > 0 && cut < e.length()) e.delete(0, cut);
        }
        scrollToBottom();
    }

    public void scrollToBottom() {
        post(new Runnable() {
            @Override
            public void run() {
                Layout l = getLayout();
                if (l == null) return;
                int y = l.getLineTop(getLineCount());
                int max = Math.max(0, y - (getHeight() - getPaddingTop() - getPaddingBottom()));
                scrollTo(0, max);
            }
        });
    }
}
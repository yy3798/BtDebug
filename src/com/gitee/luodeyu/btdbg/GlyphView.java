package com.gitee.luodeyu.btdbg;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** 首页/列表用的简洁线性图标（描边风格，和原配色一致） */
public class GlyphView extends View {
    public static final int ICON_LAYOUT = 0;   // 自定义界面
    public static final int ICON_SEARCH = 1;   // 查找设备
    public static final int ICON_BT = 2;       // 蓝牙串口
    public static final int ICON_JOY = 3;      // 遥控面板
    public static final int ICON_BOOK = 4;     // 教程
    public static final int ICON_INFO = 5;     // 关于
    public static final int ICON_WAVE = 6;     // 波形
    public static final int ICON_BLE = 7;      // BLE 从机
    public static final int ICON_TCP = 8;      // TCP 客户端

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final float d;
    private int kind;

    public GlyphView(Context c, int kind) {
        super(c);
        this.kind = kind;
        d = c.getResources().getDisplayMetrics().density;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.2f * d);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(Ui.ACCENT);
    }

    public void setKind(int k) {
        kind = k;
        invalidate();
    }

    public void setColor(int color) {
        p.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h / 2f;
        float r = Math.min(w, h) * 0.30f;
        switch (kind) {
            case ICON_LAYOUT: {
                float s = r * 1.5f;
                rect.set(cx - s, cy - s * 0.85f, cx + s, cy + s * 0.85f);
                canvas.drawRoundRect(rect, 4f * d, 4f * d, p);
                float q = s * 0.36f;
                for (int i = 0; i < 2; i++) {
                    for (int j = 0; j < 2; j++) {
                        float lx = cx - s * 0.78f + j * s * 0.86f;
                        float ty = cy - s * 0.62f + i * s * 0.72f;
                        rect.set(lx, ty, lx + q * 1.5f, ty + q * 1.3f);
                        canvas.drawRoundRect(rect, 2f * d, 2f * d, p);
                    }
                }
                break;
            }
            case ICON_SEARCH: {
                canvas.drawCircle(cx, cy, r * 1.25f, p);
                canvas.drawCircle(cx, cy, r * 0.18f, p);
                canvas.drawLine(cx + r * 0.5f, cy - r * 0.5f, cx + r * 0.85f, cy - r * 0.85f, p);
                break;
            }
            case ICON_BT: {
                float s = r * 1.25f;
                canvas.drawLine(cx, cy - s, cx, cy + s, p);
                canvas.drawLine(cx, cy - s, cx + s * 0.62f, cy - s * 0.45f, p);
                canvas.drawLine(cx + s * 0.62f, cy - s * 0.45f, cx - s * 0.5f, cy + s * 0.38f, p);
                canvas.drawLine(cx, cy + s, cx + s * 0.62f, cy + s * 0.45f, p);
                canvas.drawLine(cx + s * 0.62f, cy + s * 0.45f, cx - s * 0.5f, cy - s * 0.38f, p);
                break;
            }
            case ICON_JOY: {
                canvas.drawCircle(cx, cy, r * 1.3f, p);
                canvas.drawLine(cx - r, cy, cx + r, cy, p);
                canvas.drawLine(cx, cy - r, cx, cy + r, p);
                p.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy, r * 0.42f, p);
                p.setStyle(Paint.Style.STROKE);
                break;
            }
            case ICON_BOOK: {
                float s = r * 1.35f;
                rect.set(cx - s, cy - s * 0.75f, cx - 1f * d, cy + s * 0.8f);
                canvas.drawRoundRect(rect, 3f * d, 3f * d, p);
                rect.set(cx + 1f * d, cy - s * 0.75f, cx + s, cy + s * 0.8f);
                canvas.drawRoundRect(rect, 3f * d, 3f * d, p);
                canvas.drawLine(cx - s * 0.7f, cy - s * 0.3f, cx - s * 0.25f, cy - s * 0.3f, p);
                canvas.drawLine(cx + s * 0.25f, cy - s * 0.3f, cx + s * 0.7f, cy - s * 0.3f, p);
                break;
            }
            case ICON_WAVE: {
                path.reset();
                float s = r * 1.4f;
                path.moveTo(cx - s, cy + s * 0.25f);
                path.lineTo(cx - s * 0.5f, cy - s * 0.55f);
                path.lineTo(cx, cy + s * 0.35f);
                path.lineTo(cx + s * 0.5f, cy - s * 0.8f);
                path.lineTo(cx + s, cy + s * 0.1f);
                canvas.drawPath(path, p);
                break;
            }
            case ICON_BLE: {
                float s = r * 1.35f;
                rect.set(cx - s, cy - s * 0.78f, cx + s, cy + s * 0.78f);
                canvas.drawRoundRect(rect, s * 0.35f, s * 0.35f, p);
                float dy = s * 0.42f;
                float rr = Math.max(1.8f * d, s * 0.17f);
                for (int i = -1; i <= 1; i++) {
                    canvas.drawCircle(cx + i * s * 0.55f, cy - dy, rr, p);
                    canvas.drawCircle(cx + i * s * 0.55f, cy + dy, rr, p);
                }
                break;
            }
            case ICON_TCP: {
                // 圆角框里写 T C P（线性字标）
                float s = r * 1.45f;
                rect.set(cx - s, cy - s * 0.8f, cx + s, cy + s * 0.8f);
                canvas.drawRoundRect(rect, 6f * d, 6f * d, p);
                Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
                tp.setColor(p.getColor());
                tp.setTextAlign(Paint.Align.CENTER);
                tp.setTextSize(r * 0.95f);
                tp.setFakeBoldText(true);
                tp.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                Paint.FontMetrics fm = tp.getFontMetrics();
                float by = cy - (fm.ascent + fm.descent) / 2f;
                canvas.drawText("TCP", cx, by, tp);
                break;
            }
            default: { // ICON_INFO
                canvas.drawCircle(cx, cy, r * 1.3f, p);
                canvas.drawLine(cx, cy - r * 0.15f, cx, cy + r * 0.62f, p);
                p.setStyle(Paint.Style.FILL);
                canvas.drawCircle(cx, cy - r * 0.55f, 1.6f * d, p);
                p.setStyle(Paint.Style.STROKE);
                break;
            }
        }
    }
}
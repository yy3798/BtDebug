package com.gitee.luodeyu.btdbg;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

/** 电源样式总开关：圆形电源符号（缺口圆环 + 竖线），点一下切换开/关 */
public class PowerView extends View {
    public interface Listener {
        void onToggle(boolean on);
    }

    private final Paint pFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pArc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pStatus = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final float density;
    private String name = "总开关";
    private boolean on = true;
    private boolean pressed = false;
    private Listener listener;

    public PowerView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        pFill.setStyle(Paint.Style.FILL);
        pRing.setStyle(Paint.Style.STROKE);
        pRing.setStrokeWidth(2f * density);
        pArc.setStyle(Paint.Style.STROKE);
        pArc.setStrokeCap(Paint.Cap.ROUND);
        pText.setTextAlign(Paint.Align.CENTER);
        pText.setFakeBoldText(true);
        pText.setTextSize(12f * getResources().getDisplayMetrics().scaledDensity);
        pStatus.setTextAlign(Paint.Align.CENTER);
        pStatus.setTextSize(10f * getResources().getDisplayMetrics().scaledDensity);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public void setName(String s) {
        name = s == null ? "" : s;
        invalidate();
    }

    public void setOn(boolean v) {
        on = v;
        invalidate();
    }

    public boolean isOn() {
        return on;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h / 2f;
        float R = Math.min(w, h) / 2f - 4f * density;
        if (R <= 0) return;

        // 底座
        pFill.setShader(new RadialGradient(cx, cy, R,
                on ? new int[]{0xFF1B4A57, 0xFF102235, 0xFF0A1322}
                        : new int[]{0xFF1E2836, 0xFF131B28, 0xFF0A1322},
                new float[]{0f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, R, pFill);
        pFill.setShader(null);

        // 外圈
        pRing.setColor(on ? 0xFF22D3EE : 0x556B7C96);
        canvas.drawCircle(cx, cy, R, pRing);

        // 电源符号：顶部留缺口的圆弧
        float pr = R * 0.36f;
        float py = cy - R * 0.04f;
        pArc.setStrokeWidth(R * 0.13f);
        pArc.setColor(on ? 0xFF22D3EE : 0xFF7C8DA6);
        if (on) pArc.setShadowLayer(R * 0.10f, 0, 0, 0xAA22D3EE);
        else pArc.clearShadowLayer();
        oval.set(cx - pr, py - pr, cx + pr, py + pr);
        canvas.drawArc(oval, -62f, 304f, false, pArc);
        pArc.clearShadowLayer();
        // 竖线
        canvas.drawLine(cx, py - pr * 1.32f, cx, py - pr * 0.05f, pArc);

        // 状态文字 + 名称
        pStatus.setColor(on ? 0xFF34D399 : 0xFF8EA3C4);
        canvas.drawText(on ? "ON" : "OFF", cx, cy + R * 0.70f, pStatus);
        pText.setColor(pressed ? 0xFF22D3EE : 0xFFE6EDF7);
        canvas.drawText(name, cx, h - 6f * density, pText);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        int a = ev.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            pressed = true;
            invalidate();
            return true;
        }
        if (a == MotionEvent.ACTION_UP) {
            pressed = false;
            on = !on;
            invalidate();
            if (listener != null) listener.onToggle(on);
            return true;
        }
        if (a == MotionEvent.ACTION_CANCEL) {
            pressed = false;
            invalidate();
            return true;
        }
        return true;
    }
}
package com.gitee.luodeyu.btdbg;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

/** 自定义滑条：输出 0 ~ 100 的整数 */
public class SliderView extends View {
    public interface Listener {
        void onValue(int value, boolean released);
    }

    private final Paint pTrack = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pKnob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pLabel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private String name = "滑条";
    private int value = 0;
    private boolean active = false;
    private Listener listener;
    private final float density;

    public SliderView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        pTrack.setColor(0xFF22314D);
        pKnob.setColor(0xFF22D3EE);
        pText.setColor(0xFFE6EDF7);
        pText.setTextAlign(Paint.Align.RIGHT);
        pText.setFakeBoldText(true);
        pText.setTextSize(13f * getResources().getDisplayMetrics().scaledDensity);
        pLabel.setColor(0xFFB6C6E0);
        pLabel.setTextSize(12f * getResources().getDisplayMetrics().scaledDensity);
        pLabel.setFakeBoldText(true);
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public void setName(String s) {
        name = s == null ? "" : s;
        invalidate();
    }

    public int getValue() {
        return value;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float pad = 12f * density;
        float labelH = 20f * density;
        canvas.drawText(name, pad, labelH, pLabel);
        canvas.drawText(String.valueOf(value), w - pad, labelH, pText);

        float cy = labelH + (h - labelH) / 2f;
        float trackH = 12f * density;
        float left = pad + 8f * density;
        float right = w - pad - 8f * density;
        float radius = trackH / 2f;
        rect.set(left, cy - radius, right, cy + radius);
        canvas.drawRoundRect(rect, radius, radius, pTrack);

        float ratio = value / 100f;
        float vx = left + (right - left) * ratio;
        if (ratio > 0.001f) {
            pFill.setShader(new LinearGradient(left, cy, right, cy, 0xFF0E7490, 0xFF22D3EE, Shader.TileMode.CLAMP));
            rect.set(left, cy - radius, Math.max(left + trackH, vx), cy + radius);
            canvas.drawRoundRect(rect, radius, radius, pFill);
            pFill.setShader(null);
        }
        canvas.drawCircle(vx, cy, (active ? 13f : 11f) * density, pKnob);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        int a = ev.getActionMasked();
        float pad = 12f * density + 8f * density;
        float left = pad, right = getWidth() - pad;
        if (right <= left) return true;
        switch (a) {
            case MotionEvent.ACTION_DOWN:
                active = true;
                getParent().requestDisallowInterceptTouchEvent(true);
                setFromX(ev.getX(), left, right, false);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (active) setFromX(ev.getX(), left, right, false);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                active = false;
                setFromX(ev.getX(), left, right, true);
                return true;
        }
        return super.onTouchEvent(ev);
    }

    private void setFromX(float x, float left, float right, boolean released) {
        float r = (x - left) / (right - left);
        r = Math.max(0f, Math.min(1f, r));
        value = Math.round(r * 100f);
        invalidate();
        if (listener != null) listener.onValue(value, released);
    }
}
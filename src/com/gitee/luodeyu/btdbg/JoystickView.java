package com.gitee.luodeyu.btdbg;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

/** 可视化虚拟摇杆控件：输出 x、y 归一化到 [-1, 1]，向上为正 */
public class JoystickView extends View {
    public interface Listener {
        void onMove(float x, float y, boolean released);
    }

    private final Paint pBase = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pCross = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pHandle = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pText = new Paint(Paint.ANTI_ALIAS_FLAG);

    private String name = "摇杆";
    private float dead = 0.12f;
    private float nx = 0f, ny = 0f;
    private boolean active = false;
    private Listener listener;
    private final float density;

    public JoystickView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        pBase.setStyle(Paint.Style.FILL);
        pRing.setStyle(Paint.Style.STROKE);
        pRing.setStrokeWidth(2f * density);
        pRing.setColor(0x8822D3EE);
        pCross.setStyle(Paint.Style.STROKE);
        pCross.setStrokeWidth(1f * density);
        pCross.setColor(0x33FFFFFF);
        pHandle.setStyle(Paint.Style.FILL);
        pText.setTextAlign(Paint.Align.CENTER);
        pText.setTextSize(11f * getResources().getDisplayMetrics().scaledDensity);
        pText.setColor(0xCCFFFFFF);
        pText.setFakeBoldText(true);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public void setName(String s) {
        name = s == null ? "" : s;
        invalidate();
    }

    /** 死区比例 0 ~ 0.5 */
    public void setDead(float d) {
        dead = Math.max(0f, Math.min(0.5f, d));
        invalidate();
    }

    /** 复位到中心（不发回调） */
    public void reset() {
        active = false;
        nx = 0f;
        ny = 0f;
        invalidate();
    }

    public float getX() {
        return nx;
    }

    public float getY() {
        return ny;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float d = Math.min(w, h);
        float cx = w / 2f, cy = h / 2f;
        float R = d / 2f - 3f * density;
        if (R <= 0) return;
        float max = R * 0.68f;

        // 底座
        pBase.setShader(new RadialGradient(cx, cy, R,
                new int[]{0xFF1D3557, 0xFF101C33, 0xFF0A1322},
                new float[]{0f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, R, pBase);
        pBase.setShader(null);

        // 外圈
        pRing.setColor(active ? 0xFF22D3EE : 0x7722D3EE);
        canvas.drawCircle(cx, cy, R, pRing);

        // 死区圈
        float dz = R * max / max * (0.68f) * dead;
        if (dz > 2f) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1f * density);
            p.setColor(0x33FFFFFF);
            canvas.drawCircle(cx, cy, dz + R * 0.08f, p);
        }

        // 十字线
        canvas.drawLine(cx - R * 0.82f, cy, cx + R * 0.82f, cy, pCross);
        canvas.drawLine(cx, cy - R * 0.82f, cx, cy + R * 0.82f, pCross);

        // 摇杆头位置：屏幕坐标（ny 向上为正 → 画布 y 取反）
        float hx = cx + nx * max;
        float hy = cy - ny * max;
        float hr = R * 0.26f;

        pHandle.setShader(new RadialGradient(hx - hr * 0.35f, hy - hr * 0.35f, hr * 1.4f,
                new int[]{0xFFFFFFFF, active ? 0xFF22D3EE : 0xCC38BDF8, 0xFF0E7490},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        pHandle.setShadowLayer(8f * density, 0f, 2f * density, 0x9922D3EE);
        canvas.drawCircle(hx, hy, hr, pHandle);

        // 名称
        canvas.drawText(name, cx, h - 5f * density, pText);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        int a = ev.getActionMasked();
        float w = getWidth(), h = getHeight();
        float d = Math.min(w, h);
        float cx = w / 2f, cy = h / 2f;
        float R = d / 2f - 3f * density;
        float max = R * 0.68f;
        if (max <= 0) return true;

        switch (a) {
            case MotionEvent.ACTION_DOWN:
                active = true;
                getParent().requestDisallowInterceptTouchEvent(true);
                update(ev.getX() - cx, ev.getY() - cy, max);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (active) update(ev.getX() - cx, ev.getY() - cy, max);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                active = false;
                nx = 0f;
                ny = 0f;
                invalidate();
                if (listener != null) listener.onMove(0f, 0f, true);
                return true;
        }
        return super.onTouchEvent(ev);
    }

    private void update(float dx, float dy, float max) {
        float dist = (float) Math.hypot(dx, dy);
        float ux = dist > 0.0001f ? dx / dist : 0f;
        float uy = dist > 0.0001f ? dy / dist : 0f;
        float cl = Math.min(dist, max);
        float vx = ux * cl / max;
        float vy = uy * cl / max;
        float mag = (float) Math.hypot(vx, vy);
        if (mag <= dead) {
            nx = 0f;
            ny = 0f;
        } else {
            float k = (mag - dead) / (1f - dead);
            nx = vx / mag * k;
            ny = -vy / mag * k;
        }
        invalidate();
        if (listener != null) listener.onMove(nx, ny, false);
    }
}
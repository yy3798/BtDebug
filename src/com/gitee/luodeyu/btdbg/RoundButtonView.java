package com.gitee.luodeyu.btdbg;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

/** 圆形按钮：与矩形按钮区分样式，按下高亮，支持切换保持状态 */
public class RoundButtonView extends View {
    public interface Listener {
        void onPress(boolean down, boolean cancelled);
    }

    private final Paint pFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pRing = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private String name = "圆按钮";
    private boolean pressed = false;
    private boolean latched = false;
    private Listener listener;

    public RoundButtonView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        pFill.setStyle(Paint.Style.FILL);
        pRing.setStyle(Paint.Style.STROKE);
        pRing.setStrokeWidth(2f * density);
        pText.setTextAlign(Paint.Align.CENTER);
        pText.setFakeBoldText(true);
        pText.setTextSize(14f * getResources().getDisplayMetrics().scaledDensity);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public void setName(String s) {
        name = s == null ? "" : s;
        invalidate();
    }

    public void setLatched(boolean v) {
        latched = v;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float cx = w / 2f, cy = h / 2f;
        float R = Math.min(w, h) / 2f - 4f * density;
        if (R <= 0) return;
        boolean hot = pressed || latched;
        pFill.setShader(new RadialGradient(cx - R * 0.25f, cy - R * 0.3f, R * 1.3f,
                hot ? new int[]{0xFF2BC3DD, 0xFF128BA6, 0xFF0B4C61}
                        : new int[]{0xFF1D4260, 0xFF14304F, 0xFF0D2138},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, R, pFill);
        pFill.setShader(null);

        pRing.setColor(hot ? 0xFFA5F3FC : 0xFF22D3EE);
        if (hot) pRing.setShadowLayer(R * 0.12f, 0, 0, 0xAA22D3EE);
        else pRing.clearShadowLayer();
        canvas.drawCircle(cx, cy, R - 1f * density, pRing);
        pRing.clearShadowLayer();

        if (latched) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.2f * density);
            p.setColor(0x6622D3EE);
            canvas.drawCircle(cx, cy, R * 0.80f, p);
        }
        pText.setColor(hot ? 0xFF06202B : 0xFFE6FBFF);
        Paint.FontMetrics fm = pText.getFontMetrics();
        float baseY = cy - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(name, cx, baseY, pText);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        int a = ev.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            pressed = true;
            invalidate();
            if (listener != null) listener.onPress(true, false);
            return true;
        }
        if (a == MotionEvent.ACTION_UP) {
            pressed = false;
            invalidate();
            if (listener != null) listener.onPress(false, false);
            return true;
        }
        if (a == MotionEvent.ACTION_CANCEL) {
            pressed = false;
            invalidate();
            if (listener != null) listener.onPress(false, true);
            return true;
        }
        return true;
    }
}
package com.gitee.luodeyu.btdbg;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** 状态指示灯：一个圆点灯 + 名称，可亮（带光晕）/灭 */
public class LedView extends View {
    private final Paint pBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pLamp = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pName = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pState = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float density;
    private String name = "指示灯";
    private boolean lit = false;
    private int color = Ui.OK;

    public LedView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        pBg.setStyle(Paint.Style.FILL);
        pBg.setColor(0xFF152238);
        pBorder.setStyle(Paint.Style.STROKE);
        pBorder.setStrokeWidth(1.4f * density);
        pBorder.setColor(0xFF2A3F63);
        pGlow.setStyle(Paint.Style.FILL);
        pLamp.setStyle(Paint.Style.FILL);
        pName.setColor(0xFFE6EDF7);
        pName.setFakeBoldText(true);
        pName.setTextSize(12f * getResources().getDisplayMetrics().scaledDensity);
        pState.setColor(0xFF8EA3C4);
        pState.setTextSize(10f * getResources().getDisplayMetrics().scaledDensity);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    public void setName(String s) {
        name = s == null ? "" : s;
        invalidate();
    }

    public void setColor(int c) {
        color = c;
        invalidate();
    }

    public void setLit(boolean v) {
        if (lit == v) return;
        lit = v;
        invalidate();
    }

    public boolean isLit() {
        return lit;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float r = Math.min(12f * density, h / 2f);
        rect.set(0.5f * density, 0.5f * density, w - 0.5f * density, h - 0.5f * density);
        canvas.drawRoundRect(rect, r, r, pBg);
        canvas.drawRoundRect(rect, r, r, pBorder);

        float lx = 18f * density;
        float cy = h / 2f;
        float lr = Math.min(9f * density, h * 0.26f);

        if (lit) {
            pGlow.setShader(new RadialGradient(lx, cy, lr * 2.6f,
                    new int[]{withAlpha(color, 0xCC), withAlpha(color, 0x44), 0x00000000},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(lx, cy, lr * 2.6f, pGlow);
            pGlow.setShader(null);
            pLamp.setColor(color);
        } else {
            pLamp.setColor(0xFF33465F);
        }
        canvas.drawCircle(lx, cy, lr, pLamp);
        // 高光
        Paint hl = new Paint(Paint.ANTI_ALIAS_FLAG);
        hl.setColor(lit ? 0x99FFFFFF : 0x33FFFFFF);
        canvas.drawCircle(lx - lr * 0.3f, cy - lr * 0.3f, lr * 0.3f, hl);

        pName.setTextAlign(Paint.Align.LEFT);
        float tx = lx + lr + 10f * density;
        canvas.drawText(name, tx, cy - 1f * density, pName);
        pState.setTextAlign(Paint.Align.LEFT);
        pState.setColor(lit ? color : 0xFF8EA3C4);
        canvas.drawText(lit ? "● 已点亮" : "○ 未点亮", tx, cy + 13f * density, pState);
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }
}
package com.gitee.luodeyu.btdbg;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 波形绘图组件：实时绘制设备回传的数字（传感器 / 电压 / 速度等），最多 3 个通道 */
public class WaveView extends View {
    private static final int[] SERIES_COLORS = {0xFF22D3EE, 0xFFFBBF24, 0xFFA78BFA};
    private static final Pattern NUM = Pattern.compile("[-+]?\\d+(?:\\.\\d+)?");

    private final Paint pBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pGrid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pAxis = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pTitle = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pSub = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pDot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final RectF plot = new RectF();
    private final Path path = new Path();
    private final float density;
    private final float scaled;

    private String title = "波形";
    private int channels = 2;
    private int points = 120;
    private final List<ArrayList<Float>> series = new ArrayList<>();

    public WaveView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        scaled = c.getResources().getDisplayMetrics().scaledDensity;
        pBg.setStyle(Paint.Style.FILL);
        pBg.setColor(0xE60E1828);
        pBorder.setStyle(Paint.Style.STROKE);
        pBorder.setStrokeWidth(1.2f * density);
        pBorder.setColor(0xFF2B3D61);
        pGrid.setStyle(Paint.Style.STROKE);
        pGrid.setStrokeWidth(1f);
        pGrid.setColor(0x18FFFFFF);
        pAxis.setStyle(Paint.Style.STROKE);
        pAxis.setStrokeWidth(1.2f * density);
        pAxis.setColor(0x55FFFFFF);
        pTitle.setColor(0xFFE6EDF7);
        pTitle.setFakeBoldText(true);
        pTitle.setTextSize(12f * scaled);
        pSub.setTextSize(10f * scaled);
        pSub.setColor(0xFF8EA3C4);
        pLine.setStyle(Paint.Style.STROKE);
        pLine.setStrokeWidth(2f * density);
        pLine.setStrokeJoin(Paint.Join.ROUND);
        pLine.setStrokeCap(Paint.Cap.ROUND);
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        setChannels(2);
    }

    public void setTitle(String s) {
        title = s == null ? "" : s;
        invalidate();
    }

    public void setChannels(int n) {
        channels = Math.max(1, Math.min(3, n));
        series.clear();
        for (int i = 0; i < channels; i++) series.add(new ArrayList<Float>());
        invalidate();
    }

    public int getChannels() {
        return channels;
    }

    public void setPoints(int n) {
        points = Math.max(20, Math.min(1000, n));
        for (ArrayList<Float> s : series) {
            while (s.size() > points) s.remove(0);
        }
        invalidate();
    }

    public void clear() {
        for (ArrayList<Float> s : series) s.clear();
        invalidate();
    }

    /** 喂入一段设备回传的文本：提取其中所有数字，按顺序分给各通道 */
    public void feedText(String text) {
        if (text == null || text.isEmpty()) return;
        Matcher m = NUM.matcher(text);
        List<Float> nums = new ArrayList<>();
        while (m.find()) {
            try {
                nums.add(Float.parseFloat(m.group()));
            } catch (Exception ignored) {
            }
        }
        if (nums.isEmpty()) return;
        for (int ch = 0; ch < channels; ch++) {
            float v;
            if (nums.size() == 1) {
                v = nums.get(0);
            } else if (ch < nums.size()) {
                v = nums.get(ch);
            } else {
                ArrayList<Float> s = series.get(ch);
                v = s.isEmpty() ? 0f : s.get(s.size() - 1);
            }
            ArrayList<Float> s = series.get(ch);
            s.add(v);
            while (s.size() > points) s.remove(0);
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        rect.set(0.5f * density, 0.5f * density, w - 0.5f * density, h - 0.5f * density);
        canvas.drawRoundRect(rect, 12f * density, 12f * density, pBg);
        canvas.drawRoundRect(rect, 12f * density, 12f * density, pBorder);

        float pad = 10f * density;
        float top = pad + 14f * density;
        // 标题 + 图例
        canvas.drawText(title, pad, pad + 10f * density, pTitle);
        float lx = w - pad;
        for (int ch = channels - 1; ch >= 0; ch--) {
            ArrayList<Float> s = series.get(ch);
            String v = s.isEmpty() ? "--" : fmt(s.get(s.size() - 1));
            String label = "CH" + (ch + 1) + " " + v;
            pSub.setColor(SERIES_COLORS[ch]);
            pSub.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(label, lx, pad + 10f * density, pSub);
            lx -= pSub.measureText(label) + 12f * density;
        }

        // 绘图区
        plot.set(pad, top, w - pad, h - pad - 4f * density);
        if (plot.width() <= 10f || plot.height() <= 10f) return;

        // 网格
        for (int i = 0; i <= 4; i++) {
            float y = plot.top + plot.height() * i / 4f;
            canvas.drawLine(plot.left, y, plot.right, y, pGrid);
        }
        for (int i = 0; i <= 6; i++) {
            float x = plot.left + plot.width() * i / 6f;
            canvas.drawLine(x, plot.top, x, plot.bottom, pGrid);
        }

        // 计算量程
        float mn = Float.MAX_VALUE, mx = -Float.MAX_VALUE;
        int total = 0;
        for (ArrayList<Float> s : series) {
            total += s.size();
            for (float v : s) {
                if (v < mn) mn = v;
                if (v > mx) mx = v;
            }
        }
        if (total == 0) {
            pSub.setColor(0xFF8EA3C4);
            pSub.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("等待设备回传数据（如 12.5,48）", plot.centerX(), plot.centerY(), pSub);
            return;
        }
        if (mn == mx) {
            mn -= 1f;
            mx += 1f;
        }
        float margin = (mx - mn) * 0.12f;
        mn -= margin;
        mx += margin;
        float span = mx - mn;

        // 量程标注
        pSub.setColor(0xFF8EA3C4);
        pSub.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(fmt(mx), plot.left + 3f * density, plot.top + 11f * density, pSub);
        canvas.drawText(fmt(mn), plot.left + 3f * density, plot.bottom - 3f * density, pSub);
        pSub.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(points + " 点", plot.right - 3f * density, plot.bottom - 3f * density, pSub);

        // 曲线
        canvas.save();
        canvas.clipRect(plot);
        for (int ch = 0; ch < channels; ch++) {
            ArrayList<Float> s = series.get(ch);
            int n = s.size();
            if (n == 0) continue;
            pLine.setColor(SERIES_COLORS[ch]);
            path.reset();
            for (int i = 0; i < n; i++) {
                float x = plot.left + (points <= 1 ? 0 : plot.width() * (i + (points - n)) / (float) (points - 1));
                float y = plot.bottom - (s.get(i) - mn) / span * plot.height();
                if (i == 0) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
            canvas.drawPath(path, pLine);
            // 最新点
            float lx2 = plot.left + plot.width() * (points - 1) / (float) (points - 1);
            float ly2 = plot.bottom - (s.get(n - 1) - mn) / span * plot.height();
            pDot.setColor(SERIES_COLORS[ch]);
            canvas.drawCircle(lx2, ly2, 3f * density, pDot);
        }
        canvas.restore();
    }

    private static String fmt(float v) {
        if (Math.abs(v) >= 100f) return String.format(Locale.US, "%.0f", v);
        if (Math.abs(v) >= 10f) return String.format(Locale.US, "%.1f", v);
        return String.format(Locale.US, "%.2f", v);
    }
}
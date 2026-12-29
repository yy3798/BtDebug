package com.gitee.luodeyu.btdbg;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 可自由编辑的遥控面板容器：摇杆 / 矩形按钮 / 滑条 / 圆形按钮 / 电源总开关 / 状态指示灯 / 信息文本框 / 波形绘图 */
public class PanelView extends FrameLayout {
    public interface Callback {
        void onPayload(byte[] data, String preview);
        void onEditItem(int index);
        void onLayoutChanged();
        void onBlocked();
    }

    private final List<RemoteItem> items = new ArrayList<>();
    private final Paint gridPaint = new Paint();
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint selPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tmpRect = new RectF();
    private final float density;
    private final Map<RemoteItem, Long> lastSend = new HashMap<>();
    private final Map<RemoteItem, Boolean> powerOn = new HashMap<>();
    private final Map<RemoteItem, LedView> ledViews = new HashMap<>();
    private final Map<RemoteItem, WaveView> waveViews = new HashMap<>();
    private final Map<RemoteItem, Runnable> ledOffTimers = new HashMap<>();
    private final List<LogBoxView> logBoxViews = new ArrayList<>();
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final List<Runnable> timers = new ArrayList<>();
    private boolean editMode = false;
    private boolean connected = false;
    private int selected = -1;
    private int dragIndex = -1;
    private float downX, downY, startX, startY;
    private boolean moved = false;
    private int pinchIndex = -1;
    private float pinchStartSize = 0f, pinchStartSpan = 1f;
    private Callback cb;

    public PanelView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        setBackground(Ui.roundStroke(Ui.CARD, 18, 0x4422D3EE, 1, c));
        gridPaint.setColor(0x0FFFFFFF);
        gridPaint.setStrokeWidth(1f);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(1.5f * density);
        borderPaint.setColor(0x7722D3EE);
        borderPaint.setPathEffect(new DashPathEffect(new float[]{6f * density, 5f * density}, 0));
        selPaint.setStyle(Paint.Style.STROKE);
        selPaint.setStrokeWidth(2.5f * density);
        selPaint.setColor(0xFF22D3EE);
        selPaint.setPathEffect(new DashPathEffect(new float[]{10f * density, 6f * density}, 0));
    }

    public void setCallback(Callback c) {
        cb = c;
    }

    public List<RemoteItem> getItems() {
        return items;
    }

    private void cancelTimers() {
        for (Runnable r : timers) uiHandler.removeCallbacks(r);
        timers.clear();
        for (Runnable r : ledOffTimers.values()) uiHandler.removeCallbacks(r);
        ledOffTimers.clear();
    }

    public void setEditMode(boolean on) {
        editMode = on;
        cancelTimers();
        if (on) {
            for (int i = 0; i < getChildCount(); i++) {
                View c = getChildAt(i);
                if (c instanceof JoystickView) ((JoystickView) c).reset();
            }
        } else {
            selected = -1;
        }
        invalidate();
    }

    public boolean isEditMode() {
        return editMode;
    }

    /** 根据 items 重建所有子控件 */
    public void sync() {
        cancelTimers();
        removeAllViews();
        lastSend.clear();
        ledViews.clear();
        waveViews.clear();
        logBoxViews.clear();
        for (RemoteItem it : items) {
            if (it.type == RemoteItem.TYPE_POWER && !powerOn.containsKey(it)) {
                powerOn.put(it, it.initOn);
            }
        }
        for (final RemoteItem it : items) {
            View v = createView(it);
            addView(v);
        }
        for (Map.Entry<RemoteItem, LedView> e : ledViews.entrySet()) {
            RemoteItem it = e.getKey();
            if (it.ledMode == 0) e.getValue().setLit(connected);
        }
        requestLayout();
        invalidate();
    }

    /** 设备连接状态变化（驱动「连接状态」型指示灯） */
    public void setConnected(boolean on) {
        connected = on;
        for (RemoteItem it : new ArrayList<>(ledViews.keySet())) {
            LedView lv = ledViews.get(it);
            if (lv != null && it.ledMode == 0) lv.setLit(on);
        }
    }

    /** 保存/读取日志（给信息文本框用） */
    public void addLog(String prefix, String msg, int color, boolean isTx) {
        for (LogBoxView lb : logBoxViews) {
            if (isTx && !lb.isShowTx()) continue;
            lb.addLine(prefix, msg, color);
        }
    }

    /** 收到设备回传数据（BLE 通知 / 读取，或经典蓝牙 RX）；t 为流式解码后的完整文本，可为 null */
    public void onRx(byte[] data) {
        onRx(data, data == null || data.length == 0 ? null : Ui.printable(data));
    }

    public void onRx(byte[] data, String t) {
        if (data == null || data.length == 0) return;
        String hex = Ui.hex(data);
        if (hex.length() > 120) hex = hex.substring(0, 120) + "…";
        String info = "[" + data.length + "字节] " + hex;
        String showText = (t != null && !t.isEmpty() && t.length() <= 160) ? t : null;
        for (LogBoxView lb : logBoxViews) lb.addRxLine("RX ←", info, showText, Ui.OK, 0xFF5EF2D6);

        // 数据触发型指示灯
        String plain = t == null ? "" : t;
        for (final RemoteItem it : new ArrayList<>(ledViews.keySet())) {
            final LedView lv = ledViews.get(it);
            if (lv == null || it.ledMode != 1) continue;
            String kw = it.ledKeyword == null ? "" : it.ledKeyword.trim();
            boolean hit = kw.isEmpty() || plain.toUpperCase(Locale.US).contains(kw.toUpperCase(Locale.US))
                    || hex.toUpperCase(Locale.US).contains(kw.toUpperCase(Locale.US));
            if (hit) {
                lv.setLit(true);
                Runnable old = ledOffTimers.remove(it);
                if (old != null) uiHandler.removeCallbacks(old);
                Runnable off = new Runnable() {
                    @Override
                    public void run() {
                        lv.setLit(false);
                        ledOffTimers.remove(it);
                    }
                };
                ledOffTimers.put(it, off);
                uiHandler.postDelayed(off, Math.max(100, it.ledHoldMs));
            }
        }

        // 波形绘图组件
        if (!waveViews.isEmpty() && t != null) {
            for (WaveView wv : waveViews.values()) wv.feedText(t);
        }
    }

    private static final int DIR_UP = 1, DIR_DOWN = 2, DIR_LEFT = 3, DIR_RIGHT = 4,
            DIR_UP_LEFT = 5, DIR_UP_RIGHT = 6, DIR_DOWN_LEFT = 7, DIR_DOWN_RIGHT = 8;

    private static String dirCmd(RemoteItem it, int dir) {
        switch (dir) {
            case DIR_UP: return it.cmdUp;
            case DIR_DOWN: return it.cmdDown;
            case DIR_LEFT: return it.cmdLeft;
            case DIR_RIGHT: return it.cmdRight;
            case DIR_UP_LEFT: return it.cmdUpLeft;
            case DIR_UP_RIGHT: return it.cmdUpRight;
            case DIR_DOWN_LEFT: return it.cmdDownLeft;
            case DIR_DOWN_RIGHT: return it.cmdDownRight;
            default: return "";
        }
    }

    private static boolean has(int dir, String cmd) {
        return cmd != null && !cmd.isEmpty();
    }

    /** 根据角度得到 8 个扇区之一，某个方向没填指令时回退到主轴方向 */
    private static int resolveDir(RemoteItem it, float x, float y) {
        if (Math.hypot(x, y) < 0.001f) return 0;
        double deg = Math.toDegrees(Math.atan2(y, x)); // y 向上为正，范围 -180~180
        int ns;
        if (deg >= 67.5 && deg < 112.5) ns = DIR_UP;
        else if (deg >= 112.5 && deg < 157.5) ns = DIR_UP_LEFT;
        else if (deg >= 157.5 || deg < -157.5) ns = DIR_LEFT;
        else if (deg >= -157.5 && deg < -112.5) ns = DIR_DOWN_LEFT;
        else if (deg >= -112.5 && deg < -67.5) ns = DIR_DOWN;
        else if (deg >= -67.5 && deg < -22.5) ns = DIR_DOWN_RIGHT;
        else if (deg >= -22.5 && deg < 22.5) ns = DIR_RIGHT;
        else ns = DIR_UP_RIGHT;

        if (has(ns, dirCmd(it, ns))) return ns;

        boolean vertical = Math.abs(y) >= Math.abs(x);
        int up = y >= 0 ? DIR_UP : DIR_DOWN;
        int down = y >= 0 ? DIR_DOWN : DIR_UP;
        int right = x >= 0 ? DIR_RIGHT : DIR_LEFT;
        int left = x >= 0 ? DIR_LEFT : DIR_RIGHT;
        int[] order = vertical
                ? new int[]{up, right, down, left}
                : new int[]{right, up, left, down};
        for (int d : order) {
            if (has(d, dirCmd(it, d))) return d;
        }
        return 0;
    }

    /** 是否被「总开关」屏蔽（总开关关闭时，其它控件不允许发送） */
    private boolean blockedByMaster(RemoteItem src) {
        for (RemoteItem it : items) {
            if (it == src) continue;
            if (it.type == RemoteItem.TYPE_POWER && it.master) {
                Boolean st = powerOn.get(it);
                if (st != null && !st) return true;
            }
        }
        return false;
    }

    private void blocked() {
        if (cb != null) cb.onBlocked();
    }

    private int ledColorOf(int idx) {
        switch (idx) {
            case 1: return Ui.DANGER;
            case 2: return Ui.WARN;
            case 3: return Ui.ACCENT;
            default: return Ui.OK;
        }
    }

    private View createView(final RemoteItem it) {
        switch (it.type) {
            case RemoteItem.TYPE_JOY: {
                final JoystickView jv = new JoystickView(getContext());
                jv.setName(it.name);
                jv.setDead(it.dead / 100f);
                if (it.joyMode == 1) {
                    final int[] curDir = {0};
                    final Runnable[] tick = new Runnable[1];
                    tick[0] = new Runnable() {
                        @Override
                        public void run() {
                            if (curDir[0] == 0 || editMode) return;
                            sendDir(it, curDir[0]);
                            uiHandler.postDelayed(this, Math.max(20, it.periodMs));
                        }
                    };
                    timers.add(tick[0]);
                    jv.setListener(new JoystickView.Listener() {
                        @Override
                        public void onMove(float x, float y, boolean released) {
                            if (editMode) return;
                            if (released) {
                                uiHandler.removeCallbacks(tick[0]);
                                int prev = curDir[0];
                                curDir[0] = 0;
                                if (prev != 0 && !it.originCmd.isEmpty()) sendCmd(it, it.originCmd);
                                return;
                            }
                            int ns = resolveDir(it, x, y);
                            if (ns == curDir[0]) return;
                            uiHandler.removeCallbacks(tick[0]);
                            int prev = curDir[0];
                            curDir[0] = ns;
                            if (ns == 0) {
                                if (prev != 0 && !it.originCmd.isEmpty()) sendCmd(it, it.originCmd);
                            } else {
                                sendDir(it, ns);
                                if (it.periodMs > 0) uiHandler.postDelayed(tick[0], Math.max(20, it.periodMs));
                            }
                        }
                    });
                } else {
                    jv.setListener(new JoystickView.Listener() {
                        @Override
                        public void onMove(float x, float y, boolean released) {
                            if (editMode) return;
                            long now = System.currentTimeMillis();
                            Long last = lastSend.get(it);
                            if (!released && last != null && now - last < 40) return;
                            lastSend.put(it, now);
                            String t = it.template == null ? "{X},{Y}" : it.template;
                            String s = t.replace("{X}", String.valueOf(Math.round(x * 100)))
                                    .replace("{Y}", String.valueOf(Math.round(y * 100)))
                                    .replace("{x}", String.format(Locale.US, "%.2f", x))
                                    .replace("{y}", String.format(Locale.US, "%.2f", y));
                            if (it.newline) s = s + "\n";
                            emitFrom(it, s.getBytes(StandardCharsets.UTF_8), s);
                        }
                    });
                }
                return jv;
            }
            case RemoteItem.TYPE_BTN: {
                final TextView btn = Ui.button(getContext(), it.name, Ui.ACCENT_DARK, 0xFFE6FBFF, 14);
                applyButtonStyle(btn, it);
                btn.setOnTouchListener(new OnTouchListener() {
                    @Override
                    public boolean onTouch(View v, MotionEvent ev) {
                        if (editMode) return false;
                        int a = ev.getActionMasked();
                        if (it.btnMode == 1) {
                            if (a == MotionEvent.ACTION_DOWN) {
                                v.setAlpha(0.65f);
                                return true;
                            }
                            if (a == MotionEvent.ACTION_UP) {
                                v.setAlpha(1f);
                                if (it.latched) {
                                    it.latched = false;
                                    if (it.release != null && !it.release.isEmpty()) sendCmd(it, it.release);
                                } else {
                                    it.latched = true;
                                    if (it.template != null && !it.template.isEmpty()) sendCmd(it, it.template);
                                }
                                applyButtonStyle(btn, it);
                                return true;
                            }
                            if (a == MotionEvent.ACTION_CANCEL) {
                                v.setAlpha(1f);
                                return true;
                            }
                            return true;
                        } else {
                            if (a == MotionEvent.ACTION_DOWN) {
                                v.setAlpha(0.65f);
                                if (it.template != null && !it.template.isEmpty()) sendCmd(it, it.template);
                                return true;
                            }
                            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                                v.setAlpha(1f);
                                if (a == MotionEvent.ACTION_UP && it.release != null && !it.release.isEmpty()) {
                                    sendCmd(it, it.release);
                                }
                                return true;
                            }
                            return true;
                        }
                    }
                });
                return btn;
            }
            case RemoteItem.TYPE_ROUND: {
                final RoundButtonView rb = new RoundButtonView(getContext());
                rb.setName(it.name);
                rb.setLatched(it.btnMode == 1 && it.latched);
                rb.setListener(new RoundButtonView.Listener() {
                    @Override
                    public void onPress(boolean down, boolean cancelled) {
                        if (editMode) return;
                        if (it.btnMode == 1) {
                            // 切换模式：松手时切换保持状态
                            if (!down && !cancelled) {
                                if (it.latched) {
                                    it.latched = false;
                                    if (it.release != null && !it.release.isEmpty()) sendCmd(it, it.release);
                                } else {
                                    it.latched = true;
                                    if (it.template != null && !it.template.isEmpty()) sendCmd(it, it.template);
                                }
                                rb.setLatched(it.latched);
                            }
                        } else {
                            if (down) {
                                if (it.template != null && !it.template.isEmpty()) sendCmd(it, it.template);
                            } else if (!cancelled) {
                                if (it.release != null && !it.release.isEmpty()) sendCmd(it, it.release);
                            }
                        }
                    }
                });
                return rb;
            }
            case RemoteItem.TYPE_POWER: {
                final PowerView pv = new PowerView(getContext());
                pv.setName(it.name);
                Boolean st = powerOn.get(it);
                pv.setOn(st == null ? it.initOn : st);
                pv.setListener(new PowerView.Listener() {
                    @Override
                    public void onToggle(boolean on) {
                        if (editMode) return;
                        powerOn.put(it, on);
                        sendPowerCmd(it, on ? it.onCmd : it.offCmd);
                    }
                });
                return pv;
            }
            case RemoteItem.TYPE_LED: {
                LedView lv = new LedView(getContext());
                lv.setName(it.name);
                lv.setColor(ledColorOf(it.ledColor));
                lv.setLit(it.ledMode == 0 && connected);
                ledViews.put(it, lv);
                return lv;
            }
            case RemoteItem.TYPE_TEXT: {
                LogBoxView lb = new LogBoxView(getContext());
                lb.setMaxLinesKeep(it.maxLines);
                lb.setShowTx(it.showTx);
                logBoxViews.add(lb);
                return lb;
            }
            case RemoteItem.TYPE_WAVE: {
                WaveView wv = new WaveView(getContext());
                wv.setTitle(it.name);
                wv.setPoints(it.points);
                wv.setChannels(it.channels);
                waveViews.put(it, wv);
                return wv;
            }
            case RemoteItem.TYPE_SLIDER:
            default: {
                SliderView sv = new SliderView(getContext());
                sv.setName(it.name);
                if (it.sliderMode == 1) {
                    final int[] lastTh = {Integer.MIN_VALUE - 1};
                    sv.setListener(new SliderView.Listener() {
                        @Override
                        public void onValue(int value, boolean released) {
                            if (editMode) return;
                            int th = segThreshold(it.segments, value);
                            if (th == lastTh[0]) return;
                            lastTh[0] = th;
                            if (th != Integer.MIN_VALUE) {
                                String cmd = segCmd(it.segments, th);
                                if (cmd != null && !cmd.isEmpty()) sendCmd(it, cmd);
                            }
                        }
                    });
                } else {
                    sv.setListener(new SliderView.Listener() {
                        @Override
                        public void onValue(int value, boolean released) {
                            if (editMode) return;
                            if (!released) {
                                long now = System.currentTimeMillis();
                                Long last = lastSend.get(it);
                                if (last != null && now - last < 40) return;
                                lastSend.put(it, now);
                            }
                            String t = it.template == null ? "{V}" : it.template;
                            String s = t.replace("{V}", String.valueOf(value));
                            if (it.newline) s = s + "\n";
                            emitFrom(it, s.getBytes(StandardCharsets.UTF_8), s);
                        }
                    });
                }
                return sv;
            }
        }
    }

    // ===== 分段指令解析 =====
    private static int sepIndex(String s) {
        int m = -1;
        char[] seps = {':', '：', '=', ',', '，'};
        for (char c : seps) {
            int i = s.indexOf(c);
            if (i >= 0 && (m < 0 || i < m)) m = i;
        }
        return m;
    }

    /** 返回 <= value 的最高档阈值；没有命中返回 Integer.MIN_VALUE */
    public static int segThreshold(String segments, int value) {
        if (segments == null) return Integer.MIN_VALUE;
        int best = Integer.MIN_VALUE;
        for (String line : segments.split("\n")) {
            String s = line.trim();
            if (s.isEmpty()) continue;
            int idx = sepIndex(s);
            if (idx <= 0) continue;
            int v;
            try {
                v = Integer.parseInt(s.substring(0, idx).trim());
            } catch (Exception e) {
                continue;
            }
            if (v <= value && v > best) best = v;
        }
        return best;
    }

    /** 取某个阈值对应的指令 */
    public static String segCmd(String segments, int threshold) {
        if (segments == null) return "";
        for (String line : segments.split("\n")) {
            String s = line.trim();
            if (s.isEmpty()) continue;
            int idx = sepIndex(s);
            if (idx <= 0) continue;
            try {
                if (Integer.parseInt(s.substring(0, idx).trim()) == threshold) {
                    return s.substring(idx + 1).trim();
                }
            } catch (Exception ignored) {
            }
        }
        return "";
    }

    /** 校验分段文本，合法返回 null，否则返回错误说明 */
    public static String validateSegments(String segments) {
        if (segments == null || segments.trim().isEmpty()) return "分段指令不能为空，示例：0:0";
        int count = 0;
        for (String line : segments.split("\n")) {
            String s = line.trim();
            if (s.isEmpty()) continue;
            int idx = sepIndex(s);
            if (idx <= 0 || idx >= s.length() - 1) return "格式不对：" + s + "（应为 速度:指令，如 30:1）";
            try {
                int v = Integer.parseInt(s.substring(0, idx).trim());
                if (v < 0 || v > 100) return "速度要在 0~100 之间：" + s;
            } catch (Exception e) {
                return "速度不是数字：" + s;
            }
            if (s.substring(idx + 1).trim().isEmpty()) return "缺少指令：" + s;
            count++;
        }
        if (count == 0) return "至少填写一档，如 0:0";
        return null;
    }

    /** 切换模式下的按钮外观：保持状态高亮 */
    private void applyButtonStyle(TextView btn, RemoteItem it) {
        boolean on = it.btnMode == 1 && it.latched;
        int bg = on ? 0xFF22D3EE : (it.btnMode == 1 ? 0xFF123B4A : 0xFF155E75);
        int stroke = on ? 0xFFA5F3FC : 0xFF22D3EE;
        btn.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x55FFFFFF),
                Ui.roundStroke(bg, 14, stroke, 1.5f, getContext()), null));
        btn.setTextColor(on ? 0xFF06202B : 0xFFE6FBFF);
    }

    private void sendDir(RemoteItem it, int dir) {
        String cmd = dirCmd(it, dir);
        if (cmd != null && !cmd.isEmpty()) sendCmd(it, cmd);
    }

    /** 发送一条指令：按 HEX 或文本（追加换行由 newline 决定） */
    private void sendCmd(RemoteItem it, String cmd) {
        if (cmd == null || cmd.isEmpty()) return;
        if (it.hex) {
            byte[] b = parseHex(cmd);
            if (b == null) return;
            emitFrom(it, b, Ui.hex(b) + "  [HEX]");
        } else {
            String s = cmd + (it.newline ? "\n" : "");
            emitFrom(it, s.getBytes(StandardCharsets.UTF_8), s);
        }
    }

    /** 总开关自己的指令：不受总开关屏蔽 */
    private void sendPowerCmd(RemoteItem it, String cmd) {
        if (cmd == null || cmd.isEmpty()) return;
        if (it.hex) {
            byte[] b = parseHex(cmd);
            if (b != null) emitRaw(b, Ui.hex(b) + "  [HEX]");
        } else {
            String s = cmd + (it.newline ? "\n" : "");
            emitRaw(s.getBytes(StandardCharsets.UTF_8), s);
        }
    }

    public static byte[] parseHex(String s) {
        if (s == null) return null;
        String t = s.replace("0x", "").replace("0X", "").replace(",", " ").replace("-", " ").trim();
        if (t.isEmpty()) return null;
        StringBuilder clean = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if (ch == ' ') continue;
            boolean isHex = (ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'f') || (ch >= 'A' && ch <= 'F');
            if (!isHex) return null;
            clean.append(ch);
        }
        if (clean.length() % 2 != 0) return null;
        byte[] out = new byte[clean.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(clean.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    private void emitFrom(RemoteItem src, byte[] data, String preview) {
        if (blockedByMaster(src)) {
            blocked();
            return;
        }
        emitRaw(data, preview);
    }

    private void emitRaw(byte[] data, String preview) {
        if (cb != null) cb.onPayload(data, preview);
    }

    private int[] sizeOf(RemoteItem it, int panelW) {
        int s = Ui.dp(getContext(), it.size);
        int maxW = Math.max(Ui.dp(getContext(), 120), panelW - Ui.dp(getContext(), 16));
        switch (it.type) {
            case RemoteItem.TYPE_JOY:
                return new int[]{s, s};
            case RemoteItem.TYPE_BTN: {
                int w = (int) (s * 1.3f);
                int h = Math.max(Ui.dp(getContext(), 46), (int) (s * 0.56f));
                return new int[]{w, h};
            }
            case RemoteItem.TYPE_ROUND:
                return new int[]{s, s};
            case RemoteItem.TYPE_POWER:
                return new int[]{s, s};
            case RemoteItem.TYPE_LED: {
                int w = Math.min(maxW, Math.max(Ui.dp(getContext(), 118), (int) (s * 1.5f)));
                int h = Math.max(Ui.dp(getContext(), 52), (int) (s * 0.52f));
                return new int[]{w, h};
            }
            case RemoteItem.TYPE_TEXT: {
                int w = Math.min(maxW, (int) (s * 2.3f));
                int h = Math.max(Ui.dp(getContext(), 120), (int) (s * 1.3f));
                return new int[]{w, h};
            }
            case RemoteItem.TYPE_WAVE: {
                int w = Math.min(maxW, (int) (s * 2.4f));
                int h = Math.max(Ui.dp(getContext(), 120), s);
                return new int[]{w, h};
            }
            case RemoteItem.TYPE_SLIDER:
            default: {
                int w = Math.min((int) (s * 1.9f), maxW);
                int h = Ui.dp(getContext(), 68);
                return new int[]{w, h};
            }
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        setMeasuredDimension(resolveSize(w, widthMeasureSpec), resolveSize(h, heightMeasureSpec));
        int W = getMeasuredWidth();
        for (int i = 0; i < getChildCount() && i < items.size(); i++) {
            RemoteItem it = items.get(i);
            int[] sz = sizeOf(it, W);
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(sz[0], MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(sz[1], MeasureSpec.EXACTLY));
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int W = r - l, H = b - t;
        for (int i = 0; i < getChildCount() && i < items.size(); i++) {
            RemoteItem it = items.get(i);
            View c = getChildAt(i);
            int cw = c.getMeasuredWidth(), ch = c.getMeasuredHeight();
            int cx = (int) (it.x * W), cy = (int) (it.y * H);
            int left = Math.max(0, Math.min(W - cw, cx - cw / 2));
            int top = Math.max(0, Math.min(H - ch, cy - ch / 2));
            c.layout(left, top, left + cw, top + ch);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int W = getWidth(), H = getHeight();
        int step = Ui.dp(getContext(), 22);
        for (int x = step; x < W; x += step) canvas.drawLine(x, 0, x, H, gridPaint);
        for (int y = step; y < H; y += step) canvas.drawLine(0, y, W, y, gridPaint);
        if (editMode) {
            int pad = Ui.dp(getContext(), 4);
            for (int i = 0; i < getChildCount(); i++) {
                View c = getChildAt(i);
                tmpRect.set(c.getLeft() - pad, c.getTop() - pad, c.getRight() + pad, c.getBottom() + pad);
                canvas.drawRoundRect(tmpRect, Ui.dp(getContext(), 10), Ui.dp(getContext(), 10), i == selected ? selPaint : borderPaint);
            }
        }
        super.onDraw(canvas);
    }

    // ===== 双指缩放控件 =====
    private float spanOf(MotionEvent ev) {
        float dx = ev.getX(0) - ev.getX(1), dy = ev.getY(0) - ev.getY(1);
        return (float) Math.hypot(dx, dy);
    }

    private void beginPinch(MotionEvent ev) {
        float mx = (ev.getX(0) + ev.getX(1)) / 2f, my = (ev.getY(0) + ev.getY(1)) / 2f;
        pinchIndex = -1;
        int extra = Ui.dp(getContext(), 24);
        for (int i = getChildCount() - 1; i >= 0; i--) {
            View c = getChildAt(i);
            if (mx >= c.getLeft() - extra && mx <= c.getRight() + extra
                    && my >= c.getTop() - extra && my <= c.getBottom() + extra) {
                pinchIndex = i;
                break;
            }
        }
        pinchStartSpan = Math.max(1f, spanOf(ev));
        if (pinchIndex >= 0 && pinchIndex < items.size()) {
            pinchStartSize = items.get(pinchIndex).size;
            selected = pinchIndex;
        }
        dragIndex = -1;
        moved = true;
    }

    private void updatePinch(MotionEvent ev) {
        if (pinchIndex < 0 || pinchIndex >= items.size()) return;
        float scale = spanOf(ev) / pinchStartSpan;
        int ns = Math.round(pinchStartSize * scale);
        ns = Math.max(40, Math.min(420, ns));
        RemoteItem it = items.get(pinchIndex);
        if (it.size != ns) {
            it.size = ns;
            requestLayout();
            invalidate();
        }
    }

    private void endPinch() {
        if (pinchIndex >= 0) {
            pinchIndex = -1;
            if (cb != null) cb.onLayoutChanged();
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        int a = ev.getActionMasked();
        if (a == MotionEvent.ACTION_POINTER_DOWN && ev.getPointerCount() >= 2) {
            // 双指按下：拦截给 PanelView 做缩放（编辑/使用模式都支持）
            if (pinchIndex < 0) beginPinch(ev);
            return true;
        }
        if (!editMode) return false;
        return a == MotionEvent.ACTION_DOWN;
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (!editMode) {
            if (pinchIndex >= 0 || action == MotionEvent.ACTION_POINTER_DOWN) {
                switch (action) {
                    case MotionEvent.ACTION_POINTER_DOWN:
                        if (ev.getPointerCount() >= 2 && pinchIndex < 0) beginPinch(ev);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        updatePinch(ev);
                        return true;
                    case MotionEvent.ACTION_POINTER_UP:
                        if (ev.getPointerCount() <= 2) endPinch();
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        endPinch();
                        return true;
                    default:
                        return true;
                }
            }
            return super.onTouchEvent(ev);
        }
        // ===== 编辑模式 =====
        if (action == MotionEvent.ACTION_POINTER_DOWN) {
            if (ev.getPointerCount() >= 2 && pinchIndex < 0) beginPinch(ev);
            return true;
        }
        if (action == MotionEvent.ACTION_POINTER_UP) {
            if (pinchIndex >= 0 && ev.getPointerCount() <= 2) endPinch();
            moved = true;
            return true;
        }
        if (action == MotionEvent.ACTION_MOVE && pinchIndex >= 0) {
            updatePinch(ev);
            return true;
        }
        if (action == MotionEvent.ACTION_DOWN) {
            float x = ev.getX(), y = ev.getY();
            int extra = Ui.dp(getContext(), 8);
            dragIndex = -1;
            for (int i = getChildCount() - 1; i >= 0; i--) {
                View c = getChildAt(i);
                if (x >= c.getLeft() - extra && x <= c.getRight() + extra
                        && y >= c.getTop() - extra && y <= c.getBottom() + extra) {
                    dragIndex = i;
                    break;
                }
            }
            selected = dragIndex;
            moved = false;
            if (dragIndex >= 0) {
                downX = x;
                downY = y;
                startX = items.get(dragIndex).x;
                startY = items.get(dragIndex).y;
            }
            invalidate();
            return true;
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (pinchIndex < 0 && dragIndex >= 0 && dragIndex < items.size()) {
                float dx = ev.getX() - downX, dy = ev.getY() - downY;
                if (Math.hypot(dx, dy) > Ui.dp(getContext(), 6)) moved = true;
                if (moved && getWidth() > 0 && getHeight() > 0) {
                    RemoteItem it = items.get(dragIndex);
                    it.x = clamp(startX + dx / getWidth(), 0.04f, 0.96f);
                    it.y = clamp(startY + dy / getHeight(), 0.04f, 0.96f);
                    requestLayout();
                    invalidate();
                }
            }
            return true;
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (pinchIndex >= 0) {
                endPinch();
                dragIndex = -1;
                moved = false;
                return true;
            }
            int idx = dragIndex;
            boolean wasMoved = moved;
            dragIndex = -1;
            moved = false;
            if (action == MotionEvent.ACTION_UP && idx >= 0) {
                if (!wasMoved) {
                    if (cb != null) cb.onEditItem(idx);
                } else if (cb != null) {
                    cb.onLayoutChanged();
                }
            }
            return true;
        }
        return true;
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
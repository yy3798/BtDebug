package com.gitee.luodeyu.btdbg;

import android.bluetooth.BluetoothDevice;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 低功耗蓝牙 BLE 调试页 */
public class BlePage extends LinearLayout implements BleClient.Listener {
    private final MainActivity act;
    private final StreamText streamText = new StreamText();
    private final RxAssembler rxAsm = new RxAssembler(new RxAssembler.Sink() {
        @Override
        public void onLine(final byte[] data, final String text) {
            act.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    String tail = (text != null && !text.isEmpty() && text.length() <= 160) ? "  \"" + text + "\"" : "";
                    appendLog("RX ←", "[" + data.length + "字节] " + Ui.hex(data) + tail, Ui.OK);
                    act.dispatchRx(data, text);
                }
            });
        }
    });
    private final BleClient ble;
    private final TextView status;
    private final TextView scanBtn;
    private final LinearLayout deviceBox;
    private final LinearLayout charsBox;
    private final ScrollView logScroll;
    private final TextView logView;
    private final EditText input;
    private final CheckBox hex;
    private final TextView selInfo;

    private final Map<String, DevEntry> devices = new LinkedHashMap<>();
    private final List<BleClient.BleChar> chars = new ArrayList<>();
    private BleClient.BleChar selected;
    private boolean scanning = false;

    static class DevEntry {
        BluetoothDevice d;
        String name;
        int rssi;
    }

    public BlePage(MainActivity a, BleClient ble) {
        super(a);
        act = a;
        this.ble = ble;
        setOrientation(VERTICAL);
        setBackgroundColor(Ui.BG);
        setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 10));

        // 标题
        LinearLayout head = new LinearLayout(a);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Ui.text(a, "低功耗蓝牙 BLE", 20, Ui.TEXT, true), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        status = Ui.text(a, "未连接", 12, Ui.SUB, true);
        status.setPadding(Ui.dp(a, 10), Ui.dp(a, 5), Ui.dp(a, 10), Ui.dp(a, 5));
        status.setBackground(Ui.round(Ui.CARD2, 20, a));
        head.addView(status);
        addView(head);
        addView(Ui.space(a, 10));

        // 按钮
        LinearLayout ops = new LinearLayout(a);
        ops.setOrientation(HORIZONTAL);
        scanBtn = Ui.button(a, "扫描设备", 0xFF0E7490, 0xFFE6FBFF, 13);
        TextView discBtn = Ui.button(a, "断开", 0xFF3B1F2B, Ui.DANGER, 13);
        TextView clearBtn = Ui.button(a, "清空日志", Ui.CARD2, Ui.SUB, 13);
        ops.addView(scanBtn);
        ops.addView(Ui.hspace(a, 8));
        ops.addView(discBtn);
        ops.addView(Ui.hspace(a, 8));
        ops.addView(clearBtn);
        addView(ops);
        addView(Ui.space(a, 8));

        // 设备列表
        ScrollView devScroll = new ScrollView(a);
        devScroll.setBackground(Ui.round(Ui.CARD, 14, a));
        deviceBox = new LinearLayout(a);
        deviceBox.setOrientation(VERTICAL);
        deviceBox.setPadding(Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8));
        devScroll.addView(deviceBox, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(devScroll, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dp(a, 126)));
        TextView emptyDev = Ui.text(a, "点击「扫描设备」查找附近的 BLE 设备", 12, Ui.SUB, false);
        emptyDev.setGravity(Gravity.CENTER);
        emptyDev.setPadding(0, Ui.dp(a, 14), 0, Ui.dp(a, 14));
        deviceBox.addView(emptyDev, Ui.lpMatchWrap());
        addView(Ui.space(a, 8));

        // 特征区标题
        LinearLayout chHead = new LinearLayout(a);
        chHead.setOrientation(HORIZONTAL);
        chHead.setGravity(Gravity.CENTER_VERTICAL);
        chHead.addView(Ui.text(a, "服务 / 特征", 13, Ui.SUB, true), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        selInfo = Ui.text(a, "未选择写入特征", 11, Ui.PURPLE, false);
        chHead.addView(selInfo);
        addView(chHead);
        addView(Ui.space(a, 6));

        // 特征列表（同时包含日志）
        ScrollView mid = new ScrollView(a);
        mid.setBackground(Ui.round(Ui.CARD, 14, a));
        LinearLayout midBox = new LinearLayout(a);
        midBox.setOrientation(VERTICAL);
        midBox.setPadding(Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8));
        charsBox = new LinearLayout(a);
        charsBox.setOrientation(VERTICAL);
        midBox.addView(charsBox, Ui.lpMatchWrap());
        TextView logTitle = Ui.text(a, "收发日志", 12, Ui.SUB, true);
        logTitle.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 4));
        midBox.addView(logTitle);
        logView = new TextView(a);
        logView.setTextSize(11);
        logView.setTextColor(Ui.TEXT);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setTextIsSelectable(true);
        midBox.addView(logView, Ui.lpMatchWrap());
        mid.addView(midBox, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(mid, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        logScroll = mid;
        addView(Ui.space(a, 8));

        // 发送区
        LinearLayout sendRow = new LinearLayout(a);
        sendRow.setOrientation(HORIZONTAL);
        sendRow.setGravity(Gravity.CENTER_VERTICAL);
        input = Ui.edit(a, "向选中的特征写入数据…", 14);
        hex = Ui.check(a, "HEX");
        TextView sendBtn = Ui.button(a, "写入", 0xFF0E7490, 0xFFE6FBFF, 14);
        sendRow.addView(input, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        sendRow.addView(Ui.hspace(a, 6));
        sendRow.addView(hex);
        sendRow.addView(Ui.hspace(a, 4));
        sendRow.addView(sendBtn);
        addView(sendRow);

        scanBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (scanning) {
                    ble.stopScan();
                    return;
                }
                if (!BtClassic.granted(act)) {
                    act.requestPerms();
                    return;
                }
                if (!ble.isEnabled()) {
                    act.enableBluetooth();
                    return;
                }
                devices.clear();
                rebuildDevices();
                ble.startScan();
            }
        });
        discBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                ble.disconnect();
                chars.clear();
                selected = null;
                rebuildChars();
                updateSelInfo();
            }
        });
        clearBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                logView.setText("");
            }
        });
        sendBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                doSend();
            }
        });

        ble.setListener(this);
        updateSelInfo();
    }

    public BleClient.BleChar getSelectedChar() {
        return selected;
    }

    public void destroy() {
        ble.disconnect();
    }

    private void doSend() {
        if (selected == null) {
            act.toast("请先在上方列表点选一个可写特征");
            return;
        }
        String s = input.getText().toString();
        if (s.isEmpty()) {
            act.toast("请输入要写入的内容");
            return;
        }
        byte[] data;
        if (hex.isChecked()) {
            data = PanelView.parseHex(s);
            if (data == null) {
                act.toast("HEX 格式不正确，示例：01 02 0A");
                return;
            }
        } else {
            data = s.getBytes(StandardCharsets.UTF_8);
        }
        if (!ble.isConnected()) {
            act.toast("BLE 未连接");
            return;
        }
        if (ble.send(selected, data)) {
            act.logTx(Ui.hex(data), false);
        } else {
            act.toast("写入失败");
            appendLog("错误", "写入失败，特征可能不支持写入", Ui.DANGER);
        }
    }

    private void rebuildDevices() {
        deviceBox.removeAllViews();
        if (devices.isEmpty()) {
            TextView tv = Ui.text(act, "未发现设备，点击「扫描设备」开始搜索", 12, Ui.SUB, false);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(0, Ui.dp(act, 14), 0, Ui.dp(act, 14));
            deviceBox.addView(tv, Ui.lpMatchWrap());
            return;
        }
        int count = 0;
        for (final DevEntry en : devices.values()) {
            if (count++ >= 40) break;
            TextView row = new TextView(act);
            row.setTextSize(13);
            row.setTextColor(Ui.TEXT);
            row.setPadding(Ui.dp(act, 12), Ui.dp(act, 10), Ui.dp(act, 12), Ui.dp(act, 10));
            row.setBackground(Ui.roundStroke(Ui.CARD2, 10, 0xFF24365A, 1, act));
            String mac;
            try {
                mac = en.d.getAddress();
            } catch (Exception e) {
                mac = "??";
            }
            SpannableStringBuilder sb = new SpannableStringBuilder();
            sb.append(en.name).append("  ");
            int st = sb.length();
            sb.append(mac).append("  RSSI ").append(String.valueOf(en.rssi));
            sb.setSpan(new ForegroundColorSpan(en.rssi > -70 ? Ui.OK : Ui.WARN), st, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            row.setText(sb);
            LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(act, 5);
            deviceBox.addView(row, lp);
            final BluetoothDevice dev = en.d;
            row.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    ble.connect(dev);
                }
            });
        }
    }

    private static String shortUuid(String uuid) {
        if (uuid == null) return "?";
        String u = uuid.toLowerCase(Locale.US);
        if (u.startsWith("0000") && u.endsWith("-0000-1000-8000-00805f9b34fb")) {
            return "0x" + u.substring(4, 8).toUpperCase(Locale.US);
        }
        if (u.length() > 8) return u.substring(0, 8) + "…";
        return u;
    }

    private void rebuildChars() {
        charsBox.removeAllViews();
        if (chars.isEmpty()) {
            TextView tv = Ui.text(act, "连接设备后自动列出服务与特征", 12, Ui.SUB, false);
            tv.setPadding(0, Ui.dp(act, 6), 0, Ui.dp(act, 6));
            charsBox.addView(tv, Ui.lpMatchWrap());
            return;
        }
        for (final BleClient.BleChar bc : chars) {
            final boolean isSel = bc == selected;
            LinearLayout card = new LinearLayout(act);
            card.setOrientation(VERTICAL);
            card.setPadding(Ui.dp(act, 10), Ui.dp(act, 8), Ui.dp(act, 10), Ui.dp(act, 8));
            card.setBackground(Ui.roundStroke(isSel ? 0xFF132E44 : Ui.CARD2, 10, isSel ? Ui.ACCENT : 0xFF24365A, isSel ? 1.5f : 1f, act));

            TextView t1 = Ui.text(act, "特征 " + shortUuid(bc.uuid) + "   属性: " + bc.propText() + (bc.notifying ? "   ● 已订阅" : ""), 13, isSel ? Ui.ACCENT : Ui.TEXT, true);
            card.addView(t1, Ui.lpMatchWrap());
            TextView t2 = Ui.text(act, "服务 " + shortUuid(bc.serviceUuid) + "   " + bc.uuid, 10, Ui.SUB, false);
            card.addView(t2, Ui.lpMatchWrap());

            LinearLayout btns = new LinearLayout(act);
            btns.setOrientation(HORIZONTAL);
            btns.setPadding(0, Ui.dp(act, 6), 0, 0);
            if (bc.canRead()) {
                TextView b = Ui.button(act, "读取", Ui.CARD2, Ui.ACCENT, 12);
                b.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        ble.read(bc);
                    }
                });
                btns.addView(b);
                btns.addView(Ui.hspace(act, 6));
            }
            if (bc.canNotify()) {
                TextView b = Ui.button(act, bc.notifying ? "取消订阅" : "订阅通知", bc.notifying ? 0xFF3B2F1A : 0xFF113B33, bc.notifying ? Ui.WARN : Ui.OK, 12);
                b.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        ble.setNotify(bc, !bc.notifying);
                    }
                });
                btns.addView(b);
                btns.addView(Ui.hspace(act, 6));
            }
            if (bc.canWrite()) {
                TextView b = Ui.button(act, isSel ? "✓ 已选为写入目标" : "选为写入目标", isSel ? 0xFF0E7490 : Ui.CARD2, isSel ? 0xFFE6FBFF : Ui.TEXT, 12);
                b.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        selected = bc;
                        updateSelInfo();
                        rebuildChars();
                    }
                });
                btns.addView(b);
            }
            if (btns.getChildCount() > 0) card.addView(btns, Ui.lpMatchWrap());
            LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(act, 6);
            charsBox.addView(card, lp);
        }
    }

    private void updateSelInfo() {
        selInfo.setText(selected == null ? "未选择写入特征" : "写入目标: " + shortUuid(selected.uuid));
    }

    public void appendLog(String prefix, String msg, int color) {
        if (logView == null) return;
        SpannableStringBuilder sb = new SpannableStringBuilder();
        sb.append(Ui.time()).append(' ');
        int s = sb.length();
        sb.append(prefix).append(' ');
        sb.setSpan(new ForegroundColorSpan(color), s, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        Ui.appendStyled(sb, msg);
        sb.append('\n');
        if (logView.length() > 40000) logView.setText("");
        logView.append(sb);
        logScroll.post(new Runnable() {
            @Override
            public void run() {
                logScroll.fullScroll(View.FOCUS_DOWN);
            }
        });
    }

    // ===== BleClient.Listener =====
    @Override
    public void onBleState(String msg, boolean connected) {
        if (!connected) {
            rxAsm.flush();
            rxAsm.reset();
            streamText.reset();
        }
        status.setText(connected ? "已连接" : "未连接");
        status.setTextColor(connected ? Ui.OK : Ui.SUB);
        status.setBackground(Ui.round(connected ? 0xFF10362B : Ui.CARD2, 20, act));
        appendLog("状态", msg, connected ? Ui.OK : Ui.WARN);
        if (!connected) {
            if (chars.size() > 0) {
                chars.clear();
                selected = null;
                rebuildChars();
                updateSelInfo();
            }
        }
        act.onLinkChanged();
    }

    @Override
    public void onBleDevice(BluetoothDevice d, String name, int rssi) {
        String mac;
        try {
            mac = d.getAddress();
        } catch (Exception e) {
            mac = "";
        }
        DevEntry en = devices.get(mac);
        if (en == null) {
            en = new DevEntry();
            en.d = d;
            devices.put(mac, en);
        }
        en.name = name;
        en.rssi = rssi;
        rebuildDevices();
    }

    @Override
    public void onBleScan(boolean isScanning) {
        scanning = isScanning;
        scanBtn.setText(isScanning ? "停止扫描" : "扫描设备");
        appendLog("系统", isScanning ? "开始扫描 BLE 设备…" : "扫描已停止", Ui.SUB);
    }

    @Override
    public void onBleServices(List<BleClient.BleChar> list) {
        chars.clear();
        if (list != null) chars.addAll(list);
        selected = null;
        for (BleClient.BleChar c : chars) {
            if (c.canWrite() && c.canNotify()) {
                selected = c;
                break;
            }
        }
        if (selected == null) {
            for (BleClient.BleChar c : chars) {
                if (c.canWrite()) {
                    selected = c;
                    break;
                }
            }
        }
        rebuildChars();
        updateSelInfo();
        appendLog("系统", "发现 " + chars.size() + " 个特征" + (selected != null ? "，已自动选中可写特征 " + shortUuid(selected.uuid) : ""), Ui.SUB);
    }

    @Override
    public void onBleData(BleClient.BleChar c, final byte[] data, boolean fromNotify) {
        if (data == null || data.length == 0) return;
        final String t = streamText.feed(data);
        // 与经典蓝牙一样：按行合并（BLE 一包 20 字节，一句话常被拆成多包）
        rxAsm.feed(data, t);
    }

    @Override
    public void onBleWrite(BleClient.BleChar c, boolean ok) {
        if (!ok) appendLog("错误", "写入失败（特征可能不支持写入或已断开）", Ui.DANGER);
    }

    @Override
    public void onBleNotify(BleClient.BleChar c, boolean on) {
        appendLog("系统", (on ? "已订阅通知 " : "已取消订阅 ") + (c != null ? shortUuid(c.uuid) : ""), on ? Ui.OK : Ui.WARN);
        rebuildChars();
    }
}
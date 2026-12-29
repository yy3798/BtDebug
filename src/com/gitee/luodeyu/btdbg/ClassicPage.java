package com.gitee.luodeyu.btdbg;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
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
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** 经典蓝牙（SPP）调试页 */
public class ClassicPage extends LinearLayout implements BtClassic.Listener {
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
    private final BtClassic bt;
    private final TextView status;
    private final LinearLayout deviceBox;
    private final TextView logView;
    private final ScrollView logScroll;
    private final EditText input;
    private final CheckBox hex;
    private final TextView scanBtn;
    private final Map<String, BluetoothDevice> devices = new LinkedHashMap<>();
    private final Map<String, Boolean> pairedMap = new LinkedHashMap<>();
    private boolean scanning = false;
    private boolean receiverRegistered = false;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String a = intent.getAction();
            if (BluetoothDevice.ACTION_FOUND.equals(a)) {
                BluetoothDevice d;
                try {
                    d = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                } catch (Exception e) {
                    d = null;
                }
                if (d != null) addDevice(d, false);
            } else if (BluetoothAdapter.ACTION_DISCOVERY_FINISHED.equals(a)) {
                scanning = false;
                scanBtn.setText("搜索附近");
                appendLog("系统", "附近设备搜索完成", Ui.SUB);
            } else if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(a)) {
                int st = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1);
                if (st == BluetoothAdapter.STATE_ON) {
                    appendLog("系统", "蓝牙已开启", Ui.OK);
                    refreshPaired();
                } else if (st == BluetoothAdapter.STATE_OFF) {
                    appendLog("系统", "蓝牙已关闭", Ui.WARN);
                }
            }
        }
    };

    public ClassicPage(MainActivity a, BtClassic bt) {
        super(a);
        act = a;
        this.bt = bt;
        setOrientation(VERTICAL);
        setBackgroundColor(Ui.BG);
        setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 10));

        // 标题行
        LinearLayout head = new LinearLayout(a);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(a, "经典蓝牙 SPP", 20, Ui.TEXT, true);
        head.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        status = Ui.text(a, "未连接", 12, Ui.SUB, true);
        status.setPadding(Ui.dp(a, 10), Ui.dp(a, 5), Ui.dp(a, 10), Ui.dp(a, 5));
        status.setBackground(Ui.round(Ui.CARD2, 20, a));
        head.addView(status);
        addView(head);
        addView(Ui.space(a, 10));

        // 操作按钮行
        LinearLayout ops = new LinearLayout(a);
        ops.setOrientation(HORIZONTAL);
        TextView refreshBtn = Ui.button(a, "刷新设备", Ui.CARD2, Ui.ACCENT, 13);
        scanBtn = Ui.button(a, "搜索附近", 0xFF0E7490, 0xFFE6FBFF, 13);
        TextView discBtn = Ui.button(a, "断开", 0xFF3B1F2B, Ui.DANGER, 13);
        ops.addView(refreshBtn);
        ops.addView(Ui.hspace(a, 8));
        ops.addView(scanBtn);
        ops.addView(Ui.hspace(a, 8));
        ops.addView(discBtn);
        addView(ops);
        addView(Ui.space(a, 8));

        // 设备列表
        ScrollView devScroll = new ScrollView(a);
        devScroll.setBackground(Ui.round(Ui.CARD, 14, a));
        deviceBox = new LinearLayout(a);
        deviceBox.setOrientation(VERTICAL);
        deviceBox.setPadding(Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8));
        devScroll.addView(deviceBox, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        LayoutParams dslp = new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dp(a, 148));
        addView(devScroll, dslp);
        addView(Ui.space(a, 8));

        // 日志标题行
        LinearLayout logHead = new LinearLayout(a);
        logHead.setOrientation(HORIZONTAL);
        logHead.setGravity(Gravity.CENTER_VERTICAL);
        logHead.addView(Ui.text(a, "收发日志", 13, Ui.SUB, true), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        TextView clearBtn = Ui.button(a, "清空日志", Ui.CARD2, Ui.SUB, 12);
        logHead.addView(clearBtn);
        addView(logHead);
        addView(Ui.space(a, 6));

        // 日志区
        logScroll = new ScrollView(a);
        logScroll.setBackground(Ui.round(Ui.CARD, 14, a));
        logScroll.setPadding(Ui.dp(a, 10), Ui.dp(a, 8), Ui.dp(a, 10), Ui.dp(a, 8));
        logView = new TextView(a);
        logView.setTextSize(11);
        logView.setTextColor(Ui.TEXT);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setLineSpacing(0, 1.2f);
        logView.setTextIsSelectable(true);
        logScroll.addView(logView, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(logScroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        addView(Ui.space(a, 8));

        // 发送区
        LinearLayout sendRow = new LinearLayout(a);
        sendRow.setOrientation(HORIZONTAL);
        sendRow.setGravity(Gravity.CENTER_VERTICAL);
        input = Ui.edit(a, "输入要发送的内容，例如 hello 或 01 02 0A", 14);
        hex = Ui.check(a, "HEX");
        TextView sendBtn = Ui.button(a, "发送", 0xFF0E7490, 0xFFE6FBFF, 14);
        sendRow.addView(input, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        sendRow.addView(Ui.hspace(a, 6));
        sendRow.addView(hex);
        sendRow.addView(Ui.hspace(a, 4));
        sendRow.addView(sendBtn);
        addView(sendRow);

        refreshBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                refreshPaired();
            }
        });
        scanBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!bt.granted(act)) {
                    act.requestPerms();
                    return;
                }
                if (bt.getAdapter() == null) {
                    act.toast("本机不支持蓝牙");
                    return;
                }
                if (!bt.isEnabled()) {
                    act.enableBluetooth();
                    return;
                }
                if (scanning) {
                    bt.stopDiscovery();
                    return;
                }
                devices.clear();
                pairedMap.clear();
                loadPaired();
                scanning = true;
                scanBtn.setText("停止搜索");
                boolean ok = bt.startDiscovery();
                if (!ok) {
                    scanning = false;
                    scanBtn.setText("搜索附近");
                    appendLog("错误", "无法开始搜索，请检查蓝牙权限", Ui.DANGER);
                } else {
                    appendLog("系统", "正在搜索附近经典蓝牙设备…", Ui.SUB);
                }
            }
        });
        discBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                bt.disconnect();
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

        bt.setListener(this);
        registerReceiver();
        refreshPaired();
        appendLog("系统", "就绪：连接设备后即可收发数据", Ui.SUB);
    }

    private void registerReceiver() {
        if (receiverRegistered) return;
        IntentFilter f = new IntentFilter();
        f.addAction(BluetoothDevice.ACTION_FOUND);
        f.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED);
        f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        try {
            try {
                act.registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED);
            } catch (Exception e) {
                act.registerReceiver(receiver, f);
            }
            receiverRegistered = true;
        } catch (Exception ignored) {
        }
    }

    public void destroy() {
        if (receiverRegistered) {
            try {
                act.unregisterReceiver(receiver);
            } catch (Exception ignored) {
            }
            receiverRegistered = false;
        }
        bt.stopDiscovery();
        bt.disconnect();
    }

    private void doSend() {
        String s = input.getText().toString();
        if (s.isEmpty()) {
            act.toast("请输入要发送的内容");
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
        if (!bt.isConnected()) {
            act.toast("经典蓝牙未连接");
            appendLog("错误", "发送失败：经典蓝牙未连接", Ui.DANGER);
            return;
        }
        if (bt.send(data)) {
            act.logTx(Ui.hex(data), true);
        } else {
            act.toast("发送失败");
        }
    }

    private void addDevice(BluetoothDevice d, boolean paired) {
        String mac = d.getAddress();
        devices.put(mac, d);
        pairedMap.put(mac, paired);
        rebuildList();
    }

    private void loadPaired() {
        Set<BluetoothDevice> bonded = bt.getBondedDevices();
        if (bonded != null) {
            for (BluetoothDevice d : bonded) {
                devices.put(d.getAddress(), d);
                pairedMap.put(d.getAddress(), true);
            }
            rebuildList();
        }
    }

    public void refreshPaired() {
        if (!bt.granted(act)) {
            rebuildList();
            return;
        }
        devices.clear();
        pairedMap.clear();
        loadPaired();
        rebuildList();
    }

    private void rebuildList() {
        deviceBox.removeAllViews();
        if (devices.isEmpty()) {
            TextView tv = Ui.text(act, bt.granted(act) ? "暂无设备：点击「搜索附近」查找，或先在系统设置里配对一个蓝牙设备" : "请先授予蓝牙权限（点击右上角「搜索附近」会弹出授权）", 12, Ui.SUB, false);
            tv.setPadding(Ui.dp(act, 8), Ui.dp(act, 16), Ui.dp(act, 8), Ui.dp(act, 16));
            tv.setGravity(Gravity.CENTER);
            deviceBox.addView(tv, Ui.lpMatchWrap());
            return;
        }
        for (final Map.Entry<String, BluetoothDevice> en : devices.entrySet()) {
            final BluetoothDevice d = en.getValue();
            String mac = en.getKey();
            boolean paired = Boolean.TRUE.equals(pairedMap.get(mac));
            TextView row = new TextView(act);
            row.setTextSize(13);
            row.setTextColor(Ui.TEXT);
            row.setPadding(Ui.dp(act, 12), Ui.dp(act, 10), Ui.dp(act, 12), Ui.dp(act, 10));
            row.setBackground(Ui.roundStroke(Ui.CARD2, 10, 0xFF24365A, 1, act));
            String name = BtClassic.safeName(d);
            SpannableStringBuilder sb = new SpannableStringBuilder();
            sb.append(name).append("  ");
            int st = sb.length();
            sb.append(mac).append(paired ? "  [已配对]" : "  [附近]");
            sb.setSpan(new ForegroundColorSpan(paired ? Ui.OK : Ui.WARN), st, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            row.setText(sb);
            LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(act, 5);
            deviceBox.addView(row, lp);
            row.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    bt.stopDiscovery();
                    scanning = false;
                    scanBtn.setText("搜索附近");
                    bt.connect(d);
                }
            });
        }
    }

    @Override
    public void onClassicState(String msg, boolean connected, String deviceName) {
        if (!connected) {
            rxAsm.flush();
            rxAsm.reset();
            streamText.reset();
        }
        status.setText(connected ? "已连接" : "未连接");
        status.setTextColor(connected ? Ui.OK : Ui.SUB);
        status.setBackground(Ui.round(connected ? 0xFF10362B : Ui.CARD2, 20, act));
        appendLog("状态", msg, connected ? Ui.OK : Ui.WARN);
        act.onLinkChanged();
    }

    @Override
    public void onClassicData(byte[] data) {
        if (data == null || data.length == 0) return;
        // 流式解码（拼被截断的汉字）→ 按行合并（一行中文被拆成多包时合成一条显示）
        rxAsm.feed(data, streamText.feed(data));
    }

    @Override
    public void onClassicLog(String msg, int kind) {
        appendLog("系统", msg, Ui.SUB);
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
        if (logView.length() > 60000) logView.setText("");
        logView.append(sb);
        logScroll.post(new Runnable() {
            @Override
            public void run() {
                logScroll.fullScroll(View.FOCUS_DOWN);
            }
        });
    }
}
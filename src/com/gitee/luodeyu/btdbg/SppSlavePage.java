package com.gitee.luodeyu.btdbg;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** SPP 从机（经典蓝牙）：手机作为经典蓝牙 SPP 从设备，等待主机（单片机 / 另一台手机）连接，连接后双向收发，支持 HEX/ASCII、定时发送 */
public class SppSlavePage extends LinearLayout {
    private static final UUID SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    private final MainActivity act;
    private final TextView state;
    private final LogBoxView log;
    private final EditText input;
    private final CheckBox hexCb;
    private final CheckBox timerCb;
    private final EditText timerMsEt;
    private final TextView startBtn;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile boolean running = false;
    private BluetoothServerSocket server;
    private BluetoothSocket client;
    private OutputStream out;
    private boolean timerRunning = false;

    private final Runnable timerTick = new Runnable() {
        @Override
        public void run() {
            if (!timerRunning || !timerCb.isChecked()) return;
            if (out != null && !input.getText().toString().isEmpty()) sendCurrent();
            int ms = parseInterval(timerMsEt.getText().toString(), 1000);
            ui.postDelayed(this, ms);
        }
    };

    public SppSlavePage(MainActivity a) {
        super(a);
        act = a;
        setOrientation(VERTICAL);
        setBackgroundColor(Ui.BG);
        int p = Ui.dp(a, 14);
        setPadding(p, Ui.dp(a, 10), p, Ui.dp(a, 10));

        // 顶栏
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = Ui.button(a, "‹ 返回", Ui.CARD2, Ui.TEXT, 13);
        bar.addView(back);
        bar.addView(Ui.hspace(a, 10));
        bar.addView(Ui.text(a, "SPP 从机", 19, Ui.TEXT, true), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        state = Ui.text(a, "未启动", 11, Ui.SUB, true);
        state.setPadding(Ui.dp(a, 9), Ui.dp(a, 5), Ui.dp(a, 9), Ui.dp(a, 5));
        state.setBackground(Ui.round(Ui.CARD2, 20, a));
        bar.addView(state);
        addView(bar);
        addView(Ui.space(a, 8));

        // 按钮行
        LinearLayout row1 = new LinearLayout(a);
        row1.setOrientation(HORIZONTAL);
        startBtn = Ui.button(a, "启动从机", 0xFF0E7490, 0xFFE6FBFF, 13);
        TextView stopBtn = Ui.button(a, "停止", 0xFF3B1F2B, Ui.DANGER, 13);
        TextView discBtn = Ui.button(a, "允许被发现", Ui.CARD2, Ui.ACCENT, 13);
        row1.addView(startBtn);
        row1.addView(Ui.hspace(a, 6));
        row1.addView(stopBtn);
        row1.addView(Ui.hspace(a, 6));
        row1.addView(discBtn);
        addView(row1);
        addView(Ui.space(a, 4));

        TextView tip = Ui.text(a, "手机当经典蓝牙从设备：点「启动从机」后，另一台手机或单片机（HC-05 主机模式等）搜索并连接本机即可。首次使用建议先点「允许被发现 300s」。", 11, Ui.SUB, false);
        tip.setPadding(0, Ui.dp(a, 2), 0, Ui.dp(a, 6));
        addView(tip, Ui.lpMatchWrap());

        // 日志
        log = new LogBoxView(a);
        log.setMaxLinesKeep(300);
        addView(log, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        addView(Ui.space(a, 8));

        // 输入 + 发送
        LinearLayout row2 = new LinearLayout(a);
        row2.setOrientation(HORIZONTAL);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        input = Ui.edit(a, "要发送的内容，如 hello 或 57 0A", 14);
        row2.addView(input, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        row2.addView(Ui.hspace(a, 8));
        hexCb = Ui.check(a, "HEX");
        row2.addView(hexCb);
        row2.addView(Ui.hspace(a, 4));
        TextView sendBtn = Ui.button(a, "发送", 0xFF0E7490, 0xFFE6FBFF, 13);
        row2.addView(sendBtn);
        addView(row2);
        addView(Ui.space(a, 6));

        // 定时发送
        LinearLayout row3 = new LinearLayout(a);
        row3.setOrientation(HORIZONTAL);
        row3.setGravity(Gravity.CENTER_VERTICAL);
        timerCb = Ui.check(a, "定时发送（循环发上面输入框内容）");
        timerCb.setTextSize(11);
        timerCb.setPadding(0, 0, 0, 0);
        row3.addView(timerCb, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        row3.addView(Ui.hspace(a, 6));
        timerMsEt = Ui.edit(a, "1000", 13);
        timerMsEt.setText("1000");
        row3.addView(timerMsEt, new LayoutParams(Ui.dp(a, 84), LayoutParams.WRAP_CONTENT));
        row3.addView(Ui.hspace(a, 6));
        row3.addView(Ui.text(a, "ms", 12, Ui.SUB, false));
        addView(row3);

        back.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                act.closeTop();
            }
        });
        startBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                startServer();
            }
        });
        stopBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                stopServer("已停止监听");
            }
        });
        discBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent it = new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);
                    it.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300);
                    act.startActivityForResult(it, 102);
                    log.addLine("系统", "已请求开启蓝牙可被发现（约 300 秒）", Ui.SUB);
                } catch (Exception e) {
                    act.toast("无法开启可被发现，请在系统蓝牙设置中手动开启");
                }
            }
        });
        sendBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                sendCurrent();
            }
        });
        timerCb.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton b, boolean on) {
                ui.removeCallbacks(timerTick);
                timerRunning = on;
                if (on) {
                    log.addLine("系统", "定时发送已开启，间隔 " + parseInterval(timerMsEt.getText().toString(), 1000) + " ms", Ui.SUB);
                    ui.postDelayed(timerTick, parseInterval(timerMsEt.getText().toString(), 1000));
                } else {
                    log.addLine("系统", "定时发送已关闭", Ui.SUB);
                }
            }
        });
    }

    private static int parseInterval(String s, int def) {
        try {
            int v = Integer.parseInt(s.trim());
            return Math.max(50, Math.min(600000, v));
        } catch (Exception e) {
            return def;
        }
    }

    private void setState(final String s, final int color) {
        ui.post(new Runnable() {
            @Override
            public void run() {
                state.setText(s);
                state.setTextColor(color);
                state.setBackground(Ui.round(color == Ui.OK ? 0xFF10362B : (color == Ui.WARN ? 0xFF3B2F12 : Ui.CARD2), 20, act));
            }
        });
    }

    private void startServer() {
        if (running) {
            act.toast("已经在监听中");
            return;
        }
        BluetoothAdapter ad = BluetoothAdapter.getDefaultAdapter();
        if (ad == null) {
            act.toast("本机不支持经典蓝牙");
            return;
        }
        if (!ad.isEnabled()) {
            act.enableBluetooth();
            return;
        }
        if (!BtClassic.granted(act)) {
            act.requestPerms();
            act.toast("请先授予蓝牙权限");
            return;
        }
        running = true;
        setState("等待主机连接…", Ui.WARN);
        log.addLine("系统", "开始监听 SPP 服务  UUID=" + SPP_UUID, Ui.SUB);
        final BluetoothAdapter adapter = ad;
        new Thread(new Runnable() {
            @Override
            public void run() {
                acceptLoop(adapter);
            }
        }).start();
    }

    private void acceptLoop(BluetoothAdapter ad) {
        try {
            try {
                if (server != null) server.close();
            } catch (Exception ignored) {
            }
            server = ad.listenUsingRfcommWithServiceRecord("BTDebugSPP", SPP_UUID);
            while (running) {
                BluetoothSocket s = server.accept();
                if (s == null) break;
                closeClient();
                client = s;
                out = s.getOutputStream();
                String name = "";
                try {
                    name = BtClassic.safeName(s.getRemoteDevice());
                } catch (Exception ignored) {
                }
                final String nm = name;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        log.addLine("状态", "主机已连接：" + nm + "（可开始收发）", Ui.OK);
                    }
                });
                setState("已连接：" + nm, Ui.OK);
                readLoop(s);
                if (!running) break;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        log.addLine("状态", "主机已断开，继续等待连接…", Ui.WARN);
                    }
                });
                setState("等待主机连接…", Ui.WARN);
            }
        } catch (final Exception e) {
            if (running) {
                final String msg = e.getMessage() == null ? e.toString() : e.getMessage();
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        log.addLine("错误", "监听失败/中断：" + msg, Ui.DANGER);
                    }
                });
                setState("监听已中断", Ui.DANGER);
            }
        }
    }

    private void readLoop(BluetoothSocket s) {
        final StreamText dec = new StreamText();
        // 按行合并：一句中文被拆成多包时，拼成完整一行再显示
        final RxAssembler asm = new RxAssembler(new RxAssembler.Sink() {
            @Override
            public void onLine(final byte[] data, final String text) {
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        String tail = (text != null && !text.isEmpty() && text.length() <= 160) ? "  \"" + text + "\"" : "";
                        log.addLine("RX ←", "[" + data.length + "字节] " + Ui.hex(data) + tail, Ui.OK);
                    }
                });
                act.dispatchRx(data, text);
            }
        });
        try {
            InputStream in = s.getInputStream();
            byte[] buf = new byte[512];
            while (running) {
                int n = in.read(buf);
                if (n < 0) break;
                if (n == 0) continue;
                byte[] data = new byte[n];
                System.arraycopy(buf, 0, data, 0, n);
                asm.feed(data, dec.feed(data));
            }
        } catch (Exception ignored) {
        } finally {
            asm.flush();
            asm.reset();
        }
    }

    private void sendCurrent() {
        if (out == null) {
            act.toast("还没有主机连接");
            return;
        }
        String s = input.getText().toString();
        if (s.isEmpty()) return;
        byte[] data;
        if (hexCb.isChecked()) {
            data = PanelView.parseHex(s);
            if (data == null) {
                act.toast("HEX 格式不正确，示例：57 0A");
                return;
            }
        } else {
            data = s.getBytes(StandardCharsets.UTF_8);
        }
        try {
            out.write(data);
            out.flush();
            log.addLine("TX →", "[" + data.length + "字节] " + Ui.hex(data), Ui.ACCENT);
        } catch (Exception e) {
            act.toast("发送失败：连接可能已断开");
            log.addLine("错误", "发送失败：" + e, Ui.DANGER);
        }
    }

    private void closeClient() {
        out = null;
        try {
            if (client != null) client.close();
        } catch (Exception ignored) {
        }
        client = null;
    }

    private void stopServer(String msg) {
        running = false;
        timerRunning = false;
        ui.removeCallbacks(timerTick);
        try {
            if (server != null) server.close();
        } catch (Exception ignored) {
        }
        server = null;
        closeClient();
        timerCb.setChecked(false);
        log.addLine("系统", msg, Ui.SUB);
        setState("未启动", Ui.SUB);
    }

    public void destroy() {
        running = false;
        timerRunning = false;
        ui.removeCallbacks(timerTick);
        try {
            if (server != null) server.close();
        } catch (Exception ignored) {
        }
        server = null;
        closeClient();
    }
}
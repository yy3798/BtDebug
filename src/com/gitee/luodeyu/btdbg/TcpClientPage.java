package com.gitee.luodeyu.btdbg;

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
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** TCP 客户端：手机作为 TCP 客户端，手动输入 IP + 端口主动连接，长连接双向收发，支持 HEX/ASCII、定时发送、心跳包 */
public class TcpClientPage extends LinearLayout {
    private final MainActivity act;
    private final TextView state;
    private final EditText ipEt, portEt;
    private final TextView connectBtn;
    private final LogBoxView log;
    private final EditText input;
    private final CheckBox hexCb;
    private final CheckBox timerCb;
    private final EditText timerMsEt;
    private final CheckBox hbCb;
    private final EditText hbMsEt, hbDataEt;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private volatile boolean running = false;
    private volatile boolean connected = false;
    private Socket socket;
    private OutputStream out;
    private boolean timerOn = false, hbOn = false;

    private final Runnable timerTick = new Runnable() {
        @Override
        public void run() {
            if (!timerOn || !timerCb.isChecked()) return;
            if (connected && !input.getText().toString().isEmpty()) sendCurrent();
            ui.postDelayed(this, parseInterval(timerMsEt.getText().toString(), 1000));
        }
    };

    private final Runnable hbTick = new Runnable() {
        @Override
        public void run() {
            if (!hbOn || !hbCb.isChecked()) return;
            if (connected) {
                String s = hbDataEt.getText().toString();
                if (s.isEmpty()) s = "ping";
                byte[] data = s.getBytes(StandardCharsets.UTF_8);
                if (writeOut(data)) log.addLine("心跳", "[" + data.length + "字节] " + Ui.hex(data), Ui.PURPLE);
            }
            ui.postDelayed(this, parseInterval(hbMsEt.getText().toString(), 5000));
        }
    };

    public TcpClientPage(MainActivity a) {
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
        bar.addView(Ui.text(a, "TCP 客户端", 19, Ui.TEXT, true), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        state = Ui.text(a, "未连接", 11, Ui.SUB, true);
        state.setPadding(Ui.dp(a, 9), Ui.dp(a, 5), Ui.dp(a, 9), Ui.dp(a, 5));
        state.setBackground(Ui.round(Ui.CARD2, 20, a));
        bar.addView(state);
        addView(bar);
        addView(Ui.space(a, 8));

        // IP + 端口
        LinearLayout addrRow = new LinearLayout(a);
        addrRow.setOrientation(HORIZONTAL);
        addrRow.setGravity(Gravity.CENTER_VERTICAL);
        addrRow.addView(Ui.text(a, "服务器 IP", 12, Ui.SUB, true));
        addrRow.addView(Ui.hspace(a, 8));
        ipEt = Ui.edit(a, "192.168.4.1", 14);
        ipEt.setText("192.168.4.1");
        ipEt.setTypeface(android.graphics.Typeface.MONOSPACE);
        addrRow.addView(ipEt, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1.6f));
        addrRow.addView(Ui.hspace(a, 8));
        addrRow.addView(Ui.text(a, "端口", 12, Ui.SUB, true));
        addrRow.addView(Ui.hspace(a, 6));
        portEt = Ui.edit(a, "8080", 14);
        portEt.setText("8080");
        portEt.setTypeface(android.graphics.Typeface.MONOSPACE);
        portEt.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        addrRow.addView(portEt, new LayoutParams(Ui.dp(a, 76), LayoutParams.WRAP_CONTENT));
        addView(addrRow);
        addView(Ui.space(a, 8));

        connectBtn = Ui.button(a, "连接", 0xFF0E7490, 0xFFE6FBFF, 14);
        addView(connectBtn, Ui.lpMatchWrap());
        addView(Ui.space(a, 6));

        log = new LogBoxView(a);
        log.setMaxLinesKeep(300);
        addView(log, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        addView(Ui.space(a, 8));

        // 输入 + 发送
        LinearLayout row2 = new LinearLayout(a);
        row2.setOrientation(HORIZONTAL);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        input = Ui.edit(a, "要发送的内容，如 AT+OK 或 57 0A", 14);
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
        timerCb = Ui.check(a, "定时发送");
        row3.addView(timerCb);
        row3.addView(Ui.hspace(a, 6));
        timerMsEt = Ui.edit(a, "1000", 13);
        timerMsEt.setText("1000");
        timerMsEt.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        row3.addView(timerMsEt, new LayoutParams(Ui.dp(a, 84), LayoutParams.WRAP_CONTENT));
        row3.addView(Ui.hspace(a, 6));
        row3.addView(Ui.text(a, "ms", 12, Ui.SUB, false));
        addView(row3);
        TextView tipTcp = Ui.text(a, "定时发送会循环发送上面输入框的内容（HEX 按勾选解析）；心跳包按设定间隔发送心跳内容。", 11, Ui.SUB, false);
        addView(tipTcp, Ui.lpMatchWrap());
        addView(Ui.space(a, 4));
        addView(Ui.space(a, 6));

        // 心跳包
        LinearLayout row4 = new LinearLayout(a);
        row4.setOrientation(HORIZONTAL);
        row4.setGravity(Gravity.CENTER_VERTICAL);
        hbCb = Ui.check(a, "心跳包");
        row4.addView(hbCb);
        row4.addView(Ui.hspace(a, 6));
        hbDataEt = Ui.edit(a, "ping", 13);
        hbDataEt.setText("ping");
        row4.addView(hbDataEt, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        row4.addView(Ui.hspace(a, 6));
        hbMsEt = Ui.edit(a, "5000", 13);
        hbMsEt.setText("5000");
        hbMsEt.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        row4.addView(hbMsEt, new LayoutParams(Ui.dp(a, 84), LayoutParams.WRAP_CONTENT));
        row4.addView(Ui.hspace(a, 6));
        row4.addView(Ui.text(a, "ms", 12, Ui.SUB, false));
        addView(row4);

        back.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                act.closeTop();
            }
        });
        connectBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (connected || running) disconnect("已断开连接");
                else connect();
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
                timerOn = on;
                if (on) {
                    log.addLine("系统", "定时发送已开启，间隔 " + parseInterval(timerMsEt.getText().toString(), 1000) + " ms", Ui.SUB);
                    ui.postDelayed(timerTick, parseInterval(timerMsEt.getText().toString(), 1000));
                } else {
                    log.addLine("系统", "定时发送已关闭", Ui.SUB);
                }
            }
        });
        hbCb.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton b, boolean on) {
                ui.removeCallbacks(hbTick);
                hbOn = on;
                if (on) {
                    log.addLine("系统", "心跳包已开启，每 " + parseInterval(hbMsEt.getText().toString(), 5000) + " ms 发送一次", Ui.SUB);
                    ui.postDelayed(hbTick, parseInterval(hbMsEt.getText().toString(), 5000));
                } else {
                    log.addLine("系统", "心跳包已关闭", Ui.SUB);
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
                state.setBackground(Ui.round(color == Ui.OK ? 0xFF10362B : (color == Ui.WARN ? 0xFF3B2F12 : (color == Ui.DANGER ? 0xFF3B1F2B : Ui.CARD2)), 20, act));
            }
        });
    }

    private void setBtnText(final boolean isConn) {
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (isConn) {
                    connectBtn.setText("断开连接");
                    connectBtn.setBackground(Ui.round(0xFF3B1F2B, 12, act));
                    connectBtn.setTextColor(Ui.DANGER);
                } else {
                    connectBtn.setText("连接");
                    connectBtn.setBackground(Ui.round(0xFF0E7490, 12, act));
                    connectBtn.setTextColor(0xFFE6FBFF);
                }
            }
        });
    }

    private void connect() {
        if (running) return;
        final String ip = ipEt.getText().toString().trim();
        int port;
        try {
            port = Integer.parseInt(portEt.getText().toString().trim());
            if (port < 1 || port > 65535) throw new NumberFormatException();
        } catch (Exception e) {
            act.toast("端口不正确（1~65535）");
            return;
        }
        if (ip.isEmpty()) {
            act.toast("请输入服务器 IP");
            return;
        }
        running = true;
        setState("连接中…", Ui.WARN);
        setBtnText(true);
        log.addLine("系统", "正在连接 " + ip + ":" + port + " …", Ui.SUB);
        final int fport = port;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Socket s = new Socket();
                    s.connect(new InetSocketAddress(ip, fport), 5000);
                    s.setTcpNoDelay(true);
                    socket = s;
                    out = s.getOutputStream();
                    connected = true;
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            setState("已连接 " + ip + ":" + fport, Ui.OK);
                            log.addLine("状态", "连接成功：" + ip + ":" + fport, Ui.OK);
                        }
                    });
                    readLoop(s);
                } catch (final Exception e) {
                    final String msg = e.getMessage() == null ? e.toString() : e.getMessage();
                    if (running) {
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                setState("连接失败", Ui.DANGER);
                                log.addLine("错误", "连接失败：" + msg, Ui.DANGER);
                            }
                        });
                    }
                } finally {
                    connected = false;
                    out = null;
                    running = false;
                    try {
                        if (socket != null) socket.close();
                    } catch (Exception ignored) {
                    }
                    socket = null;
                    final boolean wasConnected = state.getText().toString().startsWith("已连接");
                    if (wasConnected) {
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                log.addLine("状态", "连接已断开", Ui.WARN);
                            }
                        });
                    }
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            if (!running) {
                                setState("未连接", Ui.SUB);
                                setBtnText(false);
                            }
                        }
                    });
                }
            }
        }).start();
    }

    private void readLoop(Socket s) {
        final StreamText dec = new StreamText();
        final RxAssembler asm = new RxAssembler(new RxAssembler.Sink() {
            @Override
            public void onLine(final byte[] data, final String text) {
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        String tail = (text != null && !text.isEmpty() && text.length() <= 200) ? "  \"" + text + "\"" : "";
                        log.addLine("RX ←", "[" + data.length + "字节] " + Ui.hex(data) + tail, Ui.OK);
                    }
                });
                act.dispatchRx(data, text);
            }
        });
        try {
            InputStream in = s.getInputStream();
            byte[] buf = new byte[1024];
            while (connected) {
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

    private boolean writeOut(byte[] data) {
        OutputStream o = out;
        if (o == null || !connected) return false;
        try {
            o.write(data);
            o.flush();
            return true;
        } catch (Exception e) {
            ui.post(new Runnable() {
                @Override
                public void run() {
                    act.toast("发送失败，连接可能已断开");
                }
            });
            return false;
        }
    }

    private void sendCurrent() {
        if (!connected) {
            act.toast("还未连接服务器");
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
        if (writeOut(data)) log.addLine("TX →", "[" + data.length + "字节] " + Ui.hex(data), Ui.ACCENT);
    }

    private void disconnect(String msg) {
        if (!running && !connected) {
            setState("未连接", Ui.SUB);
            setBtnText(false);
            return;
        }
        running = false;
        connected = false;
        out = null;
        try {
            if (socket != null) socket.close();
        } catch (Exception ignored) {
        }
        socket = null;
        log.addLine("系统", msg, Ui.SUB);
        setState("未连接", Ui.SUB);
        setBtnText(false);
    }

    public void destroy() {
        running = false;
        connected = false;
        timerOn = false;
        hbOn = false;
        ui.removeCallbacks(timerTick);
        ui.removeCallbacks(hbTick);
        out = null;
        try {
            if (socket != null) socket.close();
        } catch (Exception ignored) {
        }
        socket = null;
    }
}
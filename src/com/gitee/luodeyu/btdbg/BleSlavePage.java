package com.gitee.luodeyu.btdbg;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattServer;
import android.bluetooth.BluetoothGattServerCallback;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.AdvertiseCallback;
import android.bluetooth.le.AdvertiseData;
import android.bluetooth.le.AdvertiseSettings;
import android.bluetooth.le.BluetoothLeAdvertiser;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelUuid;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** BLE 从机（低功耗蓝牙）：手机作为 BLE 外设，广播自定义服务与特征 UUID，等待主机连接，支持读 / 写 / 通知 */
public class BleSlavePage extends LinearLayout {
    private static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB");

    private final MainActivity act;
    private final TextView state;
    private final EditText svcEt, chrEt, readValEt;
    private final LogBoxView log;
    private final EditText input;
    private final CheckBox hexCb;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final StreamText streamText = new StreamText();
    private final RxAssembler rxAsm = new RxAssembler(new RxAssembler.Sink() {
        @Override
        public void onLine(final byte[] data, final String text) {
            logUi("RX ←", "[" + data.length + "字节] " + Ui.hex(data) + ((text != null && !text.isEmpty() && text.length() <= 160) ? "  \"" + text + "\"" : ""), Ui.OK);
            act.dispatchRx(data, text);
        }
    });

    private BluetoothGattServer server;
    private BluetoothLeAdvertiser advertiser;
    private BluetoothGattCharacteristic chr;
    private BluetoothDevice central;
    private boolean notifyEnabled = false;
    private boolean running = false;
    private ParcelUuid curSvc;

    public BleSlavePage(MainActivity a) {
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
        bar.addView(Ui.text(a, "BLE 从机", 19, Ui.TEXT, true), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        state = Ui.text(a, "未启动", 11, Ui.SUB, true);
        state.setPadding(Ui.dp(a, 9), Ui.dp(a, 5), Ui.dp(a, 9), Ui.dp(a, 5));
        state.setBackground(Ui.round(Ui.CARD2, 20, a));
        bar.addView(state);
        addView(bar);
        addView(Ui.space(a, 8));

        // UUID 配置
        LinearLayout svcRow = new LinearLayout(a);
        svcRow.setOrientation(HORIZONTAL);
        svcRow.setGravity(Gravity.CENTER_VERTICAL);
        svcRow.addView(Ui.text(a, "服务 UUID", 12, Ui.SUB, true));
        svcRow.addView(Ui.hspace(a, 8));
        svcEt = Ui.edit(a, "0000FFE0-0000-1000-8000-00805F9B34FB", 12);
        svcEt.setText("0000FFE0-0000-1000-8000-00805F9B34FB");
        svcEt.setTypeface(android.graphics.Typeface.MONOSPACE);
        svcRow.addView(svcEt, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        addView(svcRow);
        addView(Ui.space(a, 6));

        LinearLayout chrRow = new LinearLayout(a);
        chrRow.setOrientation(HORIZONTAL);
        chrRow.setGravity(Gravity.CENTER_VERTICAL);
        chrRow.addView(Ui.text(a, "特征 UUID", 12, Ui.SUB, true));
        chrRow.addView(Ui.hspace(a, 8));
        chrEt = Ui.edit(a, "0000FFE1-0000-1000-8000-00805F9B34FB", 12);
        chrEt.setText("0000FFE1-0000-1000-8000-00805F9B34FB");
        chrEt.setTypeface(android.graphics.Typeface.MONOSPACE);
        chrRow.addView(chrEt, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        addView(chrRow);
        addView(Ui.space(a, 6));

        LinearLayout valRow = new LinearLayout(a);
        valRow.setOrientation(HORIZONTAL);
        valRow.setGravity(Gravity.CENTER_VERTICAL);
        valRow.addView(Ui.text(a, "读取返回值", 12, Ui.SUB, true));
        valRow.addView(Ui.hspace(a, 8));
        readValEt = Ui.edit(a, "主机读取特征值时返回的内容", 13);
        readValEt.setText("hello");
        valRow.addView(readValEt, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        addView(valRow);
        addView(Ui.space(a, 8));

        // 按钮
        LinearLayout row1 = new LinearLayout(a);
        row1.setOrientation(HORIZONTAL);
        TextView startBtn = Ui.button(a, "启动从机（广播）", 0xFF0E7490, 0xFFE6FBFF, 13);
        TextView stopBtn = Ui.button(a, "停止", 0xFF3B1F2B, Ui.DANGER, 13);
        row1.addView(startBtn);
        row1.addView(Ui.hspace(a, 8));
        row1.addView(stopBtn);
        addView(row1);
        addView(Ui.space(a, 4));
        TextView tip = Ui.text(a, "手机当 BLE 外设：启动后会广播上面的服务 UUID；主机（nRF Connect、另一台手机或单片机）连上后，写特征值即收到 RX，点「发送」用通知（Notify）发回主机。", 11, Ui.SUB, false);
        addView(tip, Ui.lpMatchWrap());
        addView(Ui.space(a, 6));

        log = new LogBoxView(a);
        log.setMaxLinesKeep(300);
        addView(log, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        addView(Ui.space(a, 8));

        LinearLayout row2 = new LinearLayout(a);
        row2.setOrientation(HORIZONTAL);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        input = Ui.edit(a, "要通知给主机的内容", 14);
        row2.addView(input, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        row2.addView(Ui.hspace(a, 8));
        hexCb = Ui.check(a, "HEX");
        row2.addView(hexCb);
        row2.addView(Ui.hspace(a, 4));
        TextView sendBtn = Ui.button(a, "发送(通知)", 0xFF0E7490, 0xFFE6FBFF, 13);
        row2.addView(sendBtn);
        addView(row2);

        back.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                act.closeTop();
            }
        });
        startBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                start();
            }
        });
        stopBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                stop("已停止广播");
            }
        });
        sendBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                sendNotify();
            }
        });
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

    private void logUi(final String prefix, final String msg, final int color) {
        ui.post(new Runnable() {
            @Override
            public void run() {
                log.addLine(prefix, msg, color);
            }
        });
    }

    private boolean hasPerms() {
        if (Build.VERSION.SDK_INT >= 31) {
            return act.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
                    && act.checkSelfPermission(Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED
                    && act.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED;
        }
        return act.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void start() {
        if (running) {
            act.toast("已经在运行中");
            return;
        }
        BluetoothManager bm = (BluetoothManager) act.getSystemService(Context.BLUETOOTH_SERVICE);
        if (bm == null || bm.getAdapter() == null) {
            act.toast("本机不支持蓝牙");
            return;
        }
        BluetoothAdapter adapter = bm.getAdapter();
        if (!adapter.isEnabled()) {
            act.enableBluetooth();
            return;
        }
        if (!hasPerms()) {
            act.requestPerms();
            act.toast("请先授予蓝牙权限（含「附近的设备」广播权限）");
            return;
        }
        if (!adapter.isMultipleAdvertisementSupported()) {
            log.addLine("提示", "本机可能不支持 BLE 外设广播（isMultipleAdvertisementSupported=false），仍尝试启动", Ui.WARN);
        }
        UUID svcUuid, chrUuid;
        try {
            svcUuid = UUID.fromString(svcEt.getText().toString().trim());
            chrUuid = UUID.fromString(chrEt.getText().toString().trim());
        } catch (Exception e) {
            act.toast("UUID 格式不正确（示例：0000FFE0-0000-1000-8000-00805F9B34FB）");
            return;
        }
        curSvc = new ParcelUuid(svcUuid);
        try {
            BluetoothGattService service = new BluetoothGattService(svcUuid, BluetoothGattService.SERVICE_TYPE_PRIMARY);
            chr = new BluetoothGattCharacteristic(chrUuid,
                    BluetoothGattCharacteristic.PROPERTY_READ
                            | BluetoothGattCharacteristic.PROPERTY_WRITE
                            | BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE
                            | BluetoothGattCharacteristic.PROPERTY_NOTIFY,
                    BluetoothGattCharacteristic.PERMISSION_READ | BluetoothGattCharacteristic.PERMISSION_WRITE);
            BluetoothGattDescriptor cccd = new BluetoothGattDescriptor(CCCD,
                    BluetoothGattDescriptor.PERMISSION_READ | BluetoothGattDescriptor.PERMISSION_WRITE);
            chr.addDescriptor(cccd);
            service.addCharacteristic(chr);

            server = bm.openGattServer(act, gattCallback);
            if (server == null) {
                act.toast("打开 GATT 服务失败");
                return;
            }
            running = true;
            notifyEnabled = false;
            central = null;
            setState("启动中…", Ui.WARN);
            log.addLine("系统", "创建服务 " + svcUuid + "，特征 " + chrUuid, Ui.SUB);
            server.addService(service);
        } catch (Exception e) {
            running = false;
            act.toast("启动失败：" + e);
            log.addLine("错误", "启动失败：" + e, Ui.DANGER);
        }
    }

    private void startAdvertise() {
        BluetoothManager bm = (BluetoothManager) act.getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter adapter = bm == null ? null : bm.getAdapter();
        if (adapter == null) return;
        advertiser = adapter.getBluetoothLeAdvertiser();
        if (advertiser == null) {
            setState("不支持广播", Ui.DANGER);
            log.addLine("错误", "本机不支持 BLE 广播（getBluetoothLeAdvertiser 为空）", Ui.DANGER);
            return;
        }
        AdvertiseSettings settings = new AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                .setConnectable(true)
                .setTimeout(0)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM)
                .build();
        AdvertiseData data = new AdvertiseData.Builder()
                .addServiceUuid(curSvc)
                .setIncludeDeviceName(false)
                .build();
        AdvertiseData scanResp = new AdvertiseData.Builder()
                .setIncludeDeviceName(true)
                .build();
        try {
            advertiser.startAdvertising(settings, data, scanResp, new AdvertiseCallback() {
                @Override
                public void onStartSuccess(AdvertiseSettings s) {
                    setState("广播中，等待主机…", Ui.WARN);
                    logUi("状态", "开始广播，服务 UUID = " + curSvc.getUuid() + "，等待主机连接…", Ui.OK);
                }

                @Override
                public void onStartFailure(int errorCode) {
                    setState("广播失败", Ui.DANGER);
                    logUi("错误", "广播启动失败，错误码 " + errorCode + "（可尝试重启蓝牙或关闭已连接的其他 BLE 应用）", Ui.DANGER);
                }
            });
        } catch (Exception e) {
            log.addLine("错误", "广播异常：" + e, Ui.DANGER);
        }
    }

    private final BluetoothGattServerCallback gattCallback = new BluetoothGattServerCallback() {
        @Override
        public void onServiceAdded(int status, BluetoothGattService service) {
            if (status == BluetoothGatt.GATT_SUCCESS) startAdvertise();
            else logUi("错误", "添加服务失败，status=" + status, Ui.DANGER);
        }

        @Override
        public void onConnectionStateChange(BluetoothDevice device, int status, int newState) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                central = device;
                notifyEnabled = false;
                streamText.reset();
                String n = "";
                try {
                    n = BtClassic.safeName(device);
                } catch (Exception ignored) {
                }
                final String nm = n;
                setState("已连接：" + nm, Ui.OK);
                logUi("状态", "主机已连接：" + nm + "（" + device.getAddress() + "）", Ui.OK);
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                if (central != null && central.equals(device)) {
                    central = null;
                    notifyEnabled = false;
                    rxAsm.flush();
                    rxAsm.reset();
                    streamText.reset();
                }
                setState("广播中，等待主机…", Ui.WARN);
                logUi("状态", "主机已断开，继续广播等待连接…", Ui.WARN);
            }
        }

        @Override
        public void onCharacteristicReadRequest(BluetoothDevice device, int requestId, int offset, BluetoothGattCharacteristic ch) {
            byte[] v = readValueBytes();
            byte[] outv = v;
            if (offset > 0) {
                int len = Math.max(0, v.length - offset);
                outv = new byte[len];
                System.arraycopy(v, offset, outv, 0, len);
            }
            try {
                if (server != null) server.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, outv);
            } catch (Exception ignored) {
            }
            logUi("读取 ←", "主机读取特征值，返回 " + Ui.hex(v), Ui.ACCENT);
        }

        @Override
        public void onCharacteristicWriteRequest(BluetoothDevice device, int requestId, BluetoothGattCharacteristic ch,
                                                 boolean preparedWrite, boolean responseNeeded, int offset, byte[] value) {
            if (responseNeeded) {
                try {
                    if (server != null) server.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, null);
                } catch (Exception ignored) {
                }
            }
            final byte[] data = value == null ? new byte[0] : value;
            if (data.length > 0) rxAsm.feed(data, streamText.feed(data));
        }

        @Override
        public void onDescriptorReadRequest(BluetoothDevice device, int requestId, int offset, BluetoothGattDescriptor descriptor) {
            byte[] v = descriptor.getUuid().equals(CCCD) ? (notifyEnabled ? new byte[]{0x01, 0x00} : new byte[]{0x00, 0x00}) : new byte[0];
            try {
                if (server != null) server.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, v);
            } catch (Exception ignored) {
            }
        }

        @Override
        public void onDescriptorWriteRequest(BluetoothDevice device, int requestId, BluetoothGattDescriptor descriptor,
                                             boolean preparedWrite, boolean responseNeeded, int offset, byte[] value) {
            if (responseNeeded) {
                try {
                    if (server != null) server.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, null);
                } catch (Exception ignored) {
                }
            }
            if (CCCD.equals(descriptor.getUuid()) && value != null && value.length >= 1) {
                notifyEnabled = (value[0] & 0x01) != 0;
                logUi("系统", notifyEnabled ? "主机已开启通知（Notify），现在可以点「发送(通知)」" : "主机已关闭通知", Ui.SUB);
            }
        }
    };

    private byte[] readValueBytes() {
        String s = readValEt.getText().toString();
        if (hexCb.isChecked()) {
            byte[] b = PanelView.parseHex(s);
            if (b != null) return b;
        }
        return s.getBytes(StandardCharsets.UTF_8);
    }

    private void sendNotify() {
        if (server == null || !running) {
            act.toast("请先启动 BLE 从机");
            return;
        }
        if (central == null || chr == null) {
            act.toast("还没有主机连接");
            return;
        }
        String s = input.getText().toString();
        if (s.isEmpty()) return;
        byte[] data;
        if (hexCb.isChecked()) {
            data = PanelView.parseHex(s);
            if (data == null) {
                act.toast("HEX 格式不正确");
                return;
            }
        } else {
            data = s.getBytes(StandardCharsets.UTF_8);
        }
        try {
            chr.setValue(data);
            boolean ok = server.notifyCharacteristicChanged(central, chr, false);
            if (!ok) {
                String tip = notifyEnabled ? "通知发送失败" : "主机还没开启通知（Notify）：请在主机端订阅该特征后再发；主机也可以直接读取特征值";
                act.toast(tip);
                log.addLine("提示", tip, Ui.WARN);
            } else {
                log.addLine("TX →", "[" + data.length + "字节] " + Ui.hex(data) + "  (Notify)", Ui.ACCENT);
            }
        } catch (Exception e) {
            act.toast("通知失败：" + e.getMessage());
            log.addLine("错误", "通知失败：" + e, Ui.DANGER);
        }
    }

    private void stop(String msg) {
        running = false;
        notifyEnabled = false;
        central = null;
        try {
            if (advertiser != null) advertiser.stopAdvertising(null);
        } catch (Exception ignored) {
        }
        advertiser = null;
        try {
            if (server != null) {
                server.clearServices();
                server.close();
            }
        } catch (Exception ignored) {
        }
        server = null;
        chr = null;
        log.addLine("系统", msg, Ui.SUB);
        setState("未启动", Ui.SUB);
    }

    public void destroy() {
        running = false;
        try {
            if (advertiser != null) advertiser.stopAdvertising(null);
        } catch (Exception ignored) {
        }
        advertiser = null;
        try {
            if (server != null) {
                server.clearServices();
                server.close();
            }
        } catch (Exception ignored) {
        }
        server = null;
        chr = null;
    }
}
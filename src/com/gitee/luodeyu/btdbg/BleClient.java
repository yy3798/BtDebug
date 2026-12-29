package com.gitee.luodeyu.btdbg;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** 低功耗蓝牙 BLE 客户端：扫描 / 连接 / 读 / 写 / 订阅通知 */
public class BleClient {
    public interface Listener {
        void onBleState(String msg, boolean connected);
        void onBleDevice(BluetoothDevice d, String name, int rssi);
        void onBleScan(boolean scanning);
        void onBleServices(List<BleChar> chars);
        void onBleData(BleChar c, byte[] data, boolean fromNotify);
        void onBleWrite(BleChar c, boolean ok);
        void onBleNotify(BleChar c, boolean on);
    }

    public static class BleChar {
        public BluetoothGattCharacteristic ch;
        public String uuid;
        public String serviceUuid;
        public int props;
        public boolean notifying = false;

        public boolean canRead() {
            return (props & BluetoothGattCharacteristic.PROPERTY_READ) != 0;
        }

        public boolean canWrite() {
            return (props & (BluetoothGattCharacteristic.PROPERTY_WRITE
                    | BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0;
        }

        public boolean canNotify() {
            return (props & (BluetoothGattCharacteristic.PROPERTY_NOTIFY
                    | BluetoothGattCharacteristic.PROPERTY_INDICATE)) != 0;
        }

        public String propText() {
            StringBuilder sb = new StringBuilder();
            if (canRead()) sb.append("读|");
            if ((props & BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) sb.append("写|");
            if ((props & BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) sb.append("写无响应|");
            if ((props & BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) sb.append("通知|");
            if ((props & BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) sb.append("指示|");
            if (sb.length() > 0) sb.setLength(sb.length() - 1);
            return sb.length() == 0 ? "无" : sb.toString();
        }
    }

    private static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");

    private final Context ctx;
    private final BluetoothAdapter adapter;
    private final Handler main = new Handler(Looper.getMainLooper());
    private BluetoothLeScanner scanner;
    private BluetoothGatt gatt;
    private Listener listener;
    private volatile boolean scanning = false;
    private volatile boolean connected = false;
    private String deviceName = "";
    private final Map<BluetoothGattCharacteristic, BleChar> charMap = new HashMap<>();
    private boolean writeBusy = false;
    private BleChar pendingChar;
    private byte[] pendingData;

    public BleClient(Context c) {
        ctx = c.getApplicationContext();
        BluetoothAdapter a = null;
        try {
            BluetoothManager bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
            if (bm != null) a = bm.getAdapter();
        } catch (Exception ignored) {
        }
        if (a == null) {
            try {
                a = BluetoothAdapter.getDefaultAdapter();
            } catch (Exception ignored) {
            }
        }
        adapter = a;
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public boolean isConnected() {
        return connected;
    }

    public boolean isScanning() {
        return scanning;
    }

    public boolean isEnabled() {
        return adapter != null && adapter.isEnabled();
    }

    public void startScan() {
        if (adapter == null) {
            state("本机不支持 BLE", false);
            return;
        }
        if (!BtClassic.granted(ctx)) {
            state("未授予蓝牙权限", false);
            return;
        }
        try {
            if (!adapter.isEnabled()) {
                state("请先开启蓝牙", false);
                return;
            }
            if (scanner == null) scanner = adapter.getBluetoothLeScanner();
            if (scanner == null) {
                state("无法启动 BLE 扫描", false);
                return;
            }
            if (scanning) return;
            ScanSettings settings = new ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                    .build();
            scanner.startScan(null, settings, scanCallback);
            scanning = true;
            if (listener != null) listener.onBleScan(true);
        } catch (SecurityException e) {
            state("未授予蓝牙扫描权限", false);
        } catch (Exception e) {
            state("扫描失败: " + e.getMessage(), false);
        }
    }

    public void stopScan() {
        try {
            if (scanner != null && scanning) scanner.stopScan(scanCallback);
        } catch (Exception ignored) {
        }
        if (scanning) {
            scanning = false;
            if (listener != null) listener.onBleScan(false);
        }
    }

    private final ScanCallback scanCallback = new ScanCallback() {
        @Override
        public void onScanResult(int callbackType, ScanResult result) {
            if (result == null || result.getDevice() == null) return;
            final BluetoothDevice d = result.getDevice();
            String n = null;
            try {
                n = d.getName();
            } catch (Exception ignored) {
            }
            if (n == null && result.getScanRecord() != null) n = result.getScanRecord().getDeviceName();
            final String name = (n == null || n.isEmpty()) ? "未知设备" : n;
            final int rssi = result.getRssi();
            main.post(new Runnable() {
                @Override
                public void run() {
                    if (listener != null) listener.onBleDevice(d, name, rssi);
                }
            });
        }

        @Override
        public void onScanFailed(int errorCode) {
            scanning = false;
            if (listener != null) listener.onBleScan(false);
            state("扫描失败，错误码 " + errorCode, false);
        }
    };

    public void connect(BluetoothDevice d) {
        if (d == null) return;
        if (!BtClassic.granted(ctx)) {
            state("未授予蓝牙权限", false);
            return;
        }
        close();
        stopScan();
        deviceName = BtClassic.safeName(d);
        state("正在连接 " + deviceName + " …", false);
        try {
            gatt = d.connectGatt(ctx, false, gattCallback, BluetoothDevice.TRANSPORT_LE);
        } catch (Exception e) {
            state("连接失败: " + e.getMessage(), false);
        }
    }

    private final BluetoothGattCallback gattCallback = new BluetoothGattCallback() {
        @Override
        public void onConnectionStateChange(BluetoothGatt g, int status, int newState) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                connected = true;
                state("已连接: " + deviceName, true);
                try {
                    g.discoverServices();
                } catch (Exception ignored) {
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                boolean was = connected;
                connected = false;
                state(was ? "连接已断开" : "连接失败", false);
                try {
                    g.close();
                } catch (Exception ignored) {
                }
            }
        }

        @Override
        public void onServicesDiscovered(BluetoothGatt g, int status) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                state("服务发现失败: " + status, false);
                return;
            }
            List<BleChar> list = new ArrayList<>();
            charMap.clear();
            try {
                for (BluetoothGattService s : g.getServices()) {
                    for (BluetoothGattCharacteristic c : s.getCharacteristics()) {
                        BleChar bc = new BleChar();
                        bc.ch = c;
                        bc.uuid = c.getUuid().toString().toLowerCase(Locale.US);
                        bc.serviceUuid = s.getUuid().toString().toLowerCase(Locale.US);
                        bc.props = c.getProperties();
                        charMap.put(c, bc);
                        list.add(bc);
                    }
                }
            } catch (Exception ignored) {
            }
            final List<BleChar> out = list;
            main.post(new Runnable() {
                @Override
                public void run() {
                    if (listener != null) listener.onBleServices(out);
                }
            });
        }

        @Override
        public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic c, int status) {
            final BleChar bc = charMap.get(c);
            final boolean ok = status == BluetoothGatt.GATT_SUCCESS;
            main.post(new Runnable() {
                @Override
                public void run() {
                    if (listener != null) listener.onBleWrite(bc, ok);
                }
            });
            writeBusy = false;
            // 发送被挂起的下一包（保证 BLE 一次只执行一个写操作）
            if (pendingData != null) {
                BleChar pc = pendingChar;
                byte[] pd = pendingData;
                pendingChar = null;
                pendingData = null;
                doWrite(pc, pd);
            }
        }

        @Override
        public void onCharacteristicRead(BluetoothGatt g, BluetoothGattCharacteristic c, int status) {
            byte[] v = c != null ? c.getValue() : null;
            handleRead(c, v, status);
        }

        @Override
        public void onCharacteristicRead(BluetoothGatt g, BluetoothGattCharacteristic c, byte[] value, int status) {
            handleRead(c, value, status);
        }

        private void handleRead(BluetoothGattCharacteristic c, byte[] value, int status) {
            final BleChar bc = charMap.get(c);
            final byte[] v = value == null ? new byte[0] : value;
            if (status == BluetoothGatt.GATT_SUCCESS) {
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (listener != null) listener.onBleData(bc, v, false);
                    }
                });
            }
        }

        @Override
        public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c) {
            handleChanged(c, c != null ? c.getValue() : null);
        }

        @Override
        public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c, byte[] value) {
            handleChanged(c, value);
        }

        private void handleChanged(BluetoothGattCharacteristic c, byte[] value) {
            final BleChar bc = charMap.get(c);
            final byte[] v = value == null ? new byte[0] : value;
            main.post(new Runnable() {
                @Override
                public void run() {
                    if (listener != null) listener.onBleData(bc, v, true);
                }
            });
        }

        @Override
        public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int status) {
            if (d == null) return;
            final BleChar bc = charMap.get(d.getCharacteristic());
            if (bc == null) return;
            final boolean on = status == BluetoothGatt.GATT_SUCCESS
                    && d.getValue() != null && d.getValue().length > 0 && d.getValue()[0] != 0;
            if (status != BluetoothGatt.GATT_SUCCESS) bc.notifying = !bc.notifying;
            main.post(new Runnable() {
                @Override
                public void run() {
                    if (listener != null) listener.onBleNotify(bc, on);
                }
            });
        }
    };

    public void setNotify(BleChar bc, boolean on) {
        if (gatt == null || !connected || bc == null) return;
        try {
            gatt.setCharacteristicNotification(bc.ch, on);
            BluetoothGattDescriptor d = bc.ch.getDescriptor(CCCD);
            if (d != null) {
                d.setValue(on ? BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                        : BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE);
                gatt.writeDescriptor(d);
                bc.notifying = on;
            } else {
                bc.notifying = on;
                if (listener != null) listener.onBleNotify(bc, on);
            }
        } catch (Exception e) {
            state("订阅失败: " + e.getMessage(), false);
        }
    }

    public void read(BleChar bc) {
        if (gatt == null || !connected || bc == null) return;
        try {
            gatt.readCharacteristic(bc.ch);
        } catch (Exception ignored) {
        }
    }

    /** 写入数据（带简单排队，避免高频发送时丢包） */
    public boolean send(BleChar bc, byte[] data) {
        if (gatt == null || !connected || bc == null || data == null) return false;
        if (writeBusy) {
            pendingChar = bc;
            pendingData = data;
            return true;
        }
        return doWrite(bc, data);
    }

    private boolean doWrite(BleChar bc, byte[] data) {
        if (gatt == null || !connected || bc == null || data == null) return false;
        try {
            BluetoothGattCharacteristic c = bc.ch;
            int p = c.getProperties();
            if ((p & BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                    && (p & BluetoothGattCharacteristic.PROPERTY_WRITE) == 0) {
                c.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE);
            } else {
                c.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
            }
            c.setValue(data);
            boolean ok = gatt.writeCharacteristic(c);
            writeBusy = ok;
            return ok;
        } catch (Exception e) {
            return false;
        }
    }

    public void disconnect() {
        stopScan();
        boolean was = connected;
        connected = false;
        writeBusy = false;
        pendingChar = null;
        pendingData = null;
        try {
            if (gatt != null) {
                gatt.disconnect();
                gatt.close();
            }
        } catch (Exception ignored) {
        }
        gatt = null;
        charMap.clear();
        if (was) state("已断开", false);
    }

    public void close() {
        connected = false;
        writeBusy = false;
        pendingChar = null;
        pendingData = null;
        try {
            if (gatt != null) gatt.close();
        } catch (Exception ignored) {
        }
        gatt = null;
        charMap.clear();
    }

    private void state(final String msg, final boolean conn) {
        main.post(new Runnable() {
            @Override
            public void run() {
                if (listener != null) listener.onBleState(msg, conn);
            }
        });
    }
}
package com.gitee.luodeyu.btdbg;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 经典蓝牙 SPP 客户端 */
public class BtClassic {
    public interface Listener {
        void onClassicState(String msg, boolean connected, String deviceName);
        void onClassicData(byte[] data);
        void onClassicLog(String msg, int kind);
    }

    public static final UUID SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    private final Context ctx;
    private final BluetoothAdapter adapter;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService writer = Executors.newSingleThreadExecutor();
    private BluetoothSocket socket;
    private InputStream in;
    private OutputStream out;
    private volatile boolean connected = false;
    private Thread readThread;
    private Listener listener;
    private String deviceName = "";

    public BtClassic(Context c) {
        ctx = c.getApplicationContext();
        BluetoothAdapter a = null;
        try {
            a = BluetoothAdapter.getDefaultAdapter();
        } catch (Exception ignored) {
        }
        adapter = a;
    }

    public static boolean granted(Context c) {
        if (Build.VERSION.SDK_INT >= 31) {
            return c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
                    && c.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED;
        }
        if (Build.VERSION.SDK_INT >= 23) {
            return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public BluetoothAdapter getAdapter() {
        return adapter;
    }

    public boolean isConnected() {
        return connected;
    }

    public String getDeviceName() {
        return deviceName;
    }

    public boolean isEnabled() {
        return adapter != null && adapter.isEnabled();
    }

    public Set<BluetoothDevice> getBondedDevices() {
        if (adapter == null || !granted(ctx)) return null;
        try {
            return adapter.getBondedDevices();
        } catch (Exception e) {
            return null;
        }
    }

    public boolean startDiscovery() {
        if (adapter == null || !granted(ctx)) return false;
        try {
            if (adapter.isDiscovering()) adapter.cancelDiscovery();
            return adapter.startDiscovery();
        } catch (Exception e) {
            return false;
        }
    }

    public void stopDiscovery() {
        if (adapter == null || !granted(ctx)) return;
        try {
            if (adapter.isDiscovering()) adapter.cancelDiscovery();
        } catch (Exception ignored) {
        }
    }

    public static String safeName(BluetoothDevice d) {
        try {
            String n = d.getName();
            return n == null || n.isEmpty() ? "未知设备" : n;
        } catch (Exception e) {
            return "未知设备";
        }
    }

    public void connect(final BluetoothDevice dev) {
        if (dev == null) return;
        if (adapter == null) {
            state("本机不支持蓝牙", false);
            return;
        }
        if (!granted(ctx)) {
            state("未授予蓝牙权限", false);
            return;
        }
        disconnect();
        deviceName = safeName(dev);
        state("正在连接 " + deviceName + " …", false);
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    try {
                        adapter.cancelDiscovery();
                    } catch (Exception ignored) {
                    }
                    BluetoothSocket s = dev.createRfcommSocketToServiceRecord(SPP_UUID);
                    socket = s;
                    s.connect();
                    in = s.getInputStream();
                    out = s.getOutputStream();
                    connected = true;
                    state("已连接: " + deviceName, true);
                    readThread = new Thread(new Runnable() {
                        @Override
                        public void run() {
                            readLoop();
                        }
                    }, "spp-read");
                    readThread.start();
                } catch (Exception e) {
                    closeQuietly();
                    connected = false;
                    state("连接失败: " + e.getClass().getSimpleName() + " " + e.getMessage(), false);
                }
            }
        }, "spp-connect").start();
    }

    private void readLoop() {
        byte[] buf = new byte[1024];
        try {
            while (connected) {
                int n = in.read(buf);
                if (n < 0) break;
                if (n > 0) {
                    final byte[] data = new byte[n];
                    System.arraycopy(buf, 0, data, 0, n);
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            if (listener != null) listener.onClassicData(data);
                        }
                    });
                }
            }
        } catch (IOException ignored) {
        }
        if (connected) {
            connected = false;
            closeQuietly();
            state("连接已断开", false);
        }
    }

    public boolean send(final byte[] data) {
        if (!connected || out == null || data == null) return false;
        writer.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    OutputStream o = out;
                    if (o != null && connected) {
                        o.write(data);
                        o.flush();
                    }
                } catch (Exception e) {
                    if (connected) {
                        connected = false;
                        closeQuietly();
                        state("发送失败，连接已断开", false);
                    }
                }
            }
        });
        return true;
    }

    public void disconnect() {
        boolean was = connected;
        connected = false;
        closeQuietly();
        if (was) state("已断开", false);
    }

    private void closeQuietly() {
        try {
            if (in != null) in.close();
        } catch (Exception ignored) {
        }
        try {
            if (out != null) out.close();
        } catch (Exception ignored) {
        }
        try {
            if (socket != null) socket.close();
        } catch (Exception ignored) {
        }
        in = null;
        out = null;
        socket = null;
    }

    private void state(final String msg, final boolean conn) {
        main.post(new Runnable() {
            @Override
            public void run() {
                if (listener != null) listener.onClassicState(msg, conn, deviceName);
            }
        });
    }
}
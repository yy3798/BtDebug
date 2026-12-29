package com.gitee.luodeyu.btdbg;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.net.Uri;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.ForegroundColorSpan;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private static final String[] TAB_NAMES = {"低功耗", "经典", "实验室", "使用说明"};
    private static final int TAB_BLE = 0, TAB_CLASSIC = 1, TAB_LAB = 2, TAB_ME = 3;

    private FrameLayout container;
    private LinearLayout nav;
    private final TextView[] tabs = new TextView[TAB_NAMES.length];
    private final View[] pages = new View[TAB_NAMES.length];
    private int current = TAB_LAB;

    // 全屏覆盖页（自定义界面列表 / 面板页）
    private final List<View> overlays = new ArrayList<>();
    private PanelPage currentPanel;

    private BtClassic classic;
    private BleClient ble;
    private ClassicPage classicPage;
    private BlePage blePage;
    private LabPage labPage;
    private AboutPage aboutPage;

    private final List<String[]> history = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

        classic = new BtClassic(this);
        ble = new BleClient(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        container = new FrameLayout(this);
        root.addView(container, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(0xFF0F1A2E);
        nav.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        for (int i = 0; i < TAB_NAMES.length; i++) {
            final int idx = i;
            TextView t = new TextView(this);
            t.setText(TAB_NAMES[i]);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(13);
            t.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectTab(idx);
                }
            });
            tabs[i] = t;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 4);
            nav.addView(t, lp);
        }
        root.addView(nav, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 58)));

        setContentView(root);
        selectTab(TAB_LAB);

        if (!classic.granted(this)) {
            container.postDelayed(new Runnable() {
                @Override
                public void run() {
                    requestPerms();
                }
            }, 400);
        }
    }

    private View getPage(int idx) {
        if (pages[idx] != null) return pages[idx];
        switch (idx) {
            case TAB_BLE:
                blePage = new BlePage(this, ble);
                pages[idx] = blePage;
                break;
            case TAB_CLASSIC:
                classicPage = new ClassicPage(this, classic);
                pages[idx] = classicPage;
                break;
            case TAB_ME:
                aboutPage = new AboutPage(this);
                pages[idx] = aboutPage;
                break;
            default:
                labPage = new LabPage(this);
                pages[idx] = labPage;
                break;
        }
        return pages[idx];
    }

    public void selectTab(int idx) {
        if (!overlays.isEmpty()) clearOverlays();
        current = idx;
        container.removeAllViews();
        container.addView(getPage(idx), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        for (int i = 0; i < tabs.length; i++) {
            boolean on = i == idx;
            tabs[i].setTextColor(on ? Ui.ACCENT : Ui.SUB);
            tabs[i].setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            tabs[i].setBackground(Ui.round(on ? 0xFF16283F : 0x00000000, 14, this));
            tabs[i].setTextSize(on ? 14 : 13);
        }
        if (idx == TAB_CLASSIC && classicPage != null && classic.granted(this)) classicPage.refreshPaired();
    }

    // ===== 覆盖页（自定义界面列表 / 面板页） =====

    private void pushOverlay(View v) {
        overlays.add(v);
        container.addView(v, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        nav.setVisibility(View.GONE);
    }

    private void destroyOverlay(View v) {
        if (v instanceof PanelPage) ((PanelPage) v).destroy();
        else if (v instanceof SppSlavePage) ((SppSlavePage) v).destroy();
        else if (v instanceof BleSlavePage) ((BleSlavePage) v).destroy();
        else if (v instanceof TcpClientPage) ((TcpClientPage) v).destroy();
    }

    private void clearOverlays() {
        for (int i = overlays.size() - 1; i >= 0; i--) {
            View v = overlays.get(i);
            container.removeView(v);
            destroyOverlay(v);
        }
        overlays.clear();
        currentPanel = null;
        nav.setVisibility(View.VISIBLE);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
    }

    /** 关闭最上层覆盖页 */
    public void closeTop() {
        if (overlays.isEmpty()) return;
        View top = overlays.remove(overlays.size() - 1);
        destroyOverlay(top);
        if (top instanceof PanelPage) {
            currentPanel = null;
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            setImmersive(false);
        }
        container.removeView(top);
        if (overlays.isEmpty()) {
            nav.setVisibility(View.VISIBLE);
        } else {
            View nt = overlays.get(overlays.size() - 1);
            if (nt instanceof LayoutListPage) ((LayoutListPage) nt).refresh();
            else if (nt instanceof PanelPage) currentPanel = (PanelPage) nt;
        }
    }

    /** 打开「自定义界面」列表页 */
    public void openLayoutList() {
        pushOverlay(new LayoutListPage(this));
    }

    /** 打开某个布局的面板（edit=true 时直接进入编辑模式） */
    public void openLayout(LayoutData d, boolean edit) {
        if (d == null) {
            toast("布局不存在");
            return;
        }
        if (d.orientation == 1) setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        else setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        PanelPage p = new PanelPage(this, d, edit);
        pushOverlay(p);
        currentPanel = p;
    }

    /** 首页「遥控面板」：直接打开最近修改过的布局 */
    public void openRecentLayout() {
        LayoutData d = LayoutData.mostRecent(this);
        openLayout(d, false);
    }

    /** 实验室：SPP 从机（手机作经典蓝牙从设备） */
    public void openSppSlave() {
        pushOverlay(new SppSlavePage(this));
    }

    /** 实验室：BLE 从机（手机作 BLE 外设） */
    public void openBleSlave() {
        pushOverlay(new BleSlavePage(this));
    }

    /** 实验室：TCP 客户端 */
    public void openTcpClient() {
        pushOverlay(new TcpClientPage(this));
    }

    private static final String GITEE_URL = "https://gitee.com/luo-deyu/BtDebug";

    public void showAboutDialog() {
        String head = "经典蓝牙 SPP + BLE 调试 + 自定义可视化界面\n\n· V2.1.2：关于弹窗改为 Gitee 链接（点击打开浏览器，长按复制链接）\n· V2.1.1：默认「摇杆面板」左上角加小信息框；新增默认按钮面板「点击」（前 W / 后 S / 左 A / 右 D / 停止 Q）\n· v2.1 实验室：自定义界面 / 查找设备 / SPP 从机 / BLE 从机 / TCP 客户端 / 关于软件\n· 自定义界面：可新建多个布局（名称 + 竖屏/横屏），控件支持双指捏合放大缩小\n· 控件：摇杆、矩形按钮、圆形按钮、滑条、电源总开关、状态指示灯、信息文本框、波形绘图\n\n本软件由y联合AI编写，永久免费使用，仅供学习与调试使用。\nGitee链接：";
        final String url = GITEE_URL;
        SpannableStringBuilder sb = new SpannableStringBuilder(head);
        int start = sb.length();
        sb.append(url);
        int end = sb.length();
        sb.setSpan(new ClickableSpan() {
            @Override
            public void onClick(View widget) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception e) {
                    toast("没有可用的浏览器");
                }
            }

            @Override
            public void updateDrawState(TextPaint ds) {
                super.updateDrawState(ds);
                ds.setColor(0xFF22D3EE);
                ds.setUnderlineText(true);
            }
        }, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new ForegroundColorSpan(0xFF22D3EE), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        final TextView tv = new TextView(this);
        tv.setText(sb);
        tv.setTextSize(14);
        tv.setTextColor(0xFFE6EDF7);
        tv.setLineSpacing(4, 1.0f);
        tv.setMovementMethod(LinkMovementMethod.getInstance());
        tv.setHighlightColor(0x3322D3EE);
        tv.setPadding(dp(20), dp(8), dp(20), dp(8));
        tv.setLongClickable(true);
        tv.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                try {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("Gitee链接", url));
                        toast("Gitee链接已复制");
                        return true;
                    }
                } catch (Exception ignored) {
                }
                return false;
            }
        });

        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(tv);

        new AlertDialog.Builder(this)
                .setTitle("蓝牙调试助手 V2.1.2")
                .setView(sv)
                .setPositiveButton("知道了", null)
                .show();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    /** 全屏沉浸：隐藏底部导航栏与系统状态栏 */
    public void setImmersive(boolean on) {
        try {
            if (nav != null) nav.setVisibility(on ? View.GONE : View.VISIBLE);
            if (on) {
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
                if (Build.VERSION.SDK_INT >= 30) {
                    WindowInsetsController c = getWindow().getInsetsController();
                    if (c != null) {
                        c.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                        c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    }
                } else {
                    getWindow().getDecorView().setSystemUiVisibility(
                            View.SYSTEM_UI_FLAG_FULLSCREEN
                                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
                }
            } else {
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
                if (Build.VERSION.SDK_INT >= 30) {
                    WindowInsetsController c = getWindow().getInsetsController();
                    if (c != null) {
                        c.show(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                    }
                } else {
                    getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
                }
            }
        } catch (Exception ignored) {
        }
    }

    public void requestPerms() {
        if (Build.VERSION.SDK_INT < 23) return;
        List<String> list = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 31) {
            list.add(Manifest.permission.BLUETOOTH_SCAN);
            list.add(Manifest.permission.BLUETOOTH_CONNECT);
            list.add(Manifest.permission.BLUETOOTH_ADVERTISE);
        } else {
            list.add(Manifest.permission.ACCESS_FINE_LOCATION);
        }
        list.add(Manifest.permission.BLUETOOTH);
        list.add(Manifest.permission.BLUETOOTH_ADMIN);
        List<String> need = new ArrayList<>();
        for (String p : list) {
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) need.add(p);
        }
        if (need.isEmpty()) return;
        requestPermissions(need.toArray(new String[0]), 100);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != 100) return;
        if (classic.granted(this)) {
            toast("权限已授予");
            if (classicPage != null) classicPage.refreshPaired();
        } else {
            toast("未授予蓝牙权限，无法搜索和连接设备");
        }
    }

    public void enableBluetooth() {
        try {
            startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), 101);
        } catch (Exception e) {
            toast("无法打开蓝牙，请在系统设置中手动开启");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 101) {
            if (resultCode == RESULT_OK) {
                toast("蓝牙已开启");
                if (classicPage != null) classicPage.refreshPaired();
            } else {
                toast("蓝牙未开启");
            }
        }
    }

    public void toast(String s) {
        try {
            Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
        } catch (Exception ignored) {
        }
    }

    public boolean isClassicConnected() {
        return classic != null && classic.isConnected();
    }

    public boolean isBleConnected() {
        return ble != null && ble.isConnected();
    }

    /** 在经典蓝牙页/ BLE 页记录一条发送日志 */
    public void logTx(String msg, boolean viaClassic) {
        if (viaClassic) {
            if (classicPage != null) classicPage.appendLog("TX →", msg, Ui.ACCENT);
        } else {
            if (blePage != null) blePage.appendLog("TX →", msg, Ui.ACCENT);
        }
    }

    /** 面板/摇杆发送：优先经典蓝牙，其次 BLE 当前选中特征 */
    public boolean sendAuto(byte[] data, boolean fromPanel) {
        if (data == null || data.length == 0) return false;
        if (classic != null && classic.isConnected()) {
            boolean ok = classic.send(data);
            if (ok && classicPage != null) classicPage.appendLog("TX →", "[面板] " + Ui.hex(data), Ui.ACCENT);
            return ok;
        }
        if (blePage != null && ble.isConnected()) {
            BleClient.BleChar sc = blePage.getSelectedChar();
            if (sc != null) {
                boolean ok = ble.send(sc, data);
                if (ok) blePage.appendLog("TX →", "[面板] " + Ui.hex(data), Ui.ACCENT);
                return ok;
            }
        }
        return false;
    }

    // ===== 收发历史（供信息文本框回放） =====

    public void recordLog(String prefix, String msg, int color) {
        history.add(new String[]{prefix, msg, String.valueOf(color)});
        while (history.size() > 120) history.remove(0);
    }

    public List<String[]> getHistory() {
        return history;
    }

    /** 设备回传数据（一次性解码，旧入口）：分发给当前打开的面板页（信息文本框 / 指示灯 / 波形） */
    public void dispatchRx(byte[] data) {
        dispatchRx(data, Ui.printable(data));
    }

    /** 设备回传数据：t 为调用方用 StreamText 流式解码出的完整文本（可为 null），避免中文被分包截断时乱码 */
    public void dispatchRx(byte[] data, String t) {
        if (data == null || data.length == 0) return;
        String hex = Ui.hex(data);
        if (hex.length() > 120) hex = hex.substring(0, 120) + "…";
        String tail = (t != null && !t.isEmpty() && t.length() <= 160) ? "  \"" + t + "\"" : "";
        recordLog("RX ←", "[" + data.length + "字节] " + hex + tail, Ui.OK);
        if (currentPanel != null) currentPanel.onRx(data, t);
    }

    public void onLinkChanged() {
        if (currentPanel != null) currentPanel.refreshLink();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (classicPage != null && classic.granted(this)) classicPage.refreshPaired();
        onLinkChanged();
    }

    @Override
    public void onBackPressed() {
        if (currentPanel != null && currentPanel.isFullscreen()) {
            currentPanel.setFullscreen(false);
            return;
        }
        if (!overlays.isEmpty()) {
            closeTop();
            return;
        }
        if (current != TAB_LAB) {
            selectTab(TAB_LAB);
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        try {
            if (classicPage != null) classicPage.destroy();
            if (blePage != null) blePage.destroy();
            if (currentPanel != null) currentPanel.destroy();
            for (View v : overlays) destroyOverlay(v);
            overlays.clear();
        } catch (Exception ignored) {
        }
        super.onDestroy();
    }
}
package com.gitee.luodeyu.btdbg;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 一个自定义界面的「面板页」：查看 / 遥控 / 编辑布局 / 全屏，修改实时保存到对应布局 */
public class PanelPage extends LinearLayout implements PanelView.Callback {
    private final MainActivity act;
    private final LayoutData data;
    private final PanelView panel;
    private final LinearLayout fullBar;
    private final LinearLayout headRow;
    private final LinearLayout toolsRow;
    private final HorizontalScrollView editToolsWrap;
    private final LinearLayout editTools;
    private final TextView editBtn;
    private final TextView hint;
    private final TextView linkStatus;
    private final TextView lastSent;
    private boolean editMode = false;
    private boolean fullscreen = false;

    public PanelPage(MainActivity a, LayoutData d, boolean startEdit) {
        super(a);
        act = a;
        data = d;
        setOrientation(VERTICAL);
        setBackgroundColor(Ui.BG);
        setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 10));

        // 全屏时右上角退出条
        fullBar = new LinearLayout(a);
        fullBar.setOrientation(HORIZONTAL);
        fullBar.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        fullBar.setVisibility(GONE);
        TextView exitFs = Ui.button(a, "退出全屏 ✕", 0xCC1C2A45, Ui.ACCENT, 12);
        fullBar.addView(exitFs);
        addView(fullBar, Ui.lpMatchWrap());

        // 标题行：返回 + 布局名 + 连接状态
        headRow = new LinearLayout(a);
        headRow.setOrientation(HORIZONTAL);
        headRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = Ui.button(a, "‹ 返回", Ui.CARD2, Ui.TEXT, 13);
        headRow.addView(back);
        headRow.addView(Ui.hspace(a, 8));
        TextView title = Ui.text(a, data.name == null ? "面板" : data.name, 19, Ui.TEXT, true);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        headRow.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        headRow.addView(Ui.hspace(a, 6));
        linkStatus = Ui.text(a, "未连接设备", 11, Ui.SUB, true);
        linkStatus.setPadding(Ui.dp(a, 9), Ui.dp(a, 5), Ui.dp(a, 9), Ui.dp(a, 5));
        linkStatus.setBackground(Ui.round(Ui.CARD2, 20, a));
        headRow.addView(linkStatus);
        addView(headRow);
        addView(Ui.space(a, 8));

        // 工具栏
        toolsRow = new LinearLayout(a);
        toolsRow.setOrientation(HORIZONTAL);
        toolsRow.setGravity(Gravity.CENTER_VERTICAL);
        editBtn = Ui.button(a, "编辑布局", 0xFF0E7490, 0xFFE6FBFF, 13);
        toolsRow.addView(editBtn);
        toolsRow.addView(Ui.hspace(a, 8));
        hint = Ui.text(a, "拖动控件即可控制设备", 12, Ui.SUB, false);
        hint.setSingleLine(true);
        hint.setEllipsize(android.text.TextUtils.TruncateAt.END);
        toolsRow.addView(hint, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        toolsRow.addView(Ui.hspace(a, 6));
        TextView fsBtn = Ui.button(a, "全屏", Ui.CARD2, Ui.ACCENT, 13);
        toolsRow.addView(fsBtn);
        addView(toolsRow);
        addView(Ui.space(a, 6));

        // 编辑模式工具行（横向滚动，放 8 种控件）
        editToolsWrap = new HorizontalScrollView(a);
        editToolsWrap.setHorizontalScrollBarEnabled(false);
        editTools = new LinearLayout(a);
        editTools.setOrientation(HORIZONTAL);
        editTools.setVisibility(GONE);
        String[][] addDefs = {
                {"＋摇杆", "joy"}, {"＋按钮", "btn"}, {"＋圆钮", "round"}, {"＋滑条", "slider"},
                {"＋总开关", "power"}, {"＋指示灯", "led"}, {"＋文本框", "text"}, {"＋波形", "wave"}
        };
        for (final String[] def : addDefs) {
            TextView b = Ui.button(a, def[0], Ui.CARD2, Ui.ACCENT, 12);
            b.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    addControl(def[1]);
                }
            });
            editTools.addView(b);
            editTools.addView(Ui.hspace(a, 6));
        }
        TextView reset = Ui.button(a, "恢复默认", 0xFF3B1F2B, Ui.DANGER, 12);
        editTools.addView(reset);
        editToolsWrap.addView(editTools, new HorizontalScrollView.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        addView(editToolsWrap, Ui.lpMatchWrap());
        addView(Ui.space(a, 6));

        // 面板
        panel = new PanelView(a);
        panel.setCallback(this);
        addView(panel, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        addView(Ui.space(a, 6));

        lastSent = Ui.text(a, "最近发送: --", 11, Ui.SUB, false);
        lastSent.setTypeface(android.graphics.Typeface.MONOSPACE);
        lastSent.setSingleLine(true);
        lastSent.setEllipsize(android.text.TextUtils.TruncateAt.END);
        addView(lastSent, Ui.lpMatchWrap());

        // 载入该布局的控件
        panel.getItems().clear();
        panel.getItems().addAll(data.items);
        panel.sync();
        replayHistory();
        refreshLink();

        back.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                act.closeTop();
            }
        });
        fsBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                setFullscreen(true);
            }
        });
        exitFs.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                setFullscreen(false);
            }
        });
        editBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                setEditMode(!editMode);
            }
        });
        reset.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(act)
                        .setTitle("恢复默认布局")
                        .setMessage("将删除当前界面所有控件并恢复为默认布局（一个摇杆：W/S/A/D，原点 Q，周期 500ms），确定吗？")
                        .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                panel.getItems().clear();
                                panel.getItems().addAll(LayoutData.defaultItems());
                                panel.sync();
                                save();
                                replayHistory();
                                setEditMode(false);
                                act.toast("已恢复默认布局");
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
            }
        });
        if (startEdit) setEditMode(true);
    }

    private void addControl(String kind) {
        float y = 0.5f;
        int n = panel.getItems().size();
        if (kind.equals("joy")) {
            RemoteItem it = RemoteItem.joy("摇杆" + (n + 1), 0.5f, 0.55f, 170);
            panel.getItems().add(it);
        } else if (kind.equals("btn")) {
            panel.getItems().add(RemoteItem.button("按钮" + (n + 1), 0.5f, 0.8f, 96, "1"));
        } else if (kind.equals("round")) {
            panel.getItems().add(RemoteItem.round("圆钮" + (n + 1), 0.78f, 0.75f, 84, "2"));
        } else if (kind.equals("slider")) {
            panel.getItems().add(RemoteItem.slider("滑条" + (n + 1), 0.5f, 0.16f, 96, "{V}"));
        } else if (kind.equals("power")) {
            panel.getItems().add(RemoteItem.power("总开关", 0.5f, 0.12f, 96));
        } else if (kind.equals("led")) {
            panel.getItems().add(RemoteItem.led("指示灯", 0.5f, 0.08f, 90));
        } else if (kind.equals("text")) {
            panel.getItems().add(RemoteItem.textBox("信息框", 0.5f, y, 150));
        } else if (kind.equals("wave")) {
            panel.getItems().add(RemoteItem.wave("波形", 0.5f, y, 130));
        }
        panel.sync();
        save();
        replayHistory();
        act.toast("已添加控件，点一下控件可以改参数");
    }

    /** 把最近的收发记录填回信息文本框 */
    private void replayHistory() {
        List<String[]> hist = act.getHistory();
        for (String[] h : hist) {
            boolean isTx = "TX →".equals(h[0]);
            panel.addLog(h[0], h[1], Integer.parseInt(h[2]), isTx);
        }
    }

    // ===== 全屏 =====
    public void setFullscreen(boolean on) {
        if (fullscreen == on) return;
        fullscreen = on;
        if (on && editMode) setEditMode(false);
        headRow.setVisibility(on ? GONE : VISIBLE);
        toolsRow.setVisibility(on ? GONE : VISIBLE);
        editToolsWrap.setVisibility(on ? GONE : (editMode ? VISIBLE : GONE));
        lastSent.setVisibility(on ? GONE : VISIBLE);
        fullBar.setVisibility(on ? VISIBLE : GONE);
        int side = Ui.dp(act, on ? 6 : 14);
        setPadding(side, Ui.dp(act, on ? 6 : 10), side, Ui.dp(act, on ? 6 : 10));
        act.setImmersive(on);
    }

    public boolean isFullscreen() {
        return fullscreen;
    }

    public void refreshLink() {
        if (linkStatus == null) return;
        boolean c = act.isClassicConnected();
        boolean b = act.isBleConnected();
        boolean on = c || b;
        if (on) {
            String s = (c ? "经典已连接" : "") + (c && b ? " + " : "") + (b ? "BLE 已连接" : "");
            linkStatus.setText(s);
            linkStatus.setTextColor(Ui.OK);
            linkStatus.setBackground(Ui.round(0xFF10362B, 20, act));
        } else {
            linkStatus.setText("未连接设备");
            linkStatus.setTextColor(Ui.SUB);
            linkStatus.setBackground(Ui.round(Ui.CARD2, 20, act));
        }
        panel.setConnected(on);
    }

    private void setEditMode(boolean on) {
        editMode = on;
        panel.setEditMode(on);
        editTools.setVisibility(on ? VISIBLE : GONE);
        editToolsWrap.setVisibility(on ? VISIBLE : GONE);
        editBtn.setText(on ? "完成" : "编辑布局");
        editBtn.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x44FFFFFF),
                Ui.round(on ? Ui.CARD2 : 0xFF0E7490, 10, act), null));
        editBtn.setTextColor(on ? Ui.ACCENT : 0xFFE6FBFF);
        hint.setText(on ? "拖动控件调位置，轻点改参数" : "拖动控件即可控制设备");
        if (on) act.toast("上方选控件添加，拖到合适位置后点它改参数");
    }

    /** 离开页面：保存并退出全屏 */
    public void onLeave() {
        if (fullscreen) setFullscreen(false);
        save();
    }

    public void destroy() {
        if (fullscreen) act.setImmersive(false);
        save();
    }

    private void save() {
        data.items.clear();
        data.items.addAll(panel.getItems());
        LayoutData.upsert(act, data);
    }

    // ===== PanelView.Callback =====
    @Override
    public void onPayload(byte[] data, String preview) {
        String hex = Ui.hex(data);
        if (hex.length() > 48) hex = hex.substring(0, 48) + "…";
        lastSent.setText("最近发送: " + preview.replace("\n", "\\n").replace("\r", "\\r") + "   [" + data.length + "字节: " + hex + "]");
        boolean ok = act.sendAuto(data, true);
        if (!ok) {
            act.toast("未连接设备，请先在「低功耗」或「经典」页连接");
        } else {
            String msg = "[面板] " + Ui.hex(data);
            panel.addLog("TX →", msg, Ui.ACCENT, true);
            act.recordLog("TX →", msg, Ui.ACCENT);
        }
    }

    @Override
    public void onBlocked() {
        act.toast("总开关已关闭，请先打开电源总开关");
    }

    @Override
    public void onEditItem(int index) {
        if (index < 0 || index >= panel.getItems().size()) return;
        showEditDialog(index);
    }

    @Override
    public void onLayoutChanged() {
        save();
    }

    /** 面板页收到设备回传 */
    public void onRx(byte[] bytes) {
        panel.onRx(bytes);
    }

    /** 面板页收到设备回传（带流式解码文本） */
    public void onRx(byte[] bytes, String text) {
        panel.onRx(bytes, text);
    }

    private TextView label(Context ctx, String s) {
        TextView t = Ui.text(ctx, s, 12, Ui.SUB, true);
        t.setPadding(0, Ui.dp(ctx, 8), 0, Ui.dp(ctx, 3));
        return t;
    }

    private TextView tip(Context ctx, String s) {
        TextView t = Ui.text(ctx, s, 11, Ui.PURPLE, false);
        t.setPadding(0, Ui.dp(ctx, 4), 0, 0);
        return t;
    }

    private EditText addField(LinearLayout box, Context ctx, String label, String value, String hintText) {
        box.addView(label(ctx, label), Ui.lpMatchWrap());
        EditText et = Ui.edit(ctx, hintText, 14);
        et.setText(value == null ? "" : value);
        box.addView(et, Ui.lpMatchWrap());
        return et;
    }

    /** 返回一条指令实际发出的十六进制 + 字节数，便于确认是否多了换行 */
    private String previewCmd(String cmd, boolean newline, boolean hex) {
        if (cmd == null || cmd.isEmpty()) return "（空，不发送）";
        if (hex) {
            byte[] b = PanelView.parseHex(cmd);
            if (b == null) return "HEX 格式不正确";
            return Ui.hex(b) + "  （" + b.length + " 字节）";
        }
        byte[] b = (cmd + (newline ? "\n" : "")).getBytes(java.nio.charset.StandardCharsets.UTF_8);
        return Ui.hex(b) + "  （" + b.length + " 字节，" + (newline ? "含换行 \\n" : "不含换行") + "）";
    }

    private static String typeNameOf(int type) {
        switch (type) {
            case RemoteItem.TYPE_JOY: return "摇杆";
            case RemoteItem.TYPE_BTN: return "矩形按钮";
            case RemoteItem.TYPE_ROUND: return "圆形按钮";
            case RemoteItem.TYPE_SLIDER: return "滑条";
            case RemoteItem.TYPE_POWER: return "电源总开关";
            case RemoteItem.TYPE_LED: return "状态指示灯";
            case RemoteItem.TYPE_TEXT: return "信息文本框";
            case RemoteItem.TYPE_WAVE: return "波形绘图";
            default: return "控件";
        }
    }

    private void showEditDialog(final int index) {
        final RemoteItem it = panel.getItems().get(index);
        final Context ctx = act;
        int pad = Ui.dp(ctx, 18);
        final int type = it.type;
        final boolean isJoy = type == RemoteItem.TYPE_JOY;
        final boolean isSlider = type == RemoteItem.TYPE_SLIDER;
        final boolean isBtn = type == RemoteItem.TYPE_BTN || type == RemoteItem.TYPE_ROUND;
        final boolean isPower = type == RemoteItem.TYPE_POWER;
        final boolean isLed = type == RemoteItem.TYPE_LED;
        final boolean isText = type == RemoteItem.TYPE_TEXT;
        final boolean isWave = type == RemoteItem.TYPE_WAVE;
        final String typeName = typeNameOf(type);

        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(VERTICAL);
        box.setPadding(pad, Ui.dp(ctx, 8), pad, Ui.dp(ctx, 4));

        // 名称
        box.addView(label(ctx, "名称"), Ui.lpMatchWrap());
        final EditText nameEt = Ui.edit(ctx, "控件名称", 14);
        nameEt.setText(it.name);
        box.addView(nameEt, Ui.lpMatchWrap());

        // 尺寸
        String sizeTip = "尺寸（dp，控件越大越大）";
        if (isText) sizeTip = "尺寸（dp：宽≈2.3倍，高≈1.3倍，建议 110~200）";
        if (isWave) sizeTip = "尺寸（dp：宽≈2.4倍，高=尺寸，建议 110~170）";
        if (isLed) sizeTip = "尺寸（dp：宽≈1.5倍，建议 80~120）";
        box.addView(label(ctx, sizeTip), Ui.lpMatchWrap());
        final EditText sizeEt = Ui.edit(ctx, "尺寸", 14);
        sizeEt.setInputType(InputType.TYPE_CLASS_NUMBER);
        sizeEt.setText(String.valueOf(it.size));
        box.addView(sizeEt, Ui.lpMatchWrap());

        // ===== 摇杆 =====
        final EditText deadEt, upEt, downEt, leftEt, rightEt, upLeftEt, upRightEt, downLeftEt, downRightEt, originEt, periodEt;
        final CheckBox dirCb;
        if (isJoy) {
            box.addView(label(ctx, "死区（%，0~40，越小越灵敏）"), Ui.lpMatchWrap());
            deadEt = Ui.edit(ctx, "死区", 14);
            deadEt.setInputType(InputType.TYPE_CLASS_NUMBER);
            deadEt.setText(String.valueOf(it.dead));
            box.addView(deadEt, Ui.lpMatchWrap());
            dirCb = Ui.check(ctx, "方向指令模式（8 方向 + 原点指令）");
            dirCb.setChecked(it.joyMode == 1);
            box.addView(dirCb, Ui.lpMatchWrap());
            upEt = addField(box, ctx, "前进指令（向上推）", it.cmdUp, "例如 W");
            downEt = addField(box, ctx, "后退指令（向下拉）", it.cmdDown, "例如 S");
            leftEt = addField(box, ctx, "左指令（向左推，可留空）", it.cmdLeft, "例如 A");
            rightEt = addField(box, ctx, "右指令（向右推，可留空）", it.cmdRight, "例如 D");
            upLeftEt = addField(box, ctx, "左前指令（左上斜推，可留空）", it.cmdUpLeft, "可留空");
            upRightEt = addField(box, ctx, "右前指令（右上斜推，可留空）", it.cmdUpRight, "可留空");
            downLeftEt = addField(box, ctx, "左后指令（左下斜推，可留空）", it.cmdDownLeft, "可留空");
            downRightEt = addField(box, ctx, "右后指令（右下斜推，可留空）", it.cmdDownRight, "可留空");
            originEt = addField(box, ctx, "原点指令（松开 / 回到中心时自动发送，可留空）", it.originCmd, "例如 Q");
            box.addView(label(ctx, "周期发送间隔（毫秒，0=不周期；按住方向时每隔多久重发一次）"), Ui.lpMatchWrap());
            periodEt = Ui.edit(ctx, "例如 500", 14);
            periodEt.setInputType(InputType.TYPE_CLASS_NUMBER);
            periodEt.setText(String.valueOf(it.periodMs));
            box.addView(periodEt, Ui.lpMatchWrap());
            box.addView(tip(ctx, "斜向没填指令时会自动使用主轴方向指令。\n按住方向立刻发一次，之后按周期重发；松手回到中心发原点指令。"), Ui.lpMatchWrap());
        } else {
            deadEt = upEt = downEt = leftEt = rightEt = upLeftEt = upRightEt = downLeftEt = downRightEt = originEt = periodEt = null;
            dirCb = null;
        }

        // ===== 按钮（矩形 / 圆形） =====
        final CheckBox toggleCb;
        if (isBtn) {
            toggleCb = Ui.check(ctx, "切换模式（点一下保持，再点一下取消）");
            toggleCb.setChecked(it.btnMode == 1);
            box.addView(toggleCb, Ui.lpMatchWrap());
            box.addView(tip(ctx, "不勾 = 单击模式：按下时发「按下指令」，松手时发「松开指令」。\n勾选 = 切换模式：第一次点击发「点击指令」并高亮保持，第二次点击发「再次点击指令」并恢复。"), Ui.lpMatchWrap());
        } else {
            toggleCb = null;
        }

        // ===== 滑条 =====
        final CheckBox segCb;
        final EditText segEt;
        if (isSlider) {
            segCb = Ui.check(ctx, "分段指令模式（自定义多少速度时发送什么指令）");
            segCb.setChecked(it.sliderMode == 1);
            box.addView(segCb, Ui.lpMatchWrap());
            box.addView(tip(ctx, "每行一档：速度:指令（速度 0~100）\n例如：\n0:0\n30:1\n60:2\n90:3\n拖动滑条时，按当前速度命中「不超过它的最高一档」发对应指令，换档才发。"), Ui.lpMatchWrap());
            segEt = Ui.edit(ctx, "0:0", 14);
            segEt.setSingleLine(false);
            segEt.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            segEt.setMinLines(4);
            segEt.setGravity(Gravity.TOP | Gravity.START);
            segEt.setText(it.segments == null ? "" : it.segments);
            box.addView(segEt, Ui.lpMatchWrap());
            box.addView(Ui.space(ctx, 6));
        } else {
            segCb = null;
            segEt = null;
        }

        // ===== 电源总开关 =====
        final EditText onEt, offEt;
        final CheckBox masterCb, initOnCb;
        if (isPower) {
            onEt = addField(box, ctx, "打开时发送的指令", it.onCmd, "例如 1");
            offEt = addField(box, ctx, "关闭时发送的指令", it.offCmd, "例如 0");
            masterCb = Ui.check(ctx, "作为总开关：关闭时屏蔽面板其它控件的发送");
            masterCb.setChecked(it.master);
            box.addView(masterCb, Ui.lpMatchWrap());
            initOnCb = Ui.check(ctx, "进入界面时初始状态为 开");
            initOnCb.setChecked(it.initOn);
            box.addView(initOnCb, Ui.lpMatchWrap());
            box.addView(tip(ctx, "圆形电源图标：亮 = 开，灰 = 关；点一下切换并发送对应指令。\n总开关自己的开/关指令不会被屏蔽。"), Ui.lpMatchWrap());
        } else {
            onEt = offEt = null;
            masterCb = initOnCb = null;
        }

        // ===== 状态指示灯 =====
        final CheckBox ledDataCb;
        final EditText kwEt, holdEt;
        final Spinner colorSp;
        if (isLed) {
            ledDataCb = Ui.check(ctx, "数据触发模式（不勾 = 连接状态：连上设备就亮）");
            ledDataCb.setChecked(it.ledMode == 1);
            box.addView(ledDataCb, Ui.lpMatchWrap());
            kwEt = addField(box, ctx, "触发关键词（收到的数据里包含它就点亮，留空=收到任何数据都亮）", it.ledKeyword, "例如 OK 或 1");
            box.addView(label(ctx, "点亮保持时间（毫秒）"), Ui.lpMatchWrap());
            holdEt = Ui.edit(ctx, "例如 800", 14);
            holdEt.setInputType(InputType.TYPE_CLASS_NUMBER);
            holdEt.setText(String.valueOf(it.ledHoldMs));
            box.addView(holdEt, Ui.lpMatchWrap());
            box.addView(label(ctx, "灯光颜色"), Ui.lpMatchWrap());
            colorSp = new Spinner(ctx);
            ArrayAdapter<String> ad = new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_item,
                    new String[]{"绿色", "红色", "黄色（琥珀）", "蓝色（青色）"});
            ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            colorSp.setAdapter(ad);
            colorSp.setSelection(Math.max(0, Math.min(3, it.ledColor)));
            box.addView(colorSp, Ui.lpMatchWrap());
            box.addView(tip(ctx, "连接状态模式：经典蓝牙或 BLE 任一连接即点亮，断开熄灭。\n数据触发模式：收到含关键词的数据时点亮指定毫秒后熄灭。"), Ui.lpMatchWrap());
        } else {
            ledDataCb = null;
            kwEt = holdEt = null;
            colorSp = null;
        }

        // ===== 信息文本框 =====
        final CheckBox showTxCb;
        final EditText linesEt;
        if (isText) {
            showTxCb = Ui.check(ctx, "显示发送记录（TX）");
            showTxCb.setChecked(it.showTx);
            box.addView(showTxCb, Ui.lpMatchWrap());
            box.addView(label(ctx, "最多保留行数（20~2000）"), Ui.lpMatchWrap());
            linesEt = Ui.edit(ctx, "200", 14);
            linesEt.setInputType(InputType.TYPE_CLASS_NUMBER);
            linesEt.setText(String.valueOf(it.maxLines));
            box.addView(linesEt, Ui.lpMatchWrap());
            box.addView(tip(ctx, "实时显示连接状态、设备回传（RX ←）和发送记录（TX →），可上下滑动查看。"), Ui.lpMatchWrap());
        } else {
            showTxCb = null;
            linesEt = null;
        }

        // ===== 波形绘图 =====
        final EditText chEt, pointsEt;
        if (isWave) {
            box.addView(label(ctx, "通道数（1~3）"), Ui.lpMatchWrap());
            chEt = Ui.edit(ctx, "2", 14);
            chEt.setInputType(InputType.TYPE_CLASS_NUMBER);
            chEt.setText(String.valueOf(it.channels));
            box.addView(chEt, Ui.lpMatchWrap());
            box.addView(label(ctx, "显示点数（30~600，窗口宽度）"), Ui.lpMatchWrap());
            pointsEt = Ui.edit(ctx, "120", 14);
            pointsEt.setInputType(InputType.TYPE_CLASS_NUMBER);
            pointsEt.setText(String.valueOf(it.points));
            box.addView(pointsEt, Ui.lpMatchWrap());
            box.addView(tip(ctx, "设备每回传一行数字就画一个点：\n· 2 通道：回传 \"12.5,48\" → 通道1=12.5 通道2=48\n· 1 通道：回传 \"3.85\" → 画电压曲线\n数字可以是整数或小数，其它文字会被忽略。"), Ui.lpMatchWrap());
        } else {
            chEt = pointsEt = null;
        }

        // ===== 指令 / 模板 =====
        final EditText tplEt, relEt;
        final CheckBox nlCb, hexCb;
        final TextView pv, pv2;
        if (isJoy || isBtn || isSlider) {
            String tplLabel, tplTip;
            if (isJoy) {
                tplLabel = "模板模式发送格式（仅未勾选方向指令模式时生效）";
                tplTip = "占位符：{X} {Y} 为 -100~100 整数（向上为正），{x} {y} 为 -1.00~1.00 小数。\n示例：{X},{Y} → 发送 12,-30";
            } else if (isBtn) {
                tplLabel = "点击 / 按下时发送的指令";
                tplTip = "示例：1 或 START ；勾选 HEX 后填 01 02 0A";
            } else {
                tplLabel = "模板模式发送格式（仅未勾选分段指令模式时生效，{V}=0~100）";
                tplTip = "示例：{V} → 发送 50 ；  S{V} → 发送 S50";
            }
            box.addView(label(ctx, tplLabel), Ui.lpMatchWrap());
            tplEt = Ui.edit(ctx, "", 14);
            tplEt.setText(it.template == null ? "" : it.template);
            box.addView(tplEt, Ui.lpMatchWrap());
            box.addView(tip(ctx, tplTip), Ui.lpMatchWrap());
            if (isBtn) {
                box.addView(label(ctx, "松开 / 再次点击时发送的指令（可留空）"), Ui.lpMatchWrap());
                relEt = Ui.edit(ctx, "例如 0", 14);
                relEt.setText(it.release == null ? "" : it.release);
                box.addView(relEt, Ui.lpMatchWrap());
                box.addView(tip(ctx, "单击模式 = 松手时发送；切换模式 = 第二次点击时发送"), Ui.lpMatchWrap());
            } else relEt = null;
            nlCb = Ui.check(ctx, "发送时在末尾加换行符 \\n（默认不勾，要发纯「W」就保持不勾）");
            nlCb.setChecked(it.newline);
            box.addView(nlCb, Ui.lpMatchWrap());
            hexCb = Ui.check(ctx, "按 HEX 发送（把内容当十六进制字节，如 01 02 0A；普通文字不要勾）");
            hexCb.setChecked(it.hex);
            box.addView(hexCb, Ui.lpMatchWrap());
            pv = Ui.text(ctx, "", 12, Ui.OK, true);
            pv.setPadding(0, Ui.dp(ctx, 8), 0, 0);
            pv2 = Ui.text(ctx, "", 12, Ui.OK, true);
            box.addView(pv, Ui.lpMatchWrap());
            box.addView(pv2, Ui.lpMatchWrap());
        } else {
            tplEt = relEt = null;
            nlCb = hexCb = null;
            pv = pv2 = null;
        }
        final CheckBox pNlCb;
        final CheckBox pHexCb;
        final TextView pPv;
        if (isPower) {
            pNlCb = Ui.check(ctx, "发送时在末尾加换行符 \\n（默认不勾）");
            pNlCb.setChecked(it.newline);
            box.addView(pNlCb, Ui.lpMatchWrap());
            pHexCb = Ui.check(ctx, "按 HEX 发送（如 01 02 0A）");
            pHexCb.setChecked(it.hex);
            box.addView(pHexCb, Ui.lpMatchWrap());
            pPv = Ui.text(ctx, "", 12, Ui.OK, true);
            pPv.setPadding(0, Ui.dp(ctx, 8), 0, 0);
            box.addView(pPv, Ui.lpMatchWrap());
        } else {
            pNlCb = pHexCb = null;
            pPv = null;
        }

        // ===== 实时预览 =====
        final Runnable refresh = new Runnable() {
            @Override
            public void run() {
                if (isPower) {
                    boolean nl = pNlCb.isChecked(), hx = pHexCb.isChecked();
                    pPv.setText("打开实际发送: " + previewCmd(onEt.getText().toString().trim(), nl, hx)
                            + "\n关闭实际发送: " + previewCmd(offEt.getText().toString().trim(), nl, hx));
                    return;
                }
                if (!isJoy && !isBtn && !isSlider) return;
                boolean nl = nlCb.isChecked();
                boolean hx = hexCb.isChecked();
                if (isBtn) {
                    String t = tplEt.getText().toString().trim();
                    String r = relEt.getText().toString().trim();
                    pv.setText("实际发送（点击/按下）: " + previewCmd(t, nl, hx));
                    pv2.setText("实际发送（松开/再次点击）: " + previewCmd(r, nl, hx));
                } else if (isJoy) {
                    String t = tplEt.getText().toString();
                    String up = upEt.getText().toString().trim();
                    String og = originEt.getText().toString().trim();
                    if (t.contains("{X}") || t.contains("{Y}") || t.contains("{x}") || t.contains("{y}")) {
                        pv.setText("模板模式实际发送: 按坐标实时生成，如 " + t.replace("{X}", "12").replace("{Y}", "-30").replace("{x}", "0.12").replace("{y}", "-0.30") + (nl ? "\\n" : ""));
                    } else {
                        pv.setText("模板模式实际发送: " + previewCmd(t, nl, hx));
                    }
                    pv2.setText("方向模式 前进实际发送: " + previewCmd(up, nl, hx) + "    原点实际发送: " + previewCmd(og, nl, hx));
                } else {
                    if (segCb.isChecked()) {
                        String seg = segEt.getText().toString();
                        String err = PanelView.validateSegments(seg);
                        if (err != null) {
                            pv.setText("分段指令: " + err);
                            pv2.setText("");
                        } else {
                            int th50 = PanelView.segThreshold(seg, 50);
                            String c50 = th50 == Integer.MIN_VALUE ? "" : PanelView.segCmd(seg, th50);
                            pv.setText("分段模式（示例 速度50 命中 " + (th50 == Integer.MIN_VALUE ? "无" : th50 + " 档") + "）: " + previewCmd(c50, nl, hx));
                            pv2.setText("按当前速度命中不超过它的最高一档发送，换档才发");
                        }
                    } else {
                        String t = tplEt.getText().toString();
                        pv.setText("实际发送（示例 V=50）: " + previewCmd(t.replace("{V}", "50"), nl, hx));
                        pv2.setText("");
                    }
                }
            }
        };
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                refresh.run();
            }
        };
        android.widget.CompoundButton.OnCheckedChangeListener chkListener =
                new android.widget.CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                        refresh.run();
                    }
                };
        if (tplEt != null) tplEt.addTextChangedListener(watcher);
        if (relEt != null) relEt.addTextChangedListener(watcher);
        if (upEt != null) upEt.addTextChangedListener(watcher);
        if (originEt != null) originEt.addTextChangedListener(watcher);
        if (segEt != null) segEt.addTextChangedListener(watcher);
        if (isPower) {
            onEt.addTextChangedListener(watcher);
            offEt.addTextChangedListener(watcher);
            pNlCb.setOnCheckedChangeListener(chkListener);
            pHexCb.setOnCheckedChangeListener(chkListener);
        } else if (isJoy || isBtn || isSlider) {
            nlCb.setOnCheckedChangeListener(chkListener);
            hexCb.setOnCheckedChangeListener(chkListener);
            if (segCb != null) segCb.setOnCheckedChangeListener(chkListener);
        }
        refresh.run();

        ScrollView sv = new ScrollView(ctx);
        sv.addView(box, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        final AlertDialog dlg = new AlertDialog.Builder(ctx)
                .setTitle("编辑" + typeName)
                .setView(sv)
                .setPositiveButton("确定", null)
                .setNeutralButton("删除", null)
                .setNegativeButton("取消", null)
                .create();
        dlg.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                String nm = nameEt.getText().toString().trim();
                if (nm.isEmpty()) nm = typeName;
                int size;
                try {
                    size = Integer.parseInt(sizeEt.getText().toString().trim());
                } catch (Exception e) {
                    size = it.size;
                }
                size = Math.max(40, Math.min(420, size));

                // ===== 摇杆校验与取值 =====
                int dead = it.dead;
                String up = "", down = "", leftcmd = "", right = "", upLeft = "", upRight = "", downLeft = "", downRight = "", origin = "";
                int period = 0;
                boolean dirOn = false;
                boolean hexOn = false;
                if (isJoy) {
                    try {
                        dead = Integer.parseInt(deadEt.getText().toString().trim());
                    } catch (Exception e) {
                        dead = it.dead;
                    }
                    dead = Math.max(0, Math.min(40, dead));
                    dirOn = dirCb.isChecked();
                    hexOn = hexCb.isChecked();
                    up = upEt.getText().toString().trim();
                    down = downEt.getText().toString().trim();
                    leftcmd = leftEt.getText().toString().trim();
                    right = rightEt.getText().toString().trim();
                    upLeft = upLeftEt.getText().toString().trim();
                    upRight = upRightEt.getText().toString().trim();
                    downLeft = downLeftEt.getText().toString().trim();
                    downRight = downRightEt.getText().toString().trim();
                    origin = originEt.getText().toString().trim();
                    try {
                        period = Integer.parseInt(periodEt.getText().toString().trim());
                    } catch (Exception e) {
                        period = 0;
                    }
                    period = Math.max(0, Math.min(60000, period));
                    if (dirOn && up.isEmpty() && down.isEmpty() && leftcmd.isEmpty() && right.isEmpty()
                            && upLeft.isEmpty() && upRight.isEmpty() && downLeft.isEmpty() && downRight.isEmpty()) {
                        act.toast("方向指令模式下请至少填写一个方向指令");
                        return;
                    }
                    if (dirOn && hexOn) {
                        String[] cs = {up, down, leftcmd, right, upLeft, upRight, downLeft, downRight, origin};
                        for (String c : cs) {
                            if (!c.isEmpty() && PanelView.parseHex(c) == null) {
                                act.toast("HEX 格式不正确：" + c + "（示例：01 02 0A）");
                                return;
                            }
                        }
                    }
                }

                // ===== 按钮 / 滑条 =====
                boolean segOn = false;
                String seg = "";
                String tpl = "";
                String rel = "";
                if (isBtn || isSlider) {
                    hexOn = hexCb.isChecked();
                    tpl = tplEt.getText().toString().trim();
                    if (isSlider) {
                        segOn = segCb.isChecked();
                        seg = segEt.getText().toString();
                        if (segOn) {
                            String err = PanelView.validateSegments(seg);
                            if (err != null) {
                                act.toast(err);
                                return;
                            }
                            if (hexOn) {
                                for (String line : seg.split("\n")) {
                                    String s = line.trim();
                                    if (s.isEmpty()) continue;
                                    int ix = s.indexOf(':');
                                    if (ix < 0) ix = s.indexOf('：');
                                    if (ix < 0) ix = s.indexOf('=');
                                    if (ix < 0) ix = s.indexOf(',');
                                    if (ix < 0) ix = s.indexOf('，');
                                    String c = s.substring(ix + 1).trim();
                                    if (!c.isEmpty() && PanelView.parseHex(c) == null) {
                                        act.toast("分段指令的 HEX 格式不正确：" + c);
                                        return;
                                    }
                                }
                            }
                        }
                    }
                    if (tpl.isEmpty()) {
                        boolean canEmpty = isBtn || (isSlider && segOn);
                        if (!canEmpty) {
                            act.toast("发送格式不能为空");
                            return;
                        }
                    }
                    if (hexOn && !tpl.isEmpty() && PanelView.parseHex(tpl) == null) {
                        act.toast("HEX 格式不正确，示例：01 02 0A");
                        return;
                    }
                    if (isBtn) {
                        rel = relEt.getText().toString().trim();
                        if (hexOn && !rel.isEmpty() && PanelView.parseHex(rel) == null) {
                            act.toast("松开/再次点击指令的 HEX 格式不正确，示例：01 02 0A");
                            return;
                        }
                    }
                }

                // ===== 电源总开关校验 =====
                if (isPower) {
                    hexOn = pHexCb.isChecked();
                    String onC = onEt.getText().toString().trim();
                    String offC = offEt.getText().toString().trim();
                    if (onC.isEmpty() && offC.isEmpty()) {
                        act.toast("打开/关闭指令至少填一个");
                        return;
                    }
                    if (hexOn) {
                        if (!onC.isEmpty() && PanelView.parseHex(onC) == null) {
                            act.toast("打开指令 HEX 格式不正确");
                            return;
                        }
                        if (!offC.isEmpty() && PanelView.parseHex(offC) == null) {
                            act.toast("关闭指令 HEX 格式不正确");
                            return;
                        }
                    }
                    it.onCmd = onC;
                    it.offCmd = offC;
                    it.master = masterCb.isChecked();
                    it.initOn = initOnCb.isChecked();
                    it.newline = pNlCb.isChecked();
                    it.hex = hexOn;
                }

                // ===== 指示灯 =====
                if (isLed) {
                    it.ledMode = ledDataCb.isChecked() ? 1 : 0;
                    it.ledKeyword = kwEt.getText().toString().trim();
                    try {
                        it.ledHoldMs = Integer.parseInt(holdEt.getText().toString().trim());
                    } catch (Exception e) {
                        it.ledHoldMs = 800;
                    }
                    it.ledHoldMs = Math.max(100, Math.min(10000, it.ledHoldMs));
                    it.ledColor = colorSp.getSelectedItemPosition();
                }

                // ===== 文本框 =====
                if (isText) {
                    it.showTx = showTxCb.isChecked();
                    try {
                        it.maxLines = Integer.parseInt(linesEt.getText().toString().trim());
                    } catch (Exception e) {
                        it.maxLines = 200;
                    }
                    it.maxLines = Math.max(20, Math.min(2000, it.maxLines));
                }

                // ===== 波形 =====
                if (isWave) {
                    try {
                        it.channels = Integer.parseInt(chEt.getText().toString().trim());
                    } catch (Exception e) {
                        it.channels = 2;
                    }
                    it.channels = Math.max(1, Math.min(3, it.channels));
                    try {
                        it.points = Integer.parseInt(pointsEt.getText().toString().trim());
                    } catch (Exception e) {
                        it.points = 120;
                    }
                    it.points = Math.max(30, Math.min(600, it.points));
                }

                // ===== 写入 =====
                it.name = nm;
                it.size = size;
                if (isJoy) {
                    it.dead = dead;
                    it.template = tplEt.getText().toString().trim();
                    it.newline = nlCb.isChecked();
                    it.hex = hexOn;
                    it.joyMode = dirOn ? 1 : 0;
                    it.cmdUp = up;
                    it.cmdDown = down;
                    it.cmdLeft = leftcmd;
                    it.cmdRight = right;
                    it.cmdUpLeft = upLeft;
                    it.cmdUpRight = upRight;
                    it.cmdDownLeft = downLeft;
                    it.cmdDownRight = downRight;
                    it.originCmd = origin;
                    it.periodMs = period;
                }
                if (isBtn) {
                    it.template = tpl;
                    it.release = rel;
                    it.newline = nlCb.isChecked();
                    it.hex = hexOn;
                    it.btnMode = toggleCb.isChecked() ? 1 : 0;
                    it.latched = false;
                }
                if (isSlider) {
                    it.template = tpl;
                    it.newline = nlCb.isChecked();
                    it.hex = hexOn;
                    it.sliderMode = segOn ? 1 : 0;
                    it.segments = seg;
                }
                hideKeyboard();
                panel.sync();
                replayHistory();
                save();
                act.toast("已保存：" + nm);
                dlg.dismiss();
            }
        });
        dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (index >= 0 && index < panel.getItems().size()) {
                    panel.getItems().remove(index);
                    panel.sync();
                    replayHistory();
                    save();
                }
                dlg.dismiss();
            }
        });
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) act.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && act.getCurrentFocus() != null) {
                imm.hideSoftInputFromWindow(act.getCurrentFocus().getWindowToken(), 0);
            }
        } catch (Exception ignored) {
        }
    }
}
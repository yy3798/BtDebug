package com.gitee.luodeyu.btdbg;

import org.json.JSONObject;

/** 面板控件模型（摇杆 / 矩形按钮 / 滑条 / 圆形按钮 / 电源总开关 / 状态指示灯 / 信息文本框 / 波形绘图） */
public class RemoteItem {
    public static final int TYPE_JOY = 0;
    public static final int TYPE_BTN = 1;
    public static final int TYPE_SLIDER = 2;
    public static final int TYPE_ROUND = 3;   // 圆形按钮
    public static final int TYPE_POWER = 4;   // 电源样式总开关
    public static final int TYPE_LED = 5;     // 状态指示灯
    public static final int TYPE_TEXT = 6;    // 信息文本框
    public static final int TYPE_WAVE = 7;    // 波形绘图组件

    public int type = TYPE_JOY;
    public String name = "控件";
    public float x = 0.5f;      // 中心点相对面板宽度的比例 0~1
    public float y = 0.5f;      // 中心点相对面板高度的比例 0~1
    public int size = 130;      // 尺寸（dp）
    public int dead = 12;       // 摇杆死区（百分比 0~40）
    public String template = "{X},{Y}"; // 摇杆模板模式；滑条模板 {V}；按钮点击/按下指令
    public boolean newline = false;     // 文本指令末尾是否追加换行 \n（默认不加）
    public boolean hex = false;         // 按 HEX 解析发送内容
    public String release = "";         // 按钮：单击模式=松开指令；切换模式=再次点击时的指令

    // ===== 摇杆 =====
    public int joyMode = 1;             // 0=连续坐标模板模式  1=方向指令模式（默认）
    public String cmdUp = "W";          // 前进（上）
    public String cmdDown = "S";        // 后退（下）
    public String cmdLeft = "A";        // 左
    public String cmdRight = "D";       // 右
    public String cmdUpLeft = "";       // 左前（左上）
    public String cmdUpRight = "";      // 右前（右上）
    public String cmdDownLeft = "";     // 左后（左下）
    public String cmdDownRight = "";    // 右后（右下）
    public String originCmd = "Q";      // 原点指令：松开 / 回到中心时发送
    public int periodMs = 500;          // 周期发送间隔（毫秒），0=不周期；仅方向指令模式生效

    // ===== 按钮（矩形 / 圆形通用） =====
    public int btnMode = 0;             // 0=单击（按下发一次、松开发一次）  1=切换（点一下保持，再点一下取消）
    public boolean latched = false;     // 切换模式当前是否处于保持状态（不保存）

    // ===== 滑条 =====
    public int sliderMode = 0;          // 0=模板模式（{V}）  1=分段指令模式（按速度区间发不同指令）
    public String segments = "";        // 分段指令：每行 "速度:指令"，如 0:0\n30:1\n60:2

    // ===== 电源样式总开关 =====
    public String onCmd = "1";          // 打开时发送的指令
    public String offCmd = "0";         // 关闭时发送的指令
    public boolean master = true;       // 作为总开关：关闭时屏蔽面板其他控件的发送
    public boolean initOn = true;       // 初始状态是否为开（打开界面时）

    // ===== 状态指示灯 =====
    public int ledMode = 0;             // 0=连接状态（连接设备即亮）  1=数据触发（收到含关键词的数据时亮一段时间）
    public String ledKeyword = "OK";    // 数据触发关键词
    public int ledHoldMs = 800;         // 数据触发亮灯保持时间（毫秒）
    public int ledColor = 0;            // 0 绿  1 红  2 黄  3 蓝

    // ===== 信息文本框 =====
    public int maxLines = 200;          // 最多保留行数
    public boolean showTx = true;       // 是否显示发送记录（TX）

    // ===== 波形绘图 =====
    public int channels = 2;            // 通道数 1~3
    public int points = 120;            // 显示点数（窗口宽度）

    public static RemoteItem joy(String name, float x, float y, int size) {
        RemoteItem it = new RemoteItem();
        it.type = TYPE_JOY;
        it.name = name;
        it.x = x;
        it.y = y;
        it.size = size;
        it.dead = 10;
        it.joyMode = 1;
        it.cmdUp = "W";
        it.cmdDown = "S";
        it.cmdLeft = "A";
        it.cmdRight = "D";
        it.cmdUpLeft = "";
        it.cmdUpRight = "";
        it.cmdDownLeft = "";
        it.cmdDownRight = "";
        it.originCmd = "Q";
        it.periodMs = 500;
        it.template = "{X},{Y}";
        it.newline = false;
        it.hex = false;
        return it;
    }

    public static RemoteItem button(String name, float x, float y, int size, String cmd) {
        RemoteItem it = new RemoteItem();
        it.type = TYPE_BTN;
        it.name = name;
        it.x = x;
        it.y = y;
        it.size = size;
        it.template = cmd;
        it.release = "";
        it.newline = false;
        it.hex = false;
        it.btnMode = 0;
        return it;
    }

    public static RemoteItem round(String name, float x, float y, int size, String cmd) {
        RemoteItem it = button(name, x, y, size, cmd);
        it.type = TYPE_ROUND;
        return it;
    }

    public static RemoteItem slider(String name, float x, float y, int size, String template) {
        RemoteItem it = new RemoteItem();
        it.type = TYPE_SLIDER;
        it.name = name;
        it.x = x;
        it.y = y;
        it.size = size;
        it.template = template;
        it.newline = false;
        it.hex = false;
        it.sliderMode = 0;
        it.segments = "";
        return it;
    }

    public static RemoteItem power(String name, float x, float y, int size) {
        RemoteItem it = new RemoteItem();
        it.type = TYPE_POWER;
        it.name = name;
        it.x = x;
        it.y = y;
        it.size = size;
        it.onCmd = "1";
        it.offCmd = "0";
        it.master = true;
        it.initOn = true;
        it.newline = false;
        it.hex = false;
        return it;
    }

    public static RemoteItem led(String name, float x, float y, int size) {
        RemoteItem it = new RemoteItem();
        it.type = TYPE_LED;
        it.name = name;
        it.x = x;
        it.y = y;
        it.size = size;
        it.ledMode = 0;
        it.ledColor = 0;
        return it;
    }

    public static RemoteItem textBox(String name, float x, float y, int size) {
        RemoteItem it = new RemoteItem();
        it.type = TYPE_TEXT;
        it.name = name;
        it.x = x;
        it.y = y;
        it.size = size;
        it.maxLines = 200;
        it.showTx = true;
        return it;
    }

    public static RemoteItem wave(String name, float x, float y, int size) {
        RemoteItem it = new RemoteItem();
        it.type = TYPE_WAVE;
        it.name = name;
        it.x = x;
        it.y = y;
        it.size = size;
        it.channels = 2;
        it.points = 120;
        return it;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("type", type);
            o.put("name", name);
            o.put("x", Double.parseDouble(Float.toString(x)));
            o.put("y", Double.parseDouble(Float.toString(y)));
            o.put("size", size);
            o.put("dead", dead);
            o.put("template", template);
            o.put("newline", newline);
            o.put("hex", hex);
            o.put("release", release);
            o.put("joyMode", joyMode);
            o.put("cmdUp", cmdUp);
            o.put("cmdDown", cmdDown);
            o.put("cmdLeft", cmdLeft);
            o.put("cmdRight", cmdRight);
            o.put("cmdUpLeft", cmdUpLeft);
            o.put("cmdUpRight", cmdUpRight);
            o.put("cmdDownLeft", cmdDownLeft);
            o.put("cmdDownRight", cmdDownRight);
            o.put("originCmd", originCmd);
            o.put("periodMs", periodMs);
            o.put("btnMode", btnMode);
            o.put("sliderMode", sliderMode);
            o.put("segments", segments);
            o.put("onCmd", onCmd);
            o.put("offCmd", offCmd);
            o.put("master", master);
            o.put("initOn", initOn);
            o.put("ledMode", ledMode);
            o.put("ledKeyword", ledKeyword);
            o.put("ledHoldMs", ledHoldMs);
            o.put("ledColor", ledColor);
            o.put("maxLines", maxLines);
            o.put("showTx", showTx);
            o.put("channels", channels);
            o.put("points", points);
        } catch (Exception ignored) {
        }
        return o;
    }

    public static RemoteItem fromJson(JSONObject o) {
        RemoteItem it = new RemoteItem();
        it.type = o.optInt("type", TYPE_JOY);
        it.name = o.optString("name", "控件");
        it.x = (float) o.optDouble("x", 0.5);
        it.y = (float) o.optDouble("y", 0.5);
        it.size = o.optInt("size", 130);
        it.dead = o.optInt("dead", 12);
        it.template = o.optString("template", "{X},{Y}");
        it.newline = o.optBoolean("newline", false);
        it.hex = o.optBoolean("hex", false);
        it.release = o.optString("release", "");
        it.joyMode = o.optInt("joyMode", 1);
        it.cmdUp = o.optString("cmdUp", "W");
        it.cmdDown = o.optString("cmdDown", "S");
        it.cmdLeft = o.optString("cmdLeft", "A");
        it.cmdRight = o.optString("cmdRight", "D");
        it.cmdUpLeft = o.optString("cmdUpLeft", "");
        it.cmdUpRight = o.optString("cmdUpRight", "");
        it.cmdDownLeft = o.optString("cmdDownLeft", "");
        it.cmdDownRight = o.optString("cmdDownRight", "");
        it.originCmd = o.optString("originCmd", "Q");
        it.periodMs = o.optInt("periodMs", 500);
        it.btnMode = o.optInt("btnMode", 0);
        it.sliderMode = o.optInt("sliderMode", 0);
        it.segments = o.optString("segments", "");
        it.onCmd = o.optString("onCmd", "1");
        it.offCmd = o.optString("offCmd", "0");
        it.master = o.optBoolean("master", true);
        it.initOn = o.optBoolean("initOn", true);
        it.ledMode = o.optInt("ledMode", 0);
        it.ledKeyword = o.optString("ledKeyword", "OK");
        it.ledHoldMs = o.optInt("ledHoldMs", 800);
        it.ledColor = o.optInt("ledColor", 0);
        it.maxLines = o.optInt("maxLines", 200);
        it.showTx = o.optBoolean("showTx", true);
        it.channels = o.optInt("channels", 2);
        it.points = o.optInt("points", 120);
        return it;
    }
}
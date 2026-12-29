package com.gitee.luodeyu.btdbg;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 自定义界面的「一个布局」：名称、屏幕方向、控件列表，以及本地存取 */
public class LayoutData {
    public static final String PREF = "bt_panel";
    private static final String KEY = "layouts_v2";

    public String id;
    public String name = "未命名";
    public int orientation = 0;   // 0 = 竖屏，1 = 横屏
    public String updated = "";
    public final List<RemoteItem> items = new ArrayList<>();

    public static String now() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date());
    }

    public static String newId() {
        return "L" + System.currentTimeMillis();
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("name", name);
            o.put("orientation", orientation);
            o.put("updated", updated);
            JSONArray arr = new JSONArray();
            for (RemoteItem it : items) arr.put(it.toJson());
            o.put("items", arr);
        } catch (Exception ignored) {
        }
        return o;
    }

    public static LayoutData fromJson(JSONObject o) {
        LayoutData d = new LayoutData();
        d.id = o.optString("id", newId());
        d.name = o.optString("name", "未命名");
        d.orientation = o.optInt("orientation", 0);
        d.updated = o.optString("updated", now());
        JSONArray arr = o.optJSONArray("items");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject io = arr.optJSONObject(i);
                if (io != null) d.items.add(RemoteItem.fromJson(io));
            }
        }
        return d;
    }

    /** 默认面板「摇杆面板」：摇杆（前进 W / 后退 S / 左 A / 右 D / 原点 Q，周期 500ms，不加换行）+ 左上角小号信息文本框 */
    public static List<RemoteItem> defaultItems() {
        List<RemoteItem> list = new ArrayList<>();
        list.add(RemoteItem.joy("摇杆", 0.5f, 0.58f, 180));
        list.add(defaultTextBox());
        return list;
    }

    /** 默认左上角小文本框（缩小版） */
    public static RemoteItem defaultTextBox() {
        return RemoteItem.textBox("信息框", 0.36f, 0.14f, 100);
    }

    /** 默认按钮面板「点击」：前 W / 后 S / 左 A / 右 D / 停止 Q + 左上角小号信息文本框 */
    public static List<RemoteItem> clickItems() {
        List<RemoteItem> list = new ArrayList<>();
        list.add(RemoteItem.button("停止", 0.80f, 0.30f, 92, "Q"));
        list.add(RemoteItem.button("前", 0.50f, 0.45f, 92, "W"));
        list.add(RemoteItem.button("左", 0.22f, 0.58f, 92, "A"));
        list.add(RemoteItem.button("右", 0.78f, 0.58f, 92, "D"));
        list.add(RemoteItem.button("后", 0.50f, 0.74f, 92, "S"));
        list.add(defaultTextBox());
        return list;
    }

    public static LayoutData createClickDefault() {
        LayoutData d = new LayoutData();
        d.id = "buttons";
        d.name = "点击";
        d.orientation = 0;
        d.updated = now();
        d.items.addAll(clickItems());
        return d;
    }

    private static final String KEY_MIGRATED = "migrated_v211";

    /** 旧版本已有布局升级：给「摇杆面板」补一个左上角小文本框，并补充默认按钮面板「点击」（只做一次） */
    private static void migrate(Context c, List<LayoutData> all, SharedPreferences sp) {
        if (sp.getBoolean(KEY_MIGRATED, false)) return;
        boolean changed = false;
        boolean hasClick = false;
        for (LayoutData d : all) {
            if ("buttons".equals(d.id) || "点击".equals(d.name)) hasClick = true;
        }
        for (LayoutData d : all) {
            if ("default".equals(d.id)) {
                boolean hasText = false;
                for (RemoteItem it : d.items) if (it.type == RemoteItem.TYPE_TEXT) hasText = true;
                if (!hasText) {
                    d.items.add(defaultTextBox());
                    changed = true;
                }
            }
        }
        if (!hasClick) {
            all.add(createClickDefault());
            changed = true;
        }
        if (changed) saveAll(c, all);
        sp.edit().putBoolean(KEY_MIGRATED, true).apply();
    }

    public static LayoutData createDefault() {
        LayoutData d = new LayoutData();
        d.id = "default";
        d.name = "摇杆面板";
        d.orientation = 0;
        d.updated = now();
        d.items.addAll(defaultItems());
        return d;
    }

    public static List<LayoutData> loadAll(Context c) {
        SharedPreferences sp = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        List<LayoutData> out = new ArrayList<>();
        String s = sp.getString(KEY, null);
        if (s != null) {
            try {
                JSONArray arr = new JSONArray(s);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null) out.add(fromJson(o));
                }
            } catch (Exception ignored) {
            }
        }
        if (out.isEmpty()) {
            out.add(createDefault());
            saveAll(c, out);
        }
        migrate(c, out, sp);
        return out;
    }

    public static void saveAll(Context c, List<LayoutData> list) {
        try {
            JSONArray arr = new JSONArray();
            for (LayoutData d : list) arr.put(d.toJson());
            c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public static LayoutData find(Context c, String id) {
        if (id == null) return null;
        for (LayoutData d : loadAll(c)) {
            if (id.equals(d.id)) return d;
        }
        return null;
    }

    /** 新增或更新一个布局（刷新修改时间） */
    public static void upsert(Context c, LayoutData d) {
        if (d == null) return;
        if (d.id == null) d.id = newId();
        d.updated = now();
        List<LayoutData> all = loadAll(c);
        boolean found = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id != null && all.get(i).id.equals(d.id)) {
                all.set(i, d);
                found = true;
                break;
            }
        }
        if (!found) all.add(d);
        saveAll(c, all);
    }

    public static void delete(Context c, String id) {
        List<LayoutData> all = loadAll(c);
        for (int i = all.size() - 1; i >= 0; i--) {
            if (id != null && id.equals(all.get(i).id)) all.remove(i);
        }
        saveAll(c, all);
    }

    /** 最近修改过的一个布局 */
    public static LayoutData mostRecent(Context c) {
        List<LayoutData> all = loadAll(c);
        LayoutData best = null;
        for (LayoutData d : all) {
            if (best == null || (d.updated != null && d.updated.compareTo(best.updated) > 0)) best = d;
        }
        return best;
    }
}
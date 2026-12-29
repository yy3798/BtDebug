package com.gitee.luodeyu.btdbg;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** 「自定义界面」列表页（图三风格）：顶部返回 / 标题 / 加号，每个布局一行（缩略图 + 名称 + 时间），可新建、重命名、复制、删除 */
public class LayoutListPage extends LinearLayout {
    private final MainActivity act;
    private final LinearLayout listBox;

    public LayoutListPage(MainActivity a) {
        super(a);
        act = a;
        setOrientation(VERTICAL);
        setBackgroundColor(Ui.BG);

        // 顶栏
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(a, 8), Ui.dp(a, 10), Ui.dp(a, 8), Ui.dp(a, 10));

        TextView back = Ui.text(a, "←", 24, Ui.TEXT, false);
        back.setGravity(Gravity.CENTER);
        back.setPadding(Ui.dp(a, 10), 0, Ui.dp(a, 10), 0);
        back.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                act.closeTop();
            }
        });
        bar.addView(back);

        TextView title = Ui.text(a, "界面列表", 20, Ui.TEXT, true);
        title.setGravity(Gravity.CENTER);
        bar.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView plus = Ui.text(a, "＋", 26, Ui.ACCENT, true);
        plus.setGravity(Gravity.CENTER);
        plus.setPadding(Ui.dp(a, 10), 0, Ui.dp(a, 10), 0);
        plus.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                showPropertyDialog(null);
            }
        });
        bar.addView(plus);
        addView(bar, Ui.lpMatchWrap());

        View line = new View(a);
        line.setBackgroundColor(0x14FFFFFF);
        addView(line, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(a, 0.6f))));

        ScrollView sv = new ScrollView(a);
        sv.setFillViewport(true);
        listBox = new LinearLayout(a);
        listBox.setOrientation(VERTICAL);
        int p = Ui.dp(a, 12);
        listBox.setPadding(p, p, p, p);
        sv.addView(listBox, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(sv, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

        refresh();
    }

    /** 重新读取布局列表并刷新界面（从面板页返回时会调用） */
    public void refresh() {
        listBox.removeAllViews();
        List<LayoutData> all = LayoutData.loadAll(act);
        for (final LayoutData d : all) {
            listBox.addView(makeRow(d));
        }
        TextView tip = Ui.text(act, "点右上角「＋」新建布局：设置名称和屏幕方向后，进入编辑添加控件；长按布局可重命名、复制、删除。", 11, Ui.SUB, false);
        tip.setPadding(Ui.dp(act, 4), Ui.dp(act, 12), Ui.dp(act, 4), 0);
        tip.setLineSpacing(Ui.dp(act, 2), 1.1f);
        listBox.addView(tip, Ui.lpMatchWrap());
    }

    private View makeRow(final LayoutData d) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(act, 12), Ui.dp(act, 12), Ui.dp(act, 12), Ui.dp(act, 12));
        row.setBackground(Ui.roundStroke(Ui.CARD, 16, 0xFF24365A, 1, act));

        PreviewThumb thumb = new PreviewThumb(act, d);
        int tw = Ui.dp(act, d.orientation == 1 ? 84 : 58);
        int th = Ui.dp(act, d.orientation == 1 ? 58 : 84);
        row.addView(thumb, new LinearLayout.LayoutParams(tw, th));
        row.addView(Ui.hspace(act, 14));

        LinearLayout texts = new LinearLayout(act);
        texts.setOrientation(VERTICAL);
        TextView name = Ui.text(act, d.name, 18, Ui.TEXT, false);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(name, Ui.lpMatchWrap());
        TextView time = Ui.text(act, d.updated == null ? "" : d.updated, 12, Ui.SUB, false);
        time.setPadding(0, Ui.dp(act, 5), 0, 0);
        texts.addView(time, Ui.lpMatchWrap());
        String info = (d.orientation == 1 ? "横屏" : "竖屏") + " · " + d.items.size() + " 个控件";
        TextView inf = Ui.text(act, info, 11, Ui.ACCENT, false);
        inf.setPadding(0, Ui.dp(act, 4), 0, 0);
        texts.addView(inf, Ui.lpMatchWrap());
        row.addView(texts, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        row.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                act.openLayout(d, false);
            }
        });
        row.setOnLongClickListener(new OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                new AlertDialog.Builder(act)
                        .setTitle("「" + d.name + "」")
                        .setItems(new String[]{"编辑名称 / 屏幕方向", "复制一个副本", "删除这个布局"}, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dlg, int which) {
                                if (which == 0) {
                                    showPropertyDialog(d);
                                } else if (which == 1) {
                                    LayoutData copy = LayoutData.fromJson(d.toJson());
                                    copy.id = LayoutData.newId();
                                    copy.name = d.name + " 副本";
                                    copy.updated = LayoutData.now();
                                    LayoutData.upsert(act, copy);
                                    refresh();
                                    act.toast("已复制");
                                } else {
                                    confirmDelete(d);
                                }
                            }
                        })
                        .setNegativeButton("取消", null)
                        .show();
                return true;
            }
        });
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(act, 10);
        row.setLayoutParams(lp);
        return row;
    }

    private void confirmDelete(final LayoutData d) {
        new AlertDialog.Builder(act)
                .setTitle("删除布局")
                .setMessage("确定删除「" + d.name + "」吗？删除后无法恢复。")
                .setPositiveButton("删除", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dlg, int which) {
                        LayoutData.delete(act, d.id);
                        refresh();
                        act.toast("已删除");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    /** 「界面属性」弹窗：界面名称 + 屏幕方向（竖屏 / 横屏），新建或编辑 */
    private void showPropertyDialog(final LayoutData editing) {
        final Context ctx = act;
        int pad = Ui.dp(ctx, 18);
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(VERTICAL);
        box.setPadding(pad, Ui.dp(ctx, 16), pad, Ui.dp(ctx, 12));

        TextView title = Ui.text(ctx, "界面属性", 19, Ui.TEXT, true);
        title.setGravity(Gravity.CENTER);
        box.addView(title, Ui.lpMatchWrap());
        box.addView(Ui.space(ctx, 12));

        box.addView(Ui.text(ctx, "界面名称", 13, Ui.SUB, true), Ui.lpMatchWrap());
        final EditText nameEt = Ui.edit(ctx, "请输入界面名称", 15);
        nameEt.setText(editing == null ? "" : editing.name);
        box.addView(nameEt, Ui.lpMatchWrap());
        box.addView(Ui.space(ctx, 12));

        box.addView(Ui.text(ctx, "屏幕方向", 13, Ui.SUB, true), Ui.lpMatchWrap());
        box.addView(Ui.space(ctx, 6));
        final int[] orient = {editing == null ? 0 : editing.orientation};
        final TextView[] opts = new TextView[2];
        opts[0] = Ui.text(ctx, "● 竖屏", 14, Ui.TEXT, true);
        opts[1] = Ui.text(ctx, "○ 横屏", 14, Ui.TEXT, true);
        for (final TextView o : opts) {
            o.setTextColor(Ui.ACCENT);
            o.setPadding(Ui.dp(ctx, 8), Ui.dp(ctx, 6), Ui.dp(ctx, 8), Ui.dp(ctx, 6));
            o.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    orient[0] = (v == opts[0]) ? 0 : 1;
                    updateOrient(opts, orient[0]);
                }
            });
            box.addView(o, Ui.lpMatchWrap());
        }
        updateOrient(opts, orient[0]);
        box.addView(Ui.space(ctx, 10));

        LinearLayout btns = new LinearLayout(ctx);
        btns.setOrientation(HORIZONTAL);
        TextView cancel = Ui.button(ctx, "取消", 0xFF3A4558, Ui.TEXT, 14);
        TextView ok = Ui.button(ctx, "确认", 0xFF0E7490, 0xFFE6FBFF, 14);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        btns.addView(cancel, blp);
        btns.addView(Ui.hspace(ctx, 12));
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        btns.addView(ok, blp2);
        box.addView(btns, Ui.lpMatchWrap());

        final AlertDialog dlg = new AlertDialog.Builder(ctx).setView(box).create();
        dlg.show();
        cancel.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                dlg.dismiss();
            }
        });
        ok.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                String nm = nameEt.getText().toString().trim();
                if (nm.isEmpty()) {
                    act.toast("请先输入界面名称");
                    return;
                }
                if (nm.length() > 20) nm = nm.substring(0, 20);
                hideKeyboard(v);
                dlg.dismiss();
                if (editing == null) {
                    LayoutData d = new LayoutData();
                    d.id = LayoutData.newId();
                    d.name = nm;
                    d.orientation = orient[0];
                    d.updated = LayoutData.now();
                    LayoutData.upsert(act, d);
                    refresh();
                    // 新建后直接进入编辑模式，方便添加控件
                    act.openLayout(d, true);
                } else {
                    editing.name = nm;
                    editing.orientation = orient[0];
                    LayoutData.upsert(act, editing);
                    refresh();
                    act.toast("已保存");
                }
            }
        });
    }

    private void updateOrient(TextView[] opts, int sel) {
        opts[0].setText(sel == 0 ? "● 竖屏" : "○ 竖屏");
        opts[1].setText(sel == 1 ? "● 横屏" : "○ 横屏");
        opts[0].setTextColor(sel == 0 ? Ui.ACCENT : Ui.SUB);
        opts[1].setTextColor(sel == 1 ? Ui.ACCENT : Ui.SUB);
    }

    private void hideKeyboard(View v) {
        try {
            InputMethodManager imm = (InputMethodManager) act.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
        } catch (Exception ignored) {
        }
    }
}

/** 布局缩略预览图：按控件的相对位置画出小图形 */
class PreviewThumb extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final LayoutData data;
    private final float d;

    PreviewThumb(Context c, LayoutData data) {
        super(c);
        this.data = data;
        d = c.getResources().getDisplayMetrics().density;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.4f * d);
        p.setColor(Ui.ACCENT);
        p.setStrokeCap(Paint.Cap.ROUND);
        pFill.setColor(0x6622D3EE);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        r.set(0.5f * d, 0.5f * d, w - 0.5f * d, h - 0.5f * d);
        pFill.setColor(0xFF152238);
        canvas.drawRoundRect(r, 8f * d, 8f * d, pFill);
        p.setColor(0xFF2B3D61);
        canvas.drawRoundRect(r, 8f * d, 8f * d, p);
        float pad = 4f * d;
        float iw = w - pad * 2, ih = h - pad * 2;
        p.setColor(Ui.ACCENT);
        for (RemoteItem it : data.items) {
            float cx = pad + it.x * iw;
            float cy = pad + it.y * ih;
            float s = Math.min(iw, ih);
            switch (it.type) {
                case RemoteItem.TYPE_JOY:
                    canvas.drawCircle(cx, cy, s * 0.16f, p);
                    canvas.drawCircle(cx, cy, s * 0.04f, p);
                    break;
                case RemoteItem.TYPE_BTN:
                    r.set(cx - s * 0.16f, cy - s * 0.07f, cx + s * 0.16f, cy + s * 0.07f);
                    canvas.drawRoundRect(r, 2f * d, 2f * d, p);
                    break;
                case RemoteItem.TYPE_ROUND:
                    canvas.drawCircle(cx, cy, s * 0.11f, p);
                    break;
                case RemoteItem.TYPE_SLIDER:
                    canvas.drawLine(cx - s * 0.2f, cy, cx + s * 0.2f, cy, p);
                    canvas.drawCircle(cx, cy, 2f * d, p);
                    break;
                case RemoteItem.TYPE_POWER:
                    canvas.drawCircle(cx, cy, s * 0.12f, p);
                    canvas.drawLine(cx, cy - s * 0.10f, cx, cy, p);
                    break;
                case RemoteItem.TYPE_LED:
                    pFill.setColor(Ui.OK);
                    canvas.drawCircle(cx, cy, s * 0.07f, pFill);
                    pFill.setColor(0xFF152238);
                    break;
                case RemoteItem.TYPE_TEXT:
                    r.set(cx - s * 0.26f, cy - s * 0.13f, cx + s * 0.26f, cy + s * 0.13f);
                    canvas.drawRoundRect(r, 2f * d, 2f * d, p);
                    canvas.drawLine(cx - s * 0.18f, cy - s * 0.04f, cx + s * 0.1f, cy - s * 0.04f, p);
                    break;
                case RemoteItem.TYPE_WAVE:
                    r.set(cx - s * 0.26f, cy - s * 0.13f, cx + s * 0.26f, cy + s * 0.13f);
                    canvas.drawRoundRect(r, 2f * d, 2f * d, p);
                    float l = cx - s * 0.18f, t = cy + s * 0.06f, m = cx - s * 0.04f, m2 = cx + s * 0.04f, rr = cx + s * 0.18f;
                    canvas.drawLine(l, t, m, cy - s * 0.07f, p);
                    canvas.drawLine(m, cy - s * 0.07f, m2, cy + s * 0.05f, p);
                    canvas.drawLine(m2, cy + s * 0.05f, rr, cy - s * 0.06f, p);
                    break;
                default:
                    break;
            }
        }
        if (data.items.isEmpty()) {
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(9f * getResources().getDisplayMetrics().scaledDensity);
            p.setColor(0xFF8EA3C4);
            canvas.drawText("空", w / 2f, h / 2f + 3f * d, p);
        }
    }
}
package com.gitee.luodeyu.btdbg;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 「实验室」首页：九宫格功能区（图二风格：3 列卡片图标 + 文字），颜色沿用深色+青色 */
public class LabPage extends ScrollView {
    private final MainActivity act;

    public LabPage(MainActivity a) {
        super(a);
        act = a;
        setBackgroundColor(Ui.BG);
        setFillViewport(true);

        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        addView(root, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        // 顶栏：居中标题「实验室」
        TextView title = Ui.text(a, "实验室", 21, Ui.TEXT, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, Ui.dp(a, 14), 0, Ui.dp(a, 14));
        root.addView(title, Ui.lpMatchWrap());
        View line = new View(a);
        line.setBackgroundColor(0x1FFFFFFF);
        root.addView(line, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(a, 0.6f))));

        LinearLayout grid = new LinearLayout(a);
        grid.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(a, 12);
        grid.setPadding(p, Ui.dp(a, 16), p, p);

        // 第一行：自定义界面 / 查找设备 / SPP 从机
        grid.addView(makeRow(new Card[]{
                new Card("自定义界面", GlyphView.ICON_LAYOUT, new Runnable() {
                    @Override
                    public void run() {
                        act.openLayoutList();
                    }
                }),
                new Card("查找设备", GlyphView.ICON_SEARCH, new Runnable() {
                    @Override
                    public void run() {
                        act.selectTab(0);
                    }
                }),
                new Card("SPP 从机", GlyphView.ICON_BT, new Runnable() {
                    @Override
                    public void run() {
                        act.openSppSlave();
                    }
                })
        }));
        grid.addView(Ui.space(a, 12));
        // 第二行：BLE 从机 / TCP 客户端 / 关于软件
        grid.addView(makeRow(new Card[]{
                new Card("BLE 从机", GlyphView.ICON_BLE, new Runnable() {
                    @Override
                    public void run() {
                        act.openBleSlave();
                    }
                }),
                new Card("TCP 客户端", GlyphView.ICON_TCP, new Runnable() {
                    @Override
                    public void run() {
                        act.openTcpClient();
                    }
                }),
                new Card("关于软件", GlyphView.ICON_INFO, new Runnable() {
                    @Override
                    public void run() {
                        act.showAboutDialog();
                    }
                })
        }));
        // 提示
        TextView tip = Ui.text(a, "经典蓝牙 / 低功耗蓝牙 的收发调试在底部「经典」「低功耗」页；SPP从机、BLE从机、TCP客户端 点上面卡片进入。", 11, Ui.SUB, false);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(Ui.dp(a, 6), Ui.dp(a, 20), Ui.dp(a, 6), 0);
        grid.addView(tip, Ui.lpMatchWrap());
        root.addView(grid, Ui.lpMatchWrap());
    }

    private static class Card {
        String label;
        int icon;
        Runnable action;

        Card(String l, int i, Runnable r) {
            label = l;
            icon = i;
            action = r;
        }
    }

    private LinearLayout makeRow(Card[] cards) {
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < cards.length; i++) {
            final Card c = cards[i];
            LinearLayout card = new LinearLayout(act);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setPadding(Ui.dp(act, 6), Ui.dp(act, 16), Ui.dp(act, 6), Ui.dp(act, 14));
            card.setBackground(Ui.roundStroke(Ui.CARD, 16, 0xFF24365A, 1, act));
            card.setClickable(true);
            GlyphView ic = new GlyphView(act, c.icon);
            card.addView(ic, new LinearLayout.LayoutParams(Ui.dp(act, 50), Ui.dp(act, 50)));
            TextView tv = Ui.text(act, c.label, 13.5f, Ui.TEXT, false);
            tv.setGravity(Gravity.CENTER);
            tv.setSingleLine(true);
            tv.setPadding(0, Ui.dp(act, 10), 0, 0);
            card.addView(tv, Ui.lpMatchWrap());
            card.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    c.action.run();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = Ui.dp(act, 10);
            row.addView(card, lp);
        }
        return row;
    }
}
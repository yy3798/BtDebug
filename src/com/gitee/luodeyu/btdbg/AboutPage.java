package com.gitee.luodeyu.btdbg;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 使用说明页 */
public class AboutPage extends ScrollView {
    private final MainActivity act;

    public AboutPage(MainActivity a) {
        super(a);
        act = a;
        setBackgroundColor(Ui.BG);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 14), Ui.dp(a, 20));
        addView(box, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        TextView title = Ui.text(a, "蓝牙调试助手", 22, Ui.TEXT, true);
        box.addView(title);
        TextView sub = Ui.text(a, "经典蓝牙 SPP + BLE 调试 + 自定义界面（多布局 / 多控件 / 双指缩放）   V2.1.2", 12, Ui.SUB, false);
        sub.setPadding(0, Ui.dp(a, 4), 0, Ui.dp(a, 12));
        box.addView(sub);

        addCard(box, "零-3、V2.1.2 新功能",
                "· 关于弹窗底部改为 Gitee 链接：https://gitee.com/luo-deyu/BtDebug\n" +
                "· 点击链接可直接用浏览器打开仓库；长按弹窗文字可复制链接\n" +
                "· 包名改为 com.gitee.luodeyu.btdbg（与 Gitee 仓库对应），版本号升至 V2.1.2");
        addCard(box, "零-2、V2.1.1 新功能",
                "· 默认「摇杆面板」新增一个缩小版信息文本框，放在左上角（缩小显示，不再占满上半屏）\n" +
                "· 新增默认按钮面板「点击」：停止=Q、前=W、左=A、右=D、后=S，同样带左上角小信息文本框\n" +
                "· 升级安装后首次打开会自动给原来的「摇杆面板」补上文本框，并多出「点击」面板（只补一次，不会覆盖你改过的内容）\n" +
                "· 回显文字优化：被分包拆开的中文会自动拼成完整一行显示，回显文字放大加粗并用亮青绿色显示");
        addCard(box, "零、V2.1 新功能",
                "· 实验室九宫格改为：自定义界面 / 查找设备 / SPP 从机 / BLE 从机 / TCP 客户端 / 关于软件（经典串口、使用教程已去掉：底部导航已有「经典」「低功耗」「使用说明」）\n" +
                "· 新增【SPP 从机】：手机当经典蓝牙从设备，点「启动从机（监听）」等待主机（单片机 / 另一台手机）连接，连上后双向收发字节，支持 HEX / ASCII、定时发送；首次用可点「允许被发现 300s」\n" +
                "· 新增【BLE 从机】：手机当 BLE 外设，可自定义服务 UUID / 特征 UUID（默认 FFE0 / FFE1），启动后对外广播，主机连上后写特征值即收到 RX，点「发送(通知)」通过 Notify 发回主机；「读取返回值」是主机读取特征值时返回的内容\n" +
                "· 新增【TCP 客户端】：输入服务器 IP + 端口点「连接」建立长连接，双向收发，支持 HEX / ASCII、定时发送、心跳包（自定义心跳内容与间隔）\n" +
                "· 自定义界面的控件支持双指捏合放大缩小（使用模式、编辑模式都可用），缩放后会随布局一起保存\n" +
                "· 底部「我的」改名为「使用说明」");
        addCard(box, "零-0、v2.0 功能：实验室首页 + 自定义界面",
                "· 首页「实验室」九宫格，点「自定义界面」进入「界面列表」：右上角 ＋ 新建布局，填名称、选竖屏/横屏；点某一项即可打开使用\n" +
                "· 列表默认自带一个「摇杆面板」（原来的单摇杆：W/S/A/D，原点 Q，周期 500ms）\n" +
                "· 长按某个布局可以：改名称/方向、复制副本、删除\n" +
                "· 新建的布局是空的，会自动进入「编辑布局」，点上方按钮逐个添加控件：\n" +
                "    ＋摇杆  ＋按钮（矩形）  ＋圆钮（圆形）  ＋滑条  ＋总开关  ＋指示灯  ＋文本框  ＋波形");
        addCard(box, "零-1、v2.0 新增的 5 种控件说明",
                "【信息文本框】实时显示连接状态、设备回传（RX ←）和发送记录（TX →），可上下滑动；可在参数里关掉 TX 或改最大行数\n" +
                "【电源总开关】圆形电源图标，点一下开/关并发送对应指令（默认 开=1，关=0）；勾了「作为总开关」时，关闭后其它控件全部发不出去\n" +
                "【状态指示灯】圆形灯 + 光晕：默认「连接状态」模式（连上蓝牙就亮）；也可改成「数据触发」模式，收到含关键词的数据亮 N 毫秒；可选绿/红/黄/蓝\n" +
                "【圆形按钮】和矩形按钮分开样式，单击/切换模式和指令设置与矩形按钮完全一样\n" +
                "【波形绘图】实时画设备回传的数字曲线，最多 3 通道：设备每回传一行数字画一个点，如 \"12.5,48\" → 通道1=12.5、通道2=48；单数字如 \"3.85\" → 电压曲线");

        addCard(box, "一、经典蓝牙（SPP）怎么用",
                "1. 打开手机蓝牙（第一次点「搜索附近」或「刷新设备」时会弹出权限，全部点允许）\n" +
                "2. 点「搜索附近」，在列表里点一下要连接的设备（HC-05/06、蓝牙串口模块等）\n" +
                "3. 连接成功后，在底部输入框输入内容，点「发送」\n" +
                "4. 勾选「HEX」后按十六进制发送，例如：01 02 0A\n" +
                "5. 收到的数据会在「收发日志」里显示，格式：[字节数] 十六进制 \"可读文本\"");
        addCard(box, "二、低功耗蓝牙（BLE）怎么用",
                "1. 点「扫描设备」，在列表中点设备名进行连接\n" +
                "2. 连接后会自动列出所有服务与特征（0xFFE1 这种是短 UUID）\n" +
                "3. 点特征的「读取」读取一次数据；点「订阅通知」接收模块主动上报的数据\n" +
                "4. 点「选为写入目标」，然后在底部输入框输入内容点「写入」\n" +
                "5. 可写且可通知的特征（如 0xFFE1 / 0xFFE2）连接后会自动被选中");
        addCard(box, "三、自定义摇杆面板怎么用",
                "· 默认布局一「摇杆面板」：一个摇杆（前进 W / 后退 S / 左 A / 右 D / 原点 Q / 周期 500ms，末尾不加换行）+ 左上角小信息文本框\n" +
                "· 默认布局二「点击」：按钮面板，停止=Q、前=W、左=A、右=D、后=S，带左上角小信息文本框\n" +
                "· 拖动摇杆或按按钮、拉滑条后，数据会通过当前已连接的蓝牙发出（经典蓝牙或 BLE 均可）\n" +
                "· 点「全屏」把面板放大到整屏，方便操作；点右上角「退出全屏 ✕」或按返回键退出\n" +
                "· 点「编辑布局」进入编辑模式：\n" +
                "    - 按住控件拖动，可以摆到面板任意位置\n" +
                "    - 轻点控件，弹出参数窗口（含实时「实际发送字节」预览）\n" +
                "    - 「＋摇杆」「＋按钮」「＋滑条」添加新控件\n" +
                "    - 弹窗里点「删除」可删掉该控件；「恢复默认」一键还原\n" +
                "    - 双指捏合（两根手指同时放在某个控件上张开/合拢）可以放大/缩小该控件，松手自动保存\n" +
                "· 布局会自动保存在手机里，下次打开还在");
        addCard(box, "四、摇杆的两种发送模式（编辑布局 → 点摇杆设置）",
                "【方向指令模式】默认模式，8 个方向 + 原点\n" +
                "· 前进（上）、后退（下）、左、右：默认 W / S / A / D\n" +
                "· 左前（左上）、右前（右上）、左后（左下）、右后（右下）：默认留空\n" +
                "    - 斜向没填指令时，自动改用主轴方向指令（例如左上没填 → 用上或左里幅度大的那个）\n" +
                "· 原点指令：松开摇杆 / 拖回中心时自动发送，默认 Q\n" +
                "· 周期发送间隔（毫秒）：默认 500，按住方向时立刻发一次，之后每 500ms 重发；填 0 表示只在方向变化时发一次\n\n" +
                "【模板模式】取消勾选「方向指令模式」后启用，按坐标连续发送\n" +
                "· {X} {Y}：-100 ~ 100 的整数，X 向右为正，Y 向上为正\n" +
                "· {x} {y}：-1.00 ~ 1.00 的小数；示例：{X},{Y} → 发送 12,-30");
        addCard(box, "五、按钮和滑条（编辑布局 → 点控件设置）",
                "【按钮·单击模式】默认\n" +
                "· 按下发「点击指令」，松手发「松开指令」（可留空）\n" +
                "【按钮·切换模式】勾选「切换模式」\n" +
                "· 点一下发「点击指令」并高亮保持，再点一下发「再次点击指令」并恢复\n\n" +
                "【滑条·模板模式】默认，{V} 为 0~100 的整数，例如 {V} 或 S{V}\n" +
                "【滑条·分段指令模式】勾选后按速度区间发送不同指令：\n" +
                "· 每行写一档「速度:指令」，速度 0~100，例如：\n" +
                "    0:0\n    30:1\n    60:2\n    90:3\n" +
                "· 拖动时按当前速度命中「不超过它的最高一档」发送对应指令，换档才发\n\n" +
                "· 按钮和滑条默认都不勾「末尾加换行符」；所有控件都支持 HEX 发送");
        addCard(box, "六、常见问题",
                "· 搜不到设备：确认蓝牙已打开、模块已上电；BLE 设备不广播时无法被发现\n" +
                "· 连接不上经典蓝牙：先在手机系统设置-蓝牙里配对一次，再回来点设备连接\n" +
                "· 发出去多了 0A：说明勾选了「发送时在末尾加换行符」，在编辑弹窗里取消勾选即可，弹窗底部会实时显示实际发送的字节（如 57 而不是 57 0A）\n" +
                "· 发送没反应：看「收发日志」里有没有 TX 记录；摇杆面板右上角会显示当前连接状态\n" +
                "· 权限：Android 12 及以上需要「附近设备」权限，Android 11 及以下需要「位置信息」权限（系统搜索蓝牙设备强制要求）");

        TextView foot = Ui.text(a, "本软件由y联合AI编写，永久免费使用，仅供学习与调试使用。", 11, Ui.SUB, false);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, Ui.dp(a, 8), 0, 0);
        box.addView(foot, Ui.lpMatchWrap());
    }

    private void addCard(LinearLayout parent, String title, String body) {
        LinearLayout card = new LinearLayout(act);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(act, 14), Ui.dp(act, 12), Ui.dp(act, 14), Ui.dp(act, 12));
        card.setBackground(Ui.roundStroke(Ui.CARD, 14, 0xFF24365A, 1, act));
        card.addView(Ui.text(act, title, 15, Ui.ACCENT, true), Ui.lpMatchWrap());
        TextView b = Ui.text(act, body, 13, Ui.TEXT, false);
        b.setPadding(0, Ui.dp(act, 6), 0, 0);
        b.setLineSpacing(Ui.dp(act, 3), 1.1f);
        card.addView(b, Ui.lpMatchWrap());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(act, 10);
        parent.addView(card, lp);
    }
}
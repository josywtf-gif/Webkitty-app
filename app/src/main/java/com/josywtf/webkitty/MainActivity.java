package com.josywtf.webkitty;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.*;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.*;
import java.net.InetAddress;
import java.util.Collections;
import java.util.List;

public final class MainActivity extends Activity {
    private static final int BG = 0xff0b0d13, CARD = 0xff191e2a, BORDER = 0xff30384a;
    private static final int TEXT = 0xfff4f6fb, MUTED = 0xffaeb9cb;
    private static final int CONTROL = 0xff252d3e, SELECTED = 0xff2a406a, ACCENT = 0xff9dbbff;
    private static final int BLUE = 0xff3469dd, GREEN = 0xff75e3b4, RED = 0xffffb3ae;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView status, address, siteHint;
    private Button toggle, copy, selector;
    private List<SiteCatalog.Site> sites = Collections.emptyList();
    private SiteCatalog.Site selected;
    private long pendingUntil;
    private boolean previousActive;
    private final Runnable resetCopyLabel = () -> {
        if (copy != null) copy.setText("Копировать адрес");
    };
    private final Runnable refresh = new Runnable() {
        @Override public void run() { render(); handler.postDelayed(this, 500); }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        scroll.setClipToPadding(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setClipChildren(false);
        root.setClipToPadding(false);
        root.setPadding(dp(20),dp(20),dp(20),dp(24));
        scroll.addView(root,new ScrollView.LayoutParams(-1,-2));
        setContentView(scroll);
        scroll.setOnApplyWindowInsetsListener((v,insets) -> {
            root.setPadding(dp(20)+insets.getSystemWindowInsetLeft(),
                    dp(20)+insets.getSystemWindowInsetTop(),
                    dp(20)+insets.getSystemWindowInsetRight(),
                    dp(24)+insets.getSystemWindowInsetBottom());
            return insets;
        });
        scroll.requestApplyInsets();

        add(root, text("WebKitty", 30, TEXT, true), 4);
        add(root, text("Локальный сервер", 15, MUTED, false), 20);

        LinearLayout serverCard = card();
        add(root,serverCard,16);
        status = text("Сервер остановлен", 14, MUTED, true);
        status.setPadding(dp(12),dp(8),dp(12),dp(8));
        status.setBackground(shape(0xff252d3b,0,20));
        LinearLayout.LayoutParams pill = new LinearLayout.LayoutParams(-2,-2);
        pill.bottomMargin=dp(18);
        serverCard.addView(status,pill);

        add(serverCard,text("Сайт",13,MUTED,true),6);
        selector = button("Выбрать сайт",CONTROL,TEXT,16);
        selector.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        add(serverCard,selector,6);
        siteHint = text("Выберите сайт перед запуском",12,MUTED,false);
        add(serverCard,siteHint,18);
        toggle = button("Запустить сервер",BLUE,Color.WHITE,17);
        add(serverCard,toggle,0);

        LinearLayout addressCard = card();
        add(root,addressCard,16);
        add(addressCard,text("Адрес для браузера PS4",14,MUTED,true),10);
        address = text("Запустите сервер",21,TEXT,true);
        address.setTypeface(Typeface.MONOSPACE);
        address.setTextIsSelectable(true);
        address.setHighlightColor(SELECTED);
        add(addressCard,address,12);
        copy = button("Копировать адрес",CONTROL,TEXT,15);
        add(addressCard,copy,0);

        LinearLayout guide = card();
        add(root,guide,14);
        add(guide,text("Как подключиться",20,TEXT,true),16);
        add(guide,step("1","Подключите смартфон и PS4 к одной сети Wi-Fi."),14);
        add(guide,step("2","Выберите сайт и нажмите «Запустить сервер»."),14);
        add(guide,step("3","Откройте браузер PS4 и введите адрес из приложения."),14);
        add(guide,step("4","Добавьте страницу в закладки через меню OPTIONS."),14);
        add(guide,step("5","Если сайт поддерживает автономное кеширование, используйте его встроенную функцию сохранения. Закладка сама по себе не сохраняет сайт."),0);
        add(root,text("Интернет для раздачи встроенных файлов не нужен. Используйте доверенную локальную сеть.",13,MUTED,false),0);

        try {
            sites = SiteCatalog.load(this);
            selected = SiteCatalog.selected(this,sites);
        } catch (java.io.IOException e) {
            LocalServerService.status = "Ошибка каталога: " + e.getMessage();
        }
        selector.setOnClickListener(v -> chooseSite());
        copy.setOnClickListener(v -> {
            String u = LocalServerService.url;
            if (u.isEmpty()) return;
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("WebKitty",u));
            copy.setText("Адрес скопирован");
            handler.removeCallbacks(resetCopyLabel);
            handler.postDelayed(resetCopyLabel, 1600);
        });
        toggle.setOnClickListener(v -> {
            pendingUntil = SystemClock.elapsedRealtime()+1200;
            Intent service = new Intent(this, LocalServerService.class);
            if (LocalServerService.active) stopService(service);
            else if (selected != null) {
                if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                    requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 7);
                try { startForegroundService(service); }
                catch (RuntimeException e) { LocalServerService.status = "Не удалось запустить сервер: " + e.getMessage(); }
            }
            render();
        });
        render();
    }

    private void chooseSite() {
        if (LocalServerService.active || SystemClock.elapsedRealtime() < pendingUntil || sites.isEmpty()) return;
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView viewport = new ScrollView(this);
        viewport.setBackground(shape(CARD,BORDER,22));
        viewport.setClipToOutline(true);
        viewport.setVerticalScrollBarEnabled(false);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18),dp(18),dp(18),dp(18));
        viewport.addView(panel,new ScrollView.LayoutParams(-1,-2));
        add(panel,text("Выберите сайт",20,TEXT,true),6);
        add(panel,text("Встроенных сайтов: "+sites.size(),13,MUTED,false),16);

        for (SiteCatalog.Site site : sites) {
            boolean checked = selected != null && site.id.equals(selected.id);
            RadioButton row = new RadioButton(this);
            row.setText(site.name);
            row.setTextSize(16);
            row.setTextColor(TEXT);
            row.setTypeface(checked ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            row.setButtonTintList(ColorStateList.valueOf(checked ? ACCENT : MUTED));
            row.setChecked(checked);
            row.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            row.setMinHeight(dp(56));
            row.setPadding(dp(12),dp(10),dp(12),dp(10));
            row.setCompoundDrawablePadding(dp(8));
            row.setBackground(ripple(checked ? SELECTED : CONTROL,16));
            add(panel,row,8);
            row.setOnClickListener(v -> {
                if (!LocalServerService.active) {
                    selected=site;
                    getSharedPreferences("server",MODE_PRIVATE).edit().putString("site",selected.id).apply();
                    render();
                }
                dialog.dismiss();
            });
        }

        Button cancel = button("Отмена",CONTROL,ACCENT,15);
        cancel.setElevation(0);
        add(panel,cancel,0);
        cancel.setOnClickListener(v -> dialog.dismiss());
        dialog.setContentView(viewport);
        dialog.setCanceledOnTouchOutside(true);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.55f);
        }
        dialog.show();
        if (window != null) {
            int available = getWindow().getDecorView().getWidth();
            if (available <= 0) available = getResources().getDisplayMetrics().widthPixels;
            window.setLayout(Math.min(dp(480),Math.max(dp(1),available-dp(40))),-2);
        }
    }

    @Override protected void onResume() { super.onResume(); handler.removeCallbacks(refresh); handler.post(refresh); }
    @Override protected void onPause() { handler.removeCallbacks(refresh); super.onPause(); }
    @Override protected void onDestroy() { handler.removeCallbacks(resetCopyLabel); super.onDestroy(); }

    private void render() {
        boolean active=LocalServerService.active;
        String u=LocalServerService.url;
        String s=LocalServerService.status;
        boolean running=active && !u.isEmpty();
        boolean error=s.startsWith("Ошибка") || s.startsWith("Не удалось");
        boolean ready=SystemClock.elapsedRealtime()>=pendingUntil;
        InetAddress ip=Lan.address(this);
        if (!status.getText().toString().equals(s)) {
            status.setText(s);
            status.setTextColor(running ? GREEN : error ? RED : MUTED);
            status.setBackground(shape(running ? 0xff17372e : error ? 0xff42282d : 0xff252d3b,0,20));
        }
        if (selected!=null) {
            String name=selected.name+"  ▾";
            if (!selector.getText().toString().equals(name)) selector.setText(name);
        } else selector.setText("Нет доступных сайтов");
        selector.setEnabled(!active && ready && selected!=null);
        selector.setAlpha(selector.isEnabled()?1f:0.65f);
        siteHint.setText(active?"Остановите сервер для смены сайта":"Встроенных сайтов: "+sites.size());
        String display=!u.isEmpty()?u:ip==null?"Wi-Fi не подключён":active?"Запуск…":"Запустите сервер";
        if (!address.getText().toString().equals(display)) address.setText(display);
        copy.setEnabled(running);
        copy.setAlpha(running?1f:0.55f);
        toggle.setText(active?"Остановить сервер":"Запустить сервер");
        toggle.setEnabled(ready && (active || (selected!=null && ip!=null)));
        toggle.setAlpha(toggle.isEnabled()?1f:0.55f);
        if (active!=previousActive) {
            toggle.setBackground(ripple(active?0xff434e63:BLUE,18));
            previousActive=active;
        }
    }

    private LinearLayout card() {
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(18),dp(18),dp(18),dp(18));
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xff1d2330,CARD});
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(1),BORDER);
        v.setBackground(bg);
        v.setElevation(dp(6));
        return v;
    }
    private View step(String number,String description) {
        LinearLayout row=new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.TOP);
        TextView circle=text(number,13,0xffd5e4ff,true);
        circle.setGravity(Gravity.CENTER);
        circle.setBackground(shape(SELECTED,0,20));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(28),dp(28));
        lp.rightMargin=dp(12);
        row.addView(circle,lp);
        TextView body=text(description,15,TEXT,false);
        body.setLineSpacing(dp(2),1f);
        row.addView(body,new LinearLayout.LayoutParams(0,-2,1f));
        return row;
    }
    private GradientDrawable shape(int color,int border,int radius) {
        GradientDrawable d=new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius));
        if (border!=0) d.setStroke(dp(1),border);
        return d;
    }
    private RippleDrawable ripple(int color,int radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                shape(color,0,radius),shape(Color.WHITE,0,radius));
    }
    private Button button(String label,int color,int textColor,int size) {
        Button b=new Button(this);
        b.setText(label); b.setTextColor(textColor); b.setTextSize(size);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setMinHeight(dp(52)); b.setMinimumHeight(dp(52));
        b.setPadding(dp(14),dp(12),dp(14),dp(12));
        b.setStateListAnimator(null);
        b.setBackgroundTintList(null);
        b.setBackground(ripple(color,16));
        b.setElevation(dp(2));
        return b;
    }
    private TextView text(String value,int size,int color,boolean bold) {
        TextView t=new TextView(this);
        t.setText(value);t.setTextSize(size);t.setTextColor(color);
        if (bold)t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    private void add(LinearLayout parent,View child,int margin) {
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.bottomMargin=dp(margin);parent.addView(child,lp);
    }
    private int dp(int n) { return (int)(n*getResources().getDisplayMetrics().density+0.5f); }
}

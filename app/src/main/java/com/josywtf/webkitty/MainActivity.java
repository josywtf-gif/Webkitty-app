package com.josywtf.webkitty;

import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.*;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.*;
import java.net.InetAddress;
import java.util.Collections;
import java.util.List;

public final class MainActivity extends StyledActivity {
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
        LinearLayout root = createScreen();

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

        LinearLayout connectionCard = card();
        add(root,connectionCard,16);
        add(connectionCard,text("Безопасное локальное подключение",18,TEXT,true),12);
        add(connectionCard,step("1","Подключите телефон и PS4 к обычному домашнему Wi-Fi. Интернет на роутере и телефоне отключать не нужно."),12);
        add(connectionCard,step("2","PS4: Настройки → Сеть → Установить соединение с Интернетом → Wi-Fi или LAN → Специальный."),12);
        add(connectionCard,text("IP-адрес — автоматически\nИмя хоста DHCP — не указывать\nDNS — вручную",14,TEXT,false),10);
        TextView dns = text("Основной DNS: 127.0.0.1\nДополнительный DNS: 127.0.0.1",15,ACCENT,true);
        dns.setTextIsSelectable(true);
        dns.setTypeface(Typeface.MONOSPACE);
        dns.setPadding(dp(12),dp(12),dp(12),dp(12));
        dns.setBackground(shape(CONTROL,0,14));
        add(connectionCard,dns,10);
        add(connectionCard,text("DNS указывает на саму PS4. Без локального DNS-сервиса имена сайтов не разрешаются. MTU — автоматически; прокси — не использовать.",13,MUTED,false),12);
        add(connectionCard,step("3","Проверьте соединение: получение IP — успешно; проверка интернета может завершиться ошибкой. Откройте браузер PS4 и введите IP и порт из карточки выше."),12);
        add(connectionCard,step("4","В настройках системы отключите автоматические загрузки обновлений. В настройках энергосбережения отключите подключение к интернету в режиме покоя."),12);
        TextView warning = text("DNS ограничивает разрешение имён, но не блокирует все внешние IP. Для надёжной защиты запретите выход в интернет только для PS4 в настройках роутера, сохранив доступ к локальной сети. Уже скачанное обновление может оставаться на консоли.",13,RED,true);
        warning.setPadding(dp(12),dp(12),dp(12),dp(12));
        warning.setBackground(shape(0xff36232a,0xff62404a,14));
        add(connectionCard,warning,0);

        Button instructions = button("Инструкции (обязательно!)",CONTROL,ACCENT,16);
        add(root,instructions,14);
        instructions.setOnClickListener(v -> startActivity(new Intent(this,InstructionsActivity.class)));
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

}

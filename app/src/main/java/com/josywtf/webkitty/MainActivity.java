package com.josywtf.webkitty;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.net.InetAddress;

public final class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView status, address;
    private Button toggle, copy;
    private long pendingUntil;
    private final Runnable refresh = new Runnable() {
        @Override public void run() { render(); handler.postDelayed(this, 500); }
    };
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.BLACK);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(28), dp(24), dp(24));
        scroll.addView(root);
        setContentView(scroll);
        add(root, text("WebKitty", 32, Color.WHITE, true), 8);
        add(root, text("ЛОКАЛЬНЫЙ СЕРВЕР", 13, 0xff9ca3af, true), 24);
        status = text("", 16, Color.WHITE, true); add(root, status, 16);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL); panel.setPadding(dp(16),dp(16),dp(16),dp(16));
        panel.setBackgroundColor(0xff171717);
        add(panel,text("Адрес для браузера PS4",14,0xffb0b0b0,false),10);
        address = text("",22,Color.WHITE,true); address.setTextIsSelectable(true); add(panel,address,10);
        copy = button("Копировать адрес", 0xff333333); add(panel,copy,0);
        add(root,panel,16);
        toggle = button("Запустить сервер",0xff2258bd); add(root,toggle,28);
        add(root,text("Инструкция",22,Color.WHITE,true),14);
        add(root,text("1. Подключите смартфон и PS4 к одной сети Wi-Fi.\n\n2. Нажмите «Запустить сервер».\n\n3. Откройте браузер PS4 и введите адрес, указанный выше.\n\n4. Добавьте страницу в закладки через меню OPTIONS.\n\n5. Для автономного сохранения используйте встроенную функцию кеширования сайта (Update Cache), если она поддерживается браузером. Дождитесь сообщения об окончании.\n\n6. Проверьте, открывается ли сохранённая страница без сервера. Если нет — снова запустите сервер.",16,0xffd0d0d0,false),20);
        add(root,text("Интернет не требуется для раздачи файлов. Закладка сама по себе не сохраняет сайт. Не выключайте Wi-Fi во время использования сервера.",14,0xff9ca3af,false),16);
        copy.setOnClickListener(v -> {
            String u = LocalServerService.url;
            if (u.isEmpty()) return;
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("WebKitty",u));
            Toast.makeText(this,"Адрес скопирован",Toast.LENGTH_SHORT).show();
        });
        toggle.setOnClickListener(v -> {
            pendingUntil = SystemClock.elapsedRealtime()+1200;
            Intent service = new Intent(this,LocalServerService.class);
            if (LocalServerService.active) stopService(service);
            else {
                if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                    requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 7);
                try { startForegroundService(service); }
                catch (RuntimeException e) { LocalServerService.status = "Не удалось запустить сервер: " + e.getMessage(); }
            }
            render();
        });
    }
    @Override protected void onResume() { super.onResume(); handler.removeCallbacks(refresh); handler.post(refresh); }
    @Override protected void onPause() { handler.removeCallbacks(refresh); super.onPause(); }
    private void render() {
        boolean active = LocalServerService.active;
        String u = LocalServerService.url;
        status.setText(LocalServerService.status);
        status.setTextColor(u.isEmpty() ? 0xffb0b0b0 : 0xff69d69b);
        InetAddress ip = Lan.address(this);
        address.setText(!u.isEmpty() ? u : ip == null ? "Wi-Fi не подключён" : active ? "Определение адреса…" : "Запустите сервер");
        copy.setEnabled(!u.isEmpty());
        toggle.setText(active ? "Остановить сервер" : "Запустить сервер");
        toggle.setEnabled(SystemClock.elapsedRealtime() >= pendingUntil && (active || ip != null));
    }
    private int dp(int n) { return (int)(n*getResources().getDisplayMetrics().density+0.5f); }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD); return t;
    }
    private Button button(String value, int color) {
        Button b = new Button(this); b.setText(value); b.setTextColor(Color.WHITE);
        b.setAllCaps(false); b.setTextSize(16); b.setBackgroundColor(color); b.setMinHeight(dp(52)); return b;
    }
    private void add(LinearLayout root, View v, int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=dp(bottom);
        root.addView(v,lp);
    }
}

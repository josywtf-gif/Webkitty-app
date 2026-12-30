package com.josywtf.webkitty;
import android.app.*;
import android.content.*;
import android.os.*;
import java.net.InetAddress;

public final class LocalServerService extends Service {
    static volatile String status = "Сервер остановлен";
    static volatile String url = "";
    static volatile boolean active;
    static volatile String siteId = "";
    private StaticServer server;
    private boolean stopped;
    private InetAddress boundAddress;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable checkNetwork = new Runnable() {
        @Override public void run() {
            if (stopped) return;
            InetAddress ip = Lan.address(LocalServerService.this);
            if (active && !url.isEmpty() && !java.util.Objects.equals(ip, boundAddress)) {
                status = "Сеть изменилась. Запустите сервер снова.";
                stopSelf();
                return;
            }
            main.postDelayed(this, 2000);
        }
    };
    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "STOP".equals(intent.getAction())) { stopSelf(); return START_NOT_STICKY; }
        if (active) return START_NOT_STICKY;
        stopped = false;
        active = true;
        status = "Запуск…";
        url = "";
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("server", "Локальный сервер", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, notification("Запуск сервера"));
        InetAddress ip = Lan.address(this);
        if (ip == null) { status = "Подключитесь к Wi-Fi"; stopSelf(); return START_NOT_STICKY; }
        final SiteCatalog.Site site;
        try {
            site = SiteCatalog.selected(this, SiteCatalog.load(this));
            siteId = site.id;
        } catch (java.io.IOException e) {
            status = "Ошибка каталога сайтов: " + e.getMessage();
            stopSelf();
            return START_NOT_STICKY;
        }
        int preferredPort = getSharedPreferences("server", MODE_PRIVATE).getInt(site.portKey(), site.firstPort);
        new Thread(() -> {
            StaticServer local = null;
            try {
                local = new StaticServer(getAssets(), site, ip, preferredPort);
                synchronized (this) {
                    if (stopped) { local.close(); return; }
                    server = local;
                    boundAddress = ip;
                    int actualPort = local.port();
                    getSharedPreferences("server", MODE_PRIVATE).edit().putInt(site.portKey(), actualPort).apply();
                    url = "http://" + ip.getHostAddress() + ":" + actualPort + "/";
                    status = "Сервер запущен";
                    nm.notify(1, notification(site.name + " • " + url));
                }
                main.post(checkNetwork);
                local.serve();
            } catch (Exception e) {
                synchronized (this) {
                    if (!stopped) { status = "Ошибка сервера: " + e.getMessage(); stopSelf(); }
                }
            } finally { if (local != null) local.close(); }
        }, "webkitty-http").start();
        return START_NOT_STICKY;
    }
    private Notification notification(String description) {
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop = PendingIntent.getService(this, 1, new Intent(this, LocalServerService.class).setAction("STOP"),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this, "server").setSmallIcon(android.R.drawable.ic_menu_share)
                .setContentTitle("WebKitty Local Server").setContentText(description)
                .setContentIntent(open).setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "Остановить", stop).build()).build();
    }
    @Override public void onDestroy() {
        synchronized (this) {
            stopped = true;
            if (server != null) server.close();
            server = null;
            boundAddress = null;
            url = "";
            siteId = "";
            active = false;
            if (status.equals("Сервер запущен") || status.equals("Запуск…")) status = "Сервер остановлен";
        }
        main.removeCallbacksAndMessages(null);
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}

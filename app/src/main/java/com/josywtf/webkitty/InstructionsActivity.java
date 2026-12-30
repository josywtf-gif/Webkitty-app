package com.josywtf.webkitty;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

public final class InstructionsActivity extends StyledActivity {
    private static final String[] TITLES = {
        "Пункт 1. Подготовка и инициализация PS4",
        "Пункт 1.1. Настройка DNS",
        "Пункт 1.2. Отключение обновлений",
        "Пункт 1.3. Обновление ПО с USB",
        "Пункт 2. Подключение к локальному серверу"
    };
    private final LinearLayout[] cards = new LinearLayout[TITLES.length];
    private final LinearLayout[] bodies = new LinearLayout[TITLES.length];
    private final Button[] headers = new Button[TITLES.length];
    private int opened = -1;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = createScreen();
        Button back = button("‹ Назад к серверу",CONTROL,ACCENT,15);
        add(root,back,16);
        back.setOnClickListener(v -> finish());
        add(root,text("Инструкции (обязательно!)",26,TEXT,true),6);
        add(root,text("Выберите раздел. Нажмите повторно, чтобы свернуть его. Все инструкции доступны без интернета.",14,MUTED,false),18);
        for (int i=0;i<TITLES.length;i++) {
            final int index = i;
            LinearLayout panel = card();
            cards[i] = panel;
            add(root,panel,12);
            Button header = button(TITLES[i]+"  ▾",CONTROL,TEXT,16);
            header.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            headers[i] = header;
            add(panel,header,0);
            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(0,dp(16),0,0);
            bodies[i] = body;
            add(panel,body,0);
            populate(index,body);
            body.setVisibility(View.GONE);
            header.setOnClickListener(v -> open(opened==index ? -1 : index,true));
        }
        if (state!=null) open(state.getInt("opened",-1),false);
    }

    private void open(int index, boolean scroll) {
        if (index < -1 || index >= TITLES.length) return;
        opened=index;
        for (int i=0;i<TITLES.length;i++) {
            boolean active=i==index;
            bodies[i].setVisibility(active ? View.VISIBLE : View.GONE);
            headers[i].setText(TITLES[i]+(active ? "  ▴" : "  ▾"));
            headers[i].setBackground(ripple(active ? SELECTED : CONTROL,16));
        }
        if (scroll && index>=0) pageScroll.post(() -> {
            if (opened==index) pageScroll.smoothScrollTo(0,Math.max(0,cards[index].getTop()-dp(12)));
        });
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("opened",opened);
        super.onSaveInstanceState(out);
    }

    private void p(LinearLayout body,String value) {
        TextView t=text(value,15,TEXT,false);
        t.setLineSpacing(dp(3),1f);
        add(body,t,12);
    }
    private void head(LinearLayout body,String value) {
        add(body,text(value,17,ACCENT,true),10);
    }
    private void warn(LinearLayout body,String value) {
        TextView t=text(value,15,RED,true);
        t.setPadding(dp(12),dp(12),dp(12),dp(12));
        t.setLineSpacing(dp(3),1f);
        t.setBackground(shape(0xff42282d,0xff70424a,16));
        add(body,t,14);
    }
    private void steps(LinearLayout body,String... items) {
        for (int i=0;i<items.length;i++) add(body,step(Integer.toString(i+1),items[i]),12);
    }
    private void jump(LinearLayout body,int target,String label) {
        Button b=button(label,CONTROL,ACCENT,15);
        add(body,b,12);
        b.setOnClickListener(v -> open(target,true));
    }
    private void copy(LinearLayout body,String value,String label) {
        Button b=button(label,CONTROL,ACCENT,15);
        add(body,b,12);
        b.setOnClickListener(v -> {
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("WebKitty",value));
            b.setText("Скопировано: "+value);
            b.postDelayed(() -> b.setText(label),1600);
        });
    }

    private void populate(int index,LinearLayout body) {
        switch(index) {
            case 0: {
        warn(body,"Рекомендуется очистить консоль от данных предыдущего владельца и начать с чистого листа. Инициализация необратимо удаляет локальные данные. Сделайте резервную копию нужных сохранений, профилей и файлов. Если очистка не нужна, пропустите этот раздел.");
        head(body,"Вход в безопасный режим (Recovery)");
        steps(body,"Выключите PS4 кнопкой питания на передней панели. Индикатор несколько раз мигнёт и погаснет.",
                "На выключенной PS4 снова нажмите и удерживайте кнопку питания. Отпустите после второго звукового сигнала (первый — при нажатии, второй — спустя несколько секунд).",
                "Подключите DUALSHOCK 4 кабелем USB и нажмите кнопку PS.");
        head(body,"Пункт 6 — «Инициализация PS4»");
        p(body,"Для очистки консоли с уже подходящей прошивкой (например 5.05, 6.72, 9.00, 11.02, 12.xx, 13.xx, 14.xx) выберите пункт 6, подтвердите удаление всех данных и дождитесь завершения. Не путайте инициализацию с обновлением ПО.");
        head(body,"Пункт 7 — «Инициализировать систему PS4 (переустановка системного ПО)»");
        p(body,"Если одновременно нужна полная очистка и переустановка ПО (в исходной инструкции упоминались 7.02, 7.55, 8.03, 8.52 и 9.03–14.02), используется пункт 7. Нужен именно полный файл переустановки, а не обычный файл обновления. Все данные будут удалены. Убедитесь, что выбранная версия допустима для вашей консоли.");
        warn(body,"Для 7.02–7.5x автор инструкции рекомендует рассмотреть переход на 9.00 из-за сокращения поддержки старых хостов; для 8.03 и 8.52 — также переход на 9.00. Это рекомендация из предоставленного текста, не проверенная на вашей PS4. Не обновляйте без необходимости: штатное обновление не позволяет вернуться на предыдущую версию. Если текущая версия выше 9.00, не пытайтесь установить 9.00.");
        p(body,"После инициализации заново настраиваются пользователи, параметры системы и устанавливаются игры. Загрузка может занять много времени. Обычное обновление не предназначено для удаления пользовательских данных, но резервная копия всё равно рекомендуется.");
        jump(body,3,"Перейти к обновлению с USB →");
                break;
            }
            case 1: {
        warn(body,"DNS 62.210.38.117 приведён в исходной инструкции. Его доступность, владелец и блокировка обновлений не проверены. DNS сам по себе не гарантирует блокировку. Для локального сервера интернет не нужен: достаточно одной локальной сети.");
        steps(body,"Включите PS4.",
                "Откройте «Настройки» → «Сеть».",
                "Поставьте галочку «Подключить к Интернету».",
                "Выберите «Установить соединение с Интернетом».",
                "Выберите LAN или Wi-Fi, затем способ настройки «Специальный» (ручная настройка).",
                "Настройки IP-адреса — «Автоматически».",
                "Имя хоста DHCP — «Не указывать».",
                "Настройки DNS — «Вручную».",
                "Основной DNS — 62.210.38.117. Дополнительный DNS — 0.0.0.0 (если консоль допускает пустое значение).",
                "Нажмите «Далее».",
                "MTU — «Автоматически».",
                "Прокси-сервер — «Не использовать».",
                "Выберите «Проверить соединение с Интернетом». Если доступ к интернету ограничен, последняя строка проверки может показать ошибку. Это не доказывает блокировку обновлений.",
                "Нажмите PS, чтобы вернуться на начальный экран.",
                "Параметры сохраняются. В дальнейшем сетевое подключение включается и выключается через «Настройки» → «Сеть» → «Подключить к Интернету».");
        copy(body,"62.210.38.117","Копировать основной DNS");
        copy(body,"0.0.0.0","Копировать дополнительный DNS");
        jump(body,2,"Перейти к отключению обновлений →");
                break;
            }
            case 2: {
        p(body,"Отключите автоматическую загрузку и интернет в режиме покоя, чтобы снизить риск нежелательных обновлений.");
        steps(body,"Откройте «Настройки» → «Система» → «Автоматические загрузки».",
                "Снимите галочки «Рекомендованные материалы», «Файлы обновлений системного программного обеспечения» и «Файлы обновления приложений».",
                "Вернитесь в «Настройки» → «Настройки энергосбережения» → «Выбрать функции, доступные в режиме покоя».",
                "Снимите галочку «Сохранить подключение к Интернету». При необходимости оставьте «Питание USB» на 3 часа для зарядки геймпадов и «Приостановить выполнение приложений».");
        head(body,"Если файл обновления уже загружен");
        p(body,"Откройте «Уведомления», найдите сообщение о готовом файле обновления. Нажмите OPTIONS на геймпаде → «Удалить», отметьте файл обновления и подтвердите удаление. Не выбирайте установку.");
        warn(body,"Эти настройки не гарантируют блокировку всех обновлений. Для работы WebKitty без доступа к интернету используйте локальную сеть, у которой нет выхода в интернет, если это возможно.");
        jump(body,4,"Перейти к локальному подключению →");
                break;
            }
            case 3: {
        warn(body,"Этот раздел — для обычного обновления без намеренного удаления данных. Сначала проверьте текущую версию, целевую версию и совместимость. Не используйте пункт 7, если хотите сохранить данные. Резервная копия обязательна перед рискованными действиями.");
        head(body,"Что понадобится");
        p(body,"USB-накопитель и проверенный файл системного ПО для выбранной версии (в исходной инструкции — 9.00 либо 11.00–14.02). Для обычного обновления нужен файл обновления, для полной переустановки — отдельный файл переустановки. Ссылки на конкретные файлы, зеркала и видео не были предоставлены.");
        head(body,"Подготовка флешки");
        steps(body,"Сохраните нужные данные флешки и отформатируйте её в exFAT либо FAT32.",
                "В корне USB создайте папку PS4, внутри неё — UPDATE.",
                "Перенесите файл обновления в PS4/UPDATE и назовите его PS4UPDATE.PUP. Используйте прописные латинские буквы.");
        copy(body,"PS4/UPDATE/PS4UPDATE.PUP","Копировать путь к файлу");
        head(body,"Обновление через безопасный режим");
        steps(body,"Выключите PS4 кнопкой питания. Дождитесь, пока индикатор погаснет.",
                "Удерживайте кнопку питания на выключенной консоли до второго звукового сигнала.",
                "Подключите DUALSHOCK 4 кабелем USB и нажмите PS.",
                "Выберите пункт 3 «Обновить системное программное обеспечение».",
                "Выберите обновление с USB-накопителя и подтвердите.",
                "Внимательно проверьте номер найденного обновления. Если выбрана версия 9.00, консоль должна показать именно 9.00. Если номер отличается — отмените.",
                "Продолжите установку по указаниям на экране. Не выключайте питание во время установки.");
        head(body,"Если возникает ошибка");
        p(body,"Проверьте путь, имя и тип файла, а также совместимость версии. Попробуйте другую файловую систему флешки (exFAT или FAT32) либо другую флешку. Не соглашайтесь на установку другой версии.");
        p(body,"При обычном обновлении пользовательские данные обычно сохраняются. При инициализации с переустановкой удаляются все данные и консоль настраивается заново.");
        jump(body,0,"Вернуться к подготовке и инициализации →");
                break;
            }
            case 4: {
        steps(body,"Подключите смартфон и PS4 к одной локальной сети Wi-Fi или LAN. Интернет для встроенных файлов не требуется.",
                "На главном экране WebKitty выберите нужный сайт и нажмите «Запустить сервер».",
                "Откройте браузер PS4 и введите адрес, показанный в приложении.",
                "Добавьте страницу в закладки через меню OPTIONS.",
                "Если сайт поддерживает автономное кеширование, дождитесь завершения его функции сохранения. Закладка сама по себе не сохраняет сайт.");
        p(body,"Для смены сайта сначала остановите сервер. У каждого сайта свой порт; используйте новый адрес из приложения. Если IP или порт меняются, может понадобиться обновить закладку и кеш.");
        Button home = button("Вернуться к серверу",BLUE,Color.WHITE,16);
        add(body,home,0);
        home.setOnClickListener(v -> finish());
                break;
            }
            default: break;
        }
    }
}

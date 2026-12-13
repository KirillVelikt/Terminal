package com.smartpos.terminal;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import android.util.Base64;
import android.util.Log;

public class MainActivity extends Activity implements NfcAdapter.ReaderCallback {
    private static final int PORT = 39821;
    private static final String PREFS = "smart_pos_demo";
    private final int bg = Color.rgb(9, 16, 28);
    private final int panel = Color.rgb(20, 31, 48);
    private final int panelLight = Color.rgb(31, 46, 66);
    private final int mint = Color.rgb(40, 214, 164);
    private final int muted = Color.rgb(159, 176, 197);

    private LinearLayout root;
    private TextView amountView;
    private TextView statusView;
    private TextView nfcStatusView;
    private NfcAdapter nfcAdapter;
    private volatile String nfcLastEvent = "";
    private volatile long nfcLastEventAt = 0L;
    private String amount = "";
    private String cashier = "Демо-кассир";
    private String terminalName = "SMART POS DEMO";
    private boolean soundEnabled = true;
    private boolean vibrationEnabled = true;
    private boolean paired = false;
    private final ArrayList<String> history = new ArrayList<>();
    private SharedPreferences prefs;
    private volatile Socket sessionSocket;
    private volatile PrintWriter sessionOut;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable heartbeat = new Runnable() {
        @Override public void run() {
            sendToKey("PING");
            if (paired) handler.postDelayed(this, 12000);
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        cashier = prefs.getString("cashier", cashier);
        terminalName = prefs.getString("terminal_name", terminalName);
        soundEnabled = prefs.getBoolean("sound", true);
        vibrationEnabled = prefs.getBoolean("vibration", true);
        loadHistory();
        nfcAdapter = NfcAdapter.getDefaultAdapter(this);
        styleSystemBars();
        showHome();
    }

    private void styleSystemBars() {
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(18, 14, 18, 18);
        return l;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private Button button(String label, int color) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setMinHeight(48);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));
        return b;
    }

    private void base(String title) {
        root = column();
        root.setBackgroundColor(bg);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(bg);
        scroll.addView(root);
        setContentView(scroll);

        TextView brand = text("SMART POS  /  DEMO EDITION", 12, mint, true);
        brand.setGravity(Gravity.CENTER);
        root.addView(brand, new LinearLayout.LayoutParams(-1, 36));

        TextView heading = text(title, 25, Color.WHITE, true);
        heading.setGravity(Gravity.CENTER);
        root.addView(heading, new LinearLayout.LayoutParams(-1, 54));

        LinearLayout statusCard = row();
        statusCard.setPadding(14, 8, 14, 8);
        statusCard.setBackgroundColor(panel);
        TextView dot = text(paired ? "●" : "●", 17, paired ? mint : 0xffffc45c, true);
        statusCard.addView(dot);
        statusView = text(paired ? "  ДЕМО-КЛЮЧ ПОДКЛЮЧЁН" : "  ОЖИДАНИЕ ПОДКЛЮЧЕНИЯ", 12,
                paired ? mint : 0xffffc45c, true);
        statusCard.addView(statusView, new LinearLayout.LayoutParams(0, 32, 1));
        root.addView(statusCard, new LinearLayout.LayoutParams(-1, 48));

        TextView disclaimer = text("ДЕМОНСТРАЦИЯ • НЕ ПРИНИМАЕТ И НЕ ПОДТВЕРЖДАЕТ ПЛАТЕЖИ", 10, 0xffffc45c, true);
        disclaimer.setGravity(Gravity.CENTER);
        root.addView(disclaimer, new LinearLayout.LayoutParams(-1, 34));
        nfcStatusView = text(nfcStatusText(), 12, nfcStatusColor(), true);
        nfcStatusView.setGravity(Gravity.CENTER);
        nfcStatusView.setPadding(8, 6, 8, 6);
        nfcStatusView.setBackgroundColor(panel);
        root.addView(nfcStatusView, new LinearLayout.LayoutParams(-1, 42));
    }

    private int nfcStatusColor() {
        if (nfcAdapter == null) return 0xffffc45c;
        if (!nfcAdapter.isEnabled()) return 0xffffc45c;
        return nfcLastEvent.isEmpty() || System.currentTimeMillis() - nfcLastEventAt > 6000L ? muted : mint;
    }

    private String nfcStatusText() {
        if (nfcAdapter == null) return "NFC: ЭТО УСТРОЙСТВО НЕ ПОДДЕРЖИВАЕТ NFC";
        if (!nfcAdapter.isEnabled()) return "NFC ВЫКЛЮЧЕН • ВКЛЮЧИТЕ ЕГО В НАСТРОЙКАХ ANDROID";
        if (nfcLastEvent.isEmpty() || System.currentTimeMillis() - nfcLastEventAt > 6000L)
            return "NFC ГОТОВ • ОЖИДАНИЕ БЕСКОНТАКТНОГО ОБЪЕКТА";
        return nfcLastEvent;
    }

    @Override public void onTagDiscovered(Tag tag) {
        StringBuilder technologies = new StringBuilder();
        for (String tech : tag.getTechList()) {
            if (technologies.length() > 0) technologies.append(", ");
            int dot = tech.lastIndexOf('.');
            technologies.append(dot >= 0 ? tech.substring(dot + 1) : tech);
        }
        nfcLastEvent = "NFC-ОБЪЕКТ ОБНАРУЖЕН • " + technologies
                + " • ДАННЫЕ НЕ ЧИТАЛИСЬ";
        nfcLastEventAt = System.currentTimeMillis();
        runOnUiThread(() -> {
            if (nfcStatusView != null) {
                nfcStatusView.setText(nfcStatusText());
                nfcStatusView.setTextColor(nfcStatusColor());
            }
            toast("NFC-объект обнаружен. Платёж не выполнялся.");
            handler.postDelayed(this::refreshNfcStatus, 6200L);
        });
    }

    @Override protected void onResume() {
        super.onResume();
        if (nfcAdapter != null && nfcAdapter.isEnabled()) {
            try {
                nfcAdapter.enableReaderMode(this, this,
                        NfcAdapter.FLAG_READER_NFC_A | NfcAdapter.FLAG_READER_NFC_B
                                | NfcAdapter.FLAG_READER_NFC_F | NfcAdapter.FLAG_READER_NFC_V
                                | NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK,
                        null);
            } catch (Exception e) { Log.w("SMART_POS_TERMINAL", "NFC reader mode could not be enabled", e); }
        }
        refreshNfcStatus();
    }

    @Override protected void onPause() {
        if (nfcAdapter != null) {
            try { nfcAdapter.disableReaderMode(this); } catch (Exception e) { Log.w("SMART_POS_TERMINAL", "NFC reader mode could not be disabled", e); }
        }
        super.onPause();
    }

    @Override public void onBackPressed() {
        if (root != null && !isFinishing()) {
            showExitPin();
        } else {
            super.onBackPressed();
        }
    }

    private void refreshNfcStatus() {
        if (nfcStatusView != null) {
            nfcStatusView.setText(nfcStatusText());
            nfcStatusView.setTextColor(nfcStatusColor());
        }
    }

    private void showHome() {
        if (!paired) {
            showActivation();
            return;
        }
        showTerminalHome();
    }

    private void showActivation() {
        base("Активация терминала");
        TextView title = text("ДОСТУП ЗАКРЫТ ДО СОПРЯЖЕНИЯ", 17, Color.WHITE, true);
        title.setGravity(Gravity.CENTER);
        root.addView(title, new LinearLayout.LayoutParams(-1, 58));
        TextView description = text("Для запуска демо-терминала подключитесь к приложению SMART POS Key на втором устройстве. Оба телефона должны находиться в одной доверенной Wi-Fi сети.", 14, muted, false);
        description.setPadding(10, 12, 10, 20);
        root.addView(description, new LinearLayout.LayoutParams(-1, -2));
        Button connect = button("ПОДКЛЮЧИТЬ SMART POS KEY", Color.rgb(18, 135, 105));
        root.addView(connect, new LinearLayout.LayoutParams(-1, 58));
        connect.setOnClickListener(v -> showConnectDialog());
        Button settings = button("НАСТРОЙКИ", panelLight);
        root.addView(settings, new LinearLayout.LayoutParams(-1, 50));
        settings.setOnClickListener(v -> showSettings());
        Button exit = button("ВЫХОД ИЗ ПРИЛОЖЕНИЯ", Color.rgb(105, 49, 61));
        root.addView(exit, new LinearLayout.LayoutParams(-1, 50));
        exit.setOnClickListener(v -> showExitPin());
        TextView footer = text("Пока ключ не подтвердит код, ввод суммы и демо-операции недоступны.", 12, 0xffffc45c, false);
        footer.setPadding(4, 18, 4, 8);
        root.addView(footer);
    }

    private void showTerminalHome() {
        base("Платёжный интерфейс — DEMO");
        TextView name = text(terminalName, 13, muted, true);
        name.setGravity(Gravity.CENTER);
        root.addView(name, new LinearLayout.LayoutParams(-1, 28));
        refreshNfcStatus();

        TextView label = text("СУММА ДЕМО-ОПЕРАЦИИ", 12, muted, true);
        label.setGravity(Gravity.CENTER);
        root.addView(label, new LinearLayout.LayoutParams(-1, 30));

        amountView = text(formatAmount(), 40, Color.WHITE, true);
        amountView.setGravity(Gravity.CENTER);
        amountView.setPadding(0, 14, 0, 18);
        root.addView(amountView, new LinearLayout.LayoutParams(-1, 82));

        LinearLayout keyboard = column();
        keyboard.setBackgroundColor(panel);
        String[][] keys = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"⌫", "0", "C"}};
        for (String[] line : keys) {
            LinearLayout keyRow = row();
            for (String key : line) {
                Button b = button(key, panelLight);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, 54, 1);
                p.setMargins(4, 3, 4, 3);
                keyRow.addView(b, p);
                b.setOnClickListener(v -> press(key));
            }
            keyboard.addView(keyRow);
        }
        root.addView(keyboard, new LinearLayout.LayoutParams(-1, 246));

        Button demo = button("СИМУЛИРОВАТЬ ДЕМО-ОПЕРАЦИЮ", Color.rgb(18, 135, 105));
        root.addView(demo, new LinearLayout.LayoutParams(-1, 54));
        demo.setOnClickListener(v -> simulateOperation());

        LinearLayout actions = row();
        Button connect = button(paired ? "УПРАВЛЕНИЕ СВЯЗЬЮ" : "ПОДКЛЮЧИТЬ КЛЮЧ", Color.rgb(41, 61, 86));
        Button settings = button("НАСТРОЙКИ", Color.rgb(41, 61, 86));
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, 50, 1);
        half.setMargins(3, 5, 3, 5);
        actions.addView(connect, half);
        actions.addView(settings, half);
        root.addView(actions);
        connect.setOnClickListener(v -> {
            if (paired) new AlertDialog.Builder(this).setTitle("Демо-соединение")
                    .setMessage("Терминал подключён к SMART POS Key по локальной Wi-Fi сети. Облачного платёжного сервиса нет.")
                    .setPositiveButton("Отключить", (d, w) -> disconnectSession())
                    .setNegativeButton("Закрыть", null).show();
            else showConnectDialog();
        });
        settings.setOnClickListener(v -> showSettings());

        LinearLayout bottom = row();
        Button historyButton = button("ИСТОРИЯ", panelLight);
        Button exit = button("ВЫХОД", Color.rgb(105, 49, 61));
        bottom.addView(historyButton, new LinearLayout.LayoutParams(0, 48, 1));
        bottom.addView(exit, new LinearLayout.LayoutParams(0, 48, 1));
        root.addView(bottom);
        historyButton.setOnClickListener(v -> showHistory());
        exit.setOnClickListener(v -> showExitPin());
    }

    private String formatAmount() {
        long cents = 0;
        try { if (!amount.isEmpty()) cents = Long.parseLong(amount); } catch (NumberFormatException e) { cents = 0L; }
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(new Locale("ru", "RU"));
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');
        DecimalFormat format = new DecimalFormat("#,##0.00", symbols);
        return format.format(cents / 100.0d) + " ₽";
    }

    private void press(String key) {
        feedback();
        if ("C".equals(key)) amount = "";
        else if ("⌫".equals(key)) {
            if (!amount.isEmpty()) amount = amount.substring(0, amount.length() - 1);
        } else if (amount.length() < 10) {
            if (!"0".equals(key) || !amount.isEmpty()) amount += key;
            else amount = "0";
        }
        if (amountView != null) amountView.setText(formatAmount());
    }

    private void feedback() {
        if (soundEnabled) {
            try {
                ToneGenerator tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 35);
                tone.startTone(ToneGenerator.TONE_PROP_BEEP, 70);
                handler.postDelayed(tone::release, 180);
            } catch (Exception e) { Log.w("SMART_POS_TERMINAL", "Button sound could not be played", e); }
        }
        if (vibrationEnabled) {
            try {
                Vibrator vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
                if (vibrator != null && vibrator.hasVibrator()) {
                    if (android.os.Build.VERSION.SDK_INT >= 26)
                        vibrator.vibrate(VibrationEffect.createOneShot(22, VibrationEffect.DEFAULT_AMPLITUDE));
                    else vibrator.vibrate(22);
                }
            } catch (Exception e) { Log.w("SMART_POS_TERMINAL", "Vibration feedback failed", e); }
        }
    }

    private void simulateOperation() {
        if (!paired || sessionOut == null) {
            toast("Сначала подключите SMART POS Key");
            return;
        }
        long cents;
        try { cents = amount.isEmpty() ? 0 : Long.parseLong(amount); }
        catch (NumberFormatException ex) { cents = 0; }
        if (cents <= 0) {
            toast("Введите сумму больше нуля");
            return;
        }
        String id = "DEMO-" + new SimpleDateFormat("yyMMdd-HHmmss", Locale.US).format(new Date());
        String date = new SimpleDateFormat("dd.MM.yyyy HH:mm:ss", new Locale("ru", "RU")).format(new Date());
        String receipt = id + " | " + formatAmount() + " | " + cashier + " | " + date;
        history.add(0, receipt);
        while (history.size() > 50) history.remove(history.size() - 1);
        saveHistory();
        String payload = id + "|" + formatAmount() + "|" + cashier + "|" + date;
        String encoded = Base64.encodeToString(payload.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
        sendToKey("DEMO_OP|" + encoded);
        showReceipt(id, date);
    }

    private void showReceipt(String id, String date) {
        String shownAmount = formatAmount();
        base("Демо-квитанция");
        LinearLayout receipt = column();
        receipt.setBackgroundColor(Color.WHITE);
        receipt.setPadding(20, 22, 20, 22);
        TextView mark = text("DEMO • НЕ ЯВЛЯЕТСЯ ЧЕКОМ ОБ ОПЛАТЕ", 12, Color.rgb(160, 75, 20), true);
        mark.setGravity(Gravity.CENTER);
        receipt.addView(mark, new LinearLayout.LayoutParams(-1, 42));
        TextView result = text("ОПЕРАЦИЯ СИМУЛИРОВАНА", 21, Color.rgb(20, 105, 80), true);
        result.setGravity(Gravity.CENTER);
        receipt.addView(result, new LinearLayout.LayoutParams(-1, 54));
        addReceiptLine(receipt, "СТАТУС", "НЕ ОПЛАЧЕНО");
        addReceiptLine(receipt, "СУММА", shownAmount);
        addReceiptLine(receipt, "КАССИР", cashier);
        addReceiptLine(receipt, "ТЕРМИНАЛ", terminalName);
        addReceiptLine(receipt, "ДЕМО-НОМЕР", id);
        addReceiptLine(receipt, "ДАТА", date);
        TextView warning = text("ДЕНЬГИ НЕ СПИСЫВАЛИСЬ. БАНКОВСКАЯ АВТОРИЗАЦИЯ НЕ ВЫПОЛНЯЛАСЬ.", 13,
                Color.rgb(155, 50, 34), true);
        warning.setGravity(Gravity.CENTER);
        warning.setPadding(0, 22, 0, 10);
        receipt.addView(warning);
        root.addView(receipt, new LinearLayout.LayoutParams(-1, -2));

        Button copy = button("КОПИРОВАТЬ ДЕМО-КВИТАНЦИЮ", panelLight);
        root.addView(copy, new LinearLayout.LayoutParams(-1, 50));
        copy.setOnClickListener(v -> {
            String full = "DEMO — НЕ ОПЛАЧЕНО\n" + id + "\nСумма: " + shownAmount
                    + "\nКассир: " + cashier + "\nТерминал: " + terminalName + "\n" + date
                    + "\nДеньги не списывались.";
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("Демо-квитанция", full));
            toast("Скопирована демо-квитанция");
        });
        Button back = button("НОВАЯ ДЕМО-ОПЕРАЦИЯ", Color.rgb(18, 135, 105));
        root.addView(back, new LinearLayout.LayoutParams(-1, 52));
        back.setOnClickListener(v -> { amount = ""; showHome(); });
    }

    private void addReceiptLine(LinearLayout card, String key, String value) {
        TextView line = text(key + "    " + value, 14, Color.rgb(30, 43, 58), false);
        line.setPadding(0, 9, 0, 9);
        card.addView(line);
    }

    private void showHistory() {
        base("История демо-операций");
        if (history.isEmpty()) {
            TextView empty = text("Пока нет демонстрационных операций.", 15, muted, false);
            empty.setGravity(Gravity.CENTER);
            root.addView(empty, new LinearLayout.LayoutParams(-1, 100));
        } else {
            for (String item : history) {
                TextView line = text(item, 13, Color.WHITE, false);
                line.setPadding(12, 12, 12, 12);
                line.setBackgroundColor(panel);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
                p.setMargins(0, 3, 0, 3);
                root.addView(line, p);
            }
        }
        Button back = button("НАЗАД", panelLight);
        root.addView(back, new LinearLayout.LayoutParams(-1, 50));
        back.setOnClickListener(v -> showHome());
    }

    private void loadHistory() {
        history.clear();
        String raw = prefs.getString("history", "");
        if (!raw.isEmpty()) {
            try {
                org.json.JSONArray arr = new org.json.JSONArray(raw);
                for (int i = 0; i < arr.length() && i < 50; i++) history.add(arr.getString(i));
            } catch (Exception ignored) { history.clear(); }
        }
    }

    private void saveHistory() {
        org.json.JSONArray arr = new org.json.JSONArray();
        for (String entry : history) arr.put(entry);
        prefs.edit().putString("history", arr.toString()).apply();
    }

    private void showSettings() {
        base("Настройки терминала");
        TextView title = text("ПАРАМЕТРЫ ДЕМО-ПРИЛОЖЕНИЯ", 12, mint, true);
        root.addView(title, new LinearLayout.LayoutParams(-1, 35));

        Switch sound = new Switch(this);
        sound.setText("Звук нажатий");
        sound.setTextColor(Color.WHITE);
        sound.setChecked(soundEnabled);
        root.addView(sound, new LinearLayout.LayoutParams(-1, 54));
        sound.setOnCheckedChangeListener((v, checked) -> {
            soundEnabled = checked; prefs.edit().putBoolean("sound", checked).apply();
        });

        Switch vibration = new Switch(this);
        vibration.setText("Виброотклик");
        vibration.setTextColor(Color.WHITE);
        vibration.setChecked(vibrationEnabled);
        root.addView(vibration, new LinearLayout.LayoutParams(-1, 54));
        vibration.setOnCheckedChangeListener((v, checked) -> {
            vibrationEnabled = checked; prefs.edit().putBoolean("vibration", checked).apply();
        });

        TextView cashierLabel = text("Имя кассира для демо-квитанций", 13, muted, true);
        root.addView(cashierLabel);
        EditText cashierInput = new EditText(this);
        cashierInput.setSingleLine(true);
        cashierInput.setText(cashier);
        cashierInput.setTextColor(Color.WHITE);
        cashierInput.setHintTextColor(muted);
        root.addView(cashierInput, new LinearLayout.LayoutParams(-1, 52));

        TextView terminalLabel = text("Название терминала", 13, muted, true);
        root.addView(terminalLabel);
        EditText terminalInput = new EditText(this);
        terminalInput.setSingleLine(true);
        terminalInput.setText(terminalName);
        terminalInput.setTextColor(Color.WHITE);
        root.addView(terminalInput, new LinearLayout.LayoutParams(-1, 52));

        Button save = button("СОХРАНИТЬ НАСТРОЙКИ", Color.rgb(18, 135, 105));
        root.addView(save, new LinearLayout.LayoutParams(-1, 52));
        save.setOnClickListener(v -> {
            String c = cashierInput.getText().toString().trim();
            String t = terminalInput.getText().toString().trim();
            cashier = c.isEmpty() ? "Демо-кассир" : c.substring(0, Math.min(c.length(), 40));
            terminalName = t.isEmpty() ? "SMART POS DEMO" : t.substring(0, Math.min(t.length(), 40));
            prefs.edit().putString("cashier", cashier).putString("terminal_name", terminalName).apply();
            toast("Настройки сохранены");
            showHome();
        });

        Button clear = button("ОЧИСТИТЬ ИСТОРИЮ", Color.rgb(105, 49, 61));
        root.addView(clear, new LinearLayout.LayoutParams(-1, 50));
        clear.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Очистить историю?")
                .setMessage("Будут удалены только локальные демонстрационные записи.")
                .setPositiveButton("Очистить", (d, w) -> {
                    history.clear(); saveHistory(); toast("История очищена"); showSettings();
                }).setNegativeButton("Отмена", null).show());

        TextView info = text("Сетевой режим: локальная Wi-Fi сеть. Это не облачный банк и не платёжный сервис.", 12, 0xffffc45c, false);
        info.setPadding(0, 20, 0, 16);
        root.addView(info);
        Button back = button("НАЗАД", panelLight);
        root.addView(back, new LinearLayout.LayoutParams(-1, 48));
        back.setOnClickListener(v -> showHome());
    }

    private void showConnectDialog() {
        final StringBuilder host = new StringBuilder();
        final StringBuilder code = new StringBuilder();
        final int[] active = {0};
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(16, 10, 16, 8);

        TextView hint = text("Оба устройства должны быть подключены к одной доверенной Wi-Fi сети.", 12, muted, false);
        box.addView(hint);
        TextView hostView = text("IP АДМИНИСТРАТОРА: —", 14, Color.WHITE, true);
        hostView.setPadding(0, 10, 0, 4);
        box.addView(hostView);
        TextView codeView = text("ОДНОРАЗОВЫЙ КОД: —", 14, mint, true);
        codeView.setPadding(0, 4, 0, 10);
        box.addView(codeView);

        LinearLayout tabs = row();
        Button hostTab = button("ВВОД IP", panelLight);
        Button codeTab = button("ВВОД КОДА", panelLight);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, 44, 1);
        half.setMargins(3, 3, 3, 3);
        tabs.addView(hostTab, half);
        tabs.addView(codeTab, half);
        box.addView(tabs);

        Runnable refreshTabs = () -> {
            hostTab.setBackgroundTintList(android.content.res.ColorStateList.valueOf(active[0] == 0 ? mint : panelLight));
            codeTab.setBackgroundTintList(android.content.res.ColorStateList.valueOf(active[0] == 1 ? mint : panelLight));
            hostTab.setTextColor(active[0] == 0 ? bg : Color.WHITE);
            codeTab.setTextColor(active[0] == 1 ? bg : Color.WHITE);
        };
        hostTab.setOnClickListener(v -> { active[0] = 0; refreshTabs.run(); });
        codeTab.setOnClickListener(v -> { active[0] = 1; refreshTabs.run(); });
        refreshTabs.run();

        LinearLayout keys = new LinearLayout(this);
        keys.setOrientation(LinearLayout.VERTICAL);
        String[][] layout = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {".", "0", "⌫"}};
        for (String[] line : layout) {
            LinearLayout r = row();
            for (String key : line) {
                Button b = button(key, panelLight);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, 46, 1);
                p.setMargins(3, 3, 3, 3);
                r.addView(b, p);
                b.setOnClickListener(v -> {
                    StringBuilder target = active[0] == 0 ? host : code;
                    int max = active[0] == 0 ? 15 : 6;
                    if ("⌫".equals(key)) {
                        if (target.length() > 0) target.deleteCharAt(target.length() - 1);
                    } else if (".".equals(key)) {
                        if (active[0] == 0 && target.length() < max
                                && (target.length() == 0 || target.charAt(target.length() - 1) != '.')) target.append('.');
                    } else if (target.length() < max) {
                        target.append(key);
                    }
                    hostView.setText("IP АДМИНИСТРАТОРА: " + (host.length() == 0 ? "—" : host));
                    codeView.setText("ОДНОРАЗОВЫЙ КОД: " + (code.length() == 0 ? "—" : mask(code.length())));
                    feedback();
                });
            }
            keys.addView(r);
        }
        box.addView(keys);

        Button clear = button("ОЧИСТИТЬ АКТИВНОЕ ПОЛЕ", panelLight);
        box.addView(clear, new LinearLayout.LayoutParams(-1, 44));
        clear.setOnClickListener(v -> {
            (active[0] == 0 ? host : code).setLength(0);
            hostView.setText("IP АДМИНИСТРАТОРА: " + (host.length() == 0 ? "—" : host));
            codeView.setText("ОДНОРАЗОВЫЙ КОД: " + (code.length() == 0 ? "—" : mask(code.length())));
        });

        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Подключение к SMART POS Key")
                .setView(box).setNegativeButton("Отмена", null).setPositiveButton("Подключить", null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String ip = host.toString();
            String pairingCode = code.toString();
            if (!isValidIpv4(ip) || pairingCode.length() != 6) {
                toast("Введите корректный IPv4 и шестизначный код");
                return;
            }
            dialog.dismiss();
            connectToKey(ip, pairingCode);
        }));
        dialog.show();
    }

    private boolean isValidIpv4(String ip) {
        String[] parts = ip.split("\\.", -1);
        if (parts.length != 4) return false;
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 3) return false;
            try { int n = Integer.parseInt(part); if (n < 0 || n > 255) return false; }
            catch (NumberFormatException e) { return false; }
        }
        return true;
    }

    private void connectToKey(String ip, String code) {
        toast("Подключение к демо-ключу…");
        new Thread(() -> {
            Socket socket = new Socket();
            try {
                socket.connect(new InetSocketAddress(ip, PORT), 5000);
                socket.setSoTimeout(8000);
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
                String challenge = in.readLine();
                if (challenge == null || !challenge.startsWith("CHALLENGE:")) throw new Exception("Неверный ответ сервера");
                String nonce = challenge.substring("CHALLENGE:".length());
                out.println(hmac(code, nonce));
                String response = in.readLine();
                if (!"PAIRED".equals(response)) throw new Exception("Код отклонён или истёк");
                socket.setSoTimeout(0);
                sessionSocket = socket;
                sessionOut = out;
                paired = true;
                handler.post(() -> {
                    showHome();
                    toast("Демо-ключ подтверждён по локальной сети");
                    handler.removeCallbacks(heartbeat);
                    handler.postDelayed(heartbeat, 12000);
                });
                String line;
                while ((line = in.readLine()) != null) {
                    if ("PONG".equals(line)) {
                        // Keepalive response; no personal or payment data is exchanged.
                    } else if ("DISCONNECT".equals(line)) {
                        break;
                    }
                }
            } catch (Exception e) {
                closeQuietly(socket);
                handler.post(() -> toast("Подключение не выполнено: " + safeMessage(e)));
            } finally {
                if (sessionSocket == socket) {
                    sessionSocket = null;
                    sessionOut = null;
                    paired = false;
                    handler.post(() -> { handler.removeCallbacks(heartbeat); showHome(); toast("Связь с демо-ключом потеряна"); });
                }
            }
        }, "smart-pos-pairing").start();
    }

    private String hmac(String code, String nonce) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(code.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] digest = mac.doFinal(nonce.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : digest) hex.append(String.format(Locale.US, "%02x", b & 0xff));
        return hex.toString();
    }

    private void sendToKey(String message) {
        PrintWriter out = sessionOut;
        if (out != null && paired) {
            synchronized (out) {
                out.println(message);
                if (out.checkError()) handler.post(this::disconnectSession);
            }
        }
    }

    private void disconnectSession() {
        paired = false;
        handler.removeCallbacks(heartbeat);
        Socket s = sessionSocket;
        sessionSocket = null;
        sessionOut = null;
        closeQuietly(s);
        showHome();
        toast("Демо-соединение закрыто");
    }

    private void showExitPin() {
        showNumericDialog("Введите демо-PIN выхода", 4, value -> {
            if ("1234".equals(value)) {
                disconnectSession();
                finish();
            } else toast("Неверный PIN");
        });
    }

    private interface InputCallback { void onInput(String value); }

    private String mask(int length) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < length; i++) out.append("● ");
        return out.toString();
    }

    private void showNumericDialog(String title, int maxLength, InputCallback callback) {
        final StringBuilder value = new StringBuilder();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(20, 12, 20, 12);
        TextView display = text("", 28, mint, true);
        display.setGravity(Gravity.CENTER);
        display.setPadding(0, 8, 0, 16);
        box.addView(display, new LinearLayout.LayoutParams(-1, 56));
        String[][] layout = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"⌫", "0", "C"}};
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(title).setView(box)
                .setNegativeButton("Отмена", null).setPositiveButton("Подтвердить", null).create();
        for (String[] line : layout) {
            LinearLayout r = row();
            for (String key : line) {
                Button b = button(key, panelLight);
                r.addView(b, new LinearLayout.LayoutParams(0, 48, 1));
                b.setOnClickListener(v -> {
                    feedback();
                    if ("C".equals(key)) value.setLength(0);
                    else if ("⌫".equals(key)) { if (value.length() > 0) value.deleteCharAt(value.length()-1); }
                    else if (value.length() < maxLength) value.append(key);
                    display.setText(mask(value.length()));
                });
            }
            box.addView(r);
        }
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (value.length() != maxLength) { toast("Введите все цифры"); return; }
            String result = value.toString();
            dialog.dismiss();
            callback.onInput(result);
        }));
        dialog.show();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private String safeMessage(Exception e) {
        String m = e.getMessage();
        return m == null || m.trim().isEmpty() ? "проверьте IP, код и Wi-Fi" : m;
    }

    private void closeQuietly(Socket s) {
        if (s != null) try { s.close(); } catch (Exception e) { Log.w("SMART_POS_TERMINAL", "Socket cleanup failed", e); }
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(heartbeat);
        closeQuietly(sessionSocket);
        super.onDestroy();
    }
}

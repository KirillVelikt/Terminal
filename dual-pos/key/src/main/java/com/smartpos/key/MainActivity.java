package com.smartpos.key;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import android.util.Base64;

public class MainActivity extends Activity {
    private static final int PORT = 39821;
    private static final long CODE_LIFETIME_MS = 5 * 60 * 1000L;
    private final int bg = Color.rgb(9, 16, 28);
    private final int panel = Color.rgb(20, 31, 48);
    private final int panelLight = Color.rgb(31, 46, 66);
    private final int mint = Color.rgb(40, 214, 164);
    private final int muted = Color.rgb(159, 176, 197);

    private final SecureRandom secureRandom = new SecureRandom();
    private final AtomicBoolean sessionActive = new AtomicBoolean(false);
    private final AtomicInteger failedAttempts = new AtomicInteger(0);
    private final ArrayList<String> operations = new ArrayList<>();
    private LinearLayout root;
    private TextView codeView;
    private TextView statusView;
    private TextView networkView;
    private TextView activityView;
    private TextView expiryView;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final Runnable codeTicker = new Runnable() {
        @Override public void run() {
            updateAdminStatus();
            if (codeView != null) uiHandler.postDelayed(this, 1000L);
        }
    };
    private volatile String pairingCode = "";
    private volatile long codeExpiresAt = 0L;
    private volatile boolean running = false;
    private volatile ServerSocket server;
    private volatile Socket activeSocket;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        styleSystemBars();
        showLogin();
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

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private Button button(String value, int color) {
        Button b = new Button(this);
        b.setText(value);
        b.setTextSize(14);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setMinHeight(48);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));
        return b;
    }

    private void shell(String title) {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(20, 16, 20, 20);
        root.setBackgroundColor(bg);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(bg);
        scroll.addView(root);
        setContentView(scroll);

        TextView brand = text("SMART POS KEY  /  ADMIN DEMO", 12, mint, true);
        brand.setGravity(Gravity.CENTER);
        root.addView(brand, new LinearLayout.LayoutParams(-1, 38));
        TextView heading = text(title, 25, Color.WHITE, true);
        heading.setGravity(Gravity.CENTER);
        root.addView(heading, new LinearLayout.LayoutParams(-1, 58));

        TextView disclaimer = text("ДЕМО-УПРАВЛЕНИЕ • НЕ ПЛАТЁЖНЫЙ СЕРВИС", 10, 0xffffc45c, true);
        disclaimer.setGravity(Gravity.CENTER);
        root.addView(disclaimer, new LinearLayout.LayoutParams(-1, 34));
    }

    private void showLogin() {
        uiHandler.removeCallbacks(codeTicker);
        codeView = null;
        expiryView = null;
        shell("Панель администратора");
        TextView note = text("Введите демонстрационный пароль", 15, muted, false);
        note.setGravity(Gravity.CENTER);
        root.addView(note, new LinearLayout.LayoutParams(-1, 42));

        final StringBuilder pin = new StringBuilder();
        TextView display = text("", 30, mint, true);
        display.setGravity(Gravity.CENTER);
        root.addView(display, new LinearLayout.LayoutParams(-1, 60));

        String[][] keys = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"⌫", "0", "C"}};
        for (String[] line : keys) {
            LinearLayout r = row();
            for (String key : line) {
                Button b = button(key, panelLight);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, 54, 1);
                p.setMargins(4, 4, 4, 4);
                r.addView(b, p);
                b.setOnClickListener(v -> {
                    if ("C".equals(key)) pin.setLength(0);
                    else if ("⌫".equals(key)) { if (pin.length() > 0) pin.deleteCharAt(pin.length() - 1); }
                    else if (pin.length() < 4) pin.append(key);
                    display.setText(mask(pin.length()));
                });
            }
            root.addView(r);
        }

        Button enter = button("ВОЙТИ", Color.rgb(18, 135, 105));
        root.addView(enter, new LinearLayout.LayoutParams(-1, 54));
        enter.setOnClickListener(v -> {
            if ("1234".contentEquals(pin)) showAdmin();
            else {
                pin.setLength(0);
                display.setText("");
                toast("Неверный пароль");
            }
        });
        TextView warning = text("Пароль 1234 задан для демонстрации и не защищает реальные системы.", 12, 0xffffc45c, false);
        warning.setPadding(0, 20, 0, 0);
        root.addView(warning);
    }

    private String mask(int length) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < length; i++) out.append("● ");
        return out.toString();
    }

    private void showAdmin() {
        uiHandler.removeCallbacks(codeTicker);
        shell("Управление терминалом");

        LinearLayout networkCard = new LinearLayout(this);
        networkCard.setOrientation(LinearLayout.VERTICAL);
        networkCard.setPadding(15, 12, 15, 12);
        networkCard.setBackgroundColor(panel);
        TextView networkTitle = text("ЛОКАЛЬНАЯ СЕТЬ", 12, mint, true);
        networkCard.addView(networkTitle);
        networkView = text(networkSummary(), 14, Color.WHITE, false);
        networkView.setPadding(0, 8, 0, 4);
        networkCard.addView(networkView);
        root.addView(networkCard, new LinearLayout.LayoutParams(-1, -2));

        TextView codeLabel = text("ОДНОРАЗОВЫЙ КОД ПОДКЛЮЧЕНИЯ", 12, muted, true);
        codeLabel.setGravity(Gravity.CENTER);
        codeLabel.setPadding(0, 22, 0, 4);
        root.addView(codeLabel);
        codeView = text(displayCode(), 40, Color.WHITE, true);
        codeView.setGravity(Gravity.CENTER);
        codeView.setPadding(0, 12, 0, 12);
        root.addView(codeView, new LinearLayout.LayoutParams(-1, 70));
        expiryView = text(expiryText(), 12, muted, false);
        expiryView.setGravity(Gravity.CENTER);
        root.addView(expiryView);

        Button generate = button("СОЗДАТЬ / ОБНОВИТЬ КОД", Color.rgb(18, 135, 105));
        root.addView(generate, new LinearLayout.LayoutParams(-1, 54));
        generate.setOnClickListener(v -> {
            if (sessionActive.get()) { toast("Сначала отключите текущий терминал"); return; }
            generateCode();
            updateAdminStatus();
        });

        statusView = text(statusText(), 14, running ? mint : 0xffffc45c, true);
        statusView.setGravity(Gravity.CENTER);
        statusView.setPadding(0, 16, 0, 12);
        root.addView(statusView, new LinearLayout.LayoutParams(-1, 44));

        Button start = button("ЗАПУСТИТЬ СЕРВЕР ПОДКЛЮЧЕНИЯ", Color.rgb(41, 61, 86));
        root.addView(start, new LinearLayout.LayoutParams(-1, 54));
        start.setOnClickListener(v -> startServer());

        Button stop = button("ОСТАНОВИТЬ СЕРВЕР", Color.rgb(105, 49, 61));
        root.addView(stop, new LinearLayout.LayoutParams(-1, 50));
        stop.setOnClickListener(v -> stopServer());

        TextView eventLabel = text("ПОСЛЕДНИЕ ДЕМО-СОБЫТИЯ", 12, mint, true);
        eventLabel.setPadding(0, 20, 0, 8);
        root.addView(eventLabel);
        activityView = text(activityText(), 13, Color.WHITE, false);
        activityView.setPadding(14, 12, 14, 12);
        activityView.setBackgroundColor(panel);
        root.addView(activityView, new LinearLayout.LayoutParams(-1, -2));

        Button info = button("О ПРОЕКТЕ И БЕЗОПАСНОСТЬ", panelLight);
        root.addView(info, new LinearLayout.LayoutParams(-1, 50));
        info.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("SMART POS Key")
                .setMessage("Это демонстрационный инструмент сопряжения двух приложений в одной Wi-Fi сети. Код действует 5 минут и используется один раз. Проверка выполняется через HMAC challenge-response: сам код не отправляется по сети. Приложение не ищет чужие устройства, не получает данные банковских карт и не проводит платежи. Для настоящих платежей нужен сертифицированный платёжный провайдер.")
                .setPositiveButton("Понятно", null).show());

        uiHandler.post(codeTicker);
        Button logout = button("ВЫЙТИ ИЗ ПАНЕЛИ", panelLight);
        root.addView(logout, new LinearLayout.LayoutParams(-1, 48));
        logout.setOnClickListener(v -> {
            stopServer();
            showLogin();
        });
    }

    private String displayCode() {
        if (pairingCode.isEmpty() || codeExpiresAt <= System.currentTimeMillis()) return "••••••";
        return pairingCode;
    }

    private String expiryText() {
        if (!pairingCode.isEmpty() && codeExpiresAt <= System.currentTimeMillis()) return "Срок действия кода истёк";
        if (pairingCode.isEmpty()) return "Код не создан";
        long seconds = Math.max(0L, (codeExpiresAt - System.currentTimeMillis() + 999L) / 1000L);
        long minutes = seconds / 60L;
        long remainder = seconds % 60L;
        String time = String.format(Locale.US, "%02d:%02d", minutes, remainder);
        return "Истекает через " + time + " • одноразовый";
    }

    private String statusText() {
        if (sessionActive.get()) return "● ТЕРМИНАЛ ПОДКЛЮЧЁН";
        if (running) return "● СЕРВЕР ОЖИДАЕТ ПОДКЛЮЧЕНИЯ";
        return "○ СЕРВЕР ОСТАНОВЛЕН";
    }

    private String networkSummary() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return "Состояние сети недоступно";
        Network network = cm.getActiveNetwork();
        if (network == null) return "Нет активного сетевого подключения";
        NetworkCapabilities caps = cm.getNetworkCapabilities(network);
        if (caps == null) return "Сеть подключена, параметры неизвестны";
        boolean wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        boolean ethernet = caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET);
        if (!wifi && !ethernet) return "Нужна Wi-Fi сеть или локальная Ethernet-сеть";
        return (wifi ? "Wi-Fi подключён" : "Ethernet подключён") + "\nIP: " + localIp();
    }

    private String localIp() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return "не определён";
        Network network = cm.getActiveNetwork();
        if (network == null) return "не определён";
        NetworkCapabilities caps = cm.getNetworkCapabilities(network);
        if (caps == null || (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                && !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) return "не Wi-Fi";
        LinkProperties props = cm.getLinkProperties(network);
        if (props != null) {
            for (android.net.LinkAddress link : props.getLinkAddresses()) {
                InetAddress address = link.getAddress();
                if (address instanceof Inet4Address && !address.isLoopbackAddress())
                    return address.getHostAddress();
            }
        }
        return "не определён";
    }

    private void generateCode() {
        int number = secureRandom.nextInt(1000000);
        pairingCode = String.format(Locale.US, "%06d", number);
        codeExpiresAt = System.currentTimeMillis() + CODE_LIFETIME_MS;
        failedAttempts.set(0);
        updateAdminStatus();
        toast("Создан новый одноразовый код");
    }

    private void startServer() {
        if (running) { toast("Сервер уже запущен"); return; }
        if (sessionActive.get()) { toast("Терминал уже подключён"); return; }
        if (pairingCode.isEmpty() || codeExpiresAt < System.currentTimeMillis()) generateCode();
        String ip = localIp();
        if ("не определён".equals(ip) || "не Wi-Fi".equals(ip)) {
            toast("Подключите телефон к Wi-Fi и проверьте сеть");
            return;
        }
        running = true;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        updateAdminStatus();
        new Thread(() -> {
            try (ServerSocket listener = new ServerSocket()) {
                listener.setReuseAddress(true);
                listener.bind(new java.net.InetSocketAddress(PORT));
                server = listener;
                runOnUiThread(() -> {
                    if (statusView != null) statusView.setText(statusText());
                    toast("Сервер запущен на " + localIp() + ":" + PORT);
                });
                while (running) {
                    try {
                        Socket client = listener.accept();
                        if (sessionActive.get()) {
                            try (PrintWriter out = new PrintWriter(client.getOutputStream(), true)) { out.println("BUSY"); }
                            client.close();
                        } else {
                            new Thread(() -> handleClient(client), "smart-pos-client").start();
                        }
                    } catch (SocketException e) {
                        if (running) throw e;
                    }
                }
            } catch (Exception e) {
                runOnUiThread(() -> toast("Ошибка сервера: " + safeMessage(e)));
            } finally {
                running = false;
                server = null;
                runOnUiThread(() -> {
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    updateAdminStatus();
                });
            }
        }, "smart-pos-server").start();
    }

    private void handleClient(Socket client) {
        boolean becameActive = false;
        try (Socket socket = client) {
            socket.setSoTimeout(10000);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
            byte[] random = new byte[18];
            secureRandom.nextBytes(random);
            String nonce = Base64.encodeToString(random, Base64.NO_WRAP);
            out.println("CHALLENGE:" + nonce);

            String supplied = in.readLine();
            String codeSnapshot = pairingCode;
            boolean codeCurrent = !codeSnapshot.isEmpty() && System.currentTimeMillis() <= codeExpiresAt;
            boolean valid = false;
            if (codeCurrent && supplied != null) {
                String expected = hmac(codeSnapshot, nonce);
                valid = MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                        supplied.trim().toLowerCase(Locale.US).getBytes(StandardCharsets.UTF_8));
            }
            if (!valid) {
                int failures = failedAttempts.incrementAndGet();
                if (failures >= 5) {
                    pairingCode = "";
                    codeExpiresAt = 0L;
                    runOnUiThread(() -> {
                        updateAdminStatus();
                        toast("Код сброшен после пяти неверных попыток");
                    });
                }
                out.println("DENIED");
                return;
            }
            if (!running) {
                out.println("DENIED");
                return;
            }
            if (!sessionActive.compareAndSet(false, true)) {
                out.println("BUSY");
                return;
            }

            becameActive = true;
            pairingCode = "";
            codeExpiresAt = 0L;
            activeSocket = socket;
            socket.setSoTimeout(0);
            out.println("PAIRED");
            runOnUiThread(() -> {
                updateAdminStatus();
                toast("Демо-терминал подключён");
            });

            String line;
            while (running && (line = in.readLine()) != null) {
                if ("PING".equals(line)) {
                    out.println("PONG");
                } else if (line.startsWith("DEMO_OP|")) {
                    String encoded = line.substring("DEMO_OP|".length());
                    try {
                        String event = new String(Base64.decode(encoded, Base64.DEFAULT), StandardCharsets.UTF_8);
                        if (event.length() > 240) event = event.substring(0, 240);
                        addOperation(event);
                    } catch (Exception ignored) {
                        // Invalid demo event is discarded. No financial data is accepted.
                    }
                }
            }
        } catch (Exception e) {
            // Connection closed or client left the local demo session.
        } finally {
            if (becameActive) {
                activeSocket = null;
                sessionActive.set(false);
                runOnUiThread(() -> {
                    updateAdminStatus();
                    toast("Демо-терминал отключён");
                });
            }
        }
    }

    private void addOperation(String event) {
        synchronized (operations) {
            operations.add(0, event);
            while (operations.size() > 20) operations.remove(operations.size() - 1);
        }
        runOnUiThread(() -> {
            if (activityView != null) activityView.setText(activityText());
        });
    }

    private String activityText() {
        synchronized (operations) {
            if (operations.isEmpty()) return "Пока нет событий. Демо-операции терминала появятся здесь.";
            StringBuilder out = new StringBuilder();
            for (String item : operations) out.append("• ").append(item).append("\n\n");
            return out.toString().trim();
        }
    }

    private String hmac(String code, String nonce) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(code.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] digest = mac.doFinal(nonce.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : digest) hex.append(String.format(Locale.US, "%02x", b & 0xff));
        return hex.toString();
    }

    private void updateAdminStatus() {
        if (statusView != null) {
            statusView.setText(statusText());
            statusView.setTextColor(sessionActive.get() ? mint : (running ? mint : 0xffffc45c));
        }
        if (codeView != null) codeView.setText(displayCode());
        if (expiryView != null) expiryView.setText(expiryText());
        if (networkView != null) networkView.setText(networkSummary());
    }

    private void stopServer() {
        running = false;
        pairingCode = "";
        codeExpiresAt = 0L;
        ServerSocket listener = server;
        if (listener != null) try { listener.close(); } catch (Exception ignored) { }
        Socket client = activeSocket;
        if (client != null) try { client.close(); } catch (Exception ignored) { }
        activeSocket = null;
        sessionActive.set(false);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        updateAdminStatus();
    }

    private String safeMessage(Exception e) {
        String m = e.getMessage();
        return m == null || m.trim().isEmpty() ? "проверьте Wi-Fi и порт " + PORT : m;
    }

    private void toast(String value) {
        Toast.makeText(this, value, Toast.LENGTH_SHORT).show();
    }

    @Override public void onBackPressed() {
        new AlertDialog.Builder(this)
                .setTitle("Выйти из SMART POS Key?")
                .setMessage("Сервер подключения будет остановлен, текущая демо-сессия завершится.")
                .setPositiveButton("Выйти", (d, w) -> {
                    stopServer();
                    finish();
                })
                .setNegativeButton("Остаться", null)
                .show();
    }

    @Override protected void onDestroy() {
        uiHandler.removeCallbacks(codeTicker);
        stopServer();
        super.onDestroy();
    }
}

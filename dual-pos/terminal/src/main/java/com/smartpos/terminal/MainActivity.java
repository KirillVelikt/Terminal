package com.smartpos.terminal;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private final int bg = Color.rgb(10, 17, 29), panel = Color.rgb(20, 31, 48), mint = Color.rgb(40, 214, 164);
    private LinearLayout root, keypad;
    private TextView amountView, statusView;
    private String amount = "";
    private boolean paired = false;
    private String cashier = "Демо-кассир";
    private int operations = 0;

    @Override public void onCreate(Bundle state) { super.onCreate(state); showHome(); }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(1); l.setPadding(22,18,22,18); return l; }
    private LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setOrientation(0); l.setGravity(Gravity.CENTER); return l; }
    private Button button(String label, int color) {
        Button b = new Button(this); b.setText(label); b.setTextColor(Color.WHITE); b.setAllCaps(false);
        b.setTextSize(15); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));
        return b;
    }
    private void base(String title) {
        root = column(); root.setBackgroundColor(bg);
        TextView brand = text("SMART POS  •  DEMO", 13, mint, true); brand.setGravity(Gravity.CENTER);
        root.addView(brand, new LinearLayout.LayoutParams(-1,48));
        TextView heading = text(title, 25, Color.WHITE, true); heading.setGravity(Gravity.CENTER);
        root.addView(heading, new LinearLayout.LayoutParams(-1,58));
        statusView = text(paired ? "● ДЕМО-СЕАНС ПОДКЛЮЧЁН" : "○ НЕ ПОДКЛЮЧЁН", 13, paired ? mint : 0xffffc45c, true);
        statusView.setGravity(Gravity.CENTER); root.addView(statusView, new LinearLayout.LayoutParams(-1,38));
        TextView disclaimer = text("ДЕМОНСТРАЦИОННЫЙ РЕЖИМ • НЕ ПРИНИМАЕТ ПЛАТЕЖИ", 10, 0xffffc45c, true);
        disclaimer.setGravity(Gravity.CENTER); root.addView(disclaimer, new LinearLayout.LayoutParams(-1,28));
        setContentView(root);
    }
    private void showHome() {
        base("Терминал");
        TextView label = text("СУММА ДЕМО-ОПЕРАЦИИ", 13, 0xff9fb0c5, true); label.setGravity(Gravity.CENTER);
        root.addView(label);
        amountView = text(formatAmount(), 42, Color.WHITE, true); amountView.setGravity(Gravity.CENTER);
        amountView.setPadding(0,18,0,18); root.addView(amountView, new LinearLayout.LayoutParams(-1,90));
        keypad = column(); keypad.setBackgroundColor(panel);
        String[][] keys = {{"1","2","3"},{"4","5","6"},{"7","8","9"},{"⌫","0","C"}};
        for (String[] line : keys) {
            LinearLayout r = row();
            for (String k : line) {
                Button b = button(k, Color.rgb(38,54,76));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,58,1); p.setMargins(5,4,5,4);
                r.addView(b,p); b.setOnClickListener(v -> press(k));
            }
            keypad.addView(r);
        }
        root.addView(keypad, new LinearLayout.LayoutParams(-1,270));
        Button demo = button("СИМУЛИРОВАТЬ ОПЕРАЦИЮ", Color.rgb(22,139,110));
        root.addView(demo, new LinearLayout.LayoutParams(-1,58));
        demo.setOnClickListener(v -> {
            if (!paired) { toast("Сначала подключите демо-ключ"); return; }
            if (amount.isEmpty() || Long.parseLong(amount) == 0) { toast("Введите сумму больше нуля"); return; }
            operations++; showReceipt();
        });
        Button pair = button("Подключение / настройки", Color.rgb(41,61,86));
        root.addView(pair, new LinearLayout.LayoutParams(-1,52)); pair.setOnClickListener(v -> showConnect());
        Button history = button("История демо-операций", Color.rgb(41,61,86));
        root.addView(history, new LinearLayout.LayoutParams(-1,48)); history.setOnClickListener(v -> showHistory());
        Button exit = button("ВЫХОД ИЗ ТЕРМИНАЛА", Color.rgb(105,49,61));
        root.addView(exit, new LinearLayout.LayoutParams(-1,48)); exit.setOnClickListener(v -> showExit());
    }
    private String formatAmount() {
        if (amount.isEmpty()) return "0,00 ₽";
        String s = amount.length() < 3 ? String.format(Locale.US, "%03d", Integer.parseInt(amount)) : amount;
        return s.substring(0,s.length()-2) + "," + s.substring(s.length()-2) + " ₽";
    }
    private void press(String k) {
        if (k.equals("C")) amount = "";
        else if (k.equals("⌫")) { if (!amount.isEmpty()) amount = amount.substring(0,amount.length()-1); }
        else if (amount.length() < 9) amount += k;
        amountView.setText(formatAmount());
    }
    private void showConnect() {
        LinearLayout box = column(); box.setBackgroundColor(panel);
        EditText host = new EditText(this); host.setSingleLine(true); host.setHint("IP администратора, например 192.168.1.10"); host.setTextColor(Color.WHITE); host.setHintTextColor(0xff9fb0c5);
        EditText code = new EditText(this); code.setSingleLine(true); code.setHint("Код из SMART POS Key"); code.setInputType(2); code.setTextColor(Color.WHITE); code.setHintTextColor(0xff9fb0c5);
        box.addView(host); box.addView(code);
        new AlertDialog.Builder(this).setTitle("Подключение к демо-ключу").setView(box)
            .setPositiveButton("Подключить", (d,w) -> connect(host.getText().toString().trim(), code.getText().toString().trim()))
            .setNegativeButton("Отмена", null).show();
    }
    private void connect(String host, String code) {
        if (host.isEmpty() || code.length() < 4) { toast("Укажите IP и код"); return; }
        toast("Подключение…");
        new Thread(() -> {
            boolean ok = false;
            try (Socket s = new Socket()) {
                s.connect(new java.net.InetSocketAddress(host,39821),3500); s.setSoTimeout(3500);
                PrintWriter out = new PrintWriter(s.getOutputStream(),true);
                BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()));
                out.println(code); ok = "DEMO_CONNECTED".equals(in.readLine());
            } catch (Exception ignored) { }
            final boolean result = ok;
            runOnUiThread(() -> { paired = result; showHome(); toast(result ? "Демо-ключ подтверждён" : "Не удалось подключиться. Проверьте IP, код и Wi-Fi"); });
        }).start();
    }
    private void showReceipt() {
        base("Демо-чек");
        TextView paid = text("ОПЕРАЦИЯ СИМУЛИРОВАНА",22,mint,true); paid.setGravity(Gravity.CENTER); root.addView(paid);
        addReceiptLine("Статус","ДЕМО • НЕ ОПЛАЧЕНО");
        addReceiptLine("Кассир",cashier);
        addReceiptLine("Сумма",formatAmount());
        addReceiptLine("Операция",String.format(Locale.US,"DEMO-%06d",operations));
        addReceiptLine("Дата",new SimpleDateFormat("dd.MM.yyyy HH:mm:ss",Locale.getDefault()).format(new Date()));
        addReceiptLine("Терминал","SMART POS DEMO");
        TextView warn = text("ЭТО НЕ ПОДТВЕРЖДЕНИЕ ОПЛАТЫ. ДЕНЬГИ НЕ СПИСЫВАЛИСЬ.",14,0xffffc45c,true);
        warn.setGravity(Gravity.CENTER); warn.setPadding(0,24,0,24); root.addView(warn);
        Button back = button("Вернуться к терминалу",Color.rgb(22,139,110)); root.addView(back,new LinearLayout.LayoutParams(-1,56)); back.setOnClickListener(v -> { amount=""; showHome(); });
    }
    private void addReceiptLine(String k,String v) {
        LinearLayout r = row(); TextView a=text(k,14,0xff9fb0c5,false), b=text(v,14,Color.WHITE,true);
        r.addView(a,new LinearLayout.LayoutParams(0,48,1)); r.addView(b); root.addView(r);
    }
    private void showHistory() { new AlertDialog.Builder(this).setTitle("История").setMessage("Демо-операций в этой сессии: "+operations+"\nРеальные платежи не выполнялись.").setPositiveButton("ОК",null).show(); }
    private void showExit() {
        EditText pin = new EditText(this); pin.setInputType(2); pin.setHint("Введите код выхода"); pin.setSingleLine(true);
        new AlertDialog.Builder(this).setTitle("Защищённый выход").setMessage("Демо-PIN выхода: 1234").setView(pin)
            .setPositiveButton("Выйти", (d,w) -> { if ("1234".equals(pin.getText().toString())) { paired=false; finish(); } else toast("Неверный код"); })
            .setNegativeButton("Отмена",null).show();
    }
    private void toast(String s) { Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }
}
package com.smartpos.key;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;
import java.net.*;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity {
    private final int bg=Color.rgb(10,17,29), panel=Color.rgb(20,31,48), mint=Color.rgb(40,214,164);
    private LinearLayout root;
    private TextView codeView, status;
    private String code="";
    private ServerSocket server;
    private volatile boolean running=false;

    @Override public void onCreate(Bundle b) { super.onCreate(b); showLogin(); }
    private TextView txt(String s,int z,int c,boolean bold) { TextView t=new TextView(this);t.setText(s);t.setTextSize(z);t.setTextColor(c);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t; }
    private Button btn(String s,int c) { Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(c));return b; }
    private void shell(String title) { root=new LinearLayout(this);root.setOrientation(1);root.setPadding(24,24,24,24);root.setBackgroundColor(bg);TextView brand=txt("SMART POS KEY  •  ADMIN DEMO",13,mint,true);brand.setGravity(Gravity.CENTER);root.addView(brand,new LinearLayout.LayoutParams(-1,52));TextView h=txt(title,26,Color.WHITE,true);h.setGravity(Gravity.CENTER);root.addView(h,new LinearLayout.LayoutParams(-1,64));setContentView(root); }
    private void showLogin() {
        shell("Панель администратора");
        TextView note=txt("Введите пароль администратора",16,0xffaabbd0,false);note.setGravity(Gravity.CENTER);root.addView(note);
        EditText pass=new EditText(this);pass.setInputType(2);pass.setSingleLine(true);pass.setHint("Пароль");pass.setTextColor(Color.WHITE);root.addView(pass);
        Button enter=btn("ВОЙТИ",Color.rgb(22,139,110));root.addView(enter,new LinearLayout.LayoutParams(-1,58));
        enter.setOnClickListener(v->{if("1234".equals(pass.getText().toString()))showAdmin();else Toast.makeText(this,"Неверный пароль",Toast.LENGTH_SHORT).show();});
        TextView warning=txt("Демо-пароль 1234 не предназначен для защиты реальных систем.",12,0xffffc45c,false);warning.setPadding(0,24,0,0);root.addView(warning);
    }
    private void showAdmin() {
        shell("Управление терминалом");
        TextView label=txt("ОДНОРАЗОВЫЙ КОД ПОДКЛЮЧЕНИЯ",13,0xff9fb0c5,true);label.setGravity(Gravity.CENTER);root.addView(label);
        codeView=txt(code.isEmpty()?"••••••":code,38,Color.WHITE,true);codeView.setGravity(Gravity.CENTER);codeView.setPadding(0,28,0,28);root.addView(codeView);
        Button generate=btn("СОЗДАТЬ НОВЫЙ КОД",Color.rgb(22,139,110));root.addView(generate,new LinearLayout.LayoutParams(-1,58));
        generate.setOnClickListener(v->generateCode());
        status=txt("● Сервер не запущен",14,0xffffc45c,true);status.setGravity(Gravity.CENTER);status.setPadding(0,24,0,8);root.addView(status);
        Button start=btn("ЗАПУСТИТЬ СЕТЕВОЙ СЕРВЕР",Color.rgb(41,61,86));root.addView(start,new LinearLayout.LayoutParams(-1,56));
        start.setOnClickListener(v->startServer());
        Button stop=btn("ОСТАНОВИТЬ СЕРВЕР",Color.rgb(105,49,61));root.addView(stop,new LinearLayout.LayoutParams(-1,52));stop.setOnClickListener(v->stopServer());
        Button info=btn("Информация и безопасность",Color.rgb(41,61,86));root.addView(info,new LinearLayout.LayoutParams(-1,50));
        info.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("SMART POS Key").setMessage("Ключ подключает только демонстрационный терминал в одной Wi-Fi сети. Приложение не сканирует чужие сети, не получает платёжные данные и не подтверждает оплату. Пароль 1234 — демонстрационный.").setPositiveButton("ОК",null).show());
        TextView foot=txt("IP телефона: "+localIp()+"\nПорт: 39821 • Оба устройства должны быть в одной Wi-Fi сети",13,0xffaabbd0,false);foot.setPadding(0,22,0,0);root.addView(foot);
    }
    private void generateCode() { code=String.format(Locale.US,"%06d",new Random().nextInt(1000000)); if(codeView!=null)codeView.setText(code); Toast.makeText(this,"Новый демо-код создан",Toast.LENGTH_SHORT).show(); }
    private void startServer() {
        if(code.isEmpty())generateCode();
        if(running)return;
        running=true;
        new Thread(()->{
            try {
                server=new ServerSocket(39821);
                runOnUiThread(()->{if(status!=null)status.setText("● Ожидание подключения на "+localIp()+":39821");});
                while(running) {
                    try(Socket client=server.accept()) {
                        client.setSoTimeout(5000);
                        BufferedReader in=new BufferedReader(new InputStreamReader(client.getInputStream()));
                        PrintWriter out=new PrintWriter(client.getOutputStream(),true);
                        String received=in.readLine();
                        boolean valid=code.equals(received);
                        out.println(valid?"DEMO_CONNECTED":"DENIED");
                        if(valid)runOnUiThread(()->Toast.makeText(this,"Демо-терминал подключён",Toast.LENGTH_SHORT).show());
                    } catch(SocketException stop) { if(running)throw stop; }
                }
            } catch(Exception e) { runOnUiThread(()->Toast.makeText(this,"Ошибка сервера: "+e.getMessage(),Toast.LENGTH_LONG).show()); }
            finally { running=false; }
        }).start();
    }
    private void stopServer() { running=false; try{if(server!=null)server.close();}catch(IOException ignored){} if(status!=null)status.setText("● Сервер остановлен"); }
    private String localIp() {
        try {
            Enumeration<NetworkInterface> nets=NetworkInterface.getNetworkInterfaces();
            while(nets.hasMoreElements()) {
                NetworkInterface n=nets.nextElement(); Enumeration<InetAddress> addrs=n.getInetAddresses();
                while(addrs.hasMoreElements()) { InetAddress a=addrs.nextElement(); if(!a.isLoopbackAddress() && a instanceof Inet4Address)return a.getHostAddress(); }
            }
        } catch(Exception ignored) {}
        return "IP не определён";
    }
    @Override protected void onDestroy(){stopServer();super.onDestroy();}
}
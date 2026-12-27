package com.luismi.modomoto;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraManager;
import android.location.*;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.JSONObject;
import android.app.DownloadManager;

public class MainActivity extends Activity implements LocationListener {
    SharedPreferences prefs;
    TextView speed, trip, weather, fuelInfo;
    Location last;
    double tripMeters;
    boolean torch;
    String today;
    TextView updateBanner;
    LinearLayout importantRow;
    String updateUrl;
    TextView routeBtn, routeInfo;
    boolean recording;
    long routeStart;
    double routeMeters;
    int routeMax;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences("modomoto", MODE_PRIVATE);
        today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        tripMeters = prefs.getFloat("km_" + today, 0) * 1000.0;

        ScrollView scroll = new ScrollView(this);
        LinearLayout page = col();
        page.setPadding(dp(20), dp(24), dp(20), dp(24));
        page.setBackground(new RacingBg());

        TextView title = text("MyOneRide", 26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        page.addView(title);
        weather = text("Mérida: cargando clima…", 15);
        weather.setTextColor(0xFFAEAEB2);
        weather.setPadding(0, dp(4), 0, dp(16));
        page.addView(weather);

        LinearLayout speedCard = col();
        speedCard.setGravity(Gravity.CENTER);
        card(speedCard);
        speed = text("0", 96);
        speed.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        speed.setGravity(Gravity.CENTER);
        speedCard.addView(speed);
        TextView kmh = text("km/h", 16);
        kmh.setTextColor(0xFFAEAEB2); kmh.setGravity(Gravity.CENTER);
        speedCard.addView(kmh);
        trip = text("", 16);
        trip.setGravity(Gravity.CENTER);
        trip.setPadding(0, dp(10), 0, 0);
        speedCard.addView(trip);
        speedCard.setPadding(dp(16), dp(20), dp(16), dp(20));
        page.addView(speedCard);
        updateTrip();

        updateBanner = text("", 15);
        updateBanner.setGravity(Gravity.CENTER);
        updateBanner.setTypeface(Typeface.DEFAULT_BOLD);
        updateBanner.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable bb = new GradientDrawable();
        bb.setColor(0xFF0A84FF); bb.setCornerRadius(dp(18));
        updateBanner.setBackground(bb);
        updateBanner.setVisibility(View.GONE);
        updateBanner.setOnClickListener(v -> downloadUpdate());
        page.addView(updateBanner);

        page.addView(header("Mi ruta"));
        routeInfo = text("", 15);
        routeInfo.setTextColor(0xFFAEAEB2);
        page.addView(routeInfo);
        LinearLayout routeRow = row();
        routeBtn = bigBtn("▶ Iniciar ruta", this::toggleRoute);
        routeRow.addView(routeBtn, lp());
        routeRow.addView(bigBtn("Ver rutas guardadas", this::showRoutes), lp());
        page.addView(routeRow);
        updateRouteInfo();

        page.addView(header("Mis apps importantes"));
        importantRow = row();
        page.addView(importantRow);
        renderImportant();
        LinearLayout pickRow = row();
        pickRow.addView(bigBtn("Elegir apps (máx. 3)", this::pickImportant), lp());
        page.addView(pickRow);

        page.addView(header("Música"));
        LinearLayout music = row();
        music.addView(bigBtn("⏮", () -> mediaKey(88)), lp());
        music.addView(bigBtn("⏯", () -> mediaKey(85)), lp());
        music.addView(bigBtn("⏭", () -> mediaKey(87)), lp());
        page.addView(music);
        LinearLayout vol = row();
        vol.addView(bigBtn("Vol −", () -> volume(-1)), lp());
        vol.addView(bigBtn("Vol +", () -> volume(1)), lp());
        page.addView(vol);

        page.addView(header("Gasolina"));
        fuelInfo = text("", 15);
        fuelInfo.setTextColor(0xFFAEAEB2);
        page.addView(fuelInfo);
        updateFuel();
        LinearLayout fuelRow = row();
        fuelRow.addView(bigBtn("Registrar carga", this::fuelDialog), lp());
        page.addView(fuelRow);

        page.addView(header("En la calle"));
        LinearLayout street = row();
        street.addView(bigBtn("Linterna", this::toggleTorch), lp());
        street.addView(bigBtn("SOS ubicación", this::sos), lp());
        page.addView(street);
        LinearLayout street2 = row();
        String navName = prefs.getString("nav", "Waze");
        String navPkg = navName.equals("Maps") ? "com.google.android.apps.maps" : "com.waze";
        street2.addView(bigBtn(navName, () -> openPkg(navPkg)), lp());
        street2.addView(bigBtn("WhatsApp", () -> openPkg("com.whatsapp")), lp());
        page.addView(street2);


        page.addView(header("Ajustes"));
        LinearLayout adj = row();
        adj.addView(bigBtn("Navegación: " + prefs.getString("nav", "Waze"), this::pickNav), lp());
        adj.addView(bigBtn("Tamaño", this::pickSize), lp());
        page.addView(adj);
        LinearLayout adj2 = row();
        adj2.addView(bigBtn("Fondo", this::pickBg), lp());
        adj2.addView(bigBtn("Burbuja: " + (prefs.getBoolean("bubble", false) ? "SÍ" : "NO"), this::toggleBubble), lp());
        adj2.addView(bigBtn("Actualizar ahora", () -> { toast("Buscando actualización…"); checkUpdate(true); }), lp());
        page.addView(adj2);

        scroll.addView(page);
        setContentView(scroll);
        loadWeather();
        startGps();
        checkUpdate();
    }

    float scale() { return prefs == null ? 1f : prefs.getFloat("scale", 1f); }
    int dp(int v) { return Math.round(v * scale() * getResources().getDisplayMetrics().density); }
    LinearLayout col() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    LinearLayout row() { return new LinearLayout(this); }
    LinearLayout.LayoutParams lp() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(72), 1);
        p.setMargins(dp(4), dp(4), dp(4), dp(4));
        return p;
    }
    TextView text(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size * scale()); t.setTextColor(Color.WHITE);
        return t;
    }
    TextView header(String s) {
        TextView t = text(s, 18);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(22), 0, dp(6));
        return t;
    }
    void card(View v) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x14FFFFFF); g.setStroke(dp(1), 0x24FFFFFF); g.setCornerRadius(dp(28));
        v.setBackground(g);
    }
    TextView bigBtn(String label, Runnable action) {
        TextView t = text(label, 17);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        card(t);
        t.setOnClickListener(v -> action.run());
        return t;
    }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    void mediaKey(int code) {
        AudioManager am = getSystemService(AudioManager.class);
        long now = SystemClock.uptimeMillis();
        am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0));
        am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0));
    }
    void volume(int dir) {
        getSystemService(AudioManager.class).adjustStreamVolume(AudioManager.STREAM_MUSIC,
            dir > 0 ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
    }
    void openPkg(String pkg) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) { toast("No está instalada"); return; }
        startActivity(i);
    }
    void toggleTorch() {
        try {
            CameraManager cm = getSystemService(CameraManager.class);
            torch = !torch;
            cm.setTorchMode(cm.getCameraIdList()[0], torch);
        } catch (Exception e) { toast("No se pudo encender la linterna"); }
    }
    void sos() {
        if (last == null) { toast("Aún no tengo tu ubicación GPS"); return; }
        String link = "https://maps.google.com/?q=" + last.getLatitude() + "," + last.getLongitude();
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "Estoy aquí: " + link);
        startActivity(Intent.createChooser(i, "Compartir ubicación"));
    }

    void startGps() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 1);
            return;
        }
        LocationManager lm = getSystemService(LocationManager.class);
        try { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 2, this); } catch (Exception e) { }
        try { lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2000, 5, this); } catch (Exception e) { }
    }
    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) {
        if (g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) startGps();
        else toast("Sin GPS no puedo medir velocidad ni kilómetros");
    }
    @Override public void onLocationChanged(Location loc) {
        if (last != null && loc.getAccuracy() < 30) {
            float d = last.distanceTo(loc);
            if (d > 3 && d < 200) {
                tripMeters += d;
                if (recording) routeMeters += d;
                prefs.edit().putFloat("km_" + today, (float) (tripMeters / 1000)).apply();
                updateTrip();
            }
        }
        last = loc;
        int kmh = Math.round(loc.getSpeed() * 3.6f);
        if (recording && kmh > routeMax) routeMax = kmh;
        if (recording) updateRouteInfo();
        speed.setText(String.valueOf(kmh));
        speed.setTextColor(kmh > 80 ? 0xFFFF453A : Color.WHITE);
    }
    @Override public void onStatusChanged(String p, int s, Bundle e) { }
    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { }

    void updateTrip() {
        trip.setText(String.format(Locale.US, "Hoy: %.1f km", tripMeters / 1000));
    }

    void fuelDialog() {
        LinearLayout box = col();
        EditText liters = new EditText(this);
        liters.setHint("Litros cargados");
        liters.setInputType(8194);
        EditText cost = new EditText(this);
        cost.setHint("Cuánto pagaste $");
        cost.setInputType(8194);
        box.addView(liters); box.addView(cost);
        new AlertDialog.Builder(this).setTitle("Registrar gasolina").setView(box)
            .setPositiveButton("Guardar", (d, w) -> {
                try {
                    float l = Float.parseFloat(liters.getText().toString());
                    float c = Float.parseFloat(cost.getText().toString());
                    float totalKm = (float) (tripMeters / 1000);
                    float lastKm = prefs.getFloat("fuel_km", -1);
                    String msg = "Carga guardada";
                    if (lastKm >= 0 && l > 0) {
                        float rend = (totalKm - lastKm) / l;
                        if (rend > 0) msg = String.format(Locale.US, "Rendimiento: %.1f km por litro", rend);
                    }
                    prefs.edit().putFloat("fuel_km", totalKm)
                        .putFloat("fuel_liters", l).putFloat("fuel_cost", c).apply();
                    toast(msg);
                    updateFuel();
                } catch (Exception e) { toast("Escribe litros y costo con números"); }
            })
            .setNegativeButton("Cancelar", null).show();
    }
    void updateFuel() {
        float l = prefs.getFloat("fuel_liters", 0);
        float c = prefs.getFloat("fuel_cost", 0);
        fuelInfo.setText(l > 0
            ? String.format(Locale.US, "Última carga: %.1f L por $%.0f", l, c)
            : "Sin cargas registradas todavía");
    }

    void renderImportant() {
        importantRow.removeAllViews();
        String saved = prefs.getString("important", "");
        if (saved.isEmpty()) {
            TextView t = text("Aún no eliges ninguna", 14);
            t.setTextColor(0xFFAEAEB2);
            importantRow.addView(t);
            return;
        }
        for (String entry : saved.split(";;")) {
            String[] parts = entry.split("\\|", 2);
            if (parts.length < 2) continue;
            importantRow.addView(bigBtn(parts[0], () -> openPkg(parts[1])), lp());
        }
    }

    void pickImportant() {
        PackageManager pm = getPackageManager();
        List<android.content.pm.ResolveInfo> found = pm.queryIntentActivities(
            new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        Map<String, String> byPkg = new TreeMap<>();
        for (android.content.pm.ResolveInfo r : found)
            byPkg.put(r.activityInfo.packageName,
                r.loadLabel(pm).toString());
        List<String> pkgs = new ArrayList<>(byPkg.keySet());
        String[] names = new String[pkgs.size()];
        boolean[] checked = new boolean[pkgs.size()];
        String saved = prefs.getString("important", "");
        for (int i = 0; i < pkgs.size(); i++) {
            names[i] = byPkg.get(pkgs.get(i));
            checked[i] = saved.contains(pkgs.get(i));
        }
        Set<String> chosen = new HashSet<>();
        for (int i = 0; i < pkgs.size(); i++) if (checked[i]) chosen.add(pkgs.get(i));
        new AlertDialog.Builder(this).setTitle("Elige hasta 3 apps")
            .setMultiChoiceItems(names, checked, (d, i, on) -> {
                if (on) {
                    if (chosen.size() >= 3) { toast("Máximo 3 apps"); ((AlertDialog) d).getListView().setItemChecked(i, false); }
                    else chosen.add(pkgs.get(i));
                } else chosen.remove(pkgs.get(i));
            })
            .setPositiveButton("Guardar", (d, w) -> {
                StringBuilder sb = new StringBuilder();
                for (String pkg : chosen) {
                    if (sb.length() > 0) sb.append(";;");
                    sb.append(byPkg.get(pkg)).append("|").append(pkg);
                }
                prefs.edit().putString("important", sb.toString()).apply();
                renderImportant();
            })
            .setNegativeButton("Cancelar", null).show();
    }

    void checkUpdate() { checkUpdate(false); }

    void checkUpdate(boolean manual) {
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(
                    "https://api.github.com/repos/MRSXO/MyOneRide/releases/latest").openConnection();
                c.setRequestProperty("Accept", "application/vnd.github+json");
                StringBuilder sb = new StringBuilder();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()))) {
                    for (String line; (line = r.readLine()) != null; ) sb.append(line);
                }
                JSONObject rel = new JSONObject(sb.toString());
                int remote = Integer.parseInt(rel.optString("tag_name", "0").replaceAll("[^0-9]", ""));
                int local = getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
                org.json.JSONArray assets = rel.getJSONArray("assets");
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    if (a.getString("name").endsWith(".apk")) updateUrl = a.getString("browser_download_url");
                }
                if (remote > local && updateUrl != null) runOnUiThread(() -> {
                    updateBanner.setText("Nueva versión de MyOneRide · Pulsa para actualizar");
                    updateBanner.setVisibility(View.VISIBLE);
                    if (manual) downloadUpdate();
                });
                else if (manual) runOnUiThread(() -> toast("Ya tienes la versión más nueva"));
            } catch (Exception e) {
                if (manual) runOnUiThread(() -> toast("No pude revisar: crea el repo MyOneRide en GitHub o revisa tu conexión"));
            }
        }).start();
    }

    void downloadUpdate() {
        if (updateUrl == null) return;
        DownloadManager dm = getSystemService(DownloadManager.class);
        DownloadManager.Request req = new DownloadManager.Request(Uri.parse(updateUrl));
        req.setTitle("MyOneRide actualización");
        req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "MyOneRide-nuevo.apk");
        req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        dm.enqueue(req);
        toast("Descargando; instálala desde Descargas al terminar");
    }

    class RacingBg extends android.graphics.drawable.Drawable {
        @Override public void draw(Canvas cv) {
            Rect b = getBounds();
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            int mode = prefs == null ? 0 : prefs.getInt("bg", 0);
            if (mode == 3) {
                LinearGradient grad = new LinearGradient(0, 0, 0, b.height(),
                    new int[]{0xFF1A0533, 0xFF7B1E4F, 0xFFFF6B35, 0xFF12060A},
                    new float[]{0f, 0.45f, 0.75f, 1f}, Shader.TileMode.CLAMP);
                p.setShader(grad);
                cv.drawRect(b, p);
                p.setShader(null);
                p.setColor(0xFFFFD60A);
                cv.drawCircle(b.width() * 0.78f, b.height() * 0.30f, b.width() * 0.13f, p);
                return;
            }
            if (mode == 5) { p.setColor(0xFF161618); cv.drawRect(b, p); return; }
            p.setColor(mode == 2 ? 0xFF050510 : 0xFF0A0A0C);
            cv.drawRect(b, p);
            if (mode == 1) {
                int cell = Math.max(14, b.width() / 28);
                for (int x = 0; x < b.width() / cell + 1; x++)
                    for (int y = 0; y < b.height() / cell + 1; y++) {
                        p.setColor((x + y) % 2 == 0 ? 0xFF1A1A1C : 0xFF101012);
                        cv.drawRect(x * cell, y * cell, (x + 1) * cell, (y + 1) * cell, p);
                    }
                return;
            }
            if (mode == 2) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(3);
                int[] neon = {0xFF00E5FF, 0xFFFF2D95, 0xFF7C4DFF};
                for (int i = 0; i < 3; i++) {
                    p.setColor(neon[i]);
                    cv.drawCircle(b.width() * (0.2f + 0.3f * i), b.height() * (0.25f + 0.22f * i),
                        b.width() * 0.28f, p);
                }
                p.setStyle(Paint.Style.FILL);
                return;
            }
            if (mode == 4) {
                int cell = Math.max(28, b.width() / 12);
                for (int x = 0; x < b.width() / cell + 1; x++)
                    for (int y = 0; y < b.height() / cell + 1; y++) {
                        p.setColor((x + y) % 2 == 0 ? 0xFF232326 : 0xFF0C0C0E);
                        cv.drawRect(x * cell, y * cell, (x + 1) * cell, (y + 1) * cell, p);
                    }
                p.setColor(0x99FF2D20);
                cv.drawRect(0, b.height() * 0.88f, b.width(), b.height() * 0.90f, p);
                return;
            }
            // franjas diagonales racing
            p.setColor(0xFF1C1C1E);
            for (int i = -2; i < 8; i++) {
                Path path = new Path();
                float x = i * b.width() / 5f;
                path.moveTo(x, b.bottom);
                path.lineTo(x + b.width() / 7f, b.bottom);
                path.lineTo(x + b.width() / 7f + b.height() / 3f, b.top);
                path.lineTo(x + b.height() / 3f, b.top);
                path.close();
                cv.drawPath(path, p);
            }
            // linea roja de velocidad
            p.setColor(0x99FF2D20);
            Path red = new Path();
            red.moveTo(0, b.bottom * 0.92f);
            red.lineTo(b.width(), b.bottom * 0.78f);
            red.lineTo(b.width(), b.bottom * 0.80f);
            red.lineTo(0, b.bottom * 0.94f);
            red.close();
            cv.drawPath(red, p);
            // cuadros de meta arriba
            int cell = Math.max(12, b.width() / 24);
            for (int x = 0; x < b.width() / cell; x++)
                for (int y = 0; y < 2; y++) {
                    p.setColor((x + y) % 2 == 0 ? 0x33FFFFFF : 0x11000000);
                    cv.drawRect(x * cell, y * cell, (x + 1) * cell, (y + 1) * cell, p);
                }
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.OPAQUE; }
    }

    void pickNav() {
        new AlertDialog.Builder(this).setTitle("App de navegación fija")
            .setItems(new String[]{"Waze", "Maps"}, (d, i) -> {
                prefs.edit().putString("nav", i == 0 ? "Waze" : "Maps").apply();
                recreate();
            }).show();
    }

    void pickSize() {
        String[] sizes = {"Chico", "Normal", "Grande", "Extra grande"};
        float[] values = {0.85f, 1f, 1.18f, 1.35f};
        new AlertDialog.Builder(this).setTitle("Tamaño de botones y textos")
            .setItems(sizes, (d, i) -> {
                prefs.edit().putFloat("scale", values[i]).apply();
                recreate();
            }).show();
    }

    void pickBg() {
        String[] names = {"Racing", "Carbono", "Neón noche", "Atardecer", "Cuadros de meta", "Grafito liso"};
        new AlertDialog.Builder(this).setTitle("Fondo de MyOneRide")
            .setItems(names, (d, i) -> {
                prefs.edit().putInt("bg", i).apply();
                recreate();
            }).show();
    }

    void toggleBubble() {
        boolean on = !prefs.getBoolean("bubble", false);
        if (on && !android.provider.Settings.canDrawOverlays(this)) {
            toast("Activa «Mostrar sobre otras apps» para MyOneRide");
            startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())));
            return;
        }
        prefs.edit().putBoolean("bubble", on).apply();
        toast(on ? "Al salir de la app quedará la burbuja con tu velocidad" : "Burbuja desactivada");
        recreate();
    }

    @Override protected void onPause() {
        super.onPause();
        if (prefs.getBoolean("bubble", false) && android.provider.Settings.canDrawOverlays(this))
            startService(new Intent(this, BubbleService.class));
    }

    @Override protected void onResume() {
        super.onResume();
        stopService(new Intent(this, BubbleService.class));
    }

    void loadWeather() {
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(
                    "https://api.open-meteo.com/v1/forecast?latitude=20.97&longitude=-89.62&current=temperature_2m,weather_code,precipitation").openConnection();
                StringBuilder sb = new StringBuilder();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()))) {
                    for (String line; (line = r.readLine()) != null; ) sb.append(line);
                }
                JSONObject now = new JSONObject(sb.toString()).getJSONObject("current");
                int k = now.getInt("weather_code");
                String sky = k == 0 ? "Despejado" : k <= 2 ? "Parcialmente nublado" : k == 3 ? "Nublado"
                    : k <= 57 ? "Llovizna" : k <= 67 ? "Lluvia, maneja con cuidado" : k <= 82 ? "Chubascos" : "Tormenta, mejor espera";
                String result = "Mérida " + Math.round(now.getDouble("temperature_2m")) + "°C · " + sky;
                runOnUiThread(() -> weather.setText(result));
            } catch (Exception e) { }
        }).start();
    }
    void toggleRoute() {
        if (!recording) {
            recording = true;
            routeStart = System.currentTimeMillis();
            routeMeters = 0;
            routeMax = 0;
            routeBtn.setText("⏹ Terminar ruta");
            toast("Ruta iniciada");
        } else {
            recording = false;
            long mins = Math.max(1, (System.currentTimeMillis() - routeStart) / 60000);
            String fecha = new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(routeStart));
            String entry = String.format(Locale.US, "%s · %.1f km · %d min · máx %d km/h",
                fecha, routeMeters / 1000, mins, routeMax);
            String saved = prefs.getString("routes", "");
            prefs.edit().putString("routes", entry + (saved.isEmpty() ? "" : "\n" + saved)).apply();
            routeBtn.setText("▶ Iniciar ruta");
            toast("Ruta guardada: " + entry);
        }
        updateRouteInfo();
    }

    void updateRouteInfo() {
        if (routeInfo == null) return;
        if (recording) {
            long mins = (System.currentTimeMillis() - routeStart) / 60000;
            routeInfo.setText(String.format(Locale.US,
                "Grabando: %.1f km · %d min · máx %d km/h", routeMeters / 1000, mins, routeMax));
        } else {
            String saved = prefs.getString("routes", "");
            routeInfo.setText(saved.isEmpty() ? "Sin rutas guardadas todavía"
                : "Última: " + saved.split("\n")[0]);
        }
    }

    void showRoutes() {
        String saved = prefs.getString("routes", "");
        new AlertDialog.Builder(this).setTitle("Rutas guardadas")
            .setMessage(saved.isEmpty() ? "Todavía no guardas ninguna ruta." : saved)
            .setPositiveButton("Cerrar", null)
            .setNegativeButton("Borrar todas", (d, w) -> {
                prefs.edit().remove("routes").apply();
                updateRouteInfo();
            }).show();
    }

}

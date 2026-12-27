package com.luismi.modomoto;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.location.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.TextView;

public class BubbleService extends Service implements LocationListener {
    WindowManager wm;
    TextView bubble;
    WindowManager.LayoutParams params;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return; }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
            "myoneride", "MyOneRide en uso", NotificationManager.IMPORTANCE_LOW));
        Intent open = new Intent(this, MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
            PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, "myoneride")
            .setContentTitle("MyOneRide en uso")
            .setContentText("Burbuja de velocidad activa. Mantén presionada la burbuja para cerrarla.")
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentIntent(pi)
            .setOngoing(true)
            .build();
        startForeground(7, n);
        wm = getSystemService(WindowManager.class);
        bubble = new TextView(this);
        bubble.setText("0\nkm/h");
        bubble.setTextSize(19); bubble.setLineSpacing(0, 0.85f);
        bubble.setTextColor(Color.WHITE);
        bubble.setTypeface(Typeface.DEFAULT_BOLD);
        bubble.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xE61C1C1E);
        g.setStroke(3, 0xFFFF2D20);
        bubble.setBackground(g);
        int size = Math.round(72 * getResources().getDisplayMetrics().density);
        params = new WindowManager.LayoutParams(size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 24; params.y = 240;
        bubble.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY; int startX, startY; long downTime;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX(); downY = e.getRawY();
                        startX = params.x; startY = params.y;
                        downTime = System.currentTimeMillis();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        params.x = startX + (int) (e.getRawX() - downX);
                        params.y = startY + (int) (e.getRawY() - downY);
                        wm.updateViewLayout(bubble, params);
                        return true;
                    case MotionEvent.ACTION_UP:
                        long dt = System.currentTimeMillis() - downTime;
                        float moved = Math.abs(e.getRawX() - downX) + Math.abs(e.getRawY() - downY);
                        if (dt > 700 && moved < 30) stopSelf();
                        else if (moved < 30) {
                            startActivity(new Intent(BubbleService.this, MainActivity.class)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                            stopSelf();
                        }
                        return true;
                }
                return false;
            }
        });
        wm.addView(bubble, params);
        LocationManager lm = getSystemService(LocationManager.class);
        try { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 2, this); } catch (Exception e) { }
    }

    @Override public void onLocationChanged(Location loc) {
        int kmh = Math.round(loc.getSpeed() * 3.6f);
        bubble.setText(kmh + "\nkm/h");
        bubble.setTextColor(kmh > 80 ? 0xFFFF453A : Color.WHITE);
    }
    @Override public void onStatusChanged(String p, int s, Bundle e) { }
    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { }

    @Override public void onDestroy() {
        stopForeground(true);
        try { getSystemService(LocationManager.class).removeUpdates(this); } catch (Exception e) { }
        if (bubble != null) try { wm.removeView(bubble); } catch (Exception e) { }
        super.onDestroy();
    }
}

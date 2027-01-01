package id.eavtoc.botkontrolhp;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;

/**
 * Panel tombol kontrol melayang yang terlihat jelas (tidak tersembunyi).
 * Tombol OFF besar menghentikan urutan perintah dan menutup overlay,
 * sehingga Raja dapat memakai HP sendiri kapan saja.
 */
public class OverlayService extends Service {
    public static volatile boolean showing = false;
    private WindowManager wm;
    private LinearLayout panel;

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(1, buildNotification());
        if (!showing) showPanel();
        return START_STICKY;
    }

    private Notification buildNotification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(new NotificationChannel(
                    "kontrol", "Bot Kontrol HP", NotificationManager.IMPORTANCE_LOW));
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, "kontrol") : new Notification.Builder(this);
        return b.setContentTitle("Bot Kontrol HP aktif")
                .setContentText("Tekan OFF pada panel untuk mematikan bot.")
                .setSmallIcon(android.R.drawable.ic_dialog_info).build();
    }

    private Button btn(String text, int bg, Runnable action) {
        Button b = new Button(this);
        b.setText(text); b.setTextColor(Color.WHITE); b.setBackgroundColor(bg);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private void showPanel() {
        wm = getSystemService(WindowManager.class);
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(0xE6222222);
        panel.setPadding(16, 16, 16, 16);

        ControlAccessibilityService svc = ControlAccessibilityService.instance;
        panel.addView(btn("◀ Kembali", 0xFF006B7A, () -> { if (svc() != null) svc().back(); }));
        panel.addView(btn("⌂ Home", 0xFF006B7A, () -> { if (svc() != null) svc().home(); }));
        panel.addView(btn("⬇ Scroll", 0xFF006B7A, () -> { if (svc() != null) svc().scroll(true); }));
        panel.addView(btn("⬆ Scroll", 0xFF006B7A, () -> { if (svc() != null) svc().scroll(false); }));
        // OFF: berhenti darurat — hentikan urutan + tutup overlay
        panel.addView(btn("■ OFF — MATIKAN BOT", 0xFFC62828, () -> {
            AgentEngine.get().stop();
            ControlAccessibilityService.emergencyStop = true;
            stopSelf();
        }));

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= 26
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.x = 16; lp.y = 200;

        // Panel dapat digeser dengan menyeret area kosongnya
        panel.setOnTouchListener(new android.view.View.OnTouchListener() {
            float downX, downY; int startX, startY;
            @Override public boolean onTouch(android.view.View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX(); downY = e.getRawY(); startX = lp.x; startY = lp.y;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        lp.x = startX - (int) (e.getRawX() - downX);
                        lp.y = startY + (int) (e.getRawY() - downY);
                        wm.updateViewLayout(panel, lp);
                        return true;
                }
                return false;
            }
        });

        wm.addView(panel, lp);
        showing = true;
    }

    private ControlAccessibilityService svc() { return ControlAccessibilityService.instance; }

    @Override public void onDestroy() {
        if (panel != null && wm != null) { try { wm.removeView(panel); } catch (Exception ignored) { } }
        panel = null; showing = false;
        super.onDestroy();
    }
}

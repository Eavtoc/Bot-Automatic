package id.eavtoc.botkontrolhp;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Layanan aksesibilitas: hanya aktif setelah Raja mengaktifkannya sendiri
 * di Pengaturan > Aksesibilitas. Tidak mengambil kata sandi/OTP
 * (node kata sandi selalu dilewati) dan tidak mengirim data ke mana pun.
 */
public class ControlAccessibilityService extends AccessibilityService {
    public static volatile ControlAccessibilityService instance;
    /** Saklar berhenti darurat: bila true, semua aksi ditolak. */
    public static volatile boolean emergencyStop = false;

    @Override public void onServiceConnected() { instance = this; }
    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }
    @Override public void onInterrupt() { }
    @Override public boolean onUnbind(Intent intent) { instance = null; return super.onUnbind(intent); }

    public static boolean isRunning() { return instance != null; }

    private boolean allowed() { return !emergencyStop; }

    public boolean back() { return allowed() && performGlobalAction(GLOBAL_ACTION_BACK); }
    public boolean home() { return allowed() && performGlobalAction(GLOBAL_ACTION_HOME); }
    public boolean recents() { return allowed() && performGlobalAction(GLOBAL_ACTION_RECENTS); }
    public boolean notifications() { return allowed() && performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS); }

    public boolean tap(float x, float y) {
        if (!allowed()) return false;
        Path p = new Path(); p.moveTo(x, y);
        return dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0, 80)).build(), null, null);
    }

    public boolean swipe(float x1, float y1, float x2, float y2, long ms) {
        if (!allowed()) return false;
        Path p = new Path(); p.moveTo(x1, y1); p.lineTo(x2, y2);
        return dispatchGesture(new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0, ms)).build(), null, null);
    }

    public boolean scroll(boolean down) {
        Rect r = screenRect();
        float cx = r.centerX();
        return down ? swipe(cx, r.height() * 0.75f, cx, r.height() * 0.30f, 350)
                    : swipe(cx, r.height() * 0.30f, cx, r.height() * 0.75f, 350);
    }

    public boolean clickCenter() {
        Rect r = screenRect();
        return tap(r.centerX(), r.centerY());
    }

    private Rect screenRect() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        Rect r = new Rect();
        if (root != null) root.getBoundsInScreen(r);
        if (r.isEmpty()) r.set(0, 0, 1080, 1920);
        return r;
    }

    /** Klik node yang teks/deskripsinya mengandung target. Node kata sandi dilewati. */
    public boolean clickText(String target) {
        if (!allowed() || target == null) return false;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return false;
        List<AccessibilityNodeInfo> found = new ArrayList<>();
        collect(root, target.toLowerCase(Locale.ROOT), found);
        for (AccessibilityNodeInfo node : found) {
            AccessibilityNodeInfo n = node;
            while (n != null) {
                if (n.isClickable() && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
                n = n.getParent();
            }
            Rect r = new Rect(); node.getBoundsInScreen(r);
            if (!r.isEmpty() && tap(r.centerX(), r.centerY())) return true;
        }
        return false;
    }

    private void collect(AccessibilityNodeInfo node, String target, List<AccessibilityNodeInfo> out) {
        if (node == null || node.isPassword()) return;
        CharSequence t = node.getText(), d = node.getContentDescription();
        if ((t != null && t.toString().toLowerCase(Locale.ROOT).contains(target)) ||
            (d != null && d.toString().toLowerCase(Locale.ROOT).contains(target)))
            out.add(AccessibilityNodeInfo.obtain(node));
        for (int i = 0; i < node.getChildCount(); i++) collect(node.getChild(i), target, out);
    }

    /** Baca teks layar yang terlihat. Kolom kata sandi tidak pernah dibaca. */
    public String readScreenText() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return "(layar tidak dapat dibaca)";
        StringBuilder sb = new StringBuilder();
        readNode(root, sb, 0);
        String s = sb.toString().trim();
        return s.isEmpty() ? "(tidak ada teks terbaca)" : s;
    }

    private void readNode(AccessibilityNodeInfo node, StringBuilder sb, int depth) {
        if (node == null || depth > 40 || sb.length() > 8000) return;
        if (!node.isPassword()) {
            CharSequence t = node.getText();
            if (t != null && t.length() > 0) sb.append(t).append("\n");
            else {
                CharSequence d = node.getContentDescription();
                if (d != null && d.length() > 0 && node.isClickable())
                    sb.append("[").append(d).append("]\n");
            }
        }
        for (int i = 0; i < node.getChildCount(); i++) readNode(node.getChild(i), sb, depth + 1);
    }

    public String currentPackage() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        return root != null && root.getPackageName() != null ? root.getPackageName().toString() : "";
    }

    /** Buka aplikasi berdasarkan nama tampilan atau nama paket pilihan Raja. */
    public String openApp(String nameOrPackage) {
        if (!allowed()) return "Bot dalam keadaan OFF.";
        PackageManager pm = getPackageManager();
        String target = nameOrPackage.trim().toLowerCase(Locale.ROOT);
        // 1) Cocok persis sebagai nama paket
        Intent direct = pm.getLaunchIntentForPackage(nameOrPackage.trim());
        if (direct != null) { launch(direct); return "Membuka paket " + nameOrPackage.trim(); }
        // 2) Cari di daftar aplikasi launcher berdasarkan nama
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        ResolveInfo best = null;
        for (ResolveInfo ri : pm.queryIntentActivities(query, 0)) {
            String label = ri.loadLabel(pm).toString().toLowerCase(Locale.ROOT);
            if (label.equals(target)) { best = ri; break; }
            if (best == null && label.contains(target)) best = ri;
        }
        if (best == null) return "Aplikasi \"" + nameOrPackage + "\" tidak ditemukan.";
        Intent launch = pm.getLaunchIntentForPackage(best.activityInfo.packageName);
        if (launch == null) return "Aplikasi \"" + nameOrPackage + "\" tidak bisa dibuka.";
        launch(launch);
        return "Membuka " + best.loadLabel(pm) + " (" + best.activityInfo.packageName + ")";
    }

    private void launch(Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        startActivity(i);
    }

    /** Daftar aplikasi launcher (nama — paket) untuk dipilih Raja. */
    public List<String> launcherApps() {
        PackageManager pm = getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<String> out = new ArrayList<>();
        for (ResolveInfo ri : pm.queryIntentActivities(query, 0)) {
            ApplicationInfo ai = ri.activityInfo.applicationInfo;
            out.add(ri.loadLabel(pm) + " — " + ai.packageName);
        }
        out.sort(String::compareToIgnoreCase);
        return out;
    }
}

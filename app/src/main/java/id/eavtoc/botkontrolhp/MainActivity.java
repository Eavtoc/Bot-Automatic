package id.eavtoc.botkontrolhp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * Layar utama Bot Kontrol HP.
 * - Status izin (Accessibility, overlay)
 * - Perintah bahasa Indonesia -> rencana ditampilkan -> Raja menyetujui -> bot jalan
 * - Tombol OFF besar: menghentikan urutan dan overlay kapan saja
 * - Buka aplikasi lain berdasarkan nama/paket pilihan Raja
 * - Konektor model AI opsional dengan kunci milik Raja sendiri
 */
public class MainActivity extends Activity {
    private TextView statusView, logView;
    private EditText commandInput;
    private Planner.Plan pendingPlan;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40, 40, 40, 40);

        TextView title = text("Bot Kontrol HP", 26, true);
        root.addView(title);
        root.addView(text("Bot hanya bekerja setelah Raja memberi izin sendiri. "
                + "Tidak mengambil kata sandi/OTP dan tidak mengirim data ke server, "
                + "kecuali konektor model opsional yang Raja aktifkan sendiri.", 14, false));

        statusView = text("", 15, false);
        root.addView(statusView);

        root.addView(button("1. Aktifkan Accessibility (Pengaturan)", 0xFF006B7A,
                v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))));
        root.addView(button("2. Izinkan tombol melayang (overlay)", 0xFF006B7A, v -> {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        }));
        root.addView(button("Tampilkan panel kontrol melayang", 0xFF006B7A, v -> {
            if (!Settings.canDrawOverlays(this)) { toast("Izinkan overlay dulu (langkah 2)."); return; }
            ControlAccessibilityService.emergencyStop = false;
            startForegroundService(new Intent(this, OverlayService.class));
            refreshStatus();
        }));

        // OFF besar di layar utama
        Button off = button("■ OFF — MATIKAN BOT SEKARANG", 0xFFC62828, v -> turnOff());
        off.setTextSize(20);
        root.addView(off);

        root.addView(text("\nPerintah bahasa Indonesia", 18, true));
        root.addView(text("Contoh: buka Instagram lalu scroll 3 kali lalu tunggu 2 detik lalu kembali", 13, false));
        commandInput = new EditText(this);
        commandInput.setHint("Tulis perintah untuk bot…");
        root.addView(commandInput);
        root.addView(button("Buat rencana", 0xFF2E7D32, v -> makePlan()));
        root.addView(button("Jalankan rencana di atas", 0xFF2E7D32, v -> runPlan()));
        root.addView(button("Tanya model AI (opsional) lalu buat rencana", 0xFF455A64, v -> askModel()));

        root.addView(text("\nKontrol langsung", 18, true));
        LinearLayout row1 = row();
        row1.addView(smallButton("◀ Kembali", v -> svcAction(s -> s.back())));
        row1.addView(smallButton("⌂ Home", v -> svcAction(s -> s.home())));
        row1.addView(smallButton("Recents", v -> svcAction(s -> s.recents())));
        root.addView(row1);
        LinearLayout row2 = row();
        row2.addView(smallButton("⬇ Scroll", v -> svcAction(s -> s.scroll(true))));
        row2.addView(smallButton("⬆ Scroll", v -> svcAction(s -> s.scroll(false))));
        row2.addView(smallButton("Klik tengah", v -> svcAction(s -> s.clickCenter())));
        root.addView(row2);
        root.addView(button("Baca teks layar", 0xFF006B7A, v -> svcAction(s -> {
            log("Isi layar:\n" + s.readScreenText()); return true;
        })));
        root.addView(button("Buka aplikasi lain (pilih dari daftar)", 0xFF006B7A, v -> pickApp()));
        root.addView(button("Pengaturan konektor model AI (opsional)", 0xFF455A64, v -> modelSettings()));

        root.addView(text("\nCatatan bot", 18, true));
        logView = text("", 14, false);
        root.addView(logView);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
    }

    @Override protected void onResume() { super.onResume(); refreshStatus(); }

    private void refreshStatus() {
        boolean a11y = ControlAccessibilityService.isRunning();
        boolean overlay = Settings.canDrawOverlays(this);
        statusView.setText("\nStatus izin:\n• Accessibility: " + (a11y ? "AKTIF ✓" : "belum aktif ✕")
                + "\n• Overlay: " + (overlay ? "diizinkan ✓" : "belum diizinkan ✕")
                + "\n• Panel melayang: " + (OverlayService.showing ? "tampil" : "tidak tampil")
                + "\n• Bot: " + (AgentEngine.get().running ? "SEDANG BERJALAN" : "berhenti")
                + "\n• Konektor model: " + (ModelConnector.isConfigured(this) ? "terpasang" : "tidak dipakai (mode lokal)") + "\n");
    }

    private void turnOff() {
        AgentEngine.get().stop();
        ControlAccessibilityService.emergencyStop = true;
        stopService(new Intent(this, OverlayService.class));
        log("■ OFF: urutan perintah dihentikan dan panel melayang ditutup. HP sepenuhnya milik Raja lagi.");
        refreshStatus();
    }

    private void makePlan() {
        String cmd = commandInput.getText().toString().trim();
        if (cmd.isEmpty()) { toast("Tulis perintah dulu."); return; }
        pendingPlan = Planner.plan(cmd);
        if (pendingPlan.steps.isEmpty()) {
            log("Rencana kosong. " + pendingPlan.describe());
        } else {
            log("Rencana bot (periksa sebelum menjalankan):\n" + pendingPlan.describe());
        }
    }

    private void runPlan() {
        if (pendingPlan == null || pendingPlan.steps.isEmpty()) { toast("Buat rencana dulu."); return; }
        if (!ControlAccessibilityService.isRunning()) { toast("Aktifkan Accessibility dulu (langkah 1)."); return; }
        log("Menjalankan rencana… Tekan OFF kapan saja untuk berhenti.");
        AgentEngine.get().runPlan(pendingPlan.steps, new AgentEngine.Listener() {
            @Override public void onLog(String line) { log(line); }
            @Override public void onFinished(boolean completed, String summary) {
                log(summary); refreshStatus();
            }
        });
        refreshStatus();
    }

    private void askModel() {
        if (!ModelConnector.isConfigured(this)) {
            toast("Pasang konektor model dulu, atau pakai perencana lokal.");
            modelSettings(); return;
        }
        String goal = commandInput.getText().toString().trim();
        if (goal.isEmpty()) { toast("Tulis tujuan dulu."); return; }
        String screen = ControlAccessibilityService.isRunning()
                ? ControlAccessibilityService.instance.readScreenText() : "(Accessibility belum aktif)";
        log("Meminta rencana ke model pilihan Raja…");
        new Thread(() -> {
            try {
                String commands = ModelConnector.askPlan(this, goal, screen);
                runOnUiThread(() -> {
                    commandInput.setText(commands);
                    log("Usulan perintah dari model: " + commands);
                    makePlan();
                });
            } catch (Exception e) {
                runOnUiThread(() -> log("Model gagal: " + e.getMessage()
                        + "\nBot berhenti dan bertanya: periksa kunci/model, atau pakai mode lokal."));
            }
        }).start();
    }

    private void pickApp() {
        if (!ControlAccessibilityService.isRunning()) { toast("Aktifkan Accessibility dulu (langkah 1)."); return; }
        List<String> apps = ControlAccessibilityService.instance.launcherApps();
        new AlertDialog.Builder(this).setTitle("Buka aplikasi")
                .setItems(apps.toArray(new String[0]), (d, which) -> {
                    String pkg = apps.get(which).split(" — ")[1];
                    log(ControlAccessibilityService.instance.openApp(pkg));
                }).show();
    }

    private void modelSettings() {
        String[] cfg = ModelConnector.load(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(50, 30, 50, 10);
        EditText url = field(form, "Alamat penyedia (mis. https://api.openai.com/v1)", cfg[0], false);
        EditText key = field(form, "Kunci API milik Raja sendiri", cfg[1], true);
        EditText model = field(form, "Nama model", cfg[2], false);
        new AlertDialog.Builder(this)
                .setTitle("Konektor model AI (opsional)")
                .setMessage("Kunci hanya disimpan di HP ini dan hanya dikirim ke penyedia yang Raja pilih. "
                        + "Kosongkan untuk memakai mode lokal saja.")
                .setView(form)
                .setPositiveButton("Simpan", (d, w) -> {
                    ModelConnector.save(this, url.getText().toString(),
                            key.getText().toString(), model.getText().toString());
                    log("Konektor model disimpan di HP ini."); refreshStatus();
                })
                .setNeutralButton("Hapus kunci", (d, w) -> {
                    ModelConnector.clear(this); log("Kunci model dihapus."); refreshStatus();
                })
                .setNegativeButton("Batal", null).show();
    }

    private EditText field(LinearLayout parent, String hint, String value, boolean password) {
        EditText e = new EditText(this);
        e.setHint(hint); e.setText(value);
        if (password) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        parent.addView(e);
        return e;
    }

    private interface SvcAction { boolean run(ControlAccessibilityService s); }
    private void svcAction(SvcAction action) {
        if (!ControlAccessibilityService.isRunning()) { toast("Aktifkan Accessibility dulu (langkah 1)."); return; }
        ControlAccessibilityService.emergencyStop = false;
        if (!action.run(ControlAccessibilityService.instance)) log("Aksi tidak berhasil.");
    }

    private TextView text(String s, int size, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setPadding(0, 10, 0, 10);
        return t;
    }

    private Button button(String label, int bg, android.view.View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label); b.setTextColor(Color.WHITE); b.setBackgroundColor(bg);
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 8, 0, 8);
        b.setLayoutParams(lp);
        return b;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        return r;
    }

    private Button smallButton(String label, android.view.View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label); b.setOnClickListener(click);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return b;
    }

    private void log(String s) { logView.setText(s + "\n\n" + logView.getText()); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}

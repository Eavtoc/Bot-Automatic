package id.eavtoc.botkontrolhp;

import android.os.Handler;
import android.os.Looper;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Mesin agen: menjalankan rencana langkah demi langkah, membaca keadaan
 * layar sebelum/sesudah langkah, memeriksa hasil, dan berhenti serta
 * bertanya bila terhalang. Tombol OFF menghentikan urutan kapan saja.
 */
public class AgentEngine {
    public interface Listener {
        void onLog(String line);
        void onFinished(boolean completed, String summary);
    }

    private static final AgentEngine INSTANCE = new AgentEngine();
    public static AgentEngine get() { return INSTANCE; }

    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    public volatile boolean running = false;
    private volatile boolean stopRequested = false;

    /** OFF: hentikan urutan perintah sekarang juga. */
    public void stop() {
        stopRequested = true;
        running = false;
    }

    public void runPlan(List<Step> steps, Listener listener) {
        if (running) { listener.onLog("Bot masih berjalan. Tekan OFF dulu."); return; }
        running = true; stopRequested = false;
        ControlAccessibilityService.emergencyStop = false;
        exec.execute(() -> {
            int done = 0;
            String summary;
            try {
                for (Step step : steps) {
                    if (stopRequested) { summary = "Dihentikan Raja (OFF) pada langkah " + (done + 1) + "."; finish(listener, false, summary); return; }
                    log(listener, "▶ " + step.label);
                    String result = execute(step);
                    log(listener, "   " + result);
                    if (result.startsWith("GAGAL")) {
                        summary = "Terhalang pada langkah \"" + step.label + "\": " + result
                                + "\nBot berhenti. Periksa layar, lalu beri perintah baru.";
                        finish(listener, false, summary); return;
                    }
                    done++;
                    sleep(900); // beri waktu layar berubah sebelum langkah berikut
                }
                summary = "Selesai: " + done + " langkah dijalankan.";
                finish(listener, true, summary);
            } catch (Exception e) {
                finish(listener, false, "Berhenti karena galat: " + e.getMessage());
            } finally { running = false; }
        });
    }

    private String execute(Step step) throws InterruptedException {
        ControlAccessibilityService svc = ControlAccessibilityService.instance;
        switch (step.type) {
            case WAIT:
                int sec = Integer.parseInt(step.arg);
                for (int i = 0; i < sec * 10 && !stopRequested; i++) sleep(100);
                return stopRequested ? "GAGAL: dihentikan" : "Menunggu selesai.";
            case OPEN_APP: {
                if (svc == null) return "GAGAL: Accessibility belum aktif.";
                String before = svc.currentPackage();
                String msg = svc.openApp(step.arg);
                sleep(1800);
                String after = svc.currentPackage();
                return msg + (after.equals(before) ? " (layar belum berubah, mungkin masih memuat)"
                                                   : " Kini di: " + after);
            }
            case READ_SCREEN:
                return svc == null ? "GAGAL: Accessibility belum aktif."
                                   : "Isi layar:\n" + svc.readScreenText();
            default:
                if (svc == null) return "GAGAL: Accessibility belum aktif. Aktifkan di Pengaturan > Aksesibilitas.";
                boolean ok;
                switch (step.type) {
                    case BACK: ok = svc.back(); break;
                    case HOME: ok = svc.home(); break;
                    case RECENTS: ok = svc.recents(); break;
                    case NOTIFICATIONS: ok = svc.notifications(); break;
                    case SCROLL_DOWN: ok = svc.scroll(true); break;
                    case SCROLL_UP: ok = svc.scroll(false); break;
                    case CLICK_CENTER: ok = svc.clickCenter(); break;
                    case CLICK_TEXT: ok = svc.clickText(step.arg); break;
                    default: ok = false;
                }
                return ok ? "Berhasil." : "GAGAL: aksi tidak berhasil (teks/elemen mungkin tidak ada di layar).";
        }
    }

    private void sleep(long ms) throws InterruptedException { Thread.sleep(ms); }
    private void log(Listener l, String s) { main.post(() -> l.onLog(s)); }
    private void finish(Listener l, boolean ok, String summary) {
        running = false;
        main.post(() -> l.onFinished(ok, summary));
    }
}

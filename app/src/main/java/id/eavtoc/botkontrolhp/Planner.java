package id.eavtoc.botkontrolhp;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Perencana perintah bahasa Indonesia berbasis aturan, berjalan 100% lokal.
 * Contoh: "buka Instagram lalu scroll 3 kali, tunggu 2 detik, klik Masuk, kembali"
 */
public class Planner {

    public static class Plan {
        public final List<Step> steps = new ArrayList<>();
        public final List<String> unknown = new ArrayList<>();
        public String describe() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < steps.size(); i++)
                sb.append(i + 1).append(". ").append(steps.get(i).label).append("\n");
            for (String u : unknown)
                sb.append("? Belum saya pahami: \"").append(u).append("\"\n");
            return sb.toString().trim();
        }
    }

    public static Plan plan(String command) {
        Plan plan = new Plan();
        if (command == null) return plan;
        String[] parts = command.toLowerCase(Locale.ROOT)
                .split("\\blalu\\b|\\bkemudian\\b|\\bterus\\b|[,;]|\\bdan\\b");
        for (String raw : parts) {
            String s = raw.trim();
            if (s.isEmpty()) continue;
            parsePart(s, plan);
        }
        return plan;
    }

    private static int repeatCount(String s) {
        Matcher m = Pattern.compile("(\\d+)\\s*(kali|x)").matcher(s);
        return m.find() ? Math.min(20, Integer.parseInt(m.group(1))) : 1;
    }

    private static void parsePart(String s, Plan plan) {
        int n = repeatCount(s);
        if (s.matches(".*\\b(buka|jalankan|open)\\b.*")) {
            String target = s.replaceAll(".*\\b(buka|jalankan|open)\\b", "")
                    .replaceAll("\\b(aplikasi|app)\\b", "").trim();
            if (!target.isEmpty())
                plan.steps.add(new Step(Step.Type.OPEN_APP, target, "Buka aplikasi: " + target));
            else plan.unknown.add(s);
        } else if (s.contains("kembali") || s.contains("back")) {
            for (int i = 0; i < n; i++) plan.steps.add(new Step(Step.Type.BACK, "", "Kembali (Back)"));
        } else if (s.contains("home") || s.contains("beranda") || s.contains("layar utama")) {
            plan.steps.add(new Step(Step.Type.HOME, "", "Ke layar utama (Home)"));
        } else if (s.contains("recent") || s.contains("aplikasi terakhir")) {
            plan.steps.add(new Step(Step.Type.RECENTS, "", "Buka aplikasi terakhir (Recents)"));
        } else if (s.contains("notifikasi")) {
            plan.steps.add(new Step(Step.Type.NOTIFICATIONS, "", "Buka panel notifikasi"));
        } else if (s.contains("scroll") || s.contains("gulir") || s.contains("geser")) {
            boolean up = s.contains("atas") || s.contains("naik");
            for (int i = 0; i < n; i++)
                plan.steps.add(new Step(up ? Step.Type.SCROLL_UP : Step.Type.SCROLL_DOWN, "",
                        up ? "Scroll ke atas" : "Scroll ke bawah"));
        } else if (s.matches(".*\\b(klik|tekan|tap|pencet)\\b.*")) {
            String target = s.replaceAll(".*\\b(klik|tekan|tap|pencet)\\b", "")
                    .replaceAll("\\b(tombol|teks|tulisan)\\b", "").trim()
                    .replaceAll("^[\"']|[\"']$", "");
            if (target.isEmpty() || target.equals("tengah"))
                plan.steps.add(new Step(Step.Type.CLICK_CENTER, "", "Klik tengah layar"));
            else
                plan.steps.add(new Step(Step.Type.CLICK_TEXT, target, "Klik teks: \"" + target + "\""));
        } else if (s.contains("tunggu") || s.contains("jeda") || s.contains("wait")) {
            Matcher m = Pattern.compile("(\\d+)").matcher(s);
            int sec = m.find() ? Math.min(60, Integer.parseInt(m.group(1))) : 2;
            plan.steps.add(new Step(Step.Type.WAIT, String.valueOf(sec), "Tunggu " + sec + " detik"));
        } else if (s.contains("baca") || s.contains("lihat layar") || s.contains("ada apa")) {
            plan.steps.add(new Step(Step.Type.READ_SCREEN, "", "Baca teks di layar"));
        } else {
            plan.unknown.add(s);
        }
    }
}

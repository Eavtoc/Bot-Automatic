package id.eavtoc.botkontrolhp;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Konektor model AI OPSIONAL (format OpenAI-compatible /chat/completions).
 * Kunci API dimasukkan Raja sendiri di aplikasi, disimpan hanya di
 * penyimpanan privat aplikasi, dan hanya dikirim ke penyedia yang Raja
 * pilih. Tanpa kunci, bot tetap bekerja dengan perencana lokal.
 * Tidak ada kunci apa pun di dalam kode/repo.
 */
public class ModelConnector {
    private static final String PREFS = "model_connector";

    public static void save(Context c, String baseUrl, String apiKey, String model) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("baseUrl", baseUrl.trim())
                .putString("apiKey", apiKey.trim())
                .putString("model", model.trim()).apply();
    }

    public static boolean isConfigured(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return !p.getString("apiKey", "").isEmpty() && !p.getString("baseUrl", "").isEmpty();
    }

    public static String[] load(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return new String[]{p.getString("baseUrl", ""), p.getString("apiKey", ""),
                p.getString("model", "")};
    }

    public static void clear(Context c) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
    }

    /**
     * Minta model mengubah tujuan bahasa Indonesia + keadaan layar menjadi
     * perintah langkah yang dipahami Planner lokal. Berjalan di thread latar.
     */
    public static String askPlan(Context c, String goal, String screenText) throws Exception {
        String[] cfg = load(c);
        String system = "Kamu perencana bot Android. Ubah tujuan pengguna menjadi urutan perintah "
                + "bahasa Indonesia sederhana yang dipisah kata 'lalu'. Perintah yang didukung: "
                + "'buka <nama aplikasi>', 'scroll', 'scroll ke atas', 'klik <teks>', 'kembali', "
                + "'home', 'tunggu <n> detik', 'baca layar'. Balas HANYA urutan perintahnya, "
                + "tanpa penjelasan. Jangan pernah meminta kata sandi atau OTP.";
        JSONObject body = new JSONObject();
        body.put("model", cfg[2].isEmpty() ? "gpt-4o-mini" : cfg[2]);
        JSONArray msgs = new JSONArray();
        msgs.put(new JSONObject().put("role", "system").put("content", system));
        msgs.put(new JSONObject().put("role", "user")
                .put("content", "Tujuan: " + goal + "\n\nTeks layar saat ini:\n" + screenText));
        body.put("messages", msgs);

        String url = cfg[0].replaceAll("/+$", "") + "/chat/completions";
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(20000); conn.setReadTimeout(60000);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setRequestProperty("Authorization", "Bearer " + cfg[1]);
        conn.setDoOutput(true);
        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
        }
        int code = conn.getResponseCode();
        BufferedReader br = new BufferedReader(new InputStreamReader(
                code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream(),
                StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(); String line;
        while ((line = br.readLine()) != null) sb.append(line);
        if (code < 200 || code >= 300)
            throw new Exception("Penyedia model menolak (HTTP " + code + "). Periksa kunci/model.");
        return new JSONObject(sb.toString()).getJSONArray("choices")
                .getJSONObject(0).getJSONObject("message").getString("content").trim();
    }
}

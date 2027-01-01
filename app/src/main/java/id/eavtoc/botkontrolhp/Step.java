package id.eavtoc.botkontrolhp;

/** Satu langkah rencana bot. */
public class Step {
    public enum Type { OPEN_APP, BACK, HOME, RECENTS, SCROLL_DOWN, SCROLL_UP,
                       CLICK_TEXT, CLICK_CENTER, WAIT, READ_SCREEN, NOTIFICATIONS }

    public final Type type;
    public final String arg;      // nama/paket aplikasi, teks target, atau detik tunggu
    public final String label;    // penjelasan bahasa Indonesia untuk ditampilkan

    public Step(Type type, String arg, String label) {
        this.type = type; this.arg = arg == null ? "" : arg; this.label = label;
    }
    @Override public String toString() { return label; }
}

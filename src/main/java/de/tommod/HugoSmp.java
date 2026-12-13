package de.tommod;

import java.util.Locale;

/** Erkennt, ob die Serveradresse zu hugosmp.net gehört. */
final class HugoSmp {
    private HugoSmp() {
    }

    static boolean isHugoHost(String address) {
        if (address == null) {
            return false;
        }
        String host = address.trim().toLowerCase(Locale.ROOT);
        int colon = host.indexOf(':');
        if (colon >= 0) {
            host = host.substring(0, colon);
        }
        if (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }
        return host.equals("hugosmp.net") || host.endsWith(".hugosmp.net");
    }
}

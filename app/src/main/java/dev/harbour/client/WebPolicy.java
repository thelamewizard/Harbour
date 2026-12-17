package dev.harbour.client;

import java.net.URI;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Local decisions only. No DOM, account details, cookies or session identifiers. */
final class WebPolicy {
    static final String HOME = "https://discord.com/channels/@me";
    private static final Pattern LINK = Pattern.compile(
        "/channels/([1-9][0-9]{0,19})/([1-9][0-9]{0,19})(?:/([1-9][0-9]{0,19}))?/?");
    private static final Pattern ENGINE = Pattern.compile("Chrome/([0-9]{2,3})\\.");
    private WebPolicy() {}

    static boolean discord(String url) {
        if (url == null || url.length() > 16384 || url.indexOf('\\') >= 0) return false;
        try {
            URI u = URI.create(url);
            return !u.isOpaque() && "https".equalsIgnoreCase(u.getScheme())
                    && "discord.com".equalsIgnoreCase(u.getRawAuthority())
                    && "discord.com".equalsIgnoreCase(u.getHost());
        } catch (IllegalArgumentException badUrl) { return false; }
    }

    static boolean eligibleAudio(String origin, String page, boolean visible, boolean audioOnly) {
        if (!visible || !audioOnly || !discord(origin) || !discord(page)) return false;
        URI u = URI.create(origin);
        return (u.getRawPath().isEmpty() || "/".equals(u.getRawPath()))
                && u.getRawFragment() == null && u.getRawQuery() == null;
    }

    static String destination(String input) {
        if (input == null || !discord(input.trim())) throw new IllegalArgumentException("Use a Discord link.");
        Matcher match = LINK.matcher(URI.create(input.trim()).getRawPath());
        if (!match.matches()) throw new IllegalArgumentException("Paste a server channel or message link.");
        return "https://discord.com/channels/" + match.group(1) + "/" + match.group(2)
                + (match.group(3) == null ? "" : "/" + match.group(3));
    }

    static String siteAgent(String normal, boolean desktop) {
        if (!desktop) return normal;
        Matcher engine = ENGINE.matcher(normal);
        if (!engine.find()) return normal;
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/"
                + engine.group(1) + ".0.0.0 Safari/537.36 Harbour/0.3";
    }

    static boolean shouldPause(boolean visible, boolean voice, boolean requestingMic) {
        return !visible && !voice && !requestingMic;
    }

    enum Guide {
        MUTE("Server mute", "Mute Members", "Choose Server Mute on a connected member. Use the same control to unmute."),
        DEAFEN("Server deafen", "Deafen Members", "Choose Server Deafen on a connected member. Use the same control to undeafen."),
        DISCONNECT("Disconnect", "Move Members", "Choose Disconnect on a connected member. They can usually rejoin."),
        TIMEOUT("Time out", "Time Out Members", "Open the member menu, choose Time Out, check the duration and confirm."),
        DELETE("Delete a message", "Manage Messages", "Open the message menu, check the author and text, then choose Delete Message. Deletion is permanent.");

        final String title, permission, help;
        Guide(String title, String permission, String help) {
            this.title = title;
            this.permission = permission;
            this.help = help;
        }
    }
}

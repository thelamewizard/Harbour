package dev.harbour.client;

import java.util.Set;

public final class PolicyTest {
    private static int count;
    private static void verify(boolean ok, String context) {
        if (!ok) throw new AssertionError(context);
        count++;
    }
    private static void invalid(String uri) {
        try { WebPolicy.destination(uri); throw new AssertionError("Untrusted link accepted"); }
        catch (IllegalArgumentException expected) { count++; }
    }
    public static void main(String[] args) {
        String host = "https://discord.com";
        String channel = host + "/channels/100000000000241234/200000012345678910";
        String message = channel + "/3001234567891234567";
        verify(WebPolicy.discord(WebPolicy.HOME), "home");
        verify(WebPolicy.discord(host + "/login?redirect_to=%2Fchannels%2F%40me"), "sign in");
        verify(!WebPolicy.discord(null), "empty origin");
        for (String other : new String[]{"http://discord.com", "https://discord.com:444",
              "https://discord.com.evil.example/", "https://discord.com@evil.example",
              "https://evil.example@discord.com", "https://sub.discord.com", "https://discord.com.",
              "https://dis%63ord.com", "https://discord.com\\@invalid", "https:discord.com",
              "https://discord.com# invalid", "discord://channels/1/2", "javascript:alert(1)",
              "data:text/plain,abc", "file:///private", "content://discord.com", "intent://discord.com", ""}) {
            verify(!WebPolicy.discord(other), "top-level site restricted");
            verify(!WebPolicy.eligibleAudio(other, channel, true, true), "no other microphone origin");
        }
        verify(WebPolicy.eligibleAudio(host, channel, true, true), "first-party microphone");
        verify(WebPolicy.eligibleAudio(host + "/", WebPolicy.HOME, true, true), "root origin");
        verify(!WebPolicy.eligibleAudio(host, "https://other.invalid", true, true), "wrong page");
        verify(!WebPolicy.eligibleAudio(host, channel, false, true), "hidden");
        verify(!WebPolicy.eligibleAudio(host, channel, true, false), "mixed resource request");
        verify(!WebPolicy.eligibleAudio(host + "/user", channel, true, true), "invalid origin");
        verify(!WebPolicy.eligibleAudio(host + "?query", channel, true, true), "query in origin");
        verify(WebPolicy.destination(channel).equals(channel), "channel preserved");
        verify(WebPolicy.destination(" " + message + "/?x=a#part ").equals(message), "exact message");
        invalid(channel + "/../42");
        invalid(channel + "/4/100");
        invalid(channel.replace("/channels/", "/channels/%2F"));
        invalid(channel.replace("discord.com", "discord.com:80"));
        invalid(host + "/channels/@me/89");
        invalid(host + "/login");
        invalid(host + "/invite/xxxxx");
        invalid(channel.replace("discord.com", "discord.com.example"));
        invalid(null);
        String ua = "Test Chrome/148.0.0.0 Mobile";
        verify(WebPolicy.siteAgent(ua, false).equals(ua), "default agent retained");
        verify(WebPolicy.siteAgent(ua, true).contains("Chrome/148."), "desktop uses actual engine major");
        verify(WebPolicy.siteAgent("other", true).equals("other"), "unknown engine");
        for (int mask = 0; mask < 8; mask++) {
            boolean pause = WebPolicy.shouldPause((mask & 1) > 0, (mask & 2) > 0, (mask & 4)>0);
            verify(pause == (mask == 0), "pause only hidden idle page " + mask);
        }
        Set<String> permissions = Set.of("Mute Members", "Deafen Members", "Move Members",
                "Time Out Members", "Manage Messages");
        verify(WebPolicy.Guide.values().length == 5, "exact guide count");
        for (WebPolicy.Guide g : WebPolicy.Guide.values())
            verify(permissions.contains(g.permission) && !g.help.isEmpty(), g.title);
        System.out.println(count + " offline checks passed");
    }
}

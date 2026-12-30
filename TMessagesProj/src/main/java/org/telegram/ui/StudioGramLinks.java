package org.telegram.ui;

import java.util.regex.Pattern;

public final class StudioGramLinks {
    private static final Pattern BOT = Pattern.compile("[a-z][a-z0-9_]{1,28}bot", Pattern.CASE_INSENSITIVE);
    private static final Pattern APP = Pattern.compile("[a-z][a-z0-9_]{2,29}", Pattern.CASE_INSENSITIVE);
    private static final Pattern START = Pattern.compile("[A-Za-z0-9_-]{0,512}");

    private StudioGramLinks() {
    }

    public static String botName(String value) {
        String name = value.trim().replaceFirst("^@", "");
        if (name.length() > 32 || !BOT.matcher(name).matches()) {
            throw new IllegalArgumentException("bot");
        }
        return name;
    }

    public static String bot(String value) {
        return "https://t.me/" + botName(value);
    }

    public static String miniApp(String bot, String app, String startParameter) {
        String name = botName(bot);
        String shortName = app.trim();
        String start = startParameter.trim();
        if (!APP.matcher(shortName).matches()) {
            throw new IllegalArgumentException("app");
        }
        if (!START.matcher(start).matches()) {
            throw new IllegalArgumentException("start");
        }
        return "https://t.me/" + name + "/" + shortName + (start.isEmpty() ? "" : "?startapp=" + start);
    }
}

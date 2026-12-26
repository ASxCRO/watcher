package io.github.asxcro.watcher;

import java.util.Arrays;
import java.util.regex.Pattern;

final class Titles {
    private static final Pattern CODE = Pattern.compile("\\p{Nd}{4,}");
    private static final Pattern CONTROLS = Pattern.compile("[\\p{Cc}\\p{Cf}]");
    static boolean allowed(String[] packages, String source, boolean enabled) {
        return enabled && Arrays.asList(packages).contains(source);
    }

    static String clean(CharSequence raw) {
        if (raw == null) return null;
        String t = CONTROLS.matcher(raw).replaceAll("").trim();
        if (t.isEmpty() || CODE.matcher(t).find()) return null;
        return t.codePointCount(0,t.length()) > 72 ? t.substring(0,t.offsetByCodePoints(0,72)) : t;
    }
}

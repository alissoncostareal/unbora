package com.unbora.api.domain.insight.log;

import java.util.regex.Pattern;

/** Tira senha, chave, sessao, e-mail e IP do texto antes de guardar ou mostrar. */
public final class Redactor {

    private static final Pattern URL_PASSWORD = Pattern.compile("(://[^:/\\s@]+:)[^@\\s]+@");
    private static final Pattern JWT = Pattern.compile("eyJ[\\w-]{8,}\\.[\\w-]+\\.[\\w-]*");
    private static final Pattern BEARER = Pattern.compile("(?i)(bearer\\s+)[\\w.~+/=-]+");
    private static final Pattern NAMED = Pattern.compile(
            "(?i)([\\w.-]*(?:password|passwd|senha|secret|token|api[_-]?key|authorization|credential)[\\w.-]*[\"']?\\s*[=:]\\s*[\"']?)(?!bearer\\b)[^\\s\"',;&}]+");
    private static final Pattern QUERY_KEY = Pattern.compile("(?i)([?&]key=)[^&\\s\"']+");
    private static final Pattern KNOWN_KEY = Pattern.compile("\\b(?:AIza[\\w-]{20,}|gsk_\\w{16,}|re_\\w{16,}|APP_USR-[\\w-]{16,})");
    private static final Pattern EMAIL = Pattern.compile("([\\w.%+-])[\\w.%+-]*@([\\w-]+(?:\\.[\\w-]+)+)");

    private static final Pattern IP = Pattern.compile("\\b(\\d{1,3}\\.\\d{1,3})\\.\\d{1,3}\\.\\d{1,3}\\b");

    private static final Pattern IP_V6 = Pattern.compile("(?i)(?<![\\w:])(?:[0-9a-f]{0,4}:){3,7}[0-9a-f]{1,4}(?![\\w:])");

    private Redactor() {}

    public static String clean(String text, int limit) {
        if (text == null) return null;
        // corta antes: as expressoes nao correm em textos enormes
        String value = text.length() > limit ? text.substring(0, limit) + "..." : text;
        value = URL_PASSWORD.matcher(value).replaceAll("$1***@");
        value = JWT.matcher(value).replaceAll("***");
        value = BEARER.matcher(value).replaceAll("$1***");
        value = NAMED.matcher(value).replaceAll("$1***");
        value = QUERY_KEY.matcher(value).replaceAll("$1***");
        value = KNOWN_KEY.matcher(value).replaceAll("***");
        value = IP.matcher(value).replaceAll("$1.*.*");
        value = IP_V6.matcher(value).replaceAll("***");
        // o Postgres recusa o caractere zero
        return EMAIL.matcher(value).replaceAll("$1***@$2").replace("\0", "");
    }
}

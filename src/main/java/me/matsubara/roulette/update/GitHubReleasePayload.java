package me.matsubara.roulette.update;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class GitHubReleasePayload {

    private static final Pattern REPOSITORY = Pattern.compile("[A-Za-z0-9_.-]{1,100}/[A-Za-z0-9_.-]{1,100}");
    private static final Pattern TAG_NAME = Pattern.compile("\\\"tag_name\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"\\\\])*)\\\"");

    private GitHubReleasePayload() {
    }

    public static boolean isValidRepository(@Nullable String repository) {
        return repository != null && REPOSITORY.matcher(repository).matches();
    }

    public static @Nullable String parseTagName(@NotNull String json) {
        Matcher matcher = TAG_NAME.matcher(json);
        if (!matcher.find()) return null;
        String tag = unescape(matcher.group(1)).strip();
        return tag.isEmpty() || tag.length() > 128 ? null : tag;
    }

    private static @NotNull String unescape(@NotNull String value) {
        StringBuilder result = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char current = value.charAt(index);
            if (current != '\\' || index + 1 >= value.length()) {
                result.append(current);
                continue;
            }

            char escaped = value.charAt(++index);
            switch (escaped) {
                case '"', '\\', '/' -> result.append(escaped);
                case 'b' -> result.append('\b');
                case 'f' -> result.append('\f');
                case 'n' -> result.append('\n');
                case 'r' -> result.append('\r');
                case 't' -> result.append('\t');
                case 'u' -> {
                    if (index + 4 >= value.length()) return result.toString();
                    String hex = value.substring(index + 1, index + 5);
                    try {
                        result.append((char) Integer.parseInt(hex, 16));
                        index += 4;
                    } catch (NumberFormatException ignored) {
                        result.append("\\u").append(hex);
                        index += 4;
                    }
                }
                default -> result.append(escaped);
            }
        }
        return result.toString();
    }
}

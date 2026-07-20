package me.matsubara.roulette.update;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ReleaseVersion {

    private ReleaseVersion() {
    }

    public static boolean isNewer(@NotNull String candidate, @NotNull String current) {
        return compare(candidate, current) > 0;
    }

    public static int compare(@NotNull String first, @NotNull String second) {
        ParsedVersion left = parse(first);
        ParsedVersion right = parse(second);
        int length = Math.max(left.parts().size(), right.parts().size());
        for (int index = 0; index < length; index++) {
            long leftPart = index < left.parts().size() ? left.parts().get(index) : 0L;
            long rightPart = index < right.parts().size() ? right.parts().get(index) : 0L;
            int result = Long.compare(leftPart, rightPart);
            if (result != 0) return result;
        }

        // A stable release is newer than a prerelease with the same numeric components.
        return Boolean.compare(right.prerelease(), left.prerelease());
    }

    private static @NotNull ParsedVersion parse(@NotNull String version) {
        String normalized = version.strip().toLowerCase(Locale.ROOT);
        if (normalized.startsWith("v")) normalized = normalized.substring(1);
        int metadata = normalized.indexOf('+');
        if (metadata >= 0) normalized = normalized.substring(0, metadata);

        boolean prerelease = normalized.matches(".*[a-z].*");
        String numeric = normalized.split("-", 2)[0];
        List<Long> parts = new ArrayList<>();
        for (String part : numeric.split("[._]")) {
            if (part.isBlank()) continue;
            String digits = part.replaceFirst("^(\\d+).*$", "$1");
            if (!digits.matches("\\d+")) {
                parts.add(0L);
                continue;
            }
            try {
                parts.add(Long.parseLong(digits));
            } catch (NumberFormatException ignored) {
                parts.add(Long.MAX_VALUE);
            }
        }
        if (parts.isEmpty()) parts.add(0L);
        return new ParsedVersion(List.copyOf(parts), prerelease);
    }

    private record ParsedVersion(List<Long> parts, boolean prerelease) {
    }
}

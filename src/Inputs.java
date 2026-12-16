import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

final class Inputs {
    private Inputs() {
    }

    static String required(String value, String label) {
        String cleaned = value.strip();
        if (cleaned.isEmpty() || cleaned.indexOf('\r') >= 0 || cleaned.indexOf('\n') >= 0) {
            throw new IllegalArgumentException(label + " must contain text on one line.");
        }
        return cleaned;
    }

    static int positiveInt(String value, String label) {
        try {
            int number = Integer.parseInt(value.strip());
            if (number > 0) {
                return number;
            }
        } catch (NumberFormatException ignored) {
            // Use the same helpful message for invalid text and out-of-range numbers.
        }
        throw new IllegalArgumentException(label + " must be a positive whole number.");
    }

    static boolean yesNo(String value, String label) {
        return switch (value.strip().toLowerCase(Locale.ROOT)) {
            case "yes", "y" -> true;
            case "no", "n" -> false;
            default -> throw new IllegalArgumentException(label + " must be yes or no.");
        };
    }

    static <T extends Enum<T>> T option(String value, Class<T> type, String label) {
        try {
            return Enum.valueOf(type, value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid " + label + ": " + value);
        }
    }

    static Set<String> list(String value, String label, boolean allowEmpty) {
        Set<String> items = new LinkedHashSet<>();
        if (allowEmpty && value.isBlank()) {
            return items;
        }
        for (String item : value.split(";", -1)) {
            items.add(required(item, label));
        }
        return items;
    }

    static Set<String> keywords(String value, String label) {
        Set<String> items = new LinkedHashSet<>();
        for (String item : list(value, label, true)) {
            items.add(item.toLowerCase(Locale.ROOT));
        }
        return items;
    }
}

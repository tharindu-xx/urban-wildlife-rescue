

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

final class Inputs {
    private Inputs() {
    }

    static String required(String var0, String var1) {
        String var2 = var0.strip();
        if (!var2.isEmpty() && var2.indexOf(13) < 0 && var2.indexOf(10) < 0) {
            return var2;
        } else {
            throw new IllegalArgumentException(var1 + " must contain text on one line.");
        }
    }

    static int positiveInt(String var0, String var1) {
        try {
            int var2 = Integer.parseInt(var0.strip());
            if (var2 > 0) {
                return var2;
            }
        } catch (NumberFormatException var3) {
        }

        throw new IllegalArgumentException(var1 + " must be a positive whole number.");
    }

    static boolean yesNo(String var0, String var1) {
        boolean var10000;
        switch (var0.strip().toLowerCase(Locale.ROOT)) {
            case "yes":
            case "y":
                var10000 = true;
                break;
            case "no":
            case "n":
                var10000 = false;
                break;
            default:
                throw new IllegalArgumentException(var1 + " must be yes or no.");
        }

        return var10000;
    }

    static <T extends Enum<T>> T option(String var0, Class<T> var1, String var2) {
        try {
            return (T)Enum.valueOf(var1, var0.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException var4) {
            throw new IllegalArgumentException("Invalid " + var2 + ": " + var0);
        }
    }

    static Set<String> list(String var0, String var1, boolean var2) {
        LinkedHashSet var3 = new LinkedHashSet();
        if (var2 && var0.isBlank()) {
            return var3;
        } else {
            for(String var7 : var0.split(";", -1)) {
                var3.add(required(var7, var1));
            }

            return var3;
        }
    }

    static Set<String> keywords(String var0, String var1) {
        LinkedHashSet var2 = new LinkedHashSet();

        for(String var4 : list(var0, var1, true)) {
            var2.add(var4.toLowerCase(Locale.ROOT));
        }

        return var2;
    }
}

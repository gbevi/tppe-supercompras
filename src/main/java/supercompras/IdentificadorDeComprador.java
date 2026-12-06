package supercompras;

import java.util.regex.Pattern;

final class IdentificadorDeComprador {
    private static final Pattern FORMATO = Pattern.compile("[a-z0-9][a-z0-9_.-]{2,29}");

    private IdentificadorDeComprador() {
    }

    static boolean noFormato(String compradorId) {
        return compradorId != null && FORMATO.matcher(compradorId).matches();
    }
}

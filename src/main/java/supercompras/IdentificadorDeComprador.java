package supercompras;

import java.util.regex.Pattern;

final class IdentificadorDeComprador {
    private static final Pattern FORMATO = Pattern.compile("[a-z0-9][a-z0-9_.-]{2,29}");

    private static final String FORA_DO_FORMATO =
            "lista de compras rejeitada: identificador de comprador fora do formato exigido";

    private IdentificadorDeComprador() {
    }

    static boolean noFormato(String compradorId) {
        return compradorId != null && FORMATO.matcher(compradorId).matches();
    }

    static String validado(String compradorId) {
        if (!noFormato(compradorId)) {
            throw new EntradaInvalidaException(FORA_DO_FORMATO);
        }
        return compradorId;
    }
}

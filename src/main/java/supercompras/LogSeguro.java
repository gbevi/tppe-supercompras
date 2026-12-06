package supercompras;

import java.util.PrimitiveIterator;

final class LogSeguro {
    private static final int LIMITE_DE_CARACTERES = 80;
    private static final String CORTE = "...";

    private LogSeguro() {
    }

    static String umaLinha(String valorExterno) {
        StringBuilder linha = new StringBuilder();
        PrimitiveIterator.OfInt caracteres = String.valueOf(valorExterno).codePoints().iterator();
        while (caracteres.hasNext()) {
            String proximo = visivel(caracteres.nextInt());
            if (linha.length() + proximo.length() > LIMITE_DE_CARACTERES) {
                return linha.append(CORTE).toString();
            }
            linha.append(proximo);
        }
        return linha.toString();
    }

    private static String visivel(int caractere) {
        if (invisivel(caractere)) {
            return String.format("\\u%04X", caractere);
        }
        return new String(Character.toChars(caractere));
    }

    private static boolean invisivel(int caractere) {
        int tipo = Character.getType(caractere);
        return Character.isISOControl(caractere)
                || tipo == Character.LINE_SEPARATOR
                || tipo == Character.PARAGRAPH_SEPARATOR
                || tipo == Character.FORMAT;
    }
}

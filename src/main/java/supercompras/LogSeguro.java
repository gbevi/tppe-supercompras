package supercompras;

final class LogSeguro {

    private LogSeguro() {
    }

    static String umaLinha(String valorExterno) {
        StringBuilder linha = new StringBuilder();
        String.valueOf(valorExterno).codePoints().forEach(caractere -> linha.append(visivel(caractere)));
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

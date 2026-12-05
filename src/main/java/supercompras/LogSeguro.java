package supercompras;

final class LogSeguro {

    private LogSeguro() {
    }

    static String umaLinha(String valorExterno) {
        return String.valueOf(valorExterno).replace("\r", "\\r").replace("\n", "\\n");
    }
}

package supercompras;

import java.math.BigDecimal;

final class Rateio {

    private Rateio() {
    }

    static double calcularFreteIndividual(
            BigDecimal freteLote, int quantidadeCompradores) {
        return freteLote.doubleValue() / quantidadeCompradores;
    }

    static double calcularValorSku(
            BigDecimal precoUnitario, int quantidade) {
        double valor = precoUnitario.doubleValue() * quantidade;
        return arredondar(valor);
    }

    static double arredondar(double valor) {
        return Math.round(valor * 100) / 100.0;
    }
}
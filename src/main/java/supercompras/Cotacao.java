package supercompras;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Representa a cotação obtida de um mercado para um lote de itens.
 */
final class Cotacao {

    private final Mercado mercado;
    private final String nome;
    private final Map<String, BigDecimal> precosUnitarios;
    private final double total;

    Cotacao(Mercado mercado, String nome, Map<String, BigDecimal> precosUnitarios, double total) {
        this.mercado = mercado;
        this.nome = nome;
        this.precosUnitarios = precosUnitarios;
        this.total = total;
    }

    Mercado mercado() {
        return mercado;
    }

    String nome() {
        return nome;
    }

    Map<String, BigDecimal> precosUnitarios() {
        return precosUnitarios;
    }

    double total() {
        return total;
    }
}
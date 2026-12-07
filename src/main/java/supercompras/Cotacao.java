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
    private final Map<String, BigDecimal> linhasDoLote;
    private final BigDecimal frete;
    private final BigDecimal total;

    Cotacao(
            Mercado mercado,
            String nome,
            Map<String, BigDecimal> precosUnitarios,
            Map<String, BigDecimal> linhasDoLote,
            BigDecimal frete,
            BigDecimal total) {
        this.mercado = mercado;
        this.nome = nome;
        this.precosUnitarios = precosUnitarios;
        this.linhasDoLote = linhasDoLote;
        this.frete = frete;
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

    Map<String, BigDecimal> linhasDoLote() {
        return linhasDoLote;
    }

    BigDecimal frete() {
        return frete;
    }

    BigDecimal total() {
        return total;
    }
}

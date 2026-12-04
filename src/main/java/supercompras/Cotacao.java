package supercompras;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Representa a cotação obtida de um mercado para um lote de itens.
 */
final class Cotacao {

    private final Mercado mercado;
    private final Map<String, BigDecimal> precosUnitarios;

    Cotacao(Mercado mercado, Map<String, BigDecimal> precosUnitarios) {
        this.mercado = mercado;
        this.precosUnitarios = precosUnitarios;
    }

    Mercado mercado() {
        return mercado;
    }

    Map<String, BigDecimal> precosUnitarios() {
        return precosUnitarios;
    }
}

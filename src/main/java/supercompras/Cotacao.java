package supercompras;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Representa a cotacao obtida de um mercado para um lote de itens.
 */
final class Cotacao {

    private final Mercado mercado;
    private final String nome;
    private final Map<String, BigDecimal> precosUnitarios;
    private final BigDecimal frete;

    Cotacao(Mercado mercado, String nome, Map<String, BigDecimal> precosUnitarios, BigDecimal frete) {
        this.mercado = mercado;
        this.nome = nome;
        this.precosUnitarios = Collections.unmodifiableMap(new LinkedHashMap<>(precosUnitarios));
        this.frete = frete;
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

    BigDecimal frete() {
        return frete;
    }
}
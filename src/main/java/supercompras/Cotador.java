package supercompras;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Consulta mercados externos para produzir cotações de um lote.
 */
final class Cotador {

    private static final BigDecimal PRECO_MINIMO = new BigDecimal("0.01");

    List<Cotacao> cotarTodos(List<Mercado> mercados, Map<String, Integer> lote) {
        List<Cotacao> cotacoes = new ArrayList<>();
        for (Mercado mercado : mercados) {
            cotar(mercado, lote).ifPresent(cotacoes::add);
        }
        return Collections.unmodifiableList(cotacoes);
    }

    Optional<Cotacao> cotar(Mercado mercado, Map<String, Integer> lote) {
        String nome = null;
        try {
            nome = mercado.nome();
            if (nome == null || nome.isBlank()) {
                return Optional.empty();
            }
            Map<String, BigDecimal> precosRetornados = mercado.cotarPrecosUnitarios(lote);
            return validarCotacao(mercado, nome, precosRetornados, lote);
        } catch (Throwable t) {
            System.out.println("erro no mercado " + (nome != null ? nome : "<desconhecido>"));
            return Optional.empty();
        }
    }

    private Optional<Cotacao> validarCotacao(
            Mercado mercado,
            String nome,
            Map<String, BigDecimal> precosRetornados,
            Map<String, Integer> lote) {
        if (precosRetornados == null) {
            return Optional.empty();
        }
        Map<String, BigDecimal> precosDoLote = new LinkedHashMap<>();
        double total = 0;
        for (String sku : lote.keySet()) {
            BigDecimal preco = precosRetornados.get(sku);
            if (preco == null || preco.compareTo(PRECO_MINIMO) < 0) {
                return Optional.empty();
            }
            precosDoLote.put(sku, preco);
            total += preco.doubleValue() * lote.get(sku);
        }
        return Optional.of(new Cotacao(mercado, nome, Collections.unmodifiableMap(precosDoLote), total));
    }
}

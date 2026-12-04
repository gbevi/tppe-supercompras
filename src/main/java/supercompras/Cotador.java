package supercompras;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Consulta mercados externos para produzir cotacoes de um lote.
 */
final class Cotador {

    List<Cotacao> cotarTodos(List<Mercado> mercados, Map<String, Integer> lote) {
        Map<String, Integer> loteImutavel = Collections.unmodifiableMap(new LinkedHashMap<>(lote));
        List<Cotacao> cotacoes = new ArrayList<>();
        for (Mercado mercado : mercados) {
            cotar(mercado, loteImutavel).ifPresent(cotacoes::add);
        }
        return Collections.unmodifiableList(cotacoes);
    }

    Optional<Cotacao> cotar(Mercado mercado, Map<String, Integer> loteImutavel) {
        try {
            Map<String, BigDecimal> precosRetornados = mercado.cotarPrecosUnitarios(loteImutavel);
            return validarCotacao(mercado, precosRetornados, loteImutavel);
        } catch (Throwable t) {
            System.out.println("erro no mercado " + mercado.nome());
            return Optional.empty();
        }
    }

    private Optional<Cotacao> validarCotacao(
            Mercado mercado,
            Map<String, BigDecimal> precosRetornados,
            Map<String, Integer> loteImutavel) {
        if (precosRetornados == null) {
            return Optional.empty();
        }
        Map<String, BigDecimal> precosCopiados = new LinkedHashMap<>();
        for (String sku : loteImutavel.keySet()) {
            if (precosRetornados.containsKey(sku)) {
                precosCopiados.put(sku, precosRetornados.get(sku));
            }
        }
        return Optional.of(new Cotacao(mercado, mercado.nome(), precosCopiados, null));
    }
}
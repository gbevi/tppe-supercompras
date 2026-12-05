package supercompras;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Consulta mercados externos para produzir cotações de um lote.
 */
final class Cotador {

    private static final Logger LOGGER = Logger.getLogger(Cotador.class.getName());

    List<Cotacao> cotarTodos(List<Mercado> mercados, Map<String, Integer> lote) {
        List<Cotacao> cotacoes = new ArrayList<>();
        for (Mercado mercado : mercados) {
            cotar(mercado, lote).ifPresent(cotacoes::add);
        }
        return Collections.unmodifiableList(cotacoes);
    }

    Optional<Cotacao> cotar(Mercado mercado, Map<String, Integer> lote) {
        try {
            Map<String, BigDecimal> precosRetornados = mercado.cotarPrecosUnitarios(lote);
            return validarCotacao(mercado, precosRetornados, lote);
        } catch (Throwable t) {
            LOGGER.warning("mercado desqualificado na cotação: " + LogSeguro.umaLinha(mercado.nome()));
            return Optional.empty();
        }
    }

    private Optional<Cotacao> validarCotacao(
            Mercado mercado,
            Map<String, BigDecimal> precosRetornados,
            Map<String, Integer> lote) {
        double total = 0;
        for (String sku : lote.keySet()) {
            BigDecimal preco = precosRetornados.get(sku);
            if (preco == null) {
                total += 0;
            } else {
                total += preco.doubleValue() * lote.get(sku);
            }
        }
        return Optional.of(new Cotacao(mercado, precosRetornados, total));
    }
}

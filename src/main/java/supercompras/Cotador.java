package supercompras;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Consulta mercados externos para produzir cotações de um lote.
 */
final class Cotador {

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
            return validarCotacao(mercado, precosRetornados);
        } catch (Throwable t) {
            System.out.println("erro no mercado " + mercado.nome());
            return Optional.empty();
        }
    }

    private Optional<Cotacao> validarCotacao(
            Mercado mercado,
            Map<String, BigDecimal> precosRetornados) {
        Objects.requireNonNull(precosRetornados, "mapa de preços nulo");
        return Optional.of(new Cotacao(mercado, precosRetornados));
    }
}

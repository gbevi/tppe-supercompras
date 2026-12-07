package supercompras;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Consulta mercados externos para produzir cotações de um lote.
 */
final class Cotador {

    private static final Logger LOGGER = Logger.getLogger(Cotador.class.getName());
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
                registrarDesqualificacao(null, "nome nulo ou em branco");
                return Optional.empty();
            }
            Map<String, BigDecimal> precosRetornados = mercado.cotarPrecosUnitarios(lote);
            Map<String, BigDecimal> precosDoLote = validarECopiarPrecos(nome, precosRetornados, lote);
            if (precosDoLote == null) {
                return Optional.empty();
            }
            BigDecimal frete = mercado.frete(lote);
            return validarCotacao(mercado, nome, precosDoLote, frete, lote);
        } catch (MercadoIndisponivelException | RuntimeException e) {
            registrarDesqualificacao(nome, "falha ao consultar mercado");
            return Optional.empty();
        }
    }

    private Map<String, BigDecimal> validarECopiarPrecos(
            String nome,
            Map<String, BigDecimal> precosRetornados,
            Map<String, Integer> lote) {
        if (precosRetornados == null) {
            registrarDesqualificacao(nome, "mapa de preços nulo");
            return null;
        }
        Map<String, BigDecimal> precosDoLote = new LinkedHashMap<>();
        for (String sku : lote.keySet()) {
            BigDecimal preco = precosRetornados.get(sku);
            if (preco == null || preco.compareTo(PRECO_MINIMO) < 0) {
                registrarDesqualificacao(nome, "preço inválido ou SKU ausente");
                return null;
            }
            precosDoLote.put(sku, preco);
        }
        return Collections.unmodifiableMap(precosDoLote);
    }

    private Optional<Cotacao> validarCotacao(
            Mercado mercado,
            String nome,
            Map<String, BigDecimal> precosDoLote,
            BigDecimal frete,
            Map<String, Integer> lote) {
        if (frete == null || frete.compareTo(BigDecimal.ZERO) < 0) {
            registrarDesqualificacao(nome, "frete nulo ou negativo");
            return Optional.empty();
        }
        BigDecimal totalVenda = calcularTotalVenda(precosDoLote, lote, frete);
        return Optional.of(new Cotacao(mercado, nome, precosDoLote, frete, totalVenda));
    }

    private BigDecimal calcularTotalVenda(
            Map<String, BigDecimal> precosDoLote,
            Map<String, Integer> lote,
            BigDecimal frete) {
        BigDecimal totalItens = new BigDecimal("0.00");
        for (String sku : lote.keySet()) {
            BigDecimal precoUnitario = precosDoLote.get(sku);
            int quantidade = lote.get(sku);
            BigDecimal valorDaLinha = precoUnitario.multiply(BigDecimal.valueOf(quantidade))
                    .setScale(2, RoundingMode.HALF_EVEN);
            totalItens = totalItens.add(valorDaLinha);
        }
        BigDecimal totalVenda = totalItens.add(frete.setScale(2, RoundingMode.HALF_EVEN));

        // Confere o resultado do cálculo interno, após a validação dos dados externos.
        assert totalVenda.scale() == 2 : "total da cotação deve ter escala 2";
        assert totalVenda.signum() >= 0 : "total da cotação não pode ser negativo";

        return totalVenda;
    }

    private void registrarDesqualificacao(String nome, String motivo) {
        String identificacao = (nome == null || nome.isBlank()) ? "<desconhecido>" : LogSeguro.umaLinha(nome);
        LOGGER.warning("mercado desqualificado na cotação (" + identificacao + "): " + motivo);
    }
}

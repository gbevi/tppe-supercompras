package supercompras;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Consulta mercados externos para produzir cotacoes de um lote.
 */
final class Cotador {

    List<Cotacao> cotarTodos(List<Mercado> mercados, Map<String, Integer> lote) {
        Map<String, Integer> loteImutavel = Collections.unmodifiableMap(new LinkedHashMap<>(lote));
        List<Cotacao> cotacoes = new ArrayList<>();
        for (Mercado mercado : mercados) {
            try {
                Map<String, BigDecimal> precos = mercado.cotarPrecosUnitarios(loteImutavel);
                Map<String, BigDecimal> precosCopiados = new LinkedHashMap<>();
                for (String sku : loteImutavel.keySet()) {
                    if (precos.containsKey(sku)) {
                        precosCopiados.put(sku, precos.get(sku));
                    }
                }
                cotacoes.add(new Cotacao(mercado, mercado.nome(), precosCopiados, null));
            } catch (Throwable t) {
                System.out.println("erro no mercado " + mercado.nome());
            }
        }
        return Collections.unmodifiableList(cotacoes);
    }
}
package supercompras;

import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;

/**
 * Lote da rodada: as quantidades de todas as listas somadas por SKU, ordenadas por SKU (RN-03).
 *
 * <p>O campo é final e o lote só nasce por {@link #agrupar}. Os itens, porém, ainda são o próprio
 * {@code TreeMap} entregue aos mercados, que podem alterá-lo, como no legado: devolver uma visão
 * imutável muda comportamento observável e entra com a RN-03 (frente C), com teste vermelho antes.
 */
final class Lote {
    private final Map<String, Integer> itens;

    private Lote(Map<String, Integer> itens) {
        this.itens = itens;
    }

    static Lote agrupar(Collection<ListaDeCompras> listas) {
        Map<String, Integer> itens = new TreeMap<>();
        for (ListaDeCompras lista : listas) {
            for (Map.Entry<String, Integer> item : lista.itens().entrySet()) {
                itens.merge(item.getKey(), item.getValue(), Integer::sum);
            }
        }
        return new Lote(itens);
    }

    Map<String, Integer> itens() {
        return itens;
    }
}

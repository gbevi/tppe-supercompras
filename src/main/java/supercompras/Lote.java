package supercompras;

import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/**
 * Lote da rodada: as quantidades de todas as listas somadas por SKU, ordenadas por SKU (RN-03).
 *
 * <p>O lote só nasce por {@link #agrupar} e é imutável: os itens são uma visão somente leitura de
 * um {@code TreeMap} que ninguém mais referencia, então qualquer tentativa de alteração feita por
 * um mercado lança {@code UnsupportedOperationException} e nada chega aos demais mercados.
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
        return new Lote(Collections.unmodifiableMap(itens));
    }

    Map<String, Integer> itens() {
        return itens;
    }
}

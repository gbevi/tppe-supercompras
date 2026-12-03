package supercompras;

import java.util.Map;

/**
 * Lista de compras de um comprador na rodada (RN-02).
 *
 * <p>Os campos são finais e não há como trocá-los depois de construída. O mapa de itens, porém,
 * ainda é guardado por referência, como no legado: a cópia defensiva imutável muda comportamento
 * observável e entra com a RN-02 (frente C), com teste vermelho antes.
 */
final class ListaDeCompras {
    private final String compradorId;
    private final Map<String, Integer> itens;

    ListaDeCompras(String compradorId, Map<String, Integer> itens) {
        this.compradorId = compradorId;
        this.itens = itens;
    }

    String compradorId() {
        return compradorId;
    }

    Map<String, Integer> itens() {
        return itens;
    }
}

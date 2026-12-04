package supercompras;

import java.util.Map;
import java.util.regex.Pattern;

/**
 * Lista de compras de um comprador na rodada (RN-02).
 *
 * <p>Só nasce por {@link #validada}, que aplica as regras de tamanho, SKU e quantidade. Os campos
 * são finais e não há como trocá-los depois de construída. O mapa de itens, porém, ainda é
 * guardado por referência, como no legado: a cópia defensiva ("o que foi validado é exatamente o
 * que foi guardado") é da frente D, e o lugar dela é aqui, antes de validar.
 */
final class ListaDeCompras {
    private static final int MINIMO_DE_ITENS = 1;
    private static final int MAXIMO_DE_ITENS = 20;
    private static final int QUANTIDADE_MINIMA = 1;
    private static final int QUANTIDADE_MAXIMA = 999;
    private static final Pattern SKU = Pattern.compile("[A-Z]{3}-[0-9]{4}");

    private static final String TAMANHO_INVALIDO = "lista de compras rejeitada: a lista deve ter de 1 a 20 itens";

    private static final String SKU_FORA_DO_FORMATO = "lista de compras rejeitada: SKU fora do formato exigido";

    private static final String QUANTIDADE_INVALIDA = "lista de compras rejeitada: quantidade fora do intervalo de 1 a 999";

    private final String compradorId;
    private final Map<String, Integer> itens;

    private ListaDeCompras(String compradorId, Map<String, Integer> itens) {
        this.compradorId = compradorId;
        this.itens = itens;
    }

    /**
     * Valida a lista pela RN-02. A {@link EntradaInvalidaException} traz um motivo genérico, que
     * nunca repete o SKU nem o comprador.
     */
    static ListaDeCompras validada(String compradorId, Map<String, Integer> itens) {
        if (itens == null || itens.size() < MINIMO_DE_ITENS || itens.size() > MAXIMO_DE_ITENS) {
            throw new EntradaInvalidaException(TAMANHO_INVALIDO);
        }
        for (Map.Entry<String, Integer> item : itens.entrySet()) {
            if (!skuValido(item.getKey())) {
                throw new EntradaInvalidaException(SKU_FORA_DO_FORMATO);
            }
            if (!quantidadeValida(item.getValue())) {
                throw new EntradaInvalidaException(QUANTIDADE_INVALIDA);
            }
        }
        return new ListaDeCompras(compradorId, itens);
    }

    private static boolean skuValido(String sku) {
        return sku != null && SKU.matcher(sku).matches();
    }

    private static boolean quantidadeValida(Integer quantidade) {
        return quantidade != null && quantidade >= QUANTIDADE_MINIMA && quantidade <= QUANTIDADE_MAXIMA;
    }

    String compradorId() {
        return compradorId;
    }

    Map<String, Integer> itens() {
        return itens;
    }
}

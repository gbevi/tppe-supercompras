package supercompras;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Lista de compras de um comprador na rodada (RN-02).
 *
 * <p>Só nasce por {@link #validada}, que aplica as regras de tamanho, SKU e quantidade. Os campos
 * são finais e não há como trocá-los depois de construída. O mapa de itens é a cópia que foi
 * validada: alterar o mapa original depois, ou um mapa que muda a cada leitura, não muda a lista
 * guardada.
 */
final class ListaDeCompras {
    private static final int MINIMO_DE_ITENS = 1;
    private static final int MAXIMO_DE_ITENS = 20;
    private static final int QUANTIDADE_MINIMA = 1;
    private static final int QUANTIDADE_MAXIMA = 999;
    private static final Pattern SKU = Pattern.compile("[A-Z]{3}-[0-9]{4}");

    private static final String TAMANHO_INVALIDO = "lista de compras rejeitada: a lista deve ter de 1 a 20 itens";

    private static final String LISTA_ILEGIVEL = "lista de compras rejeitada: não foi possível ler a lista";

    private static final String SKU_FORA_DO_FORMATO = "lista de compras rejeitada: SKU fora do formato exigido";

    private static final String QUANTIDADE_INVALIDA = "lista de compras rejeitada: quantidade fora do intervalo de 1 a 999";

    private final String compradorId;
    private final Map<String, Integer> itens;

    private ListaDeCompras(String compradorId, Map<String, Integer> itens) {
        this.compradorId = compradorId;
        this.itens = itens;
    }

    /**
     * Valida a lista pela RN-02. O mapa recebido não é confiável: ele é copiado primeiro, e a
     * validação e a lista guardada usam só a cópia, então o que foi validado é exatamente o que foi
     * guardado. A {@link EntradaInvalidaException} traz um motivo genérico, que nunca repete o SKU
     * nem o comprador.
     */
    static ListaDeCompras validada(String compradorId, Map<String, Integer> itens) {
        Map<String, Integer> copia = copiar(itens);
        validar(copia);
        return new ListaDeCompras(compradorId, copia);
    }

    /**
     * Lê o mapa recebido uma única vez, só pelo {@code entrySet}: nunca consulta {@code size()},
     * {@code get} nem {@code containsKey}, e lê cada chave e quantidade uma vez só. Para no 21º
     * item, que já basta para rejeitar. Qualquer falha do mapa durante a leitura vira rejeição.
     */
    private static Map<String, Integer> copiar(Map<String, Integer> itens) {
        if (itens == null) {
            throw new EntradaInvalidaException(TAMANHO_INVALIDO);
        }
        Map<String, Integer> copia = new LinkedHashMap<>();
        int lidos = 0;
        try {
            Iterator<Map.Entry<String, Integer>> leitura = itens.entrySet().iterator();
            while (lidos <= MAXIMO_DE_ITENS && leitura.hasNext()) {
                Map.Entry<String, Integer> item = leitura.next();
                copia.put(item.getKey(), item.getValue());
                lidos++;
            }
        } catch (RuntimeException falhaDoMapa) {
            throw new EntradaInvalidaException(LISTA_ILEGIVEL);
        }
        if (lidos > MAXIMO_DE_ITENS) {
            throw new EntradaInvalidaException(TAMANHO_INVALIDO);
        }
        return copia;
    }

    /** Tamanho, SKU e quantidade, conferidos na cópia. */
    private static void validar(Map<String, Integer> copia) {
        if (copia.size() < MINIMO_DE_ITENS) {
            throw new EntradaInvalidaException(TAMANHO_INVALIDO);
        }
        for (Map.Entry<String, Integer> item : copia.entrySet()) {
            if (!skuValido(item.getKey())) {
                throw new EntradaInvalidaException(SKU_FORA_DO_FORMATO);
            }
            if (!quantidadeValida(item.getValue())) {
                throw new EntradaInvalidaException(QUANTIDADE_INVALIDA);
            }
        }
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

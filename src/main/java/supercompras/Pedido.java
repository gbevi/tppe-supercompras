package supercompras;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Pedido de um comprador numa rodada. Imutável (RN-12): a classe é final, os campos são finais
 * e os mapas são copiados na construção e devolvidos como não modificáveis.
 *
 * <p>A cópia usa {@code new LinkedHashMap<>(...)} e não {@code Map.copyOf}, porque um pedido
 * lido do banco pode ter valor nulo num item, e {@code Map.copyOf} rejeita nulos.
 */
public final class Pedido {
    private final String id;
    private final String compradorId;
    private final String mercado;
    private final String protocolo;
    private final Map<String, Integer> itens;
    private final Map<String, BigDecimal> valoresPorSku;
    private final BigDecimal subtotal;
    private final BigDecimal frete;
    private final BigDecimal total;

    public Pedido(String id, String compradorId, String mercado, String protocolo,
                  Map<String, Integer> itens, Map<String, BigDecimal> valoresPorSku,
                  BigDecimal subtotal, BigDecimal frete, BigDecimal total) {
        this.id = id;
        this.compradorId = compradorId;
        this.mercado = mercado;
        this.protocolo = protocolo;
        this.itens = copiaNaoModificavel(itens, "itens");
        this.valoresPorSku = copiaNaoModificavel(valoresPorSku, "valoresPorSku");
        this.subtotal = subtotal;
        this.frete = frete;
        this.total = total;
    }

    public String getId() { return id; }
    public String getCompradorId() { return compradorId; }
    public String getMercado() { return mercado; }
    public String getProtocolo() { return protocolo; }
    public Map<String, Integer> getItens() { return itens; }
    public Map<String, BigDecimal> getValoresPorSku() { return valoresPorSku; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getFrete() { return frete; }
    public BigDecimal getTotal() { return total; }

    // cópia defensiva: quem passou o mapa não consegue mais alterar o pedido, e quem lê não altera a cópia
    private static <V> Map<String, V> copiaNaoModificavel(Map<String, V> mapa, String nome) {
        return Collections.unmodifiableMap(new LinkedHashMap<>(Objects.requireNonNull(mapa, nome)));
    }
}

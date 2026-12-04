package supercompras;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resultado de uma rodada fechada. A classe e os campos são finais e a lista de pedidos é
 * copiada na construção e devolvida como não modificável (RN-12).
 *
 * <p>Aqui {@code List.copyOf} serve: o sistema nunca põe pedido nulo na lista, e se puser é
 * defeito interno, que deve falhar cedo ({@code NullPointerException}).
 */
public final class ResultadoRodada {
    private final String mercadoVencedor;
    private final String protocolo;
    private final BigDecimal totalLote;
    private final List<Pedido> pedidos;

    public ResultadoRodada(String mercadoVencedor, String protocolo, BigDecimal totalLote,
                           List<Pedido> pedidos) {
        this.mercadoVencedor = mercadoVencedor;
        this.protocolo = protocolo;
        this.totalLote = totalLote;
        this.pedidos = List.copyOf(pedidos);
    }

    public String getMercadoVencedor() { return mercadoVencedor; }
    public String getProtocolo() { return protocolo; }
    public BigDecimal getTotalLote() { return totalLote; }
    public List<Pedido> getPedidos() { return pedidos; }
}

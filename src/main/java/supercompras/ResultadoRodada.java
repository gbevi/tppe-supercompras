package supercompras;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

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
        this.pedidos = Collections.unmodifiableList(pedidos);
    }

    public String getMercadoVencedor() { return mercadoVencedor; }
    public String getProtocolo() { return protocolo; }
    public BigDecimal getTotalLote() { return totalLote; }
    public List<Pedido> getPedidos() { return pedidos; }
}

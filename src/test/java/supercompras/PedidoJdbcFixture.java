package supercompras;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

final class PedidoJdbcFixture {

    private static final AtomicInteger SEQUENCIA = new AtomicInteger();

    private PedidoJdbcFixture() {
    }

    static Connection novaConexaoH2() throws SQLException {
        String banco = "m7_" + SEQUENCIA.incrementAndGet();
        return DriverManager.getConnection("jdbc:h2:mem:" + banco + ";DB_CLOSE_DELAY=-1");
    }

    static Pedido pedido(String id, String compradorId) {
        return pedido(id, compradorId, "Mercado Bom");
    }

    static Pedido pedido(String id, String compradorId, String mercado) {
        Map<String, Integer> itens = new LinkedHashMap<>();
        itens.put("LEI-0001", 2);
        Map<String, BigDecimal> valores = new LinkedHashMap<>();
        valores.put("LEI-0001", new BigDecimal("10.00"));
        return pedido(id, compradorId, mercado, itens, valores);
    }

    static Pedido pedido(String id,
                         String compradorId,
                         String mercado,
                         Map<String, Integer> itens,
                         Map<String, BigDecimal> valores) {
        BigDecimal subtotal = BigDecimal.ZERO.setScale(2);
        for (BigDecimal valor : valores.values()) {
            subtotal = subtotal.add(valor);
        }
        BigDecimal frete = new BigDecimal("2.00");
        Pedido pedido = new Pedido();
        pedido.setId(id);
        pedido.setCompradorId(compradorId);
        pedido.setMercado(mercado);
        pedido.setProtocolo("PROTO-1");
        pedido.setItens(new LinkedHashMap<>(itens));
        pedido.setValoresPorSku(new LinkedHashMap<>(valores));
        pedido.setSubtotal(subtotal);
        pedido.setFrete(frete);
        pedido.setTotal(subtotal.add(frete));
        return pedido;
    }

    static int contarLinhas(Connection conexao, String tabela) throws SQLException {
        try (var statement = conexao.createStatement();
             var resultSet = statement.executeQuery("SELECT COUNT(*) FROM " + tabela)) {
            resultSet.next();
            return resultSet.getInt(1);
        }
    }
}

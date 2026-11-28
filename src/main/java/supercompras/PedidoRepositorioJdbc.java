package supercompras;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class PedidoRepositorioJdbc implements PedidoRepositorio {

    private static final String DDL_PEDIDO =
            "CREATE TABLE IF NOT EXISTS pedido (id VARCHAR(200) PRIMARY KEY, comprador_id VARCHAR(100), "
            + "mercado VARCHAR(200), protocolo VARCHAR(200), subtotal DECIMAL(19,2), frete DECIMAL(19,2), "
            + "total DECIMAL(19,2))";

    private static final String DDL_PEDIDO_ITEM =
            "CREATE TABLE IF NOT EXISTS pedido_item (pedido_id VARCHAR(200), sku VARCHAR(20), "
            + "quantidade INT, valor DECIMAL(19,2))";

    private static final String INSERIR_PEDIDO =
            "INSERT INTO pedido (id, comprador_id, mercado, protocolo, subtotal, frete, total) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?)";

    private static final String INSERIR_PEDIDO_ITEM =
            "INSERT INTO pedido_item (pedido_id, sku, quantidade, valor) VALUES (?, ?, ?, ?)";

    private static final String SELECIONAR_PEDIDOS_DO_COMPRADOR =
            "SELECT id, comprador_id, mercado, protocolo, subtotal, frete, total "
            + "FROM pedido WHERE comprador_id = ?";

    private static final String SELECIONAR_ITENS_DO_PEDIDO =
            "SELECT sku, quantidade, valor FROM pedido_item WHERE pedido_id = ?";

    private final Connection conexao;

    public PedidoRepositorioJdbc(Connection conexao) {
        this.conexao = conexao;
        try {
            criarEsquema();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public void salvar(Pedido pedido) {
        try {
            inserirPedido(pedido);
            inserirItens(pedido);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public List<Pedido> buscarPorComprador(String compradorId) {
        List<Pedido> pedidos = new ArrayList<>();
        try {
            try (PreparedStatement comando = conexao.prepareStatement(SELECIONAR_PEDIDOS_DO_COMPRADOR)) {
                comando.setString(1, compradorId);
                try (ResultSet linhas = comando.executeQuery()) {
                    while (linhas.next()) {
                        pedidos.add(mapearPedido(linhas));
                    }
                }
            }
            for (Pedido pedido : pedidos) {
                carregarItens(pedido);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return pedidos;
    }

    private void criarEsquema() throws SQLException {
        try (Statement statement = conexao.createStatement()) {
            statement.execute(DDL_PEDIDO);
            statement.execute(DDL_PEDIDO_ITEM);
        }
    }

    private void inserirPedido(Pedido pedido) throws SQLException {
        try (PreparedStatement comando = conexao.prepareStatement(INSERIR_PEDIDO)) {
            comando.setString(1, pedido.getId());
            comando.setString(2, pedido.getCompradorId());
            comando.setString(3, pedido.getMercado());
            comando.setString(4, pedido.getProtocolo());
            comando.setBigDecimal(5, pedido.getSubtotal());
            comando.setBigDecimal(6, pedido.getFrete());
            comando.setBigDecimal(7, pedido.getTotal());
            comando.executeUpdate();
        }
    }

    private void inserirItens(Pedido pedido) throws SQLException {
        try (PreparedStatement comando = conexao.prepareStatement(INSERIR_PEDIDO_ITEM)) {
            for (Map.Entry<String, Integer> item : pedido.getItens().entrySet()) {
                comando.setString(1, pedido.getId());
                comando.setString(2, item.getKey());
                comando.setInt(3, item.getValue());
                comando.setBigDecimal(4, pedido.getValoresPorSku().get(item.getKey()));
                comando.executeUpdate();
            }
        }
    }

    private Pedido mapearPedido(ResultSet linha) throws SQLException {
        Pedido pedido = new Pedido();
        pedido.setId(linha.getString("id"));
        pedido.setCompradorId(linha.getString("comprador_id"));
        pedido.setMercado(linha.getString("mercado"));
        pedido.setProtocolo(linha.getString("protocolo"));
        pedido.setSubtotal(linha.getBigDecimal("subtotal"));
        pedido.setFrete(linha.getBigDecimal("frete"));
        pedido.setTotal(linha.getBigDecimal("total"));
        return pedido;
    }

    private void carregarItens(Pedido pedido) throws SQLException {
        try (PreparedStatement comando = conexao.prepareStatement(SELECIONAR_ITENS_DO_PEDIDO)) {
            comando.setString(1, pedido.getId());
            try (ResultSet linhas = comando.executeQuery()) {
                while (linhas.next()) {
                    pedido.getItens().put(linhas.getString("sku"), linhas.getInt("quantidade"));
                    pedido.getValoresPorSku().put(linhas.getString("sku"), linhas.getBigDecimal("valor"));
                }
            }
        }
    }
}

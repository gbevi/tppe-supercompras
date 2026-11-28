package supercompras;

import java.sql.Connection;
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
            "INSERT INTO pedido VALUES ('%s', '%s', '%s', '%s', %s, %s, %s)";

    private static final String INSERIR_PEDIDO_ITEM =
            "INSERT INTO pedido_item VALUES ('%s', '%s', %s, %s)";

    private static final String SELECIONAR_PEDIDOS_DO_COMPRADOR =
            "SELECT * FROM pedido WHERE comprador_id = '%s'";

    private static final String SELECIONAR_ITENS_DO_PEDIDO =
            "SELECT * FROM pedido_item WHERE pedido_id = '%s'";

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
            Statement statement = conexao.createStatement();
            inserirPedido(statement, pedido);
            inserirItens(statement, pedido);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public List<Pedido> buscarPorComprador(String compradorId) {
        List<Pedido> pedidos = new ArrayList<>();
        try {
            Statement statement = conexao.createStatement();
            ResultSet linhas = statement.executeQuery(
                    String.format(SELECIONAR_PEDIDOS_DO_COMPRADOR, compradorId));
            while (linhas.next()) {
                Pedido pedido = mapearPedido(linhas);
                carregarItens(pedido);
                pedidos.add(pedido);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return pedidos;
    }

    private void criarEsquema() throws SQLException {
        Statement statement = conexao.createStatement();
        statement.execute(DDL_PEDIDO);
        statement.execute(DDL_PEDIDO_ITEM);
    }

    private void inserirPedido(Statement statement, Pedido pedido) throws SQLException {
        statement.executeUpdate(String.format(INSERIR_PEDIDO,
                pedido.getId(),
                pedido.getCompradorId(),
                pedido.getMercado(),
                pedido.getProtocolo(),
                pedido.getSubtotal(),
                pedido.getFrete(),
                pedido.getTotal()));
    }

    private void inserirItens(Statement statement, Pedido pedido) throws SQLException {
        for (Map.Entry<String, Integer> item : pedido.getItens().entrySet()) {
            statement.executeUpdate(String.format(INSERIR_PEDIDO_ITEM,
                    pedido.getId(),
                    item.getKey(),
                    item.getValue(),
                    pedido.getValoresPorSku().get(item.getKey())));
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
        Statement statement = conexao.createStatement();
        ResultSet linhas = statement.executeQuery(
                String.format(SELECIONAR_ITENS_DO_PEDIDO, pedido.getId()));
        while (linhas.next()) {
            pedido.getItens().put(linhas.getString("sku"), linhas.getInt("quantidade"));
            pedido.getValoresPorSku().put(linhas.getString("sku"), linhas.getBigDecimal("valor"));
        }
    }
}

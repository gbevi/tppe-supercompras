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
            Statement s = conexao.createStatement();
            s.execute(DDL_PEDIDO);
            s.execute(DDL_PEDIDO_ITEM);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public void salvar(Pedido p) {
        try {
            Statement s = conexao.createStatement();
            s.executeUpdate(String.format(INSERIR_PEDIDO, p.getId(), p.getCompradorId(), p.getMercado(),
                    p.getProtocolo(), p.getSubtotal(), p.getFrete(), p.getTotal()));
            for (Map.Entry<String, Integer> e : p.getItens().entrySet()) {
                s.executeUpdate(String.format(INSERIR_PEDIDO_ITEM, p.getId(), e.getKey(), e.getValue(),
                        p.getValoresPorSku().get(e.getKey())));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public List<Pedido> buscarPorComprador(String compradorId) {
        List<Pedido> r = new ArrayList<>();
        try {
            Statement s = conexao.createStatement();
            ResultSet rs = s.executeQuery(String.format(SELECIONAR_PEDIDOS_DO_COMPRADOR, compradorId));
            while (rs.next()) {
                Pedido p = new Pedido();
                p.setId(rs.getString("id"));
                p.setCompradorId(rs.getString("comprador_id"));
                p.setMercado(rs.getString("mercado"));
                p.setProtocolo(rs.getString("protocolo"));
                p.setSubtotal(rs.getBigDecimal("subtotal"));
                p.setFrete(rs.getBigDecimal("frete"));
                p.setTotal(rs.getBigDecimal("total"));
                Statement s2 = conexao.createStatement();
                ResultSet ri = s2.executeQuery(String.format(SELECIONAR_ITENS_DO_PEDIDO, p.getId()));
                while (ri.next()) {
                    p.getItens().put(ri.getString("sku"), ri.getInt("quantidade"));
                    p.getValoresPorSku().put(ri.getString("sku"), ri.getBigDecimal("valor"));
                }
                r.add(p);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return r;
    }
}

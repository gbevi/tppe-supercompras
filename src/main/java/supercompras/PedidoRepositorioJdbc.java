package supercompras;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class PedidoRepositorioJdbc implements PedidoRepositorio {

    private static final String DDL_PEDIDO =
            "CREATE TABLE IF NOT EXISTS pedido (id VARCHAR PRIMARY KEY, comprador_id VARCHAR, "
            + "mercado VARCHAR, protocolo VARCHAR, subtotal DECIMAL(19,2), frete DECIMAL(19,2), "
            + "total DECIMAL(19,2))";

    private static final String DDL_PEDIDO_ITEM =
            "CREATE TABLE IF NOT EXISTS pedido_item (pedido_id VARCHAR, sku VARCHAR, "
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

    private static final Logger LOGGER = Logger.getLogger(PedidoRepositorioJdbc.class.getName());

    private static final Pattern COMPRADOR_ID = Pattern.compile("[a-z0-9][a-z0-9_.-]{2,29}");

    private static final String BUSCA_REJEITADA =
            "busca de pedidos rejeitada: identificador de comprador fora do formato exigido";

    private static final String FALHA_AO_CRIAR_ESQUEMA = "falha ao criar o esquema de pedidos";

    private static final String FALHA_AO_GRAVAR_PEDIDO = "falha ao gravar o pedido";

    private static final String FALHA_AO_BUSCAR_PEDIDOS = "falha ao buscar os pedidos do comprador";

    private final Connection conexao;

    public PedidoRepositorioJdbc(Connection conexao) {
        this.conexao = Objects.requireNonNull(conexao, "conexao");
        try {
            criarEsquema();
        } catch (SQLException falha) {
            throw new PersistenciaException(FALHA_AO_CRIAR_ESQUEMA, falha);
        }
    }

    public void salvar(Pedido pedido) {
        Objects.requireNonNull(pedido, "pedido");
        try {
            boolean autoCommitOriginal = conexao.getAutoCommit();
            conexao.setAutoCommit(false);
            try {
                gravarEmTransacao(pedido);
            } finally {
                conexao.setAutoCommit(autoCommitOriginal);
            }
        } catch (SQLException falha) {
            throw new PersistenciaException(FALHA_AO_GRAVAR_PEDIDO, falha);
        }
    }

    private void gravarEmTransacao(Pedido pedido) throws SQLException {
        try {
            inserirPedido(pedido);
            inserirItens(pedido);
            conexao.commit();
        } catch (SQLException | RuntimeException falha) {
            desfazer(falha);
            throw falha;
        }
    }

    private void desfazer(Throwable falha) {
        try {
            conexao.rollback();
        } catch (SQLException erroAoDesfazer) {
            falha.addSuppressed(erroAoDesfazer);
        }
    }

    public List<Pedido> buscarPorComprador(String compradorId) {
        if (!identificadorNoFormatoExigido(compradorId)) {
            LOGGER.warning(BUSCA_REJEITADA);
            return List.of();
        }
        List<Pedido> pedidosSemItens = new ArrayList<>();
        List<Pedido> pedidos = new ArrayList<>();
        try {
            try (PreparedStatement comando = conexao.prepareStatement(SELECIONAR_PEDIDOS_DO_COMPRADOR)) {
                comando.setString(1, compradorId);
                try (ResultSet linhas = comando.executeQuery()) {
                    while (linhas.next()) {
                        pedidosSemItens.add(mapearPedido(linhas));
                    }
                }
            }
            for (Pedido pedido : pedidosSemItens) {
                pedidos.add(carregarItens(pedido));
            }
        } catch (SQLException falha) {
            throw new PersistenciaException(FALHA_AO_BUSCAR_PEDIDOS, falha);
        }
        return List.copyOf(pedidos);
    }

    private static boolean identificadorNoFormatoExigido(String compradorId) {
        return compradorId != null && COMPRADOR_ID.matcher(compradorId).matches();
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
        return new Pedido(
                linha.getString("id"),
                linha.getString("comprador_id"),
                linha.getString("mercado"),
                linha.getString("protocolo"),
                Map.of(),
                Map.of(),
                linha.getBigDecimal("subtotal"),
                linha.getBigDecimal("frete"),
                linha.getBigDecimal("total"));
    }

    private Pedido carregarItens(Pedido pedido) throws SQLException {
        Map<String, Integer> itens = new LinkedHashMap<>();
        Map<String, BigDecimal> valores = new LinkedHashMap<>();
        try (PreparedStatement comando = conexao.prepareStatement(SELECIONAR_ITENS_DO_PEDIDO)) {
            comando.setString(1, pedido.getId());
            try (ResultSet linhas = comando.executeQuery()) {
                while (linhas.next()) {
                    String sku = linhas.getString("sku");
                    itens.put(sku, linhas.getInt("quantidade"));
                    valores.put(sku, linhas.getBigDecimal("valor"));
                }
            }
        }
        return new Pedido(pedido.getId(), pedido.getCompradorId(), pedido.getMercado(),
                pedido.getProtocolo(), Collections.unmodifiableMap(itens),
                Collections.unmodifiableMap(valores), pedido.getSubtotal(), pedido.getFrete(),
                pedido.getTotal());
    }
}

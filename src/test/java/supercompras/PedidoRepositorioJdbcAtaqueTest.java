package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class PedidoRepositorioJdbcAtaqueTest {

    private Connection conexao;
    private ConexaoEspia espia;

    @Before
    public void abrirConexao() throws SQLException {
        conexao = PedidoJdbcFixture.novaConexaoH2();
        espia = ConexaoEspia.espiar(conexao);
    }

    @After
    public void fecharConexao() throws SQLException {
        conexao.close();
    }

    @Test
    public void falhaNoPrimeiroExecuteUpdateDesfazTudoESoltaTodosOsRecursos() throws SQLException {
        conexao.setAutoCommit(true);
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());
        espia.falharNoExecuteUpdate(1);

        assertThrows(PersistenciaException.class,
                () -> repositorio.salvar(pedidoComTresItens()));

        assertEquals(0, espia.statementsVazados());
        assertEquals(0, espia.resultSetsVazados());
        assertEquals(1, espia.rollbacks());
        assertEquals(0, espia.commits());
        assertTrue(conexao.getAutoCommit());
        assertEquals(0, PedidoJdbcFixture.contarLinhas(conexao, "pedido"));
        assertEquals(0, PedidoJdbcFixture.contarLinhas(conexao, "pedido_item"));
    }

    @Test
    public void falhaNoMeioDosItensDesfazOPedidoInteiro() throws SQLException {
        conexao.setAutoCommit(true);
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());
        espia.falharNoExecuteUpdate(3);

        assertThrows(PersistenciaException.class,
                () -> repositorio.salvar(pedidoComTresItens()));

        assertEquals(0, espia.statementsVazados());
        assertEquals(0, espia.resultSetsVazados());
        assertEquals(1, espia.rollbacks());
        assertEquals(0, espia.commits());
        assertTrue(conexao.getAutoCommit());
        assertEquals(0, PedidoJdbcFixture.contarLinhas(conexao, "pedido"));
        assertEquals(0, PedidoJdbcFixture.contarLinhas(conexao, "pedido_item"));
    }

    @Test
    public void falhaNoUltimoItemDesfazOPedidoInteiro() throws SQLException {
        conexao.setAutoCommit(true);
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());
        espia.falharNoExecuteUpdate(4);

        assertThrows(PersistenciaException.class,
                () -> repositorio.salvar(pedidoComTresItens()));

        assertEquals(1, espia.rollbacks());
        assertEquals(0, PedidoJdbcFixture.contarLinhas(conexao, "pedido"));
        assertEquals(0, PedidoJdbcFixture.contarLinhas(conexao, "pedido_item"));
    }

    @Test
    public void falhaInjetadaRestauraAutocommitQueEstavaDesligado() throws SQLException {
        conexao.setAutoCommit(false);
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());
        espia.falharNoExecuteUpdate(2);

        assertThrows(PersistenciaException.class,
                () -> repositorio.salvar(pedidoComTresItens()));

        assertFalse(conexao.getAutoCommit());
    }

    @Test
    public void falhaInjetadaNaoFechaAConexaoDoChamador() {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());
        espia.falharNoExecuteUpdate(1);

        assertThrows(PersistenciaException.class,
                () -> repositorio.salvar(pedidoComTresItens()));

        assertFalse(espia.conexaoFechada());
    }

    @Test
    public void falhaInjetadaChegaComoCausaDaPersistenciaException() {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());
        espia.falharNoExecuteUpdate(1);

        PersistenciaException falha = assertThrows(PersistenciaException.class,
                () -> repositorio.salvar(pedidoComTresItens()));

        assertTrue(falha.getCause() instanceof SQLException);
        assertEquals("08006", ((SQLException) falha.getCause()).getSQLState());
    }

    @Test
    public void injecaoNaBuscaNaoVazaPedidoDeOutroComprador() {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);
        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));
        repositorio.salvar(PedidoJdbcFixture.pedido("P-2", "bruno"));

        List<String> ataques = List.of(
                "' OR '1'='1",
                "' OR 1=1 --",
                "ana' OR 'x'='x",
                "ana'; DROP TABLE pedido; --",
                "ana' UNION SELECT * FROM pedido --",
                "%",
                "_");

        for (String ataque : ataques) {
            assertEquals(List.of(), repositorio.buscarPorComprador(ataque));
        }
    }

    @Test
    public void injecaoNaBuscaNaoDerrubaNemAlteraOBanco() throws SQLException {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);
        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));

        repositorio.buscarPorComprador("ana'; DROP TABLE pedido_item; --");

        assertEquals(1, PedidoJdbcFixture.contarLinhas(conexao, "pedido"));
        assertEquals(1, PedidoJdbcFixture.contarLinhas(conexao, "pedido_item"));
        assertEquals(1, repositorio.buscarPorComprador("ana").size());
    }

    @Test
    public void logDaRejeicaoNaoRepeteAEntradaBrutaNemQuebraLinha() {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);
        String ataque = "ana\nWARNING: pedido aprovado por ataque";
        List<LogRecord> registros = capturarLogs();

        repositorio.buscarPorComprador(ataque);

        assertEquals(1, registros.size());
        LogRecord registro = registros.get(0);
        assertTrue(registro.getLevel().intValue() >= Level.WARNING.intValue());
        assertFalse(registro.getMessage().contains(ataque));
        assertFalse(registro.getMessage().contains("pedido aprovado por ataque"));
        assertFalse(registro.getMessage().contains("\n"));
    }

    @Test
    public void conexaoNulaNoConstrutorFalhaNaHora() {
        assertThrows(NullPointerException.class, () -> new PedidoRepositorioJdbc(null));
    }

    @Test
    public void pedidoNuloFalhaNaHoraSemTocarNoBanco() throws SQLException {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());
        int statementsDepoisDoConstrutor = espia.statementsAbertos();

        assertThrows(NullPointerException.class, () -> repositorio.salvar(null));

        assertEquals(statementsDepoisDoConstrutor, espia.statementsAbertos());
        assertEquals(0, PedidoJdbcFixture.contarLinhas(conexao, "pedido"));
    }

    @Test
    public void listaDevolvidaPelaBuscaNaoPodeSerAlterada() {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);
        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));

        List<Pedido> pedidos = repositorio.buscarPorComprador("ana");

        assertThrows(UnsupportedOperationException.class, () -> pedidos.add(PedidoJdbcFixture.pedido("P-2", "ana")));
    }

    @Test
    public void itensDoPedidoLidoDoBancoNaoPodemSerAlterados() {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);
        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));

        Pedido lido = repositorio.buscarPorComprador("ana").get(0);

        assertThrows(UnsupportedOperationException.class, () -> lido.getItens().put("XXX-9999", 1));
        assertThrows(UnsupportedOperationException.class,
                () -> lido.getValoresPorSku().put("XXX-9999", BigDecimal.ONE));
        assertThrows(UnsupportedOperationException.class, () -> lido.getItens().clear());
    }

    @Test
    public void pedidoSemItensDevolveMapasImutaveis() throws SQLException {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);
        Pedido semItens = PedidoJdbcFixture.pedido("P-1", "ana", "Mercado Bom",
                new LinkedHashMap<>(), new LinkedHashMap<>());
        repositorio.salvar(semItens);

        Pedido lido = repositorio.buscarPorComprador("ana").get(0);

        assertTrue(lido.getItens().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> lido.getItens().put("XXX-9999", 1));
    }

    @Test
    public void itemGravadoComValorNuloNaoQuebraALeitura() throws SQLException {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);
        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));
        try (Statement statement = conexao.createStatement()) {
            statement.executeUpdate(
                    "INSERT INTO pedido_item VALUES ('P-1', 'CAF-0042', 1, NULL)");
        }

        Pedido lido = repositorio.buscarPorComprador("ana").get(0);

        assertEquals(2, lido.getItens().size());
        assertTrue(lido.getValoresPorSku().containsKey("CAF-0042"));
    }

    @Test
    public void mercadoHostilComNomeEProtocoloEnormesNaoDerrubaAGravacao() {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);
        String enorme = "M".repeat(5000);
        Pedido modelo = PedidoJdbcFixture.pedido(enorme + "-ana", "ana", enorme);
        Pedido pedido = new Pedido(modelo.getId(), "ana", enorme, enorme, modelo.getItens(),
                modelo.getValoresPorSku(), modelo.getSubtotal(), modelo.getFrete(), modelo.getTotal());

        repositorio.salvar(pedido);

        Pedido lido = repositorio.buscarPorComprador("ana").get(0);
        assertEquals(enorme, lido.getMercado());
        assertEquals(enorme, lido.getProtocolo());
    }

    @Test
    public void falhaQueNaoEhSqlTambemDesfazATransacao() throws SQLException {
        conexao.setAutoCommit(true);
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);

        assertThrows(RuntimeException.class,
                () -> repositorio.salvar(pedidoComMapaQueExplodeNoMeio()));

        assertEquals(0, PedidoJdbcFixture.contarLinhas(conexao, "pedido"));
        assertEquals(0, PedidoJdbcFixture.contarLinhas(conexao, "pedido_item"));
    }

    @Test
    public void falhaQueNaoEhSqlRestauraOAutocommit() throws SQLException {
        conexao.setAutoCommit(false);
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);

        assertThrows(RuntimeException.class,
                () -> repositorio.salvar(pedidoComMapaQueExplodeNoMeio()));

        assertFalse(conexao.getAutoCommit());
    }

    private static Pedido pedidoComMapaQueExplodeNoMeio() {
        Map<String, Integer> itens = new LinkedHashMap<>();
        itens.put("LEI-0001", 2);
        itens.put("CAF-0042", 1);
        Map<String, BigDecimal> valores = new LinkedHashMap<>();
        valores.put("LEI-0001", new BigDecimal("10.00"));
        valores.put("CAF-0042", new BigDecimal("20.00"));
        Pedido modelo = PedidoJdbcFixture.pedido("P-1", "ana", "Mercado Bom", itens, valores);
        Map<String, Integer> explosivo = new LinkedHashMap<>() {
            @Override
            public Set<Map.Entry<String, Integer>> entrySet() {
                return new AbstractSet<>() {
                    @Override
                    public Iterator<Map.Entry<String, Integer>> iterator() {
                        Iterator<Map.Entry<String, Integer>> original = itens.entrySet().iterator();
                        return new Iterator<>() {
                            private int entregues;

                            @Override
                            public boolean hasNext() {
                                return original.hasNext();
                            }

                            @Override
                            public Map.Entry<String, Integer> next() {
                                if (entregues++ == 1) {
                                    throw new IllegalStateException("mapa hostil");
                                }
                                return original.next();
                            }
                        };
                    }

                    @Override
                    public int size() {
                        return itens.size();
                    }
                };
            }
        };
        return new Pedido(modelo.getId(), "ana", "Mercado Bom", modelo.getProtocolo(), explosivo,
                modelo.getValoresPorSku(), modelo.getSubtotal(), modelo.getFrete(), modelo.getTotal());
    }

    private List<LogRecord> capturarLogs() {
        List<LogRecord> registros = new ArrayList<>();
        Logger logger = Logger.getLogger(PedidoRepositorioJdbc.class.getName());
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord registro) {
                registros.add(registro);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        return registros;
    }

    private static Pedido pedidoComTresItens() {
        Map<String, Integer> itens = new LinkedHashMap<>();
        itens.put("LEI-0001", 2);
        itens.put("CAF-0042", 1);
        itens.put("ARR-0007", 5);
        Map<String, BigDecimal> valores = new LinkedHashMap<>();
        valores.put("LEI-0001", new BigDecimal("10.00"));
        valores.put("CAF-0042", new BigDecimal("20.00"));
        valores.put("ARR-0007", new BigDecimal("30.00"));
        return PedidoJdbcFixture.pedido("P-1", "ana", "Mercado Bom", itens, valores);
    }
}

package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class PedidoRepositorioJdbcCaracterizacaoTest {

    private Connection conexao;

    @Before
    public void abrirConexao() throws SQLException {
        conexao = PedidoJdbcFixture.novaConexaoH2();
    }

    @After
    public void fecharConexao() throws SQLException {
        conexao.close();
    }

    @Test
    public void injecaoNoNomeDoMercadoDerrubaTabelaDeItens() throws SQLException {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);
        String payload = "x', 'PROTO-1', 10.00, 2.00, 12.00); DROP TABLE pedido_item;--";

        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana", payload));

        try {
            PedidoJdbcFixture.contarLinhas(conexao, "pedido_item");
            fail("o legado hoje perde a tabela pedido_item por injecao de SQL");
        } catch (SQLException esperado) {
            assertTrue(esperado.getMessage().contains("PEDIDO_ITEM"));
        }
    }

    @Test
    public void nomeDeMercadoComAspaSimplesPerdeOPedidoSilenciosamente() {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);

        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana", "Mercado \"O'Brien\""));

        assertEquals(List.of(), repositorio.buscarPorComprador("ana"));
    }

    @Test
    public void buscarPorCompradorComInjecaoDevolvePedidosDeTodos() {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);
        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));
        repositorio.salvar(PedidoJdbcFixture.pedido("P-2", "bruno"));

        List<Pedido> vazados = repositorio.buscarPorComprador("' OR '1'='1");

        assertEquals(2, vazados.size());
        assertEquals("ana", vazados.get(0).getCompradorId());
        assertEquals("bruno", vazados.get(1).getCompradorId());
    }

    @Test
    public void falhaDeSqlEhEngolidaEOChamadorNaoPercebe() throws SQLException {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);
        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));

        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));

        assertEquals(1, PedidoJdbcFixture.contarLinhas(conexao, "pedido"));
        assertEquals(1, PedidoJdbcFixture.contarLinhas(conexao, "pedido_item"));
    }

    @Test
    public void salvarNaoUsaTransacaoEDeixaPedidoSemTodosOsItens() throws SQLException {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);
        Map<String, Integer> itens = new LinkedHashMap<>();
        itens.put("LEI-0001", 2);
        itens.put("LE'-0002", 1);
        Map<String, BigDecimal> valores = new LinkedHashMap<>();
        valores.put("LEI-0001", new BigDecimal("10.00"));
        valores.put("LE'-0002", new BigDecimal("1.00"));

        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana", "Mercado Bom", itens, valores));

        assertEquals(1, PedidoJdbcFixture.contarLinhas(conexao, "pedido"));
        assertEquals(1, PedidoJdbcFixture.contarLinhas(conexao, "pedido_item"));
    }

    @Test
    public void recursosJdbcNuncaSaoFechados() {
        ConexaoEspia espia = ConexaoEspia.espiar(conexao);
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());

        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));
        repositorio.buscarPorComprador("ana");

        assertTrue(espia.statementsAbertos() > 0);
        assertEquals(0, espia.statementsFechados());
        assertTrue(espia.resultSetsAbertos() > 0);
        assertEquals(0, espia.resultSetsFechados());
    }

    @Test
    public void naoMexeNoAutocommitENaoFechaAConexao() {
        ConexaoEspia espia = ConexaoEspia.espiar(conexao);
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());

        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));

        assertEquals(List.of(), espia.autoCommitDefinido());
        assertEquals(0, espia.commits());
        assertEquals(0, espia.rollbacks());
        assertFalse(espia.conexaoFechada());
    }
}

package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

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
    public void falhaDeSqlEhEngolidaEOChamadorNaoPercebe() throws SQLException {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);
        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));

        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));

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

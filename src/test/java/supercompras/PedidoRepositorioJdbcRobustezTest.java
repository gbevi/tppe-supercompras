package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.sql.Connection;
import java.sql.SQLException;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class PedidoRepositorioJdbcRobustezTest {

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
    public void construtorFechaOsRecursosQueAbre() {
        new PedidoRepositorioJdbc(espia.conexao());

        assertEquals(0, espia.statementsVazados());
        assertEquals(0, espia.resultSetsVazados());
    }

    @Test
    public void salvarFechaTodosOsRecursosJdbc() {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());

        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));

        assertEquals(0, espia.statementsVazados());
        assertEquals(0, espia.resultSetsVazados());
    }

    @Test
    public void buscarFechaTodosOsRecursosJdbc() {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());
        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));

        repositorio.buscarPorComprador("ana");

        assertEquals(0, espia.statementsVazados());
        assertEquals(0, espia.resultSetsVazados());
    }

    @Test
    public void nuncaFechaAConexaoQueRecebeu() {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());

        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));
        repositorio.buscarPorComprador("ana");

        assertFalse(espia.conexaoFechada());
    }
}

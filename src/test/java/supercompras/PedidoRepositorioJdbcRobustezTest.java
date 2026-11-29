package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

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
    public void falhaAoGravarUmItemDesfazOPedidoInteiro() throws SQLException {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());
        espia.falharNoExecuteUpdate(2);

        assertThrows(PersistenciaException.class,
                () -> repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana")));

        assertEquals(0, PedidoJdbcFixture.contarLinhas(conexao, "pedido"));
        assertEquals(0, PedidoJdbcFixture.contarLinhas(conexao, "pedido_item"));
    }

    @Test
    public void falhaSqlViraPersistenciaExceptionComACausaOriginal() {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());
        espia.falharNoExecuteUpdate(1);

        PersistenciaException falha = assertThrows(PersistenciaException.class,
                () -> repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana")));

        assertTrue(falha.getCause() instanceof SQLException);
    }

    @Test
    public void idDuplicadoViraPersistenciaException() {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(conexao);
        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));

        assertThrows(PersistenciaException.class,
                () -> repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana")));
    }

    @Test
    public void autocommitVoltaAoValorOriginalQuandoEraTrue() throws SQLException {
        conexao.setAutoCommit(true);
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());

        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));

        assertTrue(conexao.getAutoCommit());
    }

    @Test
    public void autocommitVoltaAoValorOriginalQuandoEraFalse() throws SQLException {
        conexao.setAutoCommit(false);
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());

        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));

        assertFalse(conexao.getAutoCommit());
    }

    @Test
    public void autocommitVoltaAoValorOriginalMesmoQuandoSalvarFalha() throws SQLException {
        conexao.setAutoCommit(true);
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());
        espia.falharNoExecuteUpdate(1);

        assertThrows(PersistenciaException.class,
                () -> repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana")));

        assertTrue(conexao.getAutoCommit());
    }

    @Test
    public void segundoRepositorioNaMesmaConexaoNaoFalha() {
        new PedidoRepositorioJdbc(conexao);

        new PedidoRepositorioJdbc(conexao);
    }

    @Test
    public void identificadorForaDoFormatoNemChegaAoBanco() {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());
        int statementsDepoisDoConstrutor = espia.statementsAbertos();

        repositorio.buscarPorComprador("' OR '1'='1");

        assertEquals(statementsDepoisDoConstrutor, espia.statementsAbertos());
    }

    @Test
    public void nuncaFechaAConexaoQueRecebeu() {
        PedidoRepositorioJdbc repositorio = new PedidoRepositorioJdbc(espia.conexao());

        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));
        repositorio.buscarPorComprador("ana");

        assertFalse(espia.conexaoFechada());
    }
}

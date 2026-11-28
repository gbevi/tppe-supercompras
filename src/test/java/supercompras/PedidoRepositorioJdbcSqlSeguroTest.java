package supercompras;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class PedidoRepositorioJdbcSqlSeguroTest {

    private static final List<String> IDENTIFICADORES_INVALIDOS = Arrays.asList(
            null,
            "",
            "  ",
            "ab",
            "a234567890123456789012345678901",
            "ANA",
            "ana maria",
            "ana\nbruno",
            "jose'",
            "josé",
            "_ana",
            ".ana",
            "ana/bruno",
            "' OR '1'='1",
            "ana; DROP TABLE pedido;--");

    private Connection conexao;
    private PedidoRepositorioJdbc repositorio;

    @Before
    public void abrirConexao() throws SQLException {
        conexao = PedidoJdbcFixture.novaConexaoH2();
        repositorio = new PedidoRepositorioJdbc(conexao);
    }

    @After
    public void fecharConexao() throws SQLException {
        conexao.close();
    }

    @Test
    public void nomeDeMercadoComAspasEPontoEVirgulaVoltaIdentico() {
        String mercado = "Mercado \"O'Brien\"; DROP TABLE pedido; --";

        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana", mercado));

        List<Pedido> pedidos = repositorio.buscarPorComprador("ana");
        assertEquals(1, pedidos.size());
        assertEquals(mercado, pedidos.get(0).getMercado());
    }

    @Test
    public void comandoEmendadoNoNomeDoMercadoNaoEhExecutado() throws SQLException {
        String payload = "x', 'PROTO-1', 10.00, 2.00, 12.00); DROP TABLE pedido_item;--";

        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana", payload));

        assertEquals(1, PedidoJdbcFixture.contarLinhas(conexao, "pedido"));
        assertEquals(1, PedidoJdbcFixture.contarLinhas(conexao, "pedido_item"));
    }

    @Test
    public void buscarPorCompradorComInjecaoNaoDevolvePedidosDeOutros() {
        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));
        repositorio.salvar(PedidoJdbcFixture.pedido("P-2", "bruno"));

        assertEquals(List.of(), repositorio.buscarPorComprador("' OR '1'='1"));
    }

    @Test
    public void compradorIdForaDoFormatoDevolveListaVazia() {
        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));

        for (String invalido : IDENTIFICADORES_INVALIDOS) {
            assertEquals(List.of(), repositorio.buscarPorComprador(invalido));
        }
    }

    @Test
    public void buscaComIdInvalidoNaoAlteraOBanco() throws SQLException {
        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));
        int pedidosAntes = PedidoJdbcFixture.contarLinhas(conexao, "pedido");
        int itensAntes = PedidoJdbcFixture.contarLinhas(conexao, "pedido_item");

        for (String invalido : IDENTIFICADORES_INVALIDOS) {
            repositorio.buscarPorComprador(invalido);
        }

        assertEquals(pedidosAntes, PedidoJdbcFixture.contarLinhas(conexao, "pedido"));
        assertEquals(itensAntes, PedidoJdbcFixture.contarLinhas(conexao, "pedido_item"));
    }

    @Test
    public void compradorIdNosLimitesDoFormatoContinuaSendoAceito() {
        String trintaCaracteres = "a23456789012345678901234567890";
        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));
        repositorio.salvar(PedidoJdbcFixture.pedido("P-2", "9a.b-c_d"));
        repositorio.salvar(PedidoJdbcFixture.pedido("P-3", trintaCaracteres));

        assertEquals(1, repositorio.buscarPorComprador("ana").size());
        assertEquals(1, repositorio.buscarPorComprador("9a.b-c_d").size());
        assertEquals(1, repositorio.buscarPorComprador(trintaCaracteres).size());
    }

    @Test
    public void skuEQuantidadeVoltamComoForamGravados() {
        Map<String, Integer> itens = new LinkedHashMap<>();
        itens.put("LEI-0001", 2);
        itens.put("CAF-0042", 999);
        Map<String, BigDecimal> valores = new LinkedHashMap<>();
        valores.put("LEI-0001", new BigDecimal("10.00"));
        valores.put("CAF-0042", new BigDecimal("1234.56"));

        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana", "Mercado Bom", itens, valores));

        Pedido gravado = repositorio.buscarPorComprador("ana").get(0);
        assertEquals(itens, gravado.getItens());
        assertEquals(valores, gravado.getValoresPorSku());
    }

    @Test
    public void valoresMonetariosVoltamComEscalaDois() {
        repositorio.salvar(PedidoJdbcFixture.pedido("P-1", "ana"));

        Pedido gravado = repositorio.buscarPorComprador("ana").get(0);
        assertEquals(new BigDecimal("10.00"), gravado.getSubtotal());
        assertEquals(new BigDecimal("2.00"), gravado.getFrete());
        assertEquals(new BigDecimal("12.00"), gravado.getTotal());
    }
}

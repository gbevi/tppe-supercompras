package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

/**
 * Caracterização do legado: registra como {@link Pedido} e {@link ResultadoRodada} se comportam
 * HOJE, mesmo onde está errado. Estes testes serão invertidos ou removidos quando a RN-12
 * (objetos devolvidos imutáveis) for implementada.
 */
public class ObjetosDeResultadoCaracterizacaoTest {

    @Test
    public void pedidoTemSettersQueAlteramOObjetoDepoisDeCriado() {
        Pedido pedido = new Pedido();
        pedido.setId("P-1-ana");
        pedido.setCompradorId("ana");
        pedido.setTotal(new BigDecimal("10.00"));

        pedido.setCompradorId("bia");
        pedido.setTotal(new BigDecimal("0.01"));

        assertEquals("bia", pedido.getCompradorId());
        assertEquals(new BigDecimal("0.01"), pedido.getTotal());
    }

    @Test
    public void getItensEGetValoresPorSkuDevolvemOMapaInternoAlteravel() {
        Pedido pedido = new Pedido();

        pedido.getItens().put("LEI-0001", 2);
        pedido.getValoresPorSku().put("LEI-0001", new BigDecimal("10.00"));

        assertEquals(Integer.valueOf(2), pedido.getItens().get("LEI-0001"));
        assertEquals(new BigDecimal("10.00"), pedido.getValoresPorSku().get("LEI-0001"));
        assertSame(pedido.getItens(), pedido.getItens());
    }

    @Test
    public void alterarOMapaPassadoAoSetterAlteraOPedido() {
        Map<String, Integer> itens = new HashMap<>();
        itens.put("LEI-0001", 2);
        Pedido pedido = new Pedido();
        pedido.setItens(itens);

        itens.put("LEI-0001", 99);

        assertEquals(Integer.valueOf(99), pedido.getItens().get("LEI-0001"));
    }

    @Test
    public void resultadoRodadaTemCamposPublicosGravaveis() {
        ResultadoRodada resultado = new ResultadoRodada();

        resultado.mercadoVencedor = "Mercado X";
        resultado.protocolo = "P-1";
        resultado.totalLote = new BigDecimal("10.00");

        assertEquals("Mercado X", resultado.getMercadoVencedor());
        assertEquals("P-1", resultado.getProtocolo());
        assertEquals(new BigDecimal("10.00"), resultado.getTotalLote());
    }

    @Test
    public void getPedidosDevolveAListaInternaAlteravel() {
        ResultadoRodada resultado = new ResultadoRodada();

        resultado.getPedidos().add(new Pedido());

        assertEquals(1, resultado.getPedidos().size());
        assertTrue(resultado.getPedidos() == resultado.pedidos);
    }
}

package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/**
 * Caracterização do legado: registra como {@link Pedido} e {@link ResultadoRodada} se comportam
 * HOJE, mesmo onde está errado. Estes testes serão invertidos ou removidos quando a RN-12
 * (objetos devolvidos imutáveis, issue #38) for implementada.
 *
 * <p>Os testes sobre setters de {@code Pedido} e campos públicos de {@code ResultadoRodada} saíram
 * com a refatoração da issue #37 (Remove Setting Method, Encapsulate Field), que eliminou essa
 * estrutura. O que se vê pelos getters continua coberto aqui e em
 * {@link ResultadoDaRodadaCaracterizacaoTest}.
 */
public class ObjetosDeResultadoCaracterizacaoTest {

    @Test
    public void getItensEGetValoresPorSkuDevolvemOMapaInternoAlteravel() {
        Pedido pedido = pedidoCom(new HashMap<>(), new HashMap<>());

        pedido.getItens().put("LEI-0001", 2);
        pedido.getValoresPorSku().put("LEI-0001", new BigDecimal("10.00"));

        assertEquals(Integer.valueOf(2), pedido.getItens().get("LEI-0001"));
        assertEquals(new BigDecimal("10.00"), pedido.getValoresPorSku().get("LEI-0001"));
        assertSame(pedido.getItens(), pedido.getItens());
    }

    @Test
    public void alterarOMapaPassadoAoConstrutorAlteraOPedido() {
        Map<String, Integer> itens = new HashMap<>();
        itens.put("LEI-0001", 2);
        Pedido pedido = pedidoCom(itens, new HashMap<>());

        itens.put("LEI-0001", 99);

        assertEquals(Integer.valueOf(99), pedido.getItens().get("LEI-0001"));
    }

    @Test
    public void getPedidosDevolveAListaInternaAlteravel() {
        List<Pedido> pedidos = new ArrayList<>();
        ResultadoRodada resultado = new ResultadoRodada("Mercado X", "P-1", new BigDecimal("10.00"), pedidos);

        resultado.getPedidos().add(pedidoCom(new HashMap<>(), new HashMap<>()));

        assertEquals(1, resultado.getPedidos().size());
        assertSame(pedidos, resultado.getPedidos());
    }

    private static Pedido pedidoCom(Map<String, Integer> itens, Map<String, BigDecimal> valores) {
        return new Pedido("P-1-ana", "ana", "Mercado X", "P-1", itens, valores,
                new BigDecimal("10.00"), new BigDecimal("0.00"), new BigDecimal("10.00"));
    }
}

package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

/**
 * Testes originalmente criados para caracterizar o resultado da rodada
 * e proteger a refatoração de {@link Pedido} e
 * {@link ResultadoRodada} (issue #37).
 *
 * <p>As expectativas monetárias foram atualizadas na issue #23
 * para refletir o frete proporcional (RN-07) e os valores
 * com escala de duas casas decimais (RN-09).
 *
 * <p>{@link #cadaPedidoDevolvidoEhOMesmoObjetoEntregueAoRepositorio} fixa a identidade do
 * objeto, não uma regra: se a persistência (M6) passar a salvar outra instância do pedido, ele
 * pode ser apagado, porque o pedido continua imutável.
 */
public class ResultadoDaRodadaCaracterizacaoTest {

    private MercadoFake mercado;
    private RepositorioEmMemoria repo;
    private ResultadoRodada resultado;

    @Before
    public void fecharRodadaComDoisCompradores() {
        mercado = new MercadoFake("Mercado A")
                .preco("LEI-0001", "5.00")
                .preco("CAF-0003", "7.50")
                .frete("10.00")
                .protocolo("P-1");
        repo = new RepositorioEmMemoria();
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), repo);

        sistema.receberLista("ana", itens("LEI-0001", 2, "CAF-0003", 1));
        sistema.receberLista("bia", itens("LEI-0001", 3));
        resultado = sistema.fecharRodada();
    }

    @Test
    public void resultadoTrazMercadoProtocoloETotalDoLote() {
        assertEquals("Mercado A", resultado.getMercadoVencedor());
        assertEquals("P-1", resultado.getProtocolo());
        assertEquals(new BigDecimal("42.50"), resultado.getTotalLote());
        assertEquals(2, resultado.getPedidos().size());
    }

    @Test
    public void pedidoTrazIdentificacaoDoCompradorEDaCompra() {
        Pedido ana = resultado.getPedidos().get(0);

        assertEquals("P-1-ana", ana.getId());
        assertEquals("ana", ana.getCompradorId());
        assertEquals("Mercado A", ana.getMercado());
        assertEquals("P-1", ana.getProtocolo());
        assertEquals(itens("LEI-0001", 2, "CAF-0003", 1), ana.getItens());
    }

    @Test
    public void pedidoTrazValoresComEscalaDoisEFreteProporcional() {
        Pedido ana = resultado.getPedidos().get(0);
        Pedido bia = resultado.getPedidos().get(1);

        Map<String, BigDecimal> valoresDaAna = new LinkedHashMap<>();
        valoresDaAna.put("LEI-0001", new BigDecimal("10.00"));
        valoresDaAna.put("CAF-0003", new BigDecimal("7.50"));

        assertEquals(valoresDaAna, ana.getValoresPorSku());
        assertEquals(new BigDecimal("17.50"), ana.getSubtotal());
        assertEquals(new BigDecimal("5.38"), ana.getFrete());
        assertEquals(new BigDecimal("22.88"), ana.getTotal());

        assertEquals("bia", bia.getCompradorId());
        assertEquals(new BigDecimal("15.00"), bia.getSubtotal());
        assertEquals(new BigDecimal("4.62"), bia.getFrete());
        assertEquals(new BigDecimal("19.62"), bia.getTotal());
    }

    @Test
    public void cadaPedidoDevolvidoEhOMesmoObjetoEntregueAoRepositorio() {
        assertEquals(2, repo.salvos().size());
        assertSame(resultado.getPedidos().get(0), repo.salvos().get(0));
        assertSame(resultado.getPedidos().get(1), repo.salvos().get(1));
    }

    private static Map<String, Integer> itens(Object... skuEQuantidade) {
        Map<String, Integer> itens = new LinkedHashMap<>();
        for (int i = 0; i < skuEQuantidade.length; i += 2) {
            itens.put((String) skuEQuantidade[i], (Integer) skuEQuantidade[i + 1]);
        }
        return itens;
    }
}

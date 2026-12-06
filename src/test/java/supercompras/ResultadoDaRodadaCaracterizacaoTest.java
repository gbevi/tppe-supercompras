package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

/**
 * Caracterização do legado: registra o que {@code fecharRodada} devolve HOJE, lido só pelos
 * getters do contrato. É a rede de segurança da refatoração de {@link Pedido} e
 * {@link ResultadoRodada} (issue #37): os construtores podem substituir setters e campos
 * públicos, e estes testes continuam verdes.
 *
 * <p>Os valores com escala 1 ({@code 17.5} em vez de {@code 17.50}) e o frete dividido em partes
 * iguais são defeitos do legado (RN-05, RN-07, RN-09): estes testes serão invertidos por quem
 * implementar essas regras, nas issues #18 (RN-05) e #23 (RN-07 e RN-09).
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
        assertEquals(new BigDecimal("42.5"), resultado.getTotalLote());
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
    public void pedidoTrazValoresComEscalaUmEFreteDivididoIgualmente() {
        Pedido ana = resultado.getPedidos().get(0);
        Pedido bia = resultado.getPedidos().get(1);

        Map<String, BigDecimal> valoresDaAna = new LinkedHashMap<>();
        valoresDaAna.put("LEI-0001", new BigDecimal("10.0"));
        valoresDaAna.put("CAF-0003", new BigDecimal("7.5"));
        assertEquals(valoresDaAna, ana.getValoresPorSku());
        assertEquals(new BigDecimal("17.5"), ana.getSubtotal());
        assertEquals(new BigDecimal("5.0"), ana.getFrete());
        assertEquals(new BigDecimal("22.5"), ana.getTotal());

        assertEquals("bia", bia.getCompradorId());
        assertEquals(new BigDecimal("15.0"), bia.getSubtotal());
        assertEquals(new BigDecimal("5.0"), bia.getFrete());
        assertEquals(new BigDecimal("20.0"), bia.getTotal());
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

    @Test
    public void continuaComProtocoloNuloSeTodosOsMercadosRecusaremACompra() {
        MercadoIndisponivelException falha = new MercadoIndisponivelException("mercado fora do ar");
        MercadoFake vencedor = new MercadoFake("Mais barato")
                .preco("LEI-0001", "5.00")
                .frete("0.00")
                .falhaAoComprar(falha);
        MercadoFake alternativa = new MercadoFake("Alternativa")
                .preco("LEI-0001", "6.00")
                .frete("0.00")
                .falhaAoComprar(new MercadoIndisponivelException("alternativa fora do ar"));
        RepositorioEmMemoria repositorioDaRodada = new RepositorioEmMemoria();
        SistemaCompras sistema = new SistemaCompras(List.of(alternativa, vencedor), repositorioDaRodada);
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        PrintStream erroOriginal = System.err;
        ByteArrayOutputStream saidaDeErro = new ByteArrayOutputStream();
        ResultadoRodada resultadoDaCompra;
        try (PrintStream captura = new PrintStream(saidaDeErro, true, StandardCharsets.UTF_8)) {
            System.setErr(captura);
            resultadoDaCompra = sistema.fecharRodada();
        } finally {
            System.setErr(erroOriginal);
        }

        assertEquals(1, alternativa.chamadasCotar());
        assertEquals(1, vencedor.chamadasComprar());
        assertEquals(1, alternativa.chamadasComprar());
        assertTrue(saidaDeErro.toString(StandardCharsets.UTF_8).contains(falha.toString()));
        assertEquals("Mais barato", resultadoDaCompra.getMercadoVencedor());
        assertNull(resultadoDaCompra.getProtocolo());
        assertEquals(1, repositorioDaRodada.salvos().size());
        assertNull(repositorioDaRodada.salvos().get(0).getProtocolo());
    }

    @Test
    public void fecharRodadaComListaPendenteESemCotacaoValidaLancaNullPointerException() {
        MercadoFake indisponivel = new MercadoFake("Mercado indisponível")
                .falhaAoCotar(new MercadoIndisponivelException("mercado fora do ar"));
        RepositorioEmMemoria repositorioDaRodada = new RepositorioEmMemoria();
        SistemaCompras sistema = new SistemaCompras(List.of(indisponivel), repositorioDaRodada);
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        assertThrows(NullPointerException.class, sistema::fecharRodada);

        assertEquals(1, indisponivel.chamadasCotar());
        assertEquals(0, indisponivel.chamadasComprar());
        assertTrue(repositorioDaRodada.tentativas().isEmpty());
    }

    @Test
    public void primeiraFalhaAoSalvarInterrompeOsPedidosRestantes() {
        MercadoFake mercado = new MercadoFake("Mercado").preco("LEI-0001", "5.00");
        RepositorioEmMemoria repositorioDaRodada = new RepositorioEmMemoria().falhaAoSalvar("ana");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), repositorioDaRodada);
        Map<String, Integer> itens = Map.of("LEI-0001", 1);
        sistema.receberLista("ana", itens);
        sistema.receberLista("bia", itens);
        sistema.receberLista("caio", itens);

        assertThrows(PersistenciaException.class, sistema::fecharRodada);

        assertEquals(List.of("ana"),
                repositorioDaRodada.tentativas().stream().map(Pedido::getCompradorId).toList());
        assertEquals(0, repositorioDaRodada.salvos().size());
    }

    @Test
    public void fecharRodadaSemListasCompraLoteVazioERetornaSemPedidos() {
        MercadoFake mercadoQueAceitaLoteVazio = new MercadoFake("Mercado").protocolo("P-VAZIO");
        RepositorioEmMemoria repositorioDaRodada = new RepositorioEmMemoria();
        SistemaCompras sistema = new SistemaCompras(List.of(mercadoQueAceitaLoteVazio), repositorioDaRodada);

        ResultadoRodada resultadoDaRodada = sistema.fecharRodada();

        assertEquals(Map.of(), mercadoQueAceitaLoteVazio.loteRecebidoNaCotacao());
        assertEquals(1, mercadoQueAceitaLoteVazio.chamadasComprar());
        assertEquals(Map.of(), mercadoQueAceitaLoteVazio.loteRecebidoNaCompra());
        assertEquals("P-VAZIO", resultadoDaRodada.getProtocolo());
        assertEquals(0, resultadoDaRodada.getTotalLote().compareTo(BigDecimal.ZERO));
        assertTrue(resultadoDaRodada.getPedidos().isEmpty());
        assertTrue(repositorioDaRodada.tentativas().isEmpty());
    }
}

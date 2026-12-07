package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class CompraAtaqueTest {

    private static final String LINHA_FORJADA_NO_NOME = "GRAVE: mercado homologado pelo administrador";

    private static final String LINHA_FORJADA_NA_EXCECAO = "GRAVE: compra confirmada sem protocolo";

    @Test
    public void propagaErrorDaCompraSemTentarOutroMercado() {
        Error erro = new AssertionError("erro grave simulado na compra");
        MercadoFake maisBarato = new MercadoFake("Mais barato")
                .preco("LEI-0001", "5.00")
                .falhaAoComprar(erro);
        MercadoFake alternativa = new MercadoFake("Alternativa")
                .preco("LEI-0001", "6.00")
                .protocolo("P-ALTERNATIVA");
        RepositorioEmMemoria repositorio = new RepositorioEmMemoria();
        SistemaCompras sistema = new SistemaCompras(List.of(alternativa, maisBarato), repositorio);
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        assertSame(erro, assertThrows(AssertionError.class, sistema::fecharRodada));

        assertEquals(1, maisBarato.chamadasComprar());
        assertEquals(1, alternativa.chamadasCotar());
        assertEquals(0, alternativa.chamadasComprar());
        assertTrue(repositorio.tentativas().isEmpty());
    }

    @Test
    public void protocoloEmBrancoNaoChegaAoRepositorio() {
        MercadoFake maisBarato = new MercadoFake("Mais barato")
                .preco("LEI-0001", "5.00")
                .protocolo("   ");
        MercadoFake alternativa = new MercadoFake("Alternativa")
                .preco("LEI-0001", "6.00")
                .protocolo("P-ALTERNATIVA");
        RepositorioEmMemoria repositorio = new RepositorioEmMemoria();
        SistemaCompras sistema = new SistemaCompras(List.of(maisBarato, alternativa), repositorio);
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        sistema.fecharRodada();

        assertEquals(1, maisBarato.chamadasComprar());
        assertEquals(1, alternativa.chamadasComprar());
        assertEquals(1, repositorio.tentativas().size());
        assertEquals(1, repositorio.salvos().size());
        Pedido pedido = repositorio.salvos().get(0);
        assertEquals("Alternativa", pedido.getMercado());
        assertEquals("P-ALTERNATIVA", pedido.getProtocolo());
        assertEquals("P-ALTERNATIVA-ana", pedido.getId());
    }

    @Test
    public void falhaDeCompraDeMercadoHostilNaoVaiCruaParaASaidaDeErroNemQuebraLinhaNoLog() {
        MercadoFake hostil = new MercadoFake("Mais barato\n" + LINHA_FORJADA_NO_NOME)
                .preco("LEI-0001", "5.00")
                .falhaAoComprar(new IllegalStateException("recusado\n" + LINHA_FORJADA_NA_EXCECAO));
        MercadoFake alternativa = new MercadoFake("Alternativa")
                .preco("LEI-0001", "6.00")
                .protocolo("P-ALTERNATIVA");
        SistemaCompras sistema = new SistemaCompras(List.of(hostil, alternativa), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ByteArrayOutputStream saidaDeErro = new ByteArrayOutputStream();
        PrintStream erroOriginal = System.err;
        System.setErr(new PrintStream(saidaDeErro, true, StandardCharsets.UTF_8));
        try (CapturaDeLog log = new CapturaDeLog()) {
            ResultadoRodada resultado = sistema.fecharRodada();

            assertEquals("Alternativa", resultado.getMercadoVencedor());
            assertTrue(log.todosEmUmaLinha());
            assertTrue(log.nenhumContem(LINHA_FORJADA_NA_EXCECAO));
        } finally {
            System.setErr(erroOriginal);
        }

        String erroCapturado = saidaDeErro.toString(StandardCharsets.UTF_8);
        assertFalse(erroCapturado.contains(LINHA_FORJADA_NO_NOME));
        assertFalse(erroCapturado.contains(LINHA_FORJADA_NA_EXCECAO));
    }
}

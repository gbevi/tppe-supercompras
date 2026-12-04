package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

import org.junit.Test;
import org.junit.function.ThrowingRunnable;

/**
 * RN-02: o que {@link SistemaCompras#receberLista} aceita e o que rejeita.
 *
 * <p>Tudo é observado pelo contrato: a rejeição pela {@link EntradaInvalidaException} e o que foi
 * aceito pelo lote que chega ao mercado em {@code fecharRodada}.
 */
public class ReceberListaTest {

    private final MercadoFake mercado = new MercadoFake("Mercado A").precoPadrao("1.00").frete("10.00");
    private final SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

    // ---------- SKU ----------

    @Test
    public void skuNoFormatoEhAceito() {
        sistema.receberLista("ana", lista("LEI-0001", 2));
        sistema.fecharRodada();

        assertEquals(lista("LEI-0001", 2), mercado.loteRecebidoNaCotacao());
    }

    @Test
    public void skuForaDoFormatoEhRejeitado() {
        assertRejeitada("letras minúsculas", lista("lei-0001", 1));
        assertRejeitada("três dígitos", lista("LEI-001", 1));
        assertRejeitada("cinco dígitos", lista("LEI-00001", 1));
        assertRejeitada("quebra de linha no fim", lista("LEI-0001\n", 1));
        assertRejeitada("sublinhado no lugar do hífen", lista("LEI_0001", 1));
        assertRejeitada("dígitos arábico-índicos", lista("LEI-٠٠٠١", 1));
        assertRejeitada("dígitos devanágari", lista("LEI-०००१", 1));
        assertRejeitada("dígitos de largura total", lista("LEI-０００１", 1));
        assertRejeitada("letras de largura total", lista("ＬＥＩ-0001", 1));
    }

    // ---------- quantidade ----------

    @Test
    public void quantidadesNosLimitesSaoAceitas() {
        sistema.receberLista("ana", lista("LEI-0001", 1));
        sistema.receberLista("bia", lista("ARR-0002", 999));
        sistema.fecharRodada();

        Map<String, Integer> esperado = lista("LEI-0001", 1);
        esperado.put("ARR-0002", 999);
        assertEquals(esperado, mercado.loteRecebidoNaCotacao());
    }

    @Test
    public void quantidadeForaDoIntervaloEhRejeitada() {
        assertRejeitada("zero", lista("LEI-0001", 0));
        assertRejeitada("mil", lista("LEI-0001", 1000));
        assertRejeitada("negativa", lista("LEI-0001", -1));
        assertRejeitada("menor inteiro", lista("LEI-0001", Integer.MIN_VALUE));
        assertRejeitada("maior inteiro", lista("LEI-0001", Integer.MAX_VALUE));
    }

    @Test
    public void quantidadeNulaEhRejeitada() {
        assertRejeitada("quantidade nula", lista("LEI-0001", null));
    }

    // ---------- tamanho e nulos ----------

    @Test
    public void listasComUmEVinteItensSaoAceitas() {
        sistema.receberLista("ana", lista("LEI-0001", 1));
        sistema.receberLista("bia", listaComItens(20));
        sistema.fecharRodada();

        assertEquals(20, mercado.loteRecebidoNaCotacao().size());
        assertEquals(Integer.valueOf(2), mercado.loteRecebidoNaCotacao().get("LEI-0001"));
    }

    @Test
    public void listaVaziaEhRejeitada() {
        assertRejeitada("mapa vazio", new LinkedHashMap<>());
    }

    @Test
    public void listaComVinteEUmItensEhRejeitada() {
        assertRejeitada("21 itens", listaComItens(21));
    }

    @Test
    public void listaNulaEhRejeitada() {
        assertRejeitada("mapa nulo", null);
    }

    @Test
    public void chaveNulaEhRejeitada() {
        Map<String, Integer> itens = lista("LEI-0001", 1);
        itens.put(null, 1);
        assertRejeitada("chave nula", itens);
    }

    // ---------- uma lista por comprador na rodada ----------

    @Test
    public void segundaListaDoMesmoCompradorNaRodadaEhRejeitada() {
        sistema.receberLista("ana", lista("LEI-0001", 2));

        assertThrows(EntradaInvalidaException.class, () -> sistema.receberLista("ana", lista("ARR-0002", 5)));

        ResultadoRodada resultado = sistema.fecharRodada();
        assertEquals("a primeira lista continua valendo", lista("LEI-0001", 2), mercado.loteRecebidoNaCotacao());
        assertEquals(1, resultado.getPedidos().size());
        assertEquals(lista("LEI-0001", 2), resultado.getPedidos().get(0).getItens());
    }

    @Test
    public void compradorEnviaNovaListaNaRodadaSeguinte() {
        sistema.receberLista("ana", lista("LEI-0001", 2));
        sistema.fecharRodada();

        sistema.receberLista("ana", lista("ARR-0002", 5));
        sistema.fecharRodada();

        assertEquals(lista("ARR-0002", 5), mercado.loteRecebidoNaCotacao());
    }

    // ---------- sem rastro ----------

    @Test
    public void listaRejeitadaNaoEntraNoLoteEOCompradorContinuaLivre() {
        Map<String, Integer> metadeValida = lista("LEI-0001", 3);
        metadeValida.put("lei-0002", 4);
        sistema.receberLista("ana", lista("LEI-0001", 2));

        assertThrows(EntradaInvalidaException.class, () -> sistema.receberLista("bia", metadeValida));
        sistema.receberLista("bia", lista("ARR-0002", 5));
        ResultadoRodada resultado = sistema.fecharRodada();

        Map<String, Integer> esperado = lista("LEI-0001", 2);
        esperado.put("ARR-0002", 5);
        assertEquals("nada da lista rejeitada chega ao lote", esperado, mercado.loteRecebidoNaCotacao());
        assertEquals(2, resultado.getPedidos().size());
    }

    @Test
    public void cadaTipoDeRejeicaoDeixaOCompradorLivre() {
        Map<String, Integer> chaveNula = lista("LEI-0001", 1);
        chaveNula.put(null, 1);
        List<Map<String, Integer>> invalidas = List.of(
                lista("lei-0001", 1), lista("LEI-0001", 0), new LinkedHashMap<>(), listaComItens(21), chaveNula);

        for (Map<String, Integer> invalida : invalidas) {
            assertThrows(EntradaInvalidaException.class, () -> sistema.receberLista("ana", invalida));
        }
        assertThrows(EntradaInvalidaException.class, () -> sistema.receberLista("ana", null));
        sistema.receberLista("ana", lista("ARR-0002", 5));
        sistema.fecharRodada();

        assertEquals(lista("ARR-0002", 5), mercado.loteRecebidoNaCotacao());
    }

    @Test
    public void rejeicaoNaoApagaAListaJaAceitaDoMesmoComprador() {
        sistema.receberLista("ana", lista("LEI-0001", 2));

        assertThrows(EntradaInvalidaException.class, () -> sistema.receberLista("ana", null));
        assertThrows(EntradaInvalidaException.class, () -> sistema.receberLista("ana", lista("lei-0001", 9)));
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(lista("LEI-0001", 2), mercado.loteRecebidoNaCotacao());
        assertEquals(lista("LEI-0001", 2), resultado.getPedidos().get(0).getItens());
    }

    // ---------- mensagem e log da rejeição ----------

    private static final String COMPRADOR = "comprador.secreto";
    private static final String SKU_ATAQUE = "XSS-0001";
    private static final String LINHA_FORJADA = "INFO: lista aceita";

    @Test
    public void rejeicaoTemMensagemGenericaEUmUnicoWarningEmUmaLinhaSemAEntradaBruta() {
        Map<String, Integer> ataque = lista(SKU_ATAQUE + "\n" + LINHA_FORJADA, 1);

        try (CapturaDeLog log = new CapturaDeLog()) {
            EntradaInvalidaException rejeicao = assertThrows(EntradaInvalidaException.class,
                    () -> sistema.receberLista(COMPRADOR, ataque));

            assertFalse("mensagem sem o SKU", rejeicao.getMessage().contains(SKU_ATAQUE));
            assertFalse("mensagem sem o comprador", rejeicao.getMessage().contains(COMPRADOR));
            assertEquals("um único registro WARNING ou acima", 1, log.registrosNoMinimo(Level.WARNING).size());
            assertTrue("registro em uma linha", log.todosEmUmaLinha());
            assertTrue("log sem o SKU", log.nenhumContem(SKU_ATAQUE));
            assertTrue("log sem a linha forjada", log.nenhumContem(LINHA_FORJADA));
            assertTrue("log sem o comprador", log.nenhumContem(COMPRADOR));
        }
    }

    @Test
    public void cadaTipoDeRejeicaoGeraExatamenteUmWarning() {
        Map<String, Integer> chaveNula = lista("LEI-0001", 1);
        chaveNula.put(null, 1);
        sistema.receberLista("ana", lista("LEI-0001", 1));
        List<Map<String, Integer>> invalidas = Arrays.asList(
                null, new LinkedHashMap<>(), listaComItens(21), chaveNula,
                lista("lei-0001", 1), lista("LEI-0001", 0), lista("LEI-0001", null));

        for (Map<String, Integer> invalida : invalidas) {
            assertUmWarning(() -> sistema.receberLista("bia", invalida));
        }
        assertUmWarning(() -> sistema.receberLista("ana", lista("ARR-0002", 1)));
    }

    /**
     * Fora do contrato de propósito: fixa que a validação da lista só lança e deixa o log para o
     * {@code catch} de {@code receberLista}, o ponto único (a validação do comprador segue o mesmo
     * acordo).
     */
    @Test
    public void validacaoDaListaSoLancaENaoRegistraLog() {
        List<Map<String, Integer>> invalidas = Arrays.asList(
                null, new LinkedHashMap<>(), lista("lei-0001", 1), lista("LEI-0001", 0));

        try (CapturaDeLog log = new CapturaDeLog()) {
            for (Map<String, Integer> invalida : invalidas) {
                assertThrows(EntradaInvalidaException.class, () -> ListaDeCompras.validada(COMPRADOR, invalida));
            }
            assertEquals("quem registra é receberLista", 0, log.registros().size());
        }
    }

    @Test
    public void rejeicaoNaoEscreveAEntradaBrutaNaSaidaPadrao() {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        PrintStream original = System.out;
        System.setOut(new PrintStream(saida, true, StandardCharsets.UTF_8));
        try {
            assertThrows(EntradaInvalidaException.class,
                    () -> sistema.receberLista(COMPRADOR, lista(SKU_ATAQUE + "\n", 1)));
        } finally {
            System.setOut(original);
        }

        String escrito = saida.toString(StandardCharsets.UTF_8);
        assertFalse("System.out não é log e não pode vazar o SKU", escrito.contains(SKU_ATAQUE));
        assertFalse("System.out não é log e não pode vazar o comprador", escrito.contains(COMPRADOR));
    }

    // ---------- apoio ----------

    /** A chamada é rejeitada e gera exatamente um registro WARNING ou acima. */
    private static void assertUmWarning(ThrowingRunnable chamada) {
        try (CapturaDeLog log = new CapturaDeLog()) {
            assertThrows(EntradaInvalidaException.class, chamada);
            assertEquals(1, log.registrosNoMinimo(Level.WARNING).size());
        }
    }

    /** Uma lista inválida enviada a um sistema novo lança {@link EntradaInvalidaException}. */
    private static void assertRejeitada(String caso, Map<String, Integer> itens) {
        SistemaCompras novo = new SistemaCompras(
                List.of(new MercadoFake("Mercado A").precoPadrao("1.00")), new RepositorioEmMemoria());
        assertThrows(caso, EntradaInvalidaException.class, () -> novo.receberLista("ana", itens));
    }

    /** Lista com {@code n} itens de quantidade 1: LEI-0001, LEI-0002, ... */
    private static Map<String, Integer> listaComItens(int n) {
        Map<String, Integer> itens = new LinkedHashMap<>();
        for (int i = 1; i <= n; i++) {
            itens.put(String.format("LEI-%04d", i), 1);
        }
        return itens;
    }

    /** Lista mutável com um item (LinkedHashMap, como um chamador comum faria). */
    private static Map<String, Integer> lista(String sku, Integer quantidade) {
        Map<String, Integer> itens = new LinkedHashMap<>();
        itens.put(sku, quantidade);
        return itens;
    }
}

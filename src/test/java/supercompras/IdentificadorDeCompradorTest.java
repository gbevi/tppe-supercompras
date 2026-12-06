package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

import org.junit.Test;

public class IdentificadorDeCompradorTest {

    private static final Map<String, Integer> LISTA = Map.of("LEI-0001", 1);

    private final MercadoFake mercado = new MercadoFake("Mercado A").precoPadrao("1.00").frete("0.00");
    private final RepositorioEmMemoria repositorio = new RepositorioEmMemoria();
    private final SistemaCompras sistema = new SistemaCompras(List.of(mercado), repositorio);

    @Test
    public void identificadoresNoFormatoSaoAceitos() {
        List<String> validos = List.of(
                "abc", "123", "0ab", "ana.maria", "ana_maria", "ana-maria", "a.-_", "a".repeat(30));

        for (String compradorId : validos) {
            sistema.receberLista(compradorId, LISTA);
        }
        ResultadoRodada resultado = sistema.fecharRodada();

        List<String> compradores = new ArrayList<>();
        for (Pedido pedido : resultado.getPedidos()) {
            compradores.add(pedido.getCompradorId());
        }
        assertEquals(validos.size(), compradores.size());
        assertTrue(compradores.containsAll(validos));
    }

    @Test
    public void identificadorNuloEhRejeitado() {
        assertRejeitado(null);
    }

    @Test
    public void identificadorVazioOuEmBrancoEhRejeitado() {
        assertRejeitado("");
        assertRejeitado("   ");
    }

    @Test
    public void identificadorForaDoTamanhoEhRejeitado() {
        assertRejeitado("ab");
        assertRejeitado("a".repeat(31));
    }

    @Test
    public void identificadorComMaiusculaEhRejeitado() {
        assertRejeitado("Ana");
        assertRejeitado("ANA");
        assertRejeitado("anA");
    }

    @Test
    public void identificadorComEspacoEhRejeitado() {
        assertRejeitado("ana maria");
        assertRejeitado(" ana");
        assertRejeitado("ana ");
        assertRejeitado("ana\t");
    }

    @Test
    public void identificadorComQuebraDeLinhaEhRejeitado() {
        assertRejeitado("ana\n");
        assertRejeitado("ana\r");
        assertRejeitado("\nana");
        assertRejeitado("ana\r\nbia");
    }

    @Test
    public void identificadorComAcentoEhRejeitado() {
        assertRejeitado("joão");
        assertRejeitado("josé");
        assertRejeitado("çaio");
    }

    @Test
    public void identificadorComDigitosDeOutrosAlfabetosEhRejeitado() {
        assertRejeitado("ana١٢٣");
        assertRejeitado("ana१२३");
        assertRejeitado("ana\uFF11\uFF12\uFF13");
    }

    @Test
    public void identificadorComecandoPorSimboloEhRejeitado() {
        assertRejeitado("_ana");
        assertRejeitado(".ana");
        assertRejeitado("-ana");
    }

    @Test
    public void identificadorComSimboloForaDoPermitidoEhRejeitado() {
        assertRejeitado("ana@mail");
        assertRejeitado("ana+bia");
        assertRejeitado("ana/bia");
        assertRejeitado("ana'--");
    }

    @Test
    public void compradorRejeitadoNaoDeixaRastroNoLoteNemNosPedidos() {
        assertThrows(EntradaInvalidaException.class, () -> sistema.receberLista("Ana", Map.of("ARR-0002", 7)));
        sistema.receberLista("bia", LISTA);

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(LISTA, mercado.loteRecebidoNaCotacao());
        assertEquals(1, resultado.getPedidos().size());
        assertEquals("bia", resultado.getPedidos().get(0).getCompradorId());
        assertTrue(repositorio.buscarPorComprador("Ana").isEmpty());
    }

    @Test
    public void rejeicaoDoCompradorTemMensagemGenericaSemOIdentificador() {
        String identificador = "Comprador.Secreto";

        EntradaInvalidaException rejeicao = assertThrows(EntradaInvalidaException.class,
                () -> sistema.receberLista(identificador, LISTA));

        assertFalse(rejeicao.getMessage().contains(identificador));
        assertFalse(rejeicao.getMessage().toLowerCase().contains("secreto"));
    }

    @Test
    public void rejeicaoDoCompradorGeraUmWarningEmUmaLinhaSemOIdentificador() {
        String linhaForjada = "INFO: lista aceita para admin";

        try (CapturaDeLog log = new CapturaDeLog()) {
            assertThrows(EntradaInvalidaException.class,
                    () -> sistema.receberLista("ana\n" + linhaForjada, LISTA));

            assertEquals(1, log.registrosNoMinimo(Level.WARNING).size());
            assertTrue(log.todosEmUmaLinha());
            assertTrue(log.nenhumContem(linhaForjada));
            assertTrue(log.nenhumContem("ana\n"));
        }
    }

    @Test
    public void compradorInvalidoComListaInvalidaGeraUmUnicoWarning() {
        try (CapturaDeLog log = new CapturaDeLog()) {
            assertThrows(EntradaInvalidaException.class,
                    () -> sistema.receberLista("Ana", Map.of("lei-0001", 0)));

            assertEquals(1, log.registrosNoMinimo(Level.WARNING).size());
        }
    }

    @Test
    public void cadaIdentificadorRejeitadoGeraExatamenteUmWarning() {
        for (String invalido : Arrays.asList(null, "", "ab", "Ana", "joão", "_ana", "ana\n")) {
            try (CapturaDeLog log = new CapturaDeLog()) {
                assertThrows(EntradaInvalidaException.class, () -> sistema.receberLista(invalido, LISTA));

                assertEquals(1, log.registrosNoMinimo(Level.WARNING).size());
            }
        }
    }

    private static void assertRejeitado(String compradorId) {
        SistemaCompras novo = new SistemaCompras(
                List.of(new MercadoFake("Mercado A").precoPadrao("1.00")), new RepositorioEmMemoria());
        assertThrows(String.valueOf(compradorId), EntradaInvalidaException.class,
                () -> novo.receberLista(compradorId, LISTA));
    }
}

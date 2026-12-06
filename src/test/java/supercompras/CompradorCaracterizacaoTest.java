package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.List;
import java.util.Map;
import java.util.logging.Level;

import org.junit.Test;

public class CompradorCaracterizacaoTest {

    private final MercadoFake mercado = new MercadoFake("Mercado A").precoPadrao("1.00").frete("0.00");
    private final RepositorioEmMemoria repositorio = new RepositorioEmMemoria();
    private final SistemaCompras sistema = new SistemaCompras(List.of(mercado), repositorio);

    @Test
    public void compradorComLetraMaiusculaViraPedido() {
        assertCompradorAceito("Ana");
    }

    @Test
    public void compradorComEspacoViraPedido() {
        assertCompradorAceito("ana maria");
    }

    @Test
    public void compradorComAcentoViraPedido() {
        assertCompradorAceito("joão");
    }

    @Test
    public void compradorMaisCurtoQueOMinimoViraPedido() {
        assertCompradorAceito("an");
    }

    @Test
    public void compradorMaisLongoQueOMaximoViraPedido() {
        assertCompradorAceito("a".repeat(31));
    }

    @Test
    public void compradorComecandoPorSublinhadoViraPedido() {
        assertCompradorAceito("_ana");
    }

    @Test
    public void compradorVazioViraPedido() {
        assertCompradorAceito("");
    }

    @Test
    public void compradorNuloViraPedido() {
        sistema.receberLista(null, Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(1, resultado.getPedidos().size());
        assertNull(resultado.getPedidos().get(0).getCompradorId());
    }

    @Test
    public void compradorComQuebraDeLinhaEhAceitoSemNenhumWarning() {
        String comQuebra = "ana\nINFO: lista aceita";

        try (CapturaDeLog log = new CapturaDeLog()) {
            sistema.receberLista(comQuebra, Map.of("LEI-0001", 1));

            assertEquals(0, log.registrosNoMinimo(Level.WARNING).size());
        }
        assertEquals(comQuebra, sistema.fecharRodada().getPedidos().get(0).getCompradorId());
    }

    @Test
    public void identificadoresQueSoDiferemNaCaixaSaoCompradoresDistintos() {
        sistema.receberLista("ana", Map.of("LEI-0001", 1));
        sistema.receberLista("ANA", Map.of("LEI-0001", 2));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(2, resultado.getPedidos().size());
        assertEquals(Integer.valueOf(3), mercado.loteRecebidoNaCotacao().get("LEI-0001"));
    }

    @Test
    public void pedidoDeCompradorForaDoFormatoChegaAoRepositorio() {
        sistema.receberLista("Ana Maria", Map.of("LEI-0001", 1));

        sistema.fecharRodada();

        assertEquals(1, repositorio.buscarPorComprador("Ana Maria").size());
    }

    private void assertCompradorAceito(String compradorId) {
        sistema.receberLista(compradorId, Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(1, resultado.getPedidos().size());
        assertEquals(compradorId, resultado.getPedidos().get(0).getCompradorId());
    }
}

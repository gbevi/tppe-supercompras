package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

public class EncerramentoDaRodadaTest {

    private MercadoFake mercado;
    private RepositorioEmMemoria repositorio;
    private SistemaCompras sistema;

    @Before
    public void configurarRodada() {
        mercado = new MercadoFake("Mercado")
                .preco("LEI-0001", "5.00")
                .protocolo("P-OK");
        repositorio = new RepositorioEmMemoria();
        sistema = new SistemaCompras(List.of(mercado), repositorio);
    }

    @Test
    public void rodadaSemListasLancaIllegalStateExceptionAntesDeCotar() {
        assertThrows(IllegalStateException.class, sistema::fecharRodada);

        assertEquals(0, mercado.chamadasCotar());
        assertEquals(0, mercado.chamadasComprar());
        assertEquals(0, repositorio.tentativas().size());
    }

    @Test
    public void fechamentoBemSucedidoDeixaRodadaSemListasPendentes() {
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("P-OK", resultado.getProtocolo());
        assertEquals(1, repositorio.salvos().size());
        assertThrows(IllegalStateException.class, sistema::fecharRodada);
        assertEquals(1, mercado.chamadasCotar());
        assertEquals(1, mercado.chamadasComprar());
        assertEquals(1, repositorio.tentativas().size());
    }

    @Test
    public void salvaPedidosEmOrdemDeComprador() {
        Map<String, Integer> itens = Map.of("LEI-0001", 1);
        sistema.receberLista("caio", itens);
        sistema.receberLista("ana", itens);
        sistema.receberLista("bia", itens);

        sistema.fecharRodada();

        assertEquals(List.of("ana", "bia", "caio"),
                repositorio.tentativas().stream().map(Pedido::getCompradorId).toList());
    }

    @Test
    public void falhaAoSalvarUmPedidoNaoImpedeOsDemais() {
        repositorio.falhaAoSalvar("bia");
        Map<String, Integer> itens = Map.of("LEI-0001", 1);
        sistema.receberLista("ana", itens);
        sistema.receberLista("bia", itens);
        sistema.receberLista("caio", itens);

        assertThrows(PersistenciaException.class, sistema::fecharRodada);

        assertEquals(List.of("ana", "bia", "caio"),
                repositorio.tentativas().stream().map(Pedido::getCompradorId).toList());
        assertEquals(List.of("ana", "caio"),
                repositorio.salvos().stream().map(Pedido::getCompradorId).toList());
    }
}

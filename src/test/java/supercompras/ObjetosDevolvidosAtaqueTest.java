package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

/**
 * Ataques à cópia defensiva e à imutabilidade dos objetos devolvidos (RN-12, frente D).
 * Cada teste tenta alterar um {@link Pedido} ou um {@link ResultadoRodada} por um caminho que
 * a RN-12 não cita diretamente: visões das coleções, iteradores e as entradas usadas para
 * construir os objetos.
 */
public class ObjetosDevolvidosAtaqueTest {

    private ResultadoRodada resultado;
    private Pedido pedido;

    @Before
    public void fecharRodada() {
        MercadoFake mercado = new MercadoFake("Mercado A")
                .preco("LEI-0001", "5.00")
                .preco("CAF-0003", "7.50")
                .frete("10.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());
        Map<String, Integer> itensDaAna = new LinkedHashMap<>();
        itensDaAna.put("LEI-0001", 2);
        itensDaAna.put("CAF-0003", 1);
        sistema.receberLista("ana", itensDaAna);
        sistema.receberLista("bia", Map.of("LEI-0001", 3));
        resultado = sistema.fecharRodada();
        pedido = resultado.getPedidos().get(0);
    }

    @Test
    public void visoesDosItensNaoAlteramOPedido() {
        Map<String, Integer> itens = pedido.getItens();

        assertThrows(UnsupportedOperationException.class, () -> itens.keySet().remove("LEI-0001"));
        assertThrows(UnsupportedOperationException.class, () -> itens.values().clear());
        assertThrows(UnsupportedOperationException.class, () -> itens.entrySet().clear());
        assertThrows(UnsupportedOperationException.class, () -> itens.replaceAll((sku, q) -> 999));
        assertThrows(UnsupportedOperationException.class, () -> itens.merge("LEI-0001", 1, Integer::sum));
        assertThrows(UnsupportedOperationException.class, () -> removerPeloIterador(itens.keySet().iterator()));
        assertThrows(UnsupportedOperationException.class, () -> removerPeloIterador(itens.values().iterator()));
    }

    @Test
    public void visoesDosValoresNaoAlteramOPedido() {
        Map<String, BigDecimal> valores = pedido.getValoresPorSku();

        assertThrows(UnsupportedOperationException.class, () -> valores.keySet().clear());
        assertThrows(UnsupportedOperationException.class, () -> valores.values().remove(valores.get("LEI-0001")));
        assertThrows(UnsupportedOperationException.class,
                () -> valores.replaceAll((sku, valor) -> BigDecimal.ZERO));
        assertThrows(UnsupportedOperationException.class,
                () -> removerPeloIterador(valores.entrySet().iterator()));
    }

    @Test
    public void iteradoresESublistaNaoAlteramOsPedidos() {
        List<Pedido> pedidos = resultado.getPedidos();

        assertThrows(UnsupportedOperationException.class, () -> removerPeloIterador(pedidos.iterator()));
        assertThrows(UnsupportedOperationException.class, () -> pedidos.subList(0, 1).clear());
        assertThrows(UnsupportedOperationException.class, () -> pedidos.removeIf(p -> true));
        assertThrows(UnsupportedOperationException.class, () -> pedidos.sort(null));
        ListIterator<Pedido> cursor = pedidos.listIterator();
        cursor.next();
        assertThrows(UnsupportedOperationException.class, () -> cursor.set(pedido));
        assertEquals(2, pedidos.size());
    }

    @Test
    public void alterarAListaUsadaParaConstruirOResultadoNaoMudaOResultado() {
        List<Pedido> pedidos = new ArrayList<>(List.of(pedido));
        ResultadoRodada construido = new ResultadoRodada("Mercado A", "P-1", new BigDecimal("10.00"), pedidos);

        pedidos.add(pedido);
        pedidos.clear();

        assertEquals(List.of(pedido), construido.getPedidos());
    }

    @Test
    public void pedidoSemMapaDeItensOuDeValoresFalhaNaConstrucaoDizendoQualFalta() {
        NullPointerException semItens = assertThrows(NullPointerException.class,
                () -> pedidoCom(null, Map.of()));
        NullPointerException semValores = assertThrows(NullPointerException.class,
                () -> pedidoCom(Map.of(), null));

        assertEquals("itens", semItens.getMessage());
        assertEquals("valoresPorSku", semValores.getMessage());
    }

    @Test
    public void pedidoAceitaValorNuloComoOLidoDoBancoEContinuaProtegido() {
        Map<String, BigDecimal> valores = new LinkedHashMap<>();
        valores.put("LEI-0001", null);

        Pedido lido = pedidoCom(Map.of("LEI-0001", 2), valores);

        assertTrue(lido.getValoresPorSku().containsKey("LEI-0001"));
        assertNull(lido.getValoresPorSku().get("LEI-0001"));
        assertThrows(UnsupportedOperationException.class,
                () -> lido.getValoresPorSku().put("LEI-0001", BigDecimal.ONE));
    }

    private static Pedido pedidoCom(Map<String, Integer> itens, Map<String, BigDecimal> valores) {
        return new Pedido("P-1-ana", "ana", "Mercado A", "P-1", itens, valores,
                new BigDecimal("10.00"), new BigDecimal("5.00"), new BigDecimal("15.00"));
    }

    private static void removerPeloIterador(Iterator<?> iterador) {
        iterador.next();
        iterador.remove();
    }
}

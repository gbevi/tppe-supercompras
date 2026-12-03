package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.Test;

/**
 * Caracterização do legado: registra como {@link SistemaCompras} recebe as listas de compras
 * (RN-02) e monta o lote entregue aos mercados (RN-03) HOJE, mesmo onde está errado.
 *
 * <p>Tudo é observado pelo contrato público ({@code receberLista}, {@code fecharRodada} e o que
 * os mercados recebem), nunca pelo campo público {@code listas}: assim a refatoração da frente B
 * pode encapsular o campo sem quebrar estes testes. Eles serão invertidos ou removidos quando a
 * RN-02 e a RN-03 forem implementadas (frente C).
 */
public class ListaELoteCaracterizacaoTest {

    // ---------- RN-02: lista de compras ----------

    @Test
    public void listaNulaEhIgnoradaSemExcecaoESemLog() {
        MercadoFake mercado = mercadoComPrecos();
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        try (CapturaDeLog log = new CapturaDeLog()) {
            sistema.receberLista("ana", null);
            assertTrue("nenhum registro em java.util.logging", log.registros().isEmpty());
        }
        sistema.receberLista("bia", lista("LEI-0001", 2));
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(1, resultado.getPedidos().size());
        assertEquals("bia", resultado.getPedidos().get(0).getCompradorId());
        assertEquals(lista("LEI-0001", 2), mercado.loteRecebidoNaCotacao());
    }

    @Test
    public void listaNulaNaoApagaAListaAnteriorDoMesmoComprador() {
        MercadoFake mercado = mercadoComPrecos();
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        sistema.receberLista("ana", lista("LEI-0001", 2));
        sistema.receberLista("ana", null);
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(1, resultado.getPedidos().size());
        assertEquals(lista("LEI-0001", 2), resultado.getPedidos().get(0).getItens());
        assertEquals(lista("LEI-0001", 2), mercado.loteRecebidoNaCotacao());
    }

    @Test
    public void segundaListaDoMesmoCompradorSobrescreveAPrimeiraSemExcecao() {
        MercadoFake mercado = mercadoComPrecos();
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        sistema.receberLista("ana", lista("LEI-0001", 2));
        sistema.receberLista("ana", lista("ARR-0002", 5));
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(1, resultado.getPedidos().size());
        assertEquals(lista("ARR-0002", 5), resultado.getPedidos().get(0).getItens());
        assertEquals("a primeira lista some do lote, não é somada",
                lista("ARR-0002", 5), mercado.loteRecebidoNaCotacao());
    }

    @Test
    public void alterarOMapaDepoisDeReceberListaAlteraOLote() {
        MercadoFake mercado = mercadoComPrecos();
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());
        Map<String, Integer> itens = lista("LEI-0001", 2);

        sistema.receberLista("ana", itens);
        itens.put("LEI-0001", 50);
        itens.put("ARR-0002", 7);
        ResultadoRodada resultado = sistema.fecharRodada();

        Map<String, Integer> esperado = lista("ARR-0002", 7);
        esperado.put("LEI-0001", 50);
        assertEquals("o mapa foi guardado por referência, não copiado",
                esperado, mercado.loteRecebidoNaCotacao());
        assertEquals(esperado, resultado.getPedidos().get(0).getItens());
    }

    // ---------- RN-03: lote ----------

    @Test
    public void loteSomaAsQuantidadesPorSkuEOrdenaPorSku() {
        MercadoFake mercado = mercadoComPrecos();
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());
        Map<String, Integer> daAna = lista("LEI-0001", 2);
        daAna.put("CAF-0003", 1);
        Map<String, Integer> daBia = lista("LEI-0001", 3);
        daBia.put("ARR-0002", 4);

        sistema.receberLista("ana", daAna);
        sistema.receberLista("bia", daBia);
        sistema.fecharRodada();

        Map<String, Integer> lote = mercado.loteRecebidoNaCotacao();
        assertEquals(Integer.valueOf(5), lote.get("LEI-0001"));
        assertEquals(Integer.valueOf(4), lote.get("ARR-0002"));
        assertEquals(Integer.valueOf(1), lote.get("CAF-0003"));
        assertEquals(List.of("ARR-0002", "CAF-0003", "LEI-0001"), new ArrayList<>(lote.keySet()));
    }

    @Test
    public void loteEntregueAosMercadosEhUmTreeMap() {
        MercadoFake fake = mercadoComPrecos();
        List<Class<?>> tiposRecebidos = new ArrayList<>();
        Mercado espiao = new Mercado() {
            @Override
            public String nome() {
                return fake.nome();
            }

            @Override
            public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens)
                    throws MercadoIndisponivelException {
                tiposRecebidos.add(itens.getClass());
                return fake.cotarPrecosUnitarios(itens);
            }

            @Override
            public BigDecimal frete(Map<String, Integer> itens) throws MercadoIndisponivelException {
                tiposRecebidos.add(itens.getClass());
                return fake.frete(itens);
            }

            @Override
            public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precos)
                    throws MercadoIndisponivelException {
                tiposRecebidos.add(itens.getClass());
                return fake.comprar(itens, precos);
            }
        };
        SistemaCompras sistema = new SistemaCompras(List.of(espiao), new RepositorioEmMemoria());

        sistema.receberLista("ana", lista("LEI-0001", 2));
        sistema.fecharRodada();

        assertEquals("cotação, compra e frete recebem java.util.TreeMap",
                List.of(TreeMap.class, TreeMap.class, TreeMap.class), tiposRecebidos);
    }

    @Test
    public void mercadoConsegueAlterarOLoteRecebido() {
        MercadoFake mercado = mercadoComPrecos().tentaAlterarLoteRecebido();
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        sistema.receberLista("ana", lista("LEI-0001", 2));
        ResultadoRodada resultado = sistema.fecharRodada();

        assertTrue("o put no lote não lança UnsupportedOperationException", mercado.conseguiuAlterarLote());
        assertFalse(mercado.loteRecebidoNaCotacao().containsKey(MercadoFake.SKU_INVASOR));
        assertEquals("o SKU inserido na cotação chega à compra",
                Integer.valueOf(999), mercado.loteRecebidoNaCompra().get(MercadoFake.SKU_INVASOR));
        assertEquals(Integer.valueOf(999), mercado.loteRecebidoNoFrete().get(MercadoFake.SKU_INVASOR));
        assertEquals("os pedidos vêm das listas, não do lote alterado",
                lista("LEI-0001", 2), resultado.getPedidos().get(0).getItens());
    }

    @Test
    public void alteracaoDoLoteFeitaPorUmMercadoChegaAosDemais() {
        MercadoFake hostil = new MercadoFake("Hostil").precoPadrao("9.00").tentaAlterarLoteRecebido();
        MercadoFake honesto = new MercadoFake("Honesto").precoPadrao("1.00");
        SistemaCompras sistema = new SistemaCompras(List.of(hostil, honesto), new RepositorioEmMemoria());

        sistema.receberLista("ana", lista("LEI-0001", 2));
        sistema.fecharRodada();

        assertEquals("o mesmo lote é compartilhado entre todos os mercados",
                Integer.valueOf(999), honesto.loteRecebidoNaCotacao().get(MercadoFake.SKU_INVASOR));
    }

    // ---------- apoio ----------

    /** Mercado que cota qualquer SKU a 1,00 e cobra 10,00 de frete. */
    private static MercadoFake mercadoComPrecos() {
        return new MercadoFake("Mercado A").precoPadrao("1.00").frete("10.00");
    }

    /** Lista mutável com um item (LinkedHashMap, como um chamador comum faria). */
    private static Map<String, Integer> lista(String sku, int quantidade) {
        Map<String, Integer> itens = new LinkedHashMap<>();
        itens.put(sku, quantidade);
        return itens;
    }
}

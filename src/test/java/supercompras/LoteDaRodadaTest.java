package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.junit.Test;

/**
 * RN-03: o lote é a soma, por SKU, das quantidades de todas as listas pendentes, e é entregue aos
 * mercados como mapa imutável. Observado pelo que os mercados recebem em {@code fecharRodada}.
 */
public class LoteDaRodadaTest {

    @Test
    public void loteSomaAsQuantidadesPorSkuEntreCompradores() {
        MercadoFake mercado = new MercadoFake("Mercado A").precoPadrao("1.00").frete("10.00");
        SistemaCompras sistema = new SistemaCompras(List.of(mercado), new RepositorioEmMemoria());

        sistema.receberLista("ana", itens("LEI-0001", 2, "CAF-0003", 1));
        sistema.receberLista("bia", itens("LEI-0001", 3, "ARR-0002", 4));
        sistema.receberLista("caio", itens("LEI-0001", 999, "ARR-0002", 999));
        sistema.fecharRodada();

        Map<String, Integer> esperado = itens("LEI-0001", 1004, "ARR-0002", 1003);
        esperado.put("CAF-0003", 1);
        assertEquals("cotação", esperado, mercado.loteRecebidoNaCotacao());
        assertEquals("frete", esperado, mercado.loteRecebidoNoFrete());
        assertEquals("compra", esperado, mercado.loteRecebidoNaCompra());
    }

    @Test
    public void mercadoQueTentaPutNoLoteLevaUnsupportedOperationException() {
        MercadoFake hostil = new MercadoFake("Hostil").precoPadrao("1.00").tentaAlterarLoteRecebido();
        SistemaCompras sistema = new SistemaCompras(List.of(hostil), new RepositorioEmMemoria());

        sistema.receberLista("ana", itens("LEI-0001", 2, "ARR-0002", 1));
        ResultadoRodada resultado = sistema.fecharRodada();

        assertFalse("put no lote lança UnsupportedOperationException", hostil.conseguiuAlterarLote());
        assertFalse(hostil.loteRecebidoNoFrete().containsKey(MercadoFake.SKU_INVASOR));
        assertFalse(hostil.loteRecebidoNaCompra().containsKey(MercadoFake.SKU_INVASOR));
        assertEquals("o lote segue o que os compradores pediram",
                itens("LEI-0001", 2, "ARR-0002", 1), hostil.loteRecebidoNaCompra());
        assertEquals(1, resultado.getPedidos().size());
    }

    @Test
    public void alteracaoTentadaPorUmMercadoNaoChegaAosDemais() {
        MercadoFake hostil = new MercadoFake("Hostil").precoPadrao("9.00").tentaAlterarLoteRecebido();
        MercadoFake honesto = new MercadoFake("Honesto").precoPadrao("1.00");
        SistemaCompras sistema = new SistemaCompras(List.of(hostil, honesto), new RepositorioEmMemoria());

        sistema.receberLista("ana", itens("LEI-0001", 2, "ARR-0002", 1));
        sistema.fecharRodada();

        assertEquals(itens("LEI-0001", 2, "ARR-0002", 1), honesto.loteRecebidoNaCotacao());
        assertEquals(itens("LEI-0001", 2, "ARR-0002", 1), honesto.loteRecebidoNaCompra());
    }

    @Test
    public void todaFormaDeAlterarOLoteLancaUnsupportedOperationException() {
        List<String> alteracoesAceitas = new ArrayList<>();
        MercadoFake fake = new MercadoFake("Espião").precoPadrao("1.00");
        Mercado espiao = new Mercado() {
            @Override
            public String nome() {
                return fake.nome();
            }

            @Override
            public Map<String, BigDecimal> cotarPrecosUnitarios(Map<String, Integer> itens)
                    throws MercadoIndisponivelException {
                tentarAlterar("cotação", itens, alteracoesAceitas);
                return fake.cotarPrecosUnitarios(itens);
            }

            @Override
            public BigDecimal frete(Map<String, Integer> itens) throws MercadoIndisponivelException {
                tentarAlterar("frete", itens, alteracoesAceitas);
                return fake.frete(itens);
            }

            @Override
            public String comprar(Map<String, Integer> itens, Map<String, BigDecimal> precos)
                    throws MercadoIndisponivelException {
                tentarAlterar("compra", itens, alteracoesAceitas);
                return fake.comprar(itens, precos);
            }
        };
        SistemaCompras sistema = new SistemaCompras(List.of(espiao), new RepositorioEmMemoria());

        sistema.receberLista("ana", itens("LEI-0001", 2, "ARR-0002", 1));
        sistema.fecharRodada();

        assertEquals("nenhuma alteração do lote foi aceita", List.of(), alteracoesAceitas);
        assertEquals("o espião chegou à compra", 1, fake.chamadasComprar());
    }

    // ---------- apoio ----------

    /** Tenta cada forma de alterar o mapa e anota as que não lançaram UnsupportedOperationException. */
    private static void tentarAlterar(String etapa, Map<String, Integer> lote, List<String> aceitas) {
        Map<String, Consumer<Map<String, Integer>>> tentativas = new LinkedHashMap<>();
        tentativas.put("put", m -> m.put(MercadoFake.SKU_INVASOR, 999));
        tentativas.put("remove", m -> m.remove("LEI-0001"));
        tentativas.put("clear", Map::clear);
        tentativas.put("replaceAll", m -> m.replaceAll((sku, qtd) -> 1));
        tentativas.put("entry.setValue", m -> m.entrySet().iterator().next().setValue(500));
        tentativas.put("keySet.remove", m -> m.keySet().remove("LEI-0001"));
        tentativas.put("values.clear", m -> m.values().clear());
        for (Map.Entry<String, Consumer<Map<String, Integer>>> tentativa : tentativas.entrySet()) {
            Map<String, Integer> antes = new LinkedHashMap<>(lote);
            try {
                tentativa.getValue().accept(lote);
                aceitas.add(etapa + ": " + tentativa.getKey());
                // desfaz, para a rodada seguir e a falha mostrar todas as alterações aceitas
                lote.clear();
                lote.putAll(antes);
            } catch (UnsupportedOperationException esperado) {
                assertEquals("a tentativa barrada não deixa o lote pela metade", antes, lote);
            }
        }
    }


    private static Map<String, Integer> itens(String sku1, int qtd1, String sku2, int qtd2) {
        Map<String, Integer> itens = new LinkedHashMap<>();
        itens.put(sku1, qtd1);
        itens.put(sku2, qtd2);
        return itens;
    }
}

package supercompras;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/**
 * Caracterização do legado: registra como {@link SistemaCompras} recebe as listas de compras
 * (RN-02) e monta o lote entregue aos mercados (RN-03) HOJE, mesmo onde está errado.
 *
 * <p>Tudo é observado pelo contrato público ({@code receberLista}, {@code fecharRodada} e o que
 * os mercados recebem), nunca pelo campo público {@code listas}: assim a refatoração da frente B
 * pode encapsular o campo sem quebrar estes testes.
 *
 * <p>A frente C (#8) removeu os que registravam defeitos da RN-02 e da RN-03, cada um no commit que
 * implementou a regra; a especificação está em {@link ReceberListaTest} e {@link LoteDaRodadaTest}.
 * Restam a soma do lote (comportamento já correto) e o mapa guardado por referência, que sai com
 * a cópia defensiva da frente D (#9).
 */
public class ListaELoteCaracterizacaoTest {

    // ---------- RN-02: lista de compras ----------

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

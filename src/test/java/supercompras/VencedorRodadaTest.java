package supercompras;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/** Testes de RN-05 e RN-06 pelo fechamento público da rodada. */
public class VencedorRodadaTest {

    @Test
    public void permiteCompraComTotalIgualOuSuperiorAoAntigoLimite() {
        // Cada valor é verificado em uma rodada independente.
        for (String preco : List.of("999999999.00", "1000000000.00")) {
            MercadoFake mercado = new MercadoFake("A")
                    .preco("LEI-0001", preco).frete("0.00");
            SistemaCompras sistema = new SistemaCompras(
                    List.of(mercado), new RepositorioEmMemoria());
            sistema.receberLista("ana", Map.of("LEI-0001", 1));

            ResultadoRodada resultado = sistema.fecharRodada();

            assertEquals("A", resultado.getMercadoVencedor());
            assertEquals(new BigDecimal(preco), resultado.getTotalLote());
        }
    }

    @Test
    public void escolheMercadoPeloTotalDosItensMaisFrete() {
        // O mercado A tem itens mais baratos, mas a venda completa custa mais.
        MercadoFake mercadoA = new MercadoFake("A")
                .preco("LEI-0001", "5.00").frete("100.00");
        MercadoFake mercadoB = new MercadoFake("B")
                .preco("LEI-0001", "6.00").frete("0.00");
        SistemaCompras sistema = new SistemaCompras(
                List.of(mercadoA, mercadoB), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("B", resultado.getMercadoVencedor());
        assertEquals(new BigDecimal("6.00"), resultado.getTotalLote());
    }

}

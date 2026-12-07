package supercompras;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/** Testes de RN-05 e RN-06 pelo fechamento público da rodada. */
public class VencedorRodadaTest {

    @Test
    public void desempataPorNomeIndependentementeDaOrdem() {
        // String.compareTo coloca B antes de a, mesmo com a em primeiro na lista.
        for (List<String> ordem : List.of(List.of("a", "B"), List.of("B", "a"))) {
            MercadoFake primeiro = new MercadoFake(ordem.get(0))
                    .preco("LEI-0001", "1.00").frete("0.00");
            MercadoFake segundo = new MercadoFake(ordem.get(1))
                    .preco("LEI-0001", "1.00").frete("0.00");
            SistemaCompras sistema = new SistemaCompras(
                    List.of(primeiro, segundo), new RepositorioEmMemoria());
            sistema.receberLista("ana", Map.of("LEI-0001", 1));

            ResultadoRodada resultado = sistema.fecharRodada();

            assertEquals("Ordem dos mercados " + ordem, "B", resultado.getMercadoVencedor());
        }
    }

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

    @Test
    public void desempataPorNomeQuandoTotaisArredondadosSaoIguais() {
        // Os preços brutos diferem, mas as duas vendas totalizam 0.12.
        MercadoFake mercadoZ = new MercadoFake("Z")
                .preco("LEI-0001", "0.124").frete("0.00");
        MercadoFake mercadoA = new MercadoFake("A")
                .preco("LEI-0001", "0.125").frete("0.00");
        SistemaCompras sistema = new SistemaCompras(
                List.of(mercadoZ, mercadoA), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("A", resultado.getMercadoVencedor());
        assertEquals(new BigDecimal("0.12"), resultado.getTotalLote());
    }

    @Test
    public void menorTotalPrevaleceSobreOrdemDosNomes() {
        MercadoFake mercadoA = new MercadoFake("A")
                .preco("LEI-0001", "2.00").frete("0.00");
        MercadoFake mercadoZ = new MercadoFake("Z")
                .preco("LEI-0001", "1.00").frete("0.00");
        SistemaCompras sistema = new SistemaCompras(
                List.of(mercadoA, mercadoZ), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("Z", resultado.getMercadoVencedor());
        assertEquals(new BigDecimal("1.00"), resultado.getTotalLote());
    }
}

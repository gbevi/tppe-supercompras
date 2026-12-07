package supercompras;

import static org.junit.Assert.assertEquals;
import java.math.BigDecimal;

import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

/**
 * Regressões da escolha do vencedor, originadas na caracterização da issue #16.
 *
 * <p>As expectativas acompanham as correções de RN-05 e RN-06 na issue #18.
 */
public class VencedorCaracterizacaoTest {

    private MercadoFake mercado;
    private RepositorioEmMemoria repositorio;
    private SistemaCompras sistema;

    // Cria objetos novos antes de cada teste.
    @Before
    public void configurarCenario() {
        mercado = new MercadoFake("Mercado A")
                .preco("LEI-0001", "1.00")
                .frete("0.00")
                .protocolo("P-1");
        repositorio = new RepositorioEmMemoria();
        sistema = new SistemaCompras(List.of(mercado), repositorio);
    }

    @Test
    public void totalIgualAoAntigoLimitePermiteCompra() {
        // Uma cotação válida pode atingir o valor da antiga sentinela.
        mercado.preco("LEI-0001", "999999999.00");
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(new BigDecimal("999999999.00"), resultado.getTotalLote());
        assertEquals(1, mercado.chamadasComprar());
        assertEquals(1, repositorio.salvos().size());
    }

    @Test
    public void empateEscolheNomeMinusculoQuandoEleEstaPrimeiro() {
        MercadoFake minusculo = new MercadoFake("a")
                .preco("LEI-0001", "1.00").frete("0.00");
        MercadoFake maiusculo = new MercadoFake("B")
                .preco("LEI-0001", "1.00").frete("0.00");
        // Coloca a primeiro e B depois, com preços e fretes iguais.
        sistema = new SistemaCompras(List.of(minusculo, maiusculo), repositorio);
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        // No empate, o legado compra apenas do primeiro mercado da lista.
        assertEquals("a", resultado.getMercadoVencedor());
        assertEquals(1, minusculo.chamadasComprar());
        assertEquals(0, maiusculo.chamadasComprar());
    }

    @Test
    public void empateEscolheNomeMaiusculoQuandoEleEstaPrimeiro() {
        MercadoFake minusculo = new MercadoFake("a")
                .preco("LEI-0001", "1.00").frete("0.00");
        MercadoFake maiusculo = new MercadoFake("B")
                .preco("LEI-0001", "1.00").frete("0.00");
        // Inverte a ordem dos mesmos nomes, mantendo preços e fretes iguais.
        sistema = new SistemaCompras(List.of(maiusculo, minusculo), repositorio);
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        // A mudança do vencedor mostra que a ordem da lista decide o empate.
        assertEquals("B", resultado.getMercadoVencedor());
        assertEquals(0, minusculo.chamadasComprar());
        assertEquals(1, maiusculo.chamadasComprar());
    }
}

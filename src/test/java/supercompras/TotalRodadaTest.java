package supercompras;

import static org.junit.Assert.assertEquals;

import java.util.List;
import java.util.Map;
import java.math.BigDecimal;

import org.junit.Before;
import org.junit.Test;

public class TotalRodadaTest {

    private MercadoFake mercadoA;
    private RepositorioEmMemoria repositorio;
    private SistemaCompras sistema;

    // Cria objetos novos antes de cada teste.
    @Before
    public void configurarCenario() {
        mercadoA = new MercadoFake("Mercado A")
                .frete("0.00")
                .protocolo("P-A");

        repositorio = new RepositorioEmMemoria();
        sistema = new SistemaCompras(List.of(mercadoA), repositorio);

    }

    @Test
    public void arredondaLinhaComHalfEvenParaBaixo() {
        mercadoA.preco("LEI-0001", "0.125");
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        // Executa a rodada pelo fluxo público.
        ResultadoRodada resultado = sistema.fecharRodada();

        // HALF_EVEN deve produzir doze centavos.
        assertEquals(new BigDecimal("0.12"), resultado.getTotalLote());

    }

    @Test
    public void somaLinhasArredondadasIndividualmente() {
        // Configura dois produtos diferentes com preço fracionário.
        mercadoA.preco("LEI-0001", "0.125")
                .preco("CAF-0002", "0.125");

        sistema.receberLista("ana", Map.of(
                "LEI-0001", 1,
                "CAF-0002", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        // Soma os resultados de cada linha arredondada.
        assertEquals(new BigDecimal("0.24"), resultado.getTotalLote());
    }

    @Test
    public void arredondaFreteComHalfEvenESomaAoTotal() {
        // O frete de 0.125 deve ser arredondado para 0.12.
        mercadoA.preco("LEI-0001", "1.00").frete("0.125");
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(new BigDecimal("1.12"), resultado.getTotalLote());
    }

    @Test
    public void arredondaLinhaComHalfEvenParaCima() {
        // O centavo par mais próximo de 0.135 é 0.14.
        mercadoA.preco("LEI-0001", "0.135");
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(new BigDecimal("0.14"), resultado.getTotalLote());
    }

    @Test
    public void multiplicaPrecoPelaQuantidadeAntesDeArredondar() {
        // Arredonda a linha de 0.405, preservando a precisão do preço original.
        mercadoA.preco("LEI-0001", "0.135");
        sistema.receberLista("ana", Map.of("LEI-0001", 3));

        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals(new BigDecimal("0.40"), resultado.getTotalLote());
    }

    @Test
    public void expoeTotalDecimalComEscalaDois() {
        mercadoA.preco("LEI-0001", "0.10");
        sistema.receberLista("ana", Map.of("LEI-0001", 3));

        ResultadoRodada resultado = sistema.fecharRodada();

        // BigDecimal.equals também verifica as duas casas decimais.
        assertEquals(new BigDecimal("0.30"), resultado.getTotalLote());
    }
}

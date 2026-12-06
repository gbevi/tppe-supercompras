package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.Before;
import org.junit.Test;

/**
 * Caracterização da escolha do vencedor no legado (issue #16).
 *
 * <p>Registra o limite artificial e o desempate pela ordem dos mercados.
 * As expectativas serão atualizadas conforme RN-05 e RN-06 forem corrigidas
 * na frente C (issue #18).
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
    public void totalIgualAoLimiteLancaNullPointerExceptionSemComprar() {
        // Usa um total igual ao limite inicial da escolha do vencedor.
        mercado.preco("LEI-0001", "999999999.00");
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        // A comparação usa < e deixa o vencedor nulo quando o total é igual ao limite.
        assertThrows(NullPointerException.class, sistema::fecharRodada);

        // Confirma que a falha acontece antes de comprar ou salvar pedidos.
        assertEquals(0, mercado.chamadasComprar());
        assertTrue(repositorio.tentativas().isEmpty());
        assertTrue(repositorio.salvos().isEmpty());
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

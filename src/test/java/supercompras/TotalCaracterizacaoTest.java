package supercompras;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.Before;
import org.junit.Test;

/**
 * Caracterização do cálculo do total no legado (issue #16).
 *
 * <p>Os testes de cotação ainda registram a precisão do double
 * e serão atualizados na implementação da RN-05 (issue #18).
 *
 * <p>As expectativas referentes ao fracionamento dos pedidos
 * foram atualizadas conforme RN-07 (issue #23).
 */
public class TotalCaracterizacaoTest {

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
    public void totalDaCotacaoPreservaErroDePrecisaoDoDouble() {
        // Usa dez centavos para expor a perda de precisão do double.
        mercado.preco("LEI-0001", "0.10");

        // Consulta o preço total de três unidades.
        Optional<Cotacao> cotacao = new Cotador().cotar(mercado, Map.of("LEI-0001", 3));

        // Confirma que a cotação foi aceita e registra o valor exato do legado.
        assertTrue(cotacao.isPresent());
        // O delta zero exige igualdade exata com o resultado esperado.
        assertEquals(0.30000000000000004, cotacao.get().total(), 0.0);
    }

    @Test
    public void cotacaoSomaLinhasSemArredondar() {
        // Configura dois produtos que precisam de arredondamento.
        mercado.preco("LEI-0001", "0.125")
                .preco("CAF-0002", "0.125");
        Map<String, Integer> itens = Map.of("LEI-0001", 1, "CAF-0002", 1);

        // Consulta o total dos dois produtos antes de montar o pedido.
        Optional<Cotacao> cotacao = new Cotador().cotar(mercado, itens);

        assertTrue(cotacao.isPresent());
        // Na cotação, o legado soma 0.125 + 0.125 diretamente.
        assertEquals(0.25, cotacao.get().total(), 0.0);
    }

    @Test
    public void rodadaSomaValoresArredondados() {
        // Configura dois produtos que precisam de arredondamento.
        mercado.preco("LEI-0001", "0.125")
                .preco("CAF-0002", "0.125");
        Map<String, Integer> itens = Map.of("LEI-0001", 1, "CAF-0002", 1);

        // Envia a lista de Ana e executa a compra e a montagem do pedido.
        sistema.receberLista("ana", itens);
        ResultadoRodada resultado = sistema.fecharRodada();

        // RN-07: cada linha é arredondada com HALF_EVEN antes do rateio.
        assertEquals(new BigDecimal("0.24"), resultado.getTotalLote());
    }
}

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
 * <p>As expectativas da caracterização foram atualizadas para as regressões
 * de precisão decimal e arredondamento HALF_EVEN da RN-05 (issue #18).
 * O fracionamento conserva os centavos conforme RN-07 (issue #23).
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
    public void totalDaCotacaoPreservaPrecisaoDecimal() {
        // Usa dez centavos para verificar a precisão decimal do cálculo.
        mercado.preco("LEI-0001", "0.10");

        // Consulta o preço total de três unidades.
        Optional<Cotacao> cotacao = new Cotador().cotar(mercado, Map.of("LEI-0001", 3));

        // Confirma a cotação e seu total monetário com duas casas decimais.
        assertTrue(cotacao.isPresent());
        assertEquals(new BigDecimal("0.30"), cotacao.get().total());
    }

    @Test
    public void cotacaoSomaLinhasArredondadas() {
        // Configura dois produtos que precisam de arredondamento.
        mercado.preco("LEI-0001", "0.125")
                .preco("CAF-0002", "0.125");
        Map<String, Integer> itens = Map.of("LEI-0001", 1, "CAF-0002", 1);

        // Consulta o total dos dois produtos antes de montar o pedido.
        Optional<Cotacao> cotacao = new Cotador().cotar(mercado, itens);

        assertTrue(cotacao.isPresent());
        // Cada linha de 0.125 vira 0.12 antes da soma.
        assertEquals(new BigDecimal("0.24"), cotacao.get().total());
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

        // O total da rodada vem das linhas arredondadas da cotação.
        assertEquals(new BigDecimal("0.24"), resultado.getTotalLote());
    }
}

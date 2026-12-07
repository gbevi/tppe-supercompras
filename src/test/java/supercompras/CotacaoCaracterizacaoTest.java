package supercompras;

import static org.junit.Assert.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * Regressão da escolha pelo total completo, originada na caracterização.
 *
 * <p>A expectativa foi atualizada com a correção da RN-05 (M4).
 */
public class CotacaoCaracterizacaoTest {

    @Test
    public void freteEntraNaEscolhaDoVencedor() {
        // Itens mais baratos (5.00), mas frete absurdo (100.00) -> total real 105.00
        MercadoFake freteCaro = new MercadoFake("FreteCaro")
                .preco("LEI-0001", "5.00")
                .frete("100.00")
                .protocolo("P-CARO");
        // Itens um pouco mais caros (6.00), frete grátis -> total real 6.00
        MercadoFake freteGratis = new MercadoFake("FreteGratis")
                .preco("LEI-0001", "6.00")
                .frete("0.00")
                .protocolo("P-GRATIS");

        SistemaCompras sistema = new SistemaCompras(List.of(freteCaro, freteGratis), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 1));

        // RN-05 considera o frete para escolher a venda de menor total.
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("FreteGratis", resultado.getMercadoVencedor());
        assertEquals(1, freteCaro.chamadasFrete());
        assertEquals(1, freteGratis.chamadasFrete());
    }
}

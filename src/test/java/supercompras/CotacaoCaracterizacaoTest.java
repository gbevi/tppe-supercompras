package supercompras;

import static org.junit.Assert.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * Testes de caracterização do comportamento LEGADO na cotação.
 *
 * <p>Mantém apenas o comportamento legado fora do escopo da RN-04 (escolha do
 * vencedor ignorando frete), que será substituído pela RN-05 (M4).
 */
public class CotacaoCaracterizacaoTest {

    @Test
    public void freteNaoEntraNaEscolhaDoVencedor() {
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

        // RN-04 consulta frete() na cotação, mas o legado ainda ignora o frete na escolha (RN-05)
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("FreteCaro", resultado.getMercadoVencedor());
        assertEquals(1, freteCaro.chamadasFrete());
        assertEquals(1, freteGratis.chamadasFrete());
    }
}

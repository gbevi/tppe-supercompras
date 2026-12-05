package supercompras;

import static org.junit.Assert.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * Testes de caracterização do comportamento LEGADO na cotação (RN-04).
 *
 * <p>Registram o que o sistema faz HOJE (mesmo incorreto) para formar a rede
 * de segurança antes da refatoração (#12). Serão substituídos na frente C (#13).
 */
public class CotacaoCaracterizacaoTest {

    @Test
    public void errorDoMercadoNaoDerrubaARodadaEOutroMercadoVence() {
        MercadoFake comError = new MercadoFake("A")
                .falhaAoCotar(new StackOverflowError("erro grave simulado da JVM"));
        MercadoFake valido = new MercadoFake("B")
                .preco("LEI-0001", "5.00")
                .frete("2.00")
                .protocolo("P-B");

        SistemaCompras sistema = new SistemaCompras(List.of(comError, valido), new RepositorioEmMemoria());
        sistema.receberLista("ana", Map.of("LEI-0001", 2));

        // Legado engole Error durante a cotação e segue para o próximo mercado
        ResultadoRodada resultado = sistema.fecharRodada();

        assertEquals("B", resultado.getMercadoVencedor());
        assertEquals(1, valido.chamadasComprar());
    }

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
